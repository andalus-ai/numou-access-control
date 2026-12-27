package tech.kayys.numou.accesscontrol.transport.gateway;

import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.util.HexFormat;
import java.util.Objects;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.AuthenticatedDevicePeer;
import tech.kayys.numou.accesscontrol.application.port.EventBoundDeviceTransportAuthenticator;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;

/**
 * Verifies a gateway-signed, event-bound device assertion and the gateway's
 * authenticated service-side connection. The resulting session is bound to
 * that live gateway connection so the existing M1.28 per-event gate remains
 * effective. Gateway signatures attest the original device connection binding.
 */
public final class GatewayDeviceTransportAuthenticator implements EventBoundDeviceTransportAuthenticator {
    private final LiveGatewayPeerResolver peers;
    private final LiveGatewayAttestationResolver assertions;
    private final GatewaySigningKeyResolver signingKeys;
    private final GatewayAttestationReplayGuard replayGuard;
    private final GatewayAttestationCanonicalizer canonicalizer;
    private final String audience;
    private final String signatureAlgorithm;
    private final Duration maximumAssertionLifetime;
    private final Duration allowedClockSkew;
    private final Clock clock;

    public GatewayDeviceTransportAuthenticator(LiveGatewayPeerResolver peers,
            LiveGatewayAttestationResolver assertions, GatewaySigningKeyResolver signingKeys,
            GatewayAttestationReplayGuard replayGuard, GatewayAttestationCanonicalizer canonicalizer,
            String audience, String signatureAlgorithm, Duration maximumAssertionLifetime,
            Duration allowedClockSkew, Clock clock) {
        this.peers = Objects.requireNonNull(peers);
        this.assertions = Objects.requireNonNull(assertions);
        this.signingKeys = Objects.requireNonNull(signingKeys);
        this.replayGuard = Objects.requireNonNull(replayGuard);
        this.canonicalizer = Objects.requireNonNull(canonicalizer);
        this.audience = require(audience);
        this.signatureAlgorithm = require(signatureAlgorithm);
        if (!java.util.Set.of("Ed25519", "SHA256withECDSA", "SHA384withECDSA",
                "SHA256withRSA", "SHA384withRSA").contains(this.signatureAlgorithm)) {
            throw new IllegalArgumentException("Unsupported gateway signature algorithm");
        }
        this.maximumAssertionLifetime = positive(maximumAssertionLifetime);
        if (this.maximumAssertionLifetime.compareTo(Duration.ofMinutes(2)) > 0)
            throw new IllegalArgumentException("Gateway assertion lifetime must not exceed two minutes");
        this.allowedClockSkew = Objects.requireNonNull(allowedClockSkew);
        if (allowedClockSkew.isNegative() || allowedClockSkew.compareTo(Duration.ofSeconds(30)) > 0)
            throw new IllegalArgumentException("Gateway clock skew must be between zero and thirty seconds");
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Optional<AuthenticatedDevicePeer> authenticate(TransportConnectionContext connection) {
        Objects.requireNonNull(connection);
        if (!connection.hasEventBinding()) return Optional.empty();

        var now = clock.instant();
        AuthenticatedGatewayPeer peer = peers.resolve(connection).orElse(null);
        GatewayAttestationEvidence evidence = assertions.resolve(connection).orElse(null);
        if (peer == null || evidence == null
                || !peer.channelBindingReference().equals(connection.channelBindingReference())
                || !peer.expiresAt().isAfter(now) || peer.authenticatedAt().isAfter(now)) {
            return Optional.empty();
        }
        GatewayDeviceAttestation a = evidence.attestation();
        if (!peer.gatewayId().equals(a.gatewayId())
                || !audience.equals(a.audience())
                || !connection.eventId().equals(a.eventId())
                || !connection.eventType().equals(a.eventType())
                || !connection.payloadDigest().equals(a.payloadDigest())
                || a.issuedAt().isAfter(now.plus(allowedClockSkew))
                || !a.expiresAt().isAfter(now)
                || a.expiresAt().isAfter(a.issuedAt().plus(maximumAssertionLifetime))
                || a.expiresAt().isAfter(peer.expiresAt())) {
            return Optional.empty();
        }

        PublicKey key = signingKeys.resolve(a.gatewayId(), a.signingKeyId()).orElse(null);
        if (key == null || !verify(key, canonicalizer.canonicalBytes(a), evidence.signature())) {
            return Optional.empty();
        }
        String digest = digest(canonicalizer.canonicalBytes(a), evidence.signature());
        GatewayAttestationReplayGuard.ClaimResult claim = replayGuard.claim(
                a.gatewayId(), a.nonce(), a.eventId(), digest, a.expiresAt());
        if (claim == null || claim == GatewayAttestationReplayGuard.ClaimResult.REPLAY) return Optional.empty();

        var expiry = a.expiresAt().isBefore(peer.expiresAt()) ? a.expiresAt() : peer.expiresAt();
        var authenticatedAt = a.issuedAt().isAfter(now) ? now : a.issuedAt();
        String session = "gateway:" + digest;
        return Optional.of(new AuthenticatedDevicePeer(a.tenantId(), a.deviceId(), a.keyReference(),
                a.fingerprint(), a.keyGeneration(), session, peer.channelBindingReference(),
                authenticatedAt, expiry));
    }

    private boolean verify(PublicKey key, byte[] message, byte[] signatureBytes) {
        try {
            Signature verifier = Signature.getInstance(signatureAlgorithm);
            verifier.initVerify(key);
            verifier.update(message);
            return verifier.verify(signatureBytes);
        } catch (Exception invalid) {
            return false;
        }
    }

    private static String digest(byte[] message, byte[] signature) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(message);
            md.update(signature);
            return "sha256:" + HexFormat.of().formatHex(md.digest());
        } catch (Exception impossible) {
            throw new IllegalStateException("JVM does not provide SHA-256", impossible);
        }
    }

    private static Duration positive(Duration value) {
        Objects.requireNonNull(value);
        if (value.isZero() || value.isNegative()) throw new IllegalArgumentException("Maximum assertion lifetime must be positive");
        return value;
    }

    private static String require(String value) {
        Objects.requireNonNull(value);
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 256) throw new IllegalArgumentException("Configuration value must be bounded");
        return normalized;
    }
}
