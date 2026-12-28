package tech.kayys.numou.accesscontrol.application.port;

import java.time.Instant;
import java.util.Objects;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Short-lived server-created assertion bound to one live transport connection. */
public record VerifiedDeviceSession(TenantId tenantId, AccessDeviceId deviceId, long keyGeneration,
        DeviceKeyFingerprint fingerprint, String sessionReference, String channelBindingReference,
        Instant authenticatedAt, Instant expiresAt, GatewayKeySessionIdentity gatewayKeyIdentity) {
    public VerifiedDeviceSession(TenantId tenantId, AccessDeviceId deviceId, long keyGeneration,
            DeviceKeyFingerprint fingerprint, String sessionReference, String channelBindingReference,
            Instant authenticatedAt, Instant expiresAt) {
        this(tenantId, deviceId, keyGeneration, fingerprint, sessionReference, channelBindingReference,
                authenticatedAt, expiresAt, null);
    }
    public VerifiedDeviceSession {
        Objects.requireNonNull(tenantId); Objects.requireNonNull(deviceId); Objects.requireNonNull(fingerprint);
        Objects.requireNonNull(authenticatedAt); Objects.requireNonNull(expiresAt);
        sessionReference=require(sessionReference); channelBindingReference=require(channelBindingReference);
        if(keyGeneration<1||!expiresAt.isAfter(authenticatedAt)) throw new IllegalArgumentException("Invalid verified session lifetime or generation");
    }
    public boolean isValidAt(Instant now) { Objects.requireNonNull(now); return !now.isBefore(authenticatedAt)&&now.isBefore(expiresAt); }
    public boolean isBoundTo(String currentChannelBindingReference, Instant now) {
        return isValidAt(now)&&currentChannelBindingReference!=null&&channelBindingReference.equals(currentChannelBindingReference);
    }
    private static String require(String value) {
        Objects.requireNonNull(value); String n=value.trim();
        if(n.isEmpty()||n.length()>512||n.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException("Session references must be bounded non-blank text");
        return n;
    }
}
