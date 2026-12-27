package tech.kayys.numou.accesscontrol.transport.gateway;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Claims signed by a trusted gateway after authenticating one live controller connection. */
public record GatewayDeviceAttestation(
        String gatewayId,
        String signingKeyId,
        String audience,
        TenantId tenantId,
        AccessDeviceId deviceId,
        DeviceKeyReference keyReference,
        DeviceKeyFingerprint fingerprint,
        long keyGeneration,
        String gatewaySessionReference,
        String originalDeviceConnectionReference,
        String originalDeviceChannelBindingDigest,
        UUID eventId,
        String eventType,
        String payloadDigest,
        String nonce,
        Instant issuedAt,
        Instant expiresAt) {
    public GatewayDeviceAttestation {
        gatewayId = require(gatewayId, "gateway id");
        signingKeyId = require(signingKeyId, "signing key id");
        audience = require(audience, "audience");
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(deviceId);
        Objects.requireNonNull(keyReference);
        Objects.requireNonNull(fingerprint);
        gatewaySessionReference = require(gatewaySessionReference, "gateway session reference");
        originalDeviceConnectionReference = require(originalDeviceConnectionReference, "original device connection reference");
        originalDeviceChannelBindingDigest = require(originalDeviceChannelBindingDigest, "original device channel-binding digest");
        if (!originalDeviceChannelBindingDigest.matches("sha256:[0-9a-f]{64}"))
            throw new IllegalArgumentException("Original device channel binding must be SHA-256 digested");
        Objects.requireNonNull(eventId);
        eventType = require(eventType, "event type");
        payloadDigest = require(payloadDigest, "payload digest");
        if (!payloadDigest.matches("sha256:[0-9a-f]{64}"))
            throw new IllegalArgumentException("Payload digest must be a lowercase SHA-256 digest");
        nonce = require(nonce, "nonce");
        if (nonce.length() < 22 || nonce.length() > 128)
            throw new IllegalArgumentException("Nonce must contain 128 bits or more of encoded entropy");
        Objects.requireNonNull(issuedAt);
        Objects.requireNonNull(expiresAt);
        if (keyGeneration < 1 || !expiresAt.isAfter(issuedAt))
            throw new IllegalArgumentException("Invalid generation or attestation lifetime");
    }

    private static String require(String value, String label) {
        Objects.requireNonNull(value, label);
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 512
                || normalized.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label + " must be bounded non-blank text");
        return normalized;
    }
}
