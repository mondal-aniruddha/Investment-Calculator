package com.infinance.auth.service;

import com.infinance.auth.config.JwtProperties;
import com.infinance.auth.entity.RefreshTokenEntity;
import com.infinance.auth.repository.RefreshTokenRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;
import java.util.UUID;

/**
 * Manages opaque rotating refresh tokens stored as SHA-256 hashes.
 * Reusing an already-rotated token revokes the entire token family.
 */
@Service
public class RefreshTokenService {

    private static final Logger log = LoggerFactory.getLogger(RefreshTokenService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final RefreshTokenRepository repository;
    private final JwtProperties jwtProperties;

    public record IssuedRefreshToken(String rawToken, String userId, Instant expiresAt) {}

    public RefreshTokenService(RefreshTokenRepository repository, JwtProperties jwtProperties) {
        this.repository = repository;
        this.jwtProperties = jwtProperties;
    }

    @Transactional
    public IssuedRefreshToken issue(String userId) {
        return issueInFamily(userId, UUID.randomUUID().toString());
    }

    @Transactional
    public Optional<IssuedRefreshToken> rotate(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return Optional.empty();
        }
        Optional<RefreshTokenEntity> existingOpt = repository.findByTokenHash(sha256Hex(rawToken));
        if (existingOpt.isEmpty()) {
            return Optional.empty();
        }
        RefreshTokenEntity existing = existingOpt.get();
        Instant now = Instant.now();

        if (existing.getRevokedAt() != null) {
            // Replay of a rotated/revoked token — revoke the whole family immediately
            log.warn("Refresh token reuse detected for userId={} familyId={}; revoking token family",
                    existing.getUserId(), existing.getFamilyId());
            repository.revokeFamily(existing.getFamilyId(), now);
            return Optional.empty();
        }

        if (existing.getExpiresAt().isBefore(now)) {
            existing.setRevokedAt(now);
            repository.save(existing);
            return Optional.empty();
        }

        IssuedRefreshToken next = issueInFamily(existing.getUserId(), existing.getFamilyId());
        existing.setRevokedAt(now);
        repository.findByTokenHash(sha256Hex(next.rawToken()))
                .ifPresent(saved -> existing.setReplacedById(saved.getId()));
        repository.save(existing);
        return Optional.of(next);
    }

    @Transactional
    public void revokeByRawToken(String rawToken) {
        if (rawToken == null || rawToken.isBlank()) {
            return;
        }
        repository.findByTokenHash(sha256Hex(rawToken)).ifPresent(token ->
                repository.revokeFamily(token.getFamilyId(), Instant.now()));
    }

    @Transactional
    public void revokeAllForUser(String userId) {
        repository.revokeAllForUser(userId, Instant.now());
    }

    private IssuedRefreshToken issueInFamily(String userId, String familyId) {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        String rawToken = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
        Instant expiresAt = Instant.now().plusSeconds(jwtProperties.getRefreshExpirationSeconds());
        RefreshTokenEntity entity = new RefreshTokenEntity(userId, familyId, sha256Hex(rawToken), expiresAt);
        repository.save(entity);
        return new IssuedRefreshToken(rawToken, userId, expiresAt);
    }

    private static String sha256Hex(String input) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }
}
