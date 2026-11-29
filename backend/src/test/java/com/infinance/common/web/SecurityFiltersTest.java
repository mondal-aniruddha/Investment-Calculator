package com.infinance.common.web;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletInputStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import tools.jackson.databind.ObjectMapper;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class SecurityFiltersTest {

    @Test
    @DisplayName("ClientIpResolver ignores X-Forwarded-For from untrusted proxy")
    void ignoresXffFromUntrustedProxy() {
        ClientIpResolver.TrustedProxyProperties props = new ClientIpResolver.TrustedProxyProperties();
        props.setCidrs(List.of("10.0.0.1"));
        ClientIpResolver resolver = new ClientIpResolver(props);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("192.168.1.50");
        request.addHeader("X-Forwarded-For", "1.2.3.4");

        assertThat(resolver.resolve(request)).isEqualTo("192.168.1.50");
    }

    @Test
    @DisplayName("ClientIpResolver honours X-Forwarded-For from trusted proxy")
    void honoursXffFromTrustedProxy() {
        ClientIpResolver.TrustedProxyProperties props = new ClientIpResolver.TrustedProxyProperties();
        props.setCidrs(List.of("10.0.0.1"));
        ClientIpResolver resolver = new ClientIpResolver(props);

        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setRemoteAddr("10.0.0.1");
        request.addHeader("X-Forwarded-For", "203.0.113.9, 10.0.0.1");

        assertThat(resolver.resolve(request)).isEqualTo("203.0.113.9");
    }

    @Test
    @DisplayName("RequestProtectionFilter rejects chunked body exceeding 1 MB without Content-Length")
    void rejectsChunkedBodyOverLimit() throws Exception {
        ClientIpResolver resolver = new ClientIpResolver(new ClientIpResolver.TrustedProxyProperties());
        RequestProtectionFilter filter = new RequestProtectionFilter(
                new SimpleMeterRegistry(), new ObjectMapper(), resolver);

        byte[] oversized = new byte[1_048_577];
        MockHttpServletRequest request = new MockHttpServletRequest("POST", "/api/v1/tax/calculate") {
            @Override
            public long getContentLengthLong() {
                return -1L; // simulate Transfer-Encoding: chunked
            }

            @Override
            public ServletInputStream getInputStream() {
                ByteArrayInputStream bais = new ByteArrayInputStream(oversized);
                return new ServletInputStream() {
                    @Override public int read() { return bais.read(); }
                    @Override public int read(byte[] b, int off, int len) throws IOException { return bais.read(b, off, len); }
                    @Override public boolean isFinished() { return bais.available() == 0; }
                    @Override public boolean isReady() { return true; }
                    @Override public void setReadListener(ReadListener readListener) {}
                };
            }
        };
        MockHttpServletResponse response = new MockHttpServletResponse();

        FilterChain readingChain = (req, res) -> req.getInputStream().readAllBytes();
        filter.doFilter(request, response, readingChain);

        assertThat(response.getStatus()).isEqualTo(413);
    }
}
