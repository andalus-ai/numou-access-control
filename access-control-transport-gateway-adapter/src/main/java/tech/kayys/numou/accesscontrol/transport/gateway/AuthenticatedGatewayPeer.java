package tech.kayys.numou.accesscontrol.transport.gateway;

import java.time.Instant;
import java.util.Objects;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Tenant-bound gateway identity and session derived from the actual authenticated service-side mTLS connection. */
public record AuthenticatedGatewayPeer(TenantId tenantId, String gatewayId, String gatewaySessionReference,
        String channelBindingReference, Instant authenticatedAt, Instant expiresAt) {
    public AuthenticatedGatewayPeer {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(gatewayId);
        Objects.requireNonNull(gatewaySessionReference);
        Objects.requireNonNull(channelBindingReference);
        Objects.requireNonNull(authenticatedAt);
        Objects.requireNonNull(expiresAt);
        if (gatewayId.isBlank() || gatewaySessionReference.isBlank() || channelBindingReference.isBlank()
                || !expiresAt.isAfter(authenticatedAt))
            throw new IllegalArgumentException("Invalid authenticated gateway peer");
    }
}
