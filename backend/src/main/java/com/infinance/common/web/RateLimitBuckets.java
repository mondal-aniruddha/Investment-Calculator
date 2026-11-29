package com.infinance.common.web;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;

import java.time.Duration;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;

/**
 * Factory for Caffeine-backed, bounded, expiring rate-limit {@link Bucket} caches.
 *
 * <p>The previous implementation used unbounded {@code ConcurrentHashMap<String, Bucket>}
 * which grows without bound — a denial-of-service risk. This helper creates a Caffeine
 * cache with a maximum size and TTL-based expiry, so old entries are evicted automatically.</p>
 */
public final class RateLimitBuckets {

    private RateLimitBuckets() {}

    /**
     * Creates a Caffeine-backed bucket cache with:
     * <ul>
     *   <li>{@code maxSize} maximum entries (LRU eviction)</li>
     *   <li>{@code ttl} expiry after the last write (access resets the TTL)</li>
     * </ul>
     */
    public static Cache<String, Bucket> buildCache(long maxSize, Duration ttl) {
        return Caffeine.newBuilder()
                .maximumSize(maxSize)
                .expireAfterAccess(ttl.toMillis(), TimeUnit.MILLISECONDS)
                .build();
    }

    /**
     * Gets or creates a {@link Bucket} for the given key using the provided bandwidth.
     */
    public static Bucket getOrCreate(Cache<String, Bucket> cache, String key, Bandwidth bandwidth) {
        return cache.get(key, ignored -> Bucket.builder().addLimit(bandwidth).build());
    }

    /**
     * Convenience: creates a bucket cache for typical filter use-cases
     * (up to 100,000 unique IPs, entries expire after 1 hour of inactivity).
     */
    public static Cache<String, Bucket> buildDefault() {
        return buildCache(100_000L, Duration.ofHours(1));
    }
}
