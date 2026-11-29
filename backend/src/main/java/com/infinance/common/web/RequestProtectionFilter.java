package com.infinance.common.web;

import com.github.benmanes.caffeine.cache.Cache;
import com.infinance.common.exception.ErrorResponse;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.micrometer.core.instrument.MeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import org.springframework.web.servlet.HandlerMapping;
import tools.jackson.databind.ObjectMapper;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

@Component
public class RequestProtectionFilter extends OncePerRequestFilter {
    static final long MAX_REQUEST_BYTES = 1_048_576L;
    private final Cache<String, Bucket> buckets = RateLimitBuckets.buildDefault();
    private final MeterRegistry meterRegistry;
    private final ObjectMapper objectMapper;
    private final ClientIpResolver clientIpResolver;

    public RequestProtectionFilter(MeterRegistry meterRegistry, ObjectMapper objectMapper,
                                   ClientIpResolver clientIpResolver) {
        this.meterRegistry = meterRegistry;
        this.objectMapper = objectMapper;
        this.clientIpResolver = clientIpResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String correlationId = request.getHeader("X-Correlation-ID");
        if (correlationId == null || correlationId.isBlank() || correlationId.length() > 100) {
            correlationId = UUID.randomUUID().toString();
        }
        response.setHeader("X-Correlation-ID", correlationId);
        MDC.put("correlationId", correlationId);

        String metricRoute = "unmatched";
        try {
            if (request.getContentLengthLong() > MAX_REQUEST_BYTES) {
                writeTooLarge(response, correlationId);
                metricRoute = "rejected_too_large";
                return;
            }
            String key = clientIpResolver.resolve(request);
            Bandwidth limit = Bandwidth.builder().capacity(120)
                    .refillIntervally(120, Duration.ofMinutes(1)).build();
            Bucket bucket = RateLimitBuckets.getOrCreate(buckets, key, limit);
            if (!bucket.tryConsume(1)) {
                response.setStatus(429);
                response.setHeader("Retry-After", "60");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ErrorResponse error = ErrorResponse.of(
                        429,
                        "RATE_LIMIT_EXCEEDED",
                        "Too many requests. Please retry in 60 seconds.",
                        List.of(),
                        correlationId
                );
                objectMapper.writeValue(response.getOutputStream(), error);
                metricRoute = "rejected_rate_limit";
                return;
            }

            SizeLimitingRequestWrapper wrappedRequest = new SizeLimitingRequestWrapper(request, MAX_REQUEST_BYTES);
            try {
                chain.doFilter(wrappedRequest, response);
                Object pattern = wrappedRequest.getAttribute(HandlerMapping.BEST_MATCHING_PATTERN_ATTRIBUTE);
                if (pattern != null) {
                    metricRoute = pattern.toString();
                }
            } catch (RequestTooLargeException ex) {
                metricRoute = "rejected_too_large";
                if (!response.isCommitted()) {
                    writeTooLarge(response, correlationId);
                }
            } catch (ServletException ex) {
                if (hasRequestTooLargeCause(ex)) {
                    metricRoute = "rejected_too_large";
                    if (!response.isCommitted()) {
                        writeTooLarge(response, correlationId);
                    }
                } else {
                    throw ex;
                }
            }
        } finally {
            meterRegistry.counter("infinance.http.requests", "method", request.getMethod(),
                    "route", metricRoute).increment();
            MDC.remove("correlationId");
        }
    }

    private void writeTooLarge(HttpServletResponse response, String correlationId) throws IOException {
        response.setStatus(HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        ErrorResponse error = ErrorResponse.of(
                HttpServletResponse.SC_REQUEST_ENTITY_TOO_LARGE,
                "REQUEST_TOO_LARGE",
                "Request body exceeds 1 MB",
                List.of(),
                correlationId
        );
        objectMapper.writeValue(response.getOutputStream(), error);
    }

    private static boolean hasRequestTooLargeCause(Throwable ex) {
        Throwable cur = ex;
        while (cur != null) {
            if (cur instanceof RequestTooLargeException) {
                return true;
            }
            cur = cur.getCause();
        }
        return false;
    }

    static final class RequestTooLargeException extends IOException {
        RequestTooLargeException() {
            super("Request body exceeds 1 MB");
        }
    }

    private static final class SizeLimitingRequestWrapper extends HttpServletRequestWrapper {
        private final long maxBytes;
        private ServletInputStream limitedInputStream;
        private BufferedReader reader;

        SizeLimitingRequestWrapper(HttpServletRequest request, long maxBytes) {
            super(request);
            this.maxBytes = maxBytes;
        }

        @Override
        public ServletInputStream getInputStream() throws IOException {
            if (limitedInputStream == null) {
                limitedInputStream = new SizeLimitingServletInputStream(super.getInputStream(), maxBytes);
            }
            return limitedInputStream;
        }

        @Override
        public BufferedReader getReader() throws IOException {
            if (reader == null) {
                String encoding = getCharacterEncoding();
                java.nio.charset.Charset charset = (encoding != null && !encoding.isBlank())
                        ? java.nio.charset.Charset.forName(encoding)
                        : StandardCharsets.UTF_8;
                reader = new BufferedReader(new InputStreamReader(getInputStream(), charset));
            }
            return reader;
        }
    }

    private static final class SizeLimitingServletInputStream extends ServletInputStream {
        private final ServletInputStream delegate;
        private final long maxBytes;
        private long bytesRead = 0;

        SizeLimitingServletInputStream(ServletInputStream delegate, long maxBytes) {
            this.delegate = delegate;
            this.maxBytes = maxBytes;
        }

        @Override
        public int read() throws IOException {
            int b = delegate.read();
            if (b != -1) {
                incrementAndCheck(1);
            }
            return b;
        }

        @Override
        public int read(byte[] b, int off, int len) throws IOException {
            int count = delegate.read(b, off, len);
            if (count > 0) {
                incrementAndCheck(count);
            }
            return count;
        }

        private void incrementAndCheck(long count) throws IOException {
            bytesRead += count;
            if (bytesRead > maxBytes) {
                throw new RequestTooLargeException();
            }
        }

        @Override
        public boolean isFinished() {
            return delegate.isFinished();
        }

        @Override
        public boolean isReady() {
            return delegate.isReady();
        }

        @Override
        public void setReadListener(ReadListener readListener) {
            delegate.setReadListener(readListener);
        }
    }
}
