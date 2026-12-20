package tech.kayys.numou.accesscontrol.application.port;

import java.util.Objects;

/**
 * Opaque reference to a live transport connection and its handshake evidence.
 * Construct this only in the server-side transport integration from the actual
 * TLS/session context; never deserialize it from an application request.
 */
public record TransportConnectionContext(
        String connectionReference,
        String peerCertificateChainReference,
        String channelBindingReference) {
    public TransportConnectionContext {
        connectionReference = require(connectionReference, "connection reference");
        peerCertificateChainReference = require(peerCertificateChainReference, "peer certificate reference");
        channelBindingReference = require(channelBindingReference, "channel binding reference");
    }
    private static String require(String value, String label) {
        Objects.requireNonNull(value, label);
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 512
                || normalized.chars().anyMatch(Character::isISOControl)) {
            throw new IllegalArgumentException(label + " must be bounded non-blank text");
        }
        return normalized;
    }
}
