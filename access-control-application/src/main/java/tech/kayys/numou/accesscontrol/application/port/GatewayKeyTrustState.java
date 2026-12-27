package tech.kayys.numou.accesscontrol.application.port;

import java.security.PublicKey;
import java.time.Instant;
import java.util.Objects;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Authoritative tenant-scoped gateway signing-key state. */
public record GatewayKeyTrustState(TenantId tenantId, String gatewayId, String keyId,
        long generation, String fingerprint, String status, PublicKey publicKey,
        Instant validFrom, Instant expiresAt) {
    public GatewayKeyTrustState {
        Objects.requireNonNull(tenantId); gatewayId = require(gatewayId); keyId = require(keyId);
        fingerprint = require(fingerprint); status = require(status); Objects.requireNonNull(publicKey);
        Objects.requireNonNull(validFrom);
        if (generation < 1 || (expiresAt != null && !expiresAt.isAfter(validFrom)))
            throw new IllegalArgumentException("Invalid gateway key generation or validity");
    }
    public boolean trustedAt(Instant now) {
        return "TRUSTED".equals(status) && !now.isBefore(validFrom)
                && (expiresAt == null || now.isBefore(expiresAt));
    }
    private static String require(String value) {
        Objects.requireNonNull(value); String v=value.trim();
        if(v.isEmpty() || v.length()>512 || v.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Gateway identifiers must be bounded non-blank text");
        return v;
    }
}
