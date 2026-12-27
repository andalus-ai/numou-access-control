package tech.kayys.numou.accesscontrol.transport.gateway;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class GatewayAttestationCanonicalizerTest {
    @Test
    void canonicalEncodingIsDeterministicAndBindsTimestampNanos() {
        var a = new GatewayDeviceAttestation("gateway", "key-1", "service",
                TenantId.generate(), AccessDeviceId.generate(),
                new DeviceKeyReference("kms://key/1"),
                new DeviceKeyFingerprint("sha256:" + "d".repeat(64)), 1,
                "session", "device-connection", "sha256:" + "e".repeat(64),
                UUID.randomUUID(), "access.event.v1", "sha256:" + "f".repeat(64),
                "nonce-12345678901234567890",
                Instant.parse("2026-12-27T10:00:00.000000001Z"),
                Instant.parse("2026-12-27T10:00:30.000000001Z"));
        var canonicalizer = new GatewayAttestationCanonicalizer();
        byte[] first = canonicalizer.canonicalBytes(a);
        byte[] second = canonicalizer.canonicalBytes(a);
        assertArrayEquals(first, second);

        var differentNanos = new GatewayDeviceAttestation(a.gatewayId(), a.signingKeyId(), a.audience(),
                a.tenantId(), a.deviceId(), a.keyReference(), a.fingerprint(), a.keyGeneration(),
                a.gatewaySessionReference(), a.originalDeviceConnectionReference(),
                a.originalDeviceChannelBindingDigest(), a.eventId(), a.eventType(), a.payloadDigest(),
                a.nonce(), a.issuedAt().plusNanos(1), a.expiresAt());
        assertFalse(java.util.Arrays.equals(first, canonicalizer.canonicalBytes(differentNanos)));
    }
}
