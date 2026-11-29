package com.infinance.ai.service;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import com.infinance.ai.dto.AiInsightRequest;
import com.infinance.ai.dto.AiInsightResponse;
import com.infinance.common.config.AiProperties;
import com.infinance.common.config.FinancialProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.MDC;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;

@Service
public class AiInsightService {

    private static final Logger log = LoggerFactory.getLogger(AiInsightService.class);

    private final AiProperties properties;
    private final FinancialProperties financialProperties;
    /** Boot-managed ObjectMapper — shared, not created per call. */
    private final ObjectMapper objectMapper;
    private final Cache cache;
    private final RestClient client;

    public AiInsightService(AiProperties properties, FinancialProperties financialProperties,
                            CacheManager cacheManager, ObjectMapper objectMapper) {
        this.properties = properties;
        this.financialProperties = financialProperties;
        this.objectMapper = objectMapper;
        this.cache = cacheManager.getCache("ai-insights");

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(3000);
        factory.setReadTimeout(5000);
        this.client = RestClient.builder().requestFactory(factory).build();
    }

    public AiInsightResponse explain(AiInsightRequest request) {
        String disclaimer = financialProperties.getDisclaimer();
        if (!properties.isEnabled()) return new AiInsightResponse(false, null, disclaimer, "DISABLED");
        if (properties.getApiKey() == null || properties.getApiKey().isBlank()) {
            return new AiInsightResponse(true, null, disclaimer, "NOT_CONFIGURED");
        }
        String serialized = write(request.calculationResult());
        String key = sha256Hex(serialized);
        if (cache != null) {
            Cache.ValueWrapper value = cache.get(key);
            if (value != null) return (AiInsightResponse) value.get();
        }
        String prompt = properties.getPromptTemplate().replace("{{results}}", serialized);
        for (int attempt = 0; attempt < 3; attempt++) {
            try {
                JsonNode response = client.post().uri(properties.getEndpoint()).contentType(MediaType.APPLICATION_JSON)
                        .header("x-api-key", properties.getApiKey())
                        .header("anthropic-version", "2023-06-01")
                        .body(Map.of("model", properties.getModel(), "max_tokens", 700,
                                "messages", new Object[]{Map.of("role", "user", "content", prompt)}))
                        .retrieve().body(JsonNode.class);
                // Read the first text content block safely (Anthropic API: content[].type="text")
                String text = null;
                if (response != null) {
                    JsonNode content = response.path("content");
                    for (JsonNode block : content) {
                        if ("text".equals(block.path("type").asString(""))) {
                            text = block.path("text").asString(null);
                            break;
                        }
                    }
                }
                AiInsightResponse result = new AiInsightResponse(true, text, disclaimer, "GENERATED");
                if (cache != null) cache.put(key, result);
                return result;
            } catch (RuntimeException ex) {
                String correlationId = MDC.get("correlationId");
                log.warn("[correlationId={}] AI explanation outbound attempt {} failed: {}",
                        correlationId, attempt + 1, ex.getMessage());
                try {
                    Thread.sleep(150L * (attempt + 1));
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    log.warn("[correlationId={}] AI explanation retry interrupted", correlationId);
                    break;
                }
            }
        }
        String correlationId = MDC.get("correlationId");
        log.error("[correlationId={}] All AI explanation outbound attempts exhausted", correlationId);
        return new AiInsightResponse(true, null, disclaimer, "UNAVAILABLE");
    }

    private String write(Object value) {
        try { return objectMapper.writeValueAsString(value); }
        catch (Exception ex) { return String.valueOf(value); }
    }

    private static String sha256Hex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}
