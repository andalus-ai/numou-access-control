package tech.kayys.numou.accesscontrol.application.port;

import java.time.Instant;
import java.util.Objects;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/**
 * Identity asserted by a trusted transport authenticator after validating the
 * live peer certificate/key, chain, revocation and channel binding.
 * This is an adapter-to-application contract, not a client DTO.
 */
public record AuthenticatedDevicePeer(
        TenantId tenantId,
        AccessDeviceId deviceId,
        DeviceKeyReference keyReference,
        DeviceKeyFingerprint fingerprint,
        long keyGeneration,
        String sessionReference,
        String channelBindingReference,
        Instant authenticatedAt,
        Instant expiresAt) {
    public AuthenticatedDevicePeer {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(deviceId);
        Objects.requireNonNull(keyReference); Objects.requireNonNull(fingerprint);
        sessionReference = require(sessionReference, "session reference");
        channelBindingReference = require(channelBindingReference, "channel binding reference");
        Objects.requireNonNull(authenticatedAt); Objects.requireNonNull(expiresAt);
        if (keyGeneration < 1) throw new IllegalArgumentException("Key generation must be positive");
        if (!expiresAt.isAfter(authenticatedAt)) throw new IllegalArgumentException("Session expiry must follow authentication");
    }
    private static String require(String value, String label) {
        Objects.requireNonNull(value, label);
        String normalized=value.trim();
        if(normalized.isEmpty()||normalized.length()>512||normalized.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label+" must be bounded non-blank text");
        return normalized;
    }
}
