package com.infinance.common.web;

import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

import java.net.InetAddress;
import java.net.UnknownHostException;
import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Resolves the real client IP address, honouring {@code X-Forwarded-For}
 * <em>only</em> when the direct connection comes from a trusted proxy CIDR.
 *
 * <p>Trusting XFF unconditionally lets any client spoof their IP and bypass
 * rate-limit buckets. By requiring the proxy to be listed in
 * {@code infinance.security.trusted-proxy-cidrs} (default: empty — no trust),
 * we avoid that attack surface.</p>
 *
 * <p>The default trust list is empty, so the filter falls back to
 * {@code request.getRemoteAddr()} — safe for direct connections and
 * single-instance deployments without a reverse proxy.</p>
 */
@Component
@EnableConfigurationProperties(ClientIpResolver.TrustedProxyProperties.class)
public class ClientIpResolver {

    private static final Logger log = LoggerFactory.getLogger(ClientIpResolver.class);

    private final TrustedProxyProperties trustedProxies;
    // Cache of parsed/normalised trusted CIDRs → boolean IPs (for exact matches; full CIDR is complex)
    // For simplicity we match on exact IP or /32 prefix. For full CIDR, use a library.
    private final Set<String> trustedIpCache = ConcurrentHashMap.newKeySet();
    private volatile boolean cacheBuilt = false;

    public ClientIpResolver(TrustedProxyProperties trustedProxies) {
        this.trustedProxies = trustedProxies;
    }

    /**
     * Returns the best-effort client IP:
     * <ul>
     *   <li>If the request arrives from a trusted proxy and XFF is set, return the
     *       <em>leftmost</em> (original client) IP from XFF.</li>
     *   <li>Otherwise return {@code request.getRemoteAddr()}.</li>
     * </ul>
     */
    public String resolve(HttpServletRequest request) {
        String remoteAddr = request.getRemoteAddr();

        if (isTrustedProxy(remoteAddr)) {
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                String firstIp = xff.split(",")[0].trim();
                if (!firstIp.isEmpty()) {
                    return firstIp;
                }
            }
        }

        return remoteAddr == null ? "unknown" : remoteAddr;
    }

    private boolean isTrustedProxy(String remoteAddr) {
        if (remoteAddr == null) return false;
        List<String> cidrs = trustedProxies.getCidrs();
        if (cidrs == null || cidrs.isEmpty()) return false;

        buildCacheOnce(cidrs);
        return trustedIpCache.contains(normalise(remoteAddr));
    }

    private void buildCacheOnce(List<String> cidrs) {
        if (cacheBuilt) return;
        synchronized (this) {
            if (cacheBuilt) return;
            for (String cidr : cidrs) {
                // Handle exact IP or /32 (IPv4) or /128 (IPv6)
                String ip = cidr.contains("/") ? cidr.substring(0, cidr.lastIndexOf('/')) : cidr;
                trustedIpCache.add(normalise(ip));
            }
            cacheBuilt = true;
        }
    }

    private static String normalise(String ip) {
        try {
            return InetAddress.getByName(ip).getHostAddress();
        } catch (UnknownHostException e) {
            log.warn("Cannot normalise IP address: {}", ip);
            return ip;
        }
    }

    @ConfigurationProperties(prefix = "infinance.security.trusted-proxy")
    public static class TrustedProxyProperties {
        /**
         * List of trusted proxy IP addresses or CIDRs (exact match only for now).
         * Example: ["127.0.0.1", "10.0.0.1"]
         */
        private List<String> cidrs = List.of();

        public List<String> getCidrs() { return cidrs; }
        public void setCidrs(List<String> cidrs) { this.cidrs = cidrs; }
    }
}
