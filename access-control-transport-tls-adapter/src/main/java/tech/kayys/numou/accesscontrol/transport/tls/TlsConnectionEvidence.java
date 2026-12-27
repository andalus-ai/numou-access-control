package tech.kayys.numou.accesscontrol.transport.tls;

import java.security.cert.X509Certificate;
import java.time.Instant;
import java.util.List;
import java.util.Objects;

/**
 * Evidence extracted by a host adapter from the current, live TLS connection.
 * The channel binding must come from the TLS implementation (for example a
 * TLS exporter), never from a request header or device payload.
 */
public record TlsConnectionEvidence(
        String connectionReference,
        String certificateChainReference,
        List<X509Certificate> peerCertificateChain,
        String channelBindingReference,
        String sessionReference,
        Instant authenticatedAt,
        Instant expiresAt) {
    public TlsConnectionEvidence {
        connectionReference = require(connectionReference, "connection reference");
        certificateChainReference = require(certificateChainReference, "certificate-chain reference");
        channelBindingReference = require(channelBindingReference, "channel binding");
        sessionReference = require(sessionReference, "session reference");
        peerCertificateChain = List.copyOf(Objects.requireNonNull(peerCertificateChain));
        if (peerCertificateChain.isEmpty() || peerCertificateChain.size() > 8
                || peerCertificateChain.stream().anyMatch(Objects::isNull)) {
            throw new IllegalArgumentException("TLS peer certificate chain must contain 1..8 certificates");
        }
        Objects.requireNonNull(authenticatedAt);
        Objects.requireNonNull(expiresAt);
        if (!expiresAt.isAfter(authenticatedAt)) {
            throw new IllegalArgumentException("TLS session expiry must follow authentication");
        }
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
