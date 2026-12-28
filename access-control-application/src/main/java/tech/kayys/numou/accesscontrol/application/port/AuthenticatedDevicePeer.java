package tech.kayys.numou.accesscontrol.application.port;

import java.time.Instant;
import java.util.Objects;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Trusted transport identity; gateway identity is present only for gateway-attested ingress. */
public record AuthenticatedDevicePeer(TenantId tenantId, AccessDeviceId deviceId,
        DeviceKeyReference keyReference, DeviceKeyFingerprint fingerprint, long keyGeneration,
        String sessionReference, String channelBindingReference, Instant authenticatedAt,
        Instant expiresAt, GatewayKeySessionIdentity gatewayKeyIdentity) {
    public AuthenticatedDevicePeer(TenantId tenantId, AccessDeviceId deviceId, DeviceKeyReference keyReference,
            DeviceKeyFingerprint fingerprint, long keyGeneration, String sessionReference,
            String channelBindingReference, Instant authenticatedAt, Instant expiresAt) {
        this(tenantId, deviceId, keyReference, fingerprint, keyGeneration, sessionReference,
                channelBindingReference, authenticatedAt, expiresAt, null);
    }
    public AuthenticatedDevicePeer {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(deviceId);
        Objects.requireNonNull(keyReference); Objects.requireNonNull(fingerprint);
        sessionReference = require(sessionReference); channelBindingReference = require(channelBindingReference);
        Objects.requireNonNull(authenticatedAt); Objects.requireNonNull(expiresAt);
        if (keyGeneration < 1 || !expiresAt.isAfter(authenticatedAt))
            throw new IllegalArgumentException("Invalid device session generation or lifetime");
    }
    private static String require(String value) {
        Objects.requireNonNull(value); String n=value.trim();
        if(n.isEmpty()||n.length()>512||n.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Session reference must be bounded non-blank text");
        return n;
    }
}
