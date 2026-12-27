package tech.kayys.numou.accesscontrol.transport.gateway;

import java.time.Instant;
import java.util.Objects;

/** Gateway identity and session reference derived from the actual authenticated service-side mTLS connection. */
public record AuthenticatedGatewayPeer(String gatewayId, String gatewaySessionReference,
        String channelBindingReference, Instant authenticatedAt, Instant expiresAt) {
    public AuthenticatedGatewayPeer {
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
