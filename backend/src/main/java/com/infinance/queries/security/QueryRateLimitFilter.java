package com.infinance.queries.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.infinance.common.config.ApiConstants;
import com.infinance.common.exception.ErrorResponse;
import com.infinance.common.web.ClientIpResolver;
import com.infinance.common.web.RateLimitBuckets;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.MDC;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.List;

@Component
public class QueryRateLimitFilter extends OncePerRequestFilter {

    private static final int MAX_SUBMISSIONS_PER_HOUR = 5;
    private static final Duration WINDOW_DURATION = Duration.ofHours(1);

    private final Cache<String, Bucket> buckets = RateLimitBuckets.buildDefault();
    private final ObjectMapper mapper;
    private final ClientIpResolver clientIpResolver;

    public QueryRateLimitFilter(ObjectMapper mapper, ClientIpResolver clientIpResolver) {
        this.mapper = mapper;
        this.clientIpResolver = clientIpResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod()) && ApiConstants.QUERIES.equals(request.getRequestURI())) {
            String ip = clientIpResolver.resolve(request);
            Bandwidth limit = Bandwidth.builder().capacity(MAX_SUBMISSIONS_PER_HOUR)
                    .refillIntervally(MAX_SUBMISSIONS_PER_HOUR, WINDOW_DURATION).build();
            Bucket bucket = RateLimitBuckets.getOrCreate(buckets, ip, limit);

            if (!bucket.tryConsume(1)) {
                String correlationId = request.getHeader("X-Correlation-ID");
                if (correlationId == null || correlationId.isBlank()) {
                    correlationId = MDC.get("correlationId");
                }

                response.setStatus(429);
                response.setHeader("Retry-After", "3600");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);

                ErrorResponse error = ErrorResponse.of(
                        429,
                        "RATE_LIMIT_EXCEEDED",
                        "Too many query submissions from this IP. Please retry in 1 hour.",
                        List.of(),
                        correlationId
                );
                mapper.writeValue(response.getOutputStream(), error);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    public void reset() {
        buckets.invalidateAll();
    }
}
