package tech.kayys.numou.accesscontrol.application.port;

import java.util.Objects;
import java.util.UUID;

/**
 * Opaque reference to a live server-side transport connection and its
 * authentication evidence. The event binding is populated only by trusted
 * ingress code after computing a digest of the exact received event bytes.
 * Never deserialize this object from an application request.
 */
public record TransportConnectionContext(
        String connectionReference,
        String peerCertificateChainReference,
        String channelBindingReference,
        UUID eventId,
        String eventType,
        String payloadDigest) {
    public TransportConnectionContext(String connectionReference,
            String peerCertificateChainReference, String channelBindingReference) {
        this(connectionReference, peerCertificateChainReference, channelBindingReference, null, null, null);
    }

    public TransportConnectionContext {
        connectionReference = require(connectionReference, "connection reference");
        peerCertificateChainReference = require(peerCertificateChainReference, "peer certificate reference");
        channelBindingReference = require(channelBindingReference, "channel binding reference");
        boolean allAbsent = eventId == null && eventType == null && payloadDigest == null;
        boolean allPresent = eventId != null && eventType != null && payloadDigest != null;
        if (!allAbsent && !allPresent) {
            throw new IllegalArgumentException("Event binding must be entirely present or absent");
        }
        if (allPresent) {
            eventType = require(eventType, "event type");
            payloadDigest = require(payloadDigest, "payload digest");
            if (!payloadDigest.matches("sha256:[0-9a-f]{64}")) {
                throw new IllegalArgumentException("Payload digest must be a lowercase SHA-256 digest");
            }
        }
    }

    public boolean hasEventBinding() {
        return eventId != null;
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
