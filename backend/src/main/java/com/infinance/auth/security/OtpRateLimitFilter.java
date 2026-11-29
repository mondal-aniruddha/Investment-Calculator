package com.infinance.auth.security;

import com.github.benmanes.caffeine.cache.Cache;
import com.infinance.auth.config.OtpProperties;
import com.infinance.common.exception.ErrorResponse;
import com.infinance.common.web.ClientIpResolver;
import com.infinance.common.web.RateLimitBuckets;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.ObjectMapper;

import java.io.IOException;
import java.time.Duration;
import java.util.Set;

@Component
public class OtpRateLimitFilter extends OncePerRequestFilter {

    private static final Set<String> RATE_LIMITED_PATHS = Set.of(
            "/api/v1/auth/register",
            "/api/v1/auth/register/verify",
            "/api/v1/auth/otp/resend",
            "/api/v1/auth/2fa/verify"
    );

    private final OtpProperties otpProperties;
    private final ObjectMapper objectMapper;
    private final ClientIpResolver clientIpResolver;
    private final Cache<String, Bucket> buckets = RateLimitBuckets.buildDefault();

    public OtpRateLimitFilter(OtpProperties otpProperties, ObjectMapper objectMapper, ClientIpResolver clientIpResolver) {
        this.otpProperties = otpProperties;
        this.objectMapper = objectMapper;
        this.clientIpResolver = clientIpResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String path = request.getRequestURI();
        if ("POST".equalsIgnoreCase(request.getMethod()) && RATE_LIMITED_PATHS.contains(path)) {
            String clientIp = clientIpResolver.resolve(request);
            int hourlyLimit = Math.max(10, otpProperties.getMaxSendsPerIpHour());

            Bandwidth limit = Bandwidth.builder().capacity(hourlyLimit)
                    .refillIntervally(hourlyLimit, Duration.ofHours(1)).build();
            Bucket bucket = RateLimitBuckets.getOrCreate(buckets, clientIp, limit);

            if (!bucket.tryConsume(1)) {
                response.setStatus(429);
                response.setHeader("Retry-After", "3600");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ErrorResponse error = ErrorResponse.of(429, "RATE_LIMIT_EXCEEDED",
                        "Too many verification requests from this IP. Please try again later.");
                objectMapper.writeValue(response.getOutputStream(), error);
                return;
            }
        }
        chain.doFilter(request, response);
    }

    public void reset() {
        buckets.invalidateAll();
    }
}
