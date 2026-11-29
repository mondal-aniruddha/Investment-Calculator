package com.infinance.common.config;

import tools.jackson.databind.ObjectMapper;
import com.infinance.auth.security.JwtAuthenticationFilter;
import com.infinance.auth.security.OtpRateLimitFilter;
import com.infinance.common.exception.ErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.provisioning.InMemoryUserDetailsManager;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.csrf.CsrfTokenRequestAttributeHandler;

@Configuration
@EnableMethodSecurity
public class SecurityConfiguration {

    /**
     * Uses the Boot-managed {@link ObjectMapper} (Jackson 3 / tools.jackson in Boot
     * 4.2)
     * rather than creating a new instance per handler.
     */
    @Bean
    SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            JwtAuthenticationFilter jwtFilter,
            OtpRateLimitFilter otpRateLimitFilter,
            ObjectMapper objectMapper) throws Exception {
        CookieCsrfTokenRepository csrfRepo = CookieCsrfTokenRepository.withHttpOnlyFalse();
        csrfRepo.setCookiePath("/");
        CsrfTokenRequestAttributeHandler csrfHandler = new CsrfTokenRequestAttributeHandler();
        csrfHandler.setCsrfRequestAttributeName(null);

        http.cors(Customizer.withDefaults())
                .csrf(csrf -> csrf
                        .csrfTokenRepository(csrfRepo)
                        .csrfTokenRequestHandler(csrfHandler)
                        .ignoringRequestMatchers(request -> {
                            String uri = request.getRequestURI();
                            return !(uri.equals(ApiConstants.AUTH + "/refresh")
                                    || uri.equals(ApiConstants.AUTH + "/logout"));
                        }))
                .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .contentTypeOptions(options -> {
                        })
                        .contentSecurityPolicy(
                                csp -> csp.policyDirectives("default-src 'self'; frame-ancestors 'none'"))
                        .frameOptions(options -> options.deny())
                        .httpStrictTransportSecurity(hsts -> hsts.includeSubDomains(true).maxAgeInSeconds(31536000)))
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint(authenticationEntryPoint(objectMapper))
                        .accessDeniedHandler(accessDeniedHandler(objectMapper)))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(
                                ApiConstants.AUTH + "/register",
                                ApiConstants.AUTH + "/register/verify",
                                ApiConstants.AUTH + "/otp/resend",
                                ApiConstants.AUTH + "/login",
                                ApiConstants.AUTH + "/2fa/verify",
                                ApiConstants.AUTH + "/refresh",
                                ApiConstants.AUTH + "/logout",
                                ApiConstants.AUTH + "/csrf",
                                ApiConstants.INVESTING + "/**",
                                ApiConstants.MUTUAL_FUNDS + "/**",
                                ApiConstants.TAX + "/**",
                                ApiConstants.RETIREMENT + "/**",
                                ApiConstants.LOANS + "/**",
                                ApiConstants.FIXED_INCOME + "/**",
                                ApiConstants.GOALS + "/**",
                                ApiConstants.HEALTH_SCORE + "/**",
                                ApiConstants.NET_WORTH + "/**",
                                ApiConstants.SIMULATIONS + "/**",
                                ApiConstants.ANALYSIS + "/**",
                                ApiConstants.REPORTS + "/**",
                                ApiConstants.INSIGHTS + "/**",
                                ApiConstants.MARKET + "/**",
                                ApiConstants.LEARN + "/**",
                                ApiConstants.GLOSSARY + "/**",
                                ApiConstants.QUERIES + "/**",
                                ApiConstants.BEGINNER + "/**",
                                ApiConstants.CONFIG + "/owner-contact",
                                ApiConstants.CONFIG + "/team",
                                ApiConstants.CONFIG + "/assumptions",
                                ApiConstants.CONFIG + "/refresh-status",
                                "/v3/api-docs/**",
                                "/swagger-ui/**",
                                "/swagger-ui.html",
                                "/actuator/health",
                                "/actuator/health/liveness",
                                "/actuator/health/readiness")
                        .permitAll()
                        .requestMatchers(ApiConstants.ADMIN + "/**").hasRole("ADMIN")
                        .requestMatchers(ApiConstants.CONFIG + "/refresh").hasRole("ADMIN")
                        // /actuator/metrics and /actuator/info require ADMIN — deny-by-default covers
                        // the rest
                        .requestMatchers("/actuator/**").hasRole("ADMIN")
                        .requestMatchers(ApiConstants.AUTH + "/**", ApiConstants.SCENARIOS + "/**").hasRole("USER")
                        .anyRequest().denyAll())
                .httpBasic(basic -> {
                })
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                .addFilterBefore(otpRateLimitFilter, JwtAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public AuthenticationEntryPoint authenticationEntryPoint(ObjectMapper objectMapper) {
        return (request, response, authException) -> {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            String correlationId = request.getHeader("X-Correlation-ID");
            if (correlationId == null) {
                correlationId = org.slf4j.MDC.get("correlationId");
            }
            ErrorResponse error = ErrorResponse.of(
                    HttpServletResponse.SC_UNAUTHORIZED,
                    "UNAUTHORIZED",
                    "Full authentication is required to access this resource",
                    List.of(),
                    correlationId);
            objectMapper.writeValue(response.getOutputStream(), error);
        };
    }

    @Bean
    public AccessDeniedHandler accessDeniedHandler(ObjectMapper objectMapper) {
        return (request, response, accessDeniedException) -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType(MediaType.APPLICATION_JSON_VALUE);
            String correlationId = request.getHeader("X-Correlation-ID");
            if (correlationId == null) {
                correlationId = org.slf4j.MDC.get("correlationId");
            }
            ErrorResponse error = ErrorResponse.of(
                    HttpServletResponse.SC_FORBIDDEN,
                    "FORBIDDEN",
                    "Access is denied to this resource",
                    List.of(),
                    correlationId);
            objectMapper.writeValue(response.getOutputStream(), error);
        };
    }

    @Bean
    UserDetailsService userDetailsService(AdminSecurityProperties config, PasswordEncoder encoder) {
        return new InMemoryUserDetailsManager(User.withUsername(config.getUsername())
                .password(encoder.encode(config.getPassword()))
                .roles("ADMIN")
                .build());
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}
