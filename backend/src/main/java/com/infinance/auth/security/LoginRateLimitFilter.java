package com.infinance.auth.security;

import com.github.benmanes.caffeine.cache.Cache;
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

@Component
public class LoginRateLimitFilter extends OncePerRequestFilter {
    private static final int MAX_ATTEMPTS = 5;
    private static final Duration WINDOW_DURATION = Duration.ofMinutes(15);
    private final ObjectMapper objectMapper;
    private final ClientIpResolver clientIpResolver;
    private final Cache<String, Bucket> buckets = RateLimitBuckets.buildDefault();

    public LoginRateLimitFilter(ObjectMapper objectMapper, ClientIpResolver clientIpResolver) {
        this.objectMapper = objectMapper;
        this.clientIpResolver = clientIpResolver;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        if ("POST".equalsIgnoreCase(request.getMethod()) && "/api/v1/auth/login".equals(request.getRequestURI())) {
            String ip = clientIpResolver.resolve(request);
            Bandwidth limit = Bandwidth.builder().capacity(MAX_ATTEMPTS)
                    .refillIntervally(MAX_ATTEMPTS, WINDOW_DURATION).build();
            Bucket bucket = RateLimitBuckets.getOrCreate(buckets, ip, limit);

            if (!bucket.tryConsume(1)) {
                response.setStatus(429);
                response.setHeader("Retry-After", "900");
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                ErrorResponse error = ErrorResponse.of(429, "TOO_MANY_REQUESTS",
                        "Too many login attempts. Please try again in 15 minutes.");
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
