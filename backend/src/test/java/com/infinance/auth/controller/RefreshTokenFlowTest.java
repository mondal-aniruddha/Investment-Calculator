package com.infinance.auth.controller;

import com.infinance.auth.dto.LoginRequest;
import com.infinance.auth.entity.UserEntity;
import com.infinance.auth.repository.UserRepository;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import tools.jackson.databind.ObjectMapper;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class RefreshTokenFlowTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("Login sets HttpOnly refresh cookie; /refresh requires CSRF, rotates token, and revokes family on reuse")
    void refreshRotatesAndDetectsReuseAndEnforcesCsrf() throws Exception {
        UserEntity user = new UserEntity(
                "refresh.test@example.com",
                passwordEncoder.encode("Password123!"),
                "Refresh Test",
                null, null, false, null, false, "ACTIVE", "refresh_test"
        );
        userRepository.save(user);

        // 1. Login issues HttpOnly refresh cookie
        MvcResult loginResult = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new LoginRequest("refresh.test@example.com", "Password123!"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andReturn();

        Cookie refreshCookie1 = loginResult.getResponse().getCookie(AuthController.REFRESH_COOKIE_NAME);
        assertThat(refreshCookie1).isNotNull();
        assertThat(refreshCookie1.isHttpOnly()).isTrue();

        // 2. /refresh without CSRF token must be rejected with 403
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1))
                .andExpect(status().isForbidden());

        // 3. Fetch XSRF-TOKEN cookie from /csrf
        MvcResult csrfRes = mockMvc.perform(get("/api/v1/auth/csrf"))
                .andExpect(status().isNoContent())
                .andReturn();
        Cookie xsrfCookie = csrfRes.getResponse().getCookie("XSRF-TOKEN");
        assertThat(xsrfCookie).isNotNull();

        // 4. /refresh with valid cookie + CSRF header rotates cookie and issues new access token
        MvcResult refreshRes = mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token", notNullValue()))
                .andReturn();

        Cookie refreshCookie2 = refreshRes.getResponse().getCookie(AuthController.REFRESH_COOKIE_NAME);
        assertThat(refreshCookie2).isNotNull();
        assertThat(refreshCookie2.getValue()).isNotEqualTo(refreshCookie1.getValue());

        // 5. Replaying refreshCookie1 must fail 401 and revoke the family (so refreshCookie2 also fails 401)
        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie1, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/v1/auth/refresh")
                        .cookie(refreshCookie2, xsrfCookie)
                        .header("X-XSRF-TOKEN", xsrfCookie.getValue()))
                .andExpect(status().isUnauthorized());
    }
}
