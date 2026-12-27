package tech.kayys.numou.accesscontrol.transport.gateway;

import static org.junit.jupiter.api.Assertions.*;

import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;
import tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class GatewayDeviceTransportAuthenticatorTest {
    private static final String PAYLOAD_DIGEST = "sha256:" + "a".repeat(64);
    private static final String ORIGINAL_BINDING_DIGEST = "sha256:" + "b".repeat(64);

    @Test
    void acceptsValidSignedAssertionBoundToLiveGatewayAndExactEvent() throws Exception {
        var now = Instant.parse("2026-12-27T10:00:00Z");
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        var keys = KeyPairGenerator.getInstance("Ed25519");
        KeyPair pair = keys.generateKeyPair();
        UUID eventId = UUID.randomUUID();
        var context = new TransportConnectionContext("connection-1", "gateway-cert-1",
                "gateway-channel-1", eventId, "access.controller.acknowledged.v1", PAYLOAD_DIGEST);
        var attestation = attestation(eventId, now);
        var canonicalizer = new GatewayAttestationCanonicalizer();
        byte[] signature = sign(pair, canonicalizer.canonicalBytes(attestation));
        var authenticator = new GatewayDeviceTransportAuthenticator(
                ignored -> java.util.Optional.of(new AuthenticatedGatewayPeer(attestation.tenantId(), "gateway-a", "gateway-session-123",
                        "gateway-channel-1", now.minusSeconds(30), now.plusSeconds(60))),
                ignored -> java.util.Optional.of(new GatewayAttestationEvidence(attestation, signature)),
                (tenant, gateway, keyId) -> java.util.Optional.of(new tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState(tenant, gateway, keyId, 1, "sha256:" + "f".repeat(64), "TRUSTED", pair.getPublic(), now.minusSeconds(10), now.plusSeconds(120))),
                (tenant, gateway, nonce, id, digest, expiry) -> GatewayAttestationReplayGuard.ClaimResult.NEW,
                canonicalizer, "numou-access-control", "Ed25519",
                Duration.ofSeconds(30), Duration.ofSeconds(2), clock);

        var peer = authenticator.authenticate(context).orElseThrow();
        assertEquals(attestation.tenantId(), peer.tenantId());
        assertEquals(attestation.deviceId(), peer.deviceId());
        assertEquals(attestation.keyGeneration(), peer.keyGeneration());
        assertEquals("gateway-channel-1", peer.channelBindingReference());
        assertEquals("gateway-a", peer.gatewayKeyIdentity().gatewayId());
        assertEquals("signing-key-1", peer.gatewayKeyIdentity().keyId());
        assertEquals(1, peer.gatewayKeyIdentity().generation());
        assertTrue(peer.expiresAt().isBefore(now.plusSeconds(21)));
    }

    @Test
    void rejectsAssertionBoundToDifferentEvent() throws Exception {
        var now = Instant.parse("2026-12-27T10:00:00Z");
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        UUID signedEventId = UUID.randomUUID();
        var attestation = attestation(signedEventId, now);
        var canonicalizer = new GatewayAttestationCanonicalizer();
        byte[] signature = sign(pair, canonicalizer.canonicalBytes(attestation));
        var authenticator = new GatewayDeviceTransportAuthenticator(
                ignored -> java.util.Optional.of(new AuthenticatedGatewayPeer(attestation.tenantId(), "gateway-a", "gateway-session-123", "gateway-channel-1", now.minusSeconds(30), now.plusSeconds(60))),
                ignored -> java.util.Optional.of(new GatewayAttestationEvidence(attestation, signature)),
                (tenant, gateway, keyId) -> java.util.Optional.of(new tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState(tenant, gateway, keyId, 1, "sha256:" + "f".repeat(64), "TRUSTED", pair.getPublic(), now.minusSeconds(10), now.plusSeconds(120))),
                (tenant, gateway, nonce, id, digest, expiry) -> GatewayAttestationReplayGuard.ClaimResult.NEW,
                canonicalizer, "numou-access-control", "Ed25519",
                Duration.ofSeconds(30), Duration.ofSeconds(2), clock);
        var wrongEvent = new TransportConnectionContext("connection-1", "gateway-cert-1",
                "gateway-channel-1", UUID.randomUUID(), "access.controller.acknowledged.v1", PAYLOAD_DIGEST);

        assertTrue(authenticator.authenticate(wrongEvent).isEmpty());
    }

    @Test
    void rejectsNonceReplayForDifferentAssertion() throws Exception {
        var now = Instant.parse("2026-12-27T10:00:00Z");
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        UUID eventId = UUID.randomUUID();
        var context = new TransportConnectionContext("connection-1", "gateway-cert-1",
                "gateway-channel-1", eventId, "access.controller.acknowledged.v1", PAYLOAD_DIGEST);
        var attestation = attestation(eventId, now);
        var canonicalizer = new GatewayAttestationCanonicalizer();
        byte[] signature = sign(pair, canonicalizer.canonicalBytes(attestation));
        var authenticator = new GatewayDeviceTransportAuthenticator(
                ignored -> java.util.Optional.of(new AuthenticatedGatewayPeer(attestation.tenantId(), "gateway-a", "gateway-session-123", "gateway-channel-1", now.minusSeconds(30), now.plusSeconds(60))),
                ignored -> java.util.Optional.of(new GatewayAttestationEvidence(attestation, signature)),
                (tenant, gateway, keyId) -> java.util.Optional.of(new tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState(tenant, gateway, keyId, 1, "sha256:" + "f".repeat(64), "TRUSTED", pair.getPublic(), now.minusSeconds(10), now.plusSeconds(120))),
                (tenant, gateway, nonce, id, digest, expiry) -> GatewayAttestationReplayGuard.ClaimResult.REPLAY,
                canonicalizer, "numou-access-control", "Ed25519",
                Duration.ofSeconds(30), Duration.ofSeconds(2), clock);

        assertTrue(authenticator.authenticate(context).isEmpty());
    }


    @Test
    void rejectsAttestationFromAnotherLiveGatewaySession() throws Exception {
        var now = Instant.parse("2026-12-27T10:00:00Z");
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        UUID eventId = UUID.randomUUID();
        var attestation = attestation(eventId, now);
        var canonicalizer = new GatewayAttestationCanonicalizer();
        byte[] signature = sign(pair, canonicalizer.canonicalBytes(attestation));
        var authenticator = new GatewayDeviceTransportAuthenticator(
                ignored -> java.util.Optional.of(new AuthenticatedGatewayPeer(attestation.tenantId(), "gateway-a", "different-live-session",
                        "gateway-channel-1", now.minusSeconds(30), now.plusSeconds(60))),
                ignored -> java.util.Optional.of(new GatewayAttestationEvidence(attestation, signature)),
                (tenant, gateway, keyId) -> java.util.Optional.of(new tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState(
                        tenant, gateway, keyId, 1, "sha256:" + "f".repeat(64), "TRUSTED",
                        pair.getPublic(), now.minusSeconds(10), now.plusSeconds(120))),
                (tenant, gateway, nonce, id, digest, expiry) -> GatewayAttestationReplayGuard.ClaimResult.NEW,
                canonicalizer, "numou-access-control", "Ed25519",
                Duration.ofSeconds(30), Duration.ofSeconds(2), clock);
        var context = new TransportConnectionContext("connection-1", "gateway-cert-1",
                "gateway-channel-1", eventId, "access.controller.acknowledged.v1", PAYLOAD_DIGEST);
        assertTrue(authenticator.authenticate(context).isEmpty());
    }

    @Test
    void acceptsExactAssertionRetryFromSameGatewaySession() throws Exception {
        var now = Instant.parse("2026-12-27T10:00:00Z");
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        UUID eventId = UUID.randomUUID();
        var attestation = attestation(eventId, now);
        var canonicalizer = new GatewayAttestationCanonicalizer();
        byte[] signature = sign(pair, canonicalizer.canonicalBytes(attestation));
        var authenticator = new GatewayDeviceTransportAuthenticator(
                ignored -> java.util.Optional.of(new AuthenticatedGatewayPeer(attestation.tenantId(), "gateway-a", "gateway-session-123",
                        "gateway-channel-1", now.minusSeconds(30), now.plusSeconds(60))),
                ignored -> java.util.Optional.of(new GatewayAttestationEvidence(attestation, signature)),
                (tenant, gateway, keyId) -> java.util.Optional.of(new tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState(
                        tenant, gateway, keyId, 1, "sha256:" + "f".repeat(64), "TRUSTED",
                        pair.getPublic(), now.minusSeconds(10), now.plusSeconds(120))),
                (tenant, gateway, nonce, id, digest, expiry) -> GatewayAttestationReplayGuard.ClaimResult.SAME_ASSERTION,
                canonicalizer, "numou-access-control", "Ed25519",
                Duration.ofSeconds(30), Duration.ofSeconds(2), clock);
        var context = new TransportConnectionContext("connection-1", "gateway-cert-1",
                "gateway-channel-1", eventId, "access.controller.acknowledged.v1", PAYLOAD_DIGEST);
        assertTrue(authenticator.authenticate(context).isPresent());
    }


    @Test
    void rejectsGatewayPeerRegisteredToDifferentTenant() throws Exception {
        var now = Instant.parse("2026-12-27T10:00:00Z");
        var clock = Clock.fixed(now, ZoneOffset.UTC);
        KeyPair pair = KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        UUID eventId = UUID.randomUUID();
        var attestation = attestation(eventId, now);
        var canonicalizer = new GatewayAttestationCanonicalizer();
        byte[] signature = sign(pair, canonicalizer.canonicalBytes(attestation));
        var authenticator = new GatewayDeviceTransportAuthenticator(
                ignored -> java.util.Optional.of(new AuthenticatedGatewayPeer(TenantId.of(UUID.randomUUID()),
                        "gateway-a", "gateway-session-123", "gateway-channel-1",
                        now.minusSeconds(30), now.plusSeconds(60))),
                ignored -> java.util.Optional.of(new GatewayAttestationEvidence(attestation, signature)),
                (tenant, gateway, keyId) -> java.util.Optional.of(new tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState(
                        tenant, gateway, keyId, 1, "sha256:" + "f".repeat(64), "TRUSTED",
                        pair.getPublic(), now.minusSeconds(10), now.plusSeconds(120))),
                (tenant, gateway, nonce, id, digest, expiry) -> GatewayAttestationReplayGuard.ClaimResult.NEW,
                canonicalizer, "numou-access-control", "Ed25519",
                Duration.ofSeconds(30), Duration.ofSeconds(2), clock);
        var context = new TransportConnectionContext("connection-1", "gateway-cert-1",
                "gateway-channel-1", eventId, "access.controller.acknowledged.v1", PAYLOAD_DIGEST);
        assertTrue(authenticator.authenticate(context).isEmpty());
    }

    private static GatewayDeviceAttestation attestation(UUID eventId, Instant now) {
        return new GatewayDeviceAttestation("gateway-a", "signing-key-1", "numou-access-control",
                new TenantId(UUID.randomUUID()), AccessDeviceId.generate(),
                new DeviceKeyReference("kms://device-key/42"),
                new DeviceKeyFingerprint("sha256:" + "c".repeat(64)), 3,
                "gateway-session-123", "controller-connection-7", ORIGINAL_BINDING_DIGEST,
                eventId, "access.controller.acknowledged.v1", PAYLOAD_DIGEST,
                "nonce-12345678901234567890", now.minusSeconds(1), now.plusSeconds(20));
    }

    private static byte[] sign(KeyPair pair, byte[] canonicalBytes) throws Exception {
        Signature signer = Signature.getInstance("Ed25519");
        signer.initSign(pair.getPrivate());
        signer.update(canonicalBytes);
        return signer.sign();
    }
}
