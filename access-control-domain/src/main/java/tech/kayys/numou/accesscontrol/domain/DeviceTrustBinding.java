package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.Optional;

/** One cryptographic identity generation registered for a physical access device. */
public final class DeviceTrustBinding {
    private final AccessDeviceId deviceId;
    private final DeviceKeyReference keyReference;
    private final DeviceKeyFingerprint fingerprint;
    private final long generation;
    private final DeviceTrustStatus status;
    private final Instant validFrom;
    private final Instant expiresAt;

    private DeviceTrustBinding(AccessDeviceId deviceId, DeviceKeyReference keyReference,
            DeviceKeyFingerprint fingerprint, long generation, DeviceTrustStatus status,
            Instant validFrom, Instant expiresAt) {
        this.deviceId = Objects.requireNonNull(deviceId);
        this.keyReference = Objects.requireNonNull(keyReference);
        this.fingerprint = Objects.requireNonNull(fingerprint);
        if (generation < 1) throw new IllegalArgumentException("Key generation must be positive");
        this.generation = generation;
        this.status = Objects.requireNonNull(status);
        this.validFrom = Objects.requireNonNull(validFrom);
        if (expiresAt != null && !expiresAt.isAfter(validFrom))
            throw new IllegalArgumentException("Expiry must be after validity start");
        this.expiresAt = expiresAt;
    }

    public static DeviceTrustBinding pending(AccessDeviceId deviceId, DeviceKeyReference keyReference,
            DeviceKeyFingerprint fingerprint, long generation, Instant validFrom, Instant expiresAt) {
        return new DeviceTrustBinding(deviceId, keyReference, fingerprint, generation,
            DeviceTrustStatus.PENDING_VERIFICATION, validFrom, expiresAt);
    }

    /** Rehydrates a tenant-scoped persistence row without changing its lifecycle state. */
    public static DeviceTrustBinding restore(AccessDeviceId deviceId, DeviceKeyReference keyReference,
            DeviceKeyFingerprint fingerprint, long generation, DeviceTrustStatus status,
            Instant validFrom, Instant expiresAt) {
        return new DeviceTrustBinding(deviceId, keyReference, fingerprint, generation, status, validFrom, expiresAt);
    }

    public AccessDeviceId deviceId() { return deviceId; }
    public DeviceKeyReference keyReference() { return keyReference; }
    public DeviceKeyFingerprint fingerprint() { return fingerprint; }
    public long generation() { return generation; }
    public DeviceTrustStatus status() { return status; }
    public Instant validFrom() { return validFrom; }
    public Optional<Instant> expiresAt() { return Optional.ofNullable(expiresAt); }

    public DeviceTrustBinding trust() { requireStatus(DeviceTrustStatus.PENDING_VERIFICATION); return copy(DeviceTrustStatus.TRUSTED); }
    public DeviceTrustBinding suspend() { requireStatus(DeviceTrustStatus.TRUSTED); return copy(DeviceTrustStatus.SUSPENDED); }
    public DeviceTrustBinding resume() { requireStatus(DeviceTrustStatus.SUSPENDED); return copy(DeviceTrustStatus.TRUSTED); }
    public DeviceTrustBinding revoke() {
        if (status == DeviceTrustStatus.REVOKED) throw new IllegalStateException("Device key binding is already revoked");
        return copy(DeviceTrustStatus.REVOKED);
    }
    public boolean isTrustedAt(Instant instant) {
        Objects.requireNonNull(instant);
        return status == DeviceTrustStatus.TRUSTED && !instant.isBefore(validFrom)
            && (expiresAt == null || instant.isBefore(expiresAt));
    }
    private DeviceTrustBinding copy(DeviceTrustStatus next) {
        return new DeviceTrustBinding(deviceId, keyReference, fingerprint, generation, next, validFrom, expiresAt);
    }
    private void requireStatus(DeviceTrustStatus expected) {
        if (status != expected) throw new IllegalStateException("Expected trust status " + expected + " but was " + status);
    }
}