package tech.kayys.numou.accesscontrol.transport.gateway;

import java.time.Instant;
import java.util.Objects;

/** Gateway identity derived from the actual authenticated service-side mTLS connection. */
public record AuthenticatedGatewayPeer(String gatewayId, String channelBindingReference,
        Instant authenticatedAt, Instant expiresAt) {
    public AuthenticatedGatewayPeer {
        Objects.requireNonNull(gatewayId);
        Objects.requireNonNull(channelBindingReference);
        Objects.requireNonNull(authenticatedAt);
        Objects.requireNonNull(expiresAt);
        if (gatewayId.isBlank() || channelBindingReference.isBlank() || !expiresAt.isAfter(authenticatedAt))
            throw new IllegalArgumentException("Invalid authenticated gateway peer");
    }
}
