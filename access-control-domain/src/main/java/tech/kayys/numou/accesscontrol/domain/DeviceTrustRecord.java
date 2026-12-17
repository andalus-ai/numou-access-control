package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Tenant-bound trust metadata for one registered physical device.
 * Key material itself remains in a protected device/KMS/HSM boundary.
 */
public record DeviceTrustRecord(
    UUID tenantId,
    AccessDeviceId deviceId,
    DeviceKeyFingerprint keyFingerprint,
    String keyReference,
    int keyVersion,
    DeviceTrustStatus status,
    Instant enrolledAt,
    Instant updatedAt,
    long revision
) {
    public DeviceTrustRecord {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(deviceId, "Device id must not be null");
        Objects.requireNonNull(keyFingerprint, "Key fingerprint must not be null");
        Objects.requireNonNull(keyReference, "Opaque key reference must not be null");
        keyReference = keyReference.trim();
        if (keyReference.isEmpty() || keyReference.length() > 512) {
            throw new IllegalArgumentException("Key reference is invalid");
        }
        if (keyVersion < 1 || revision < 0) throw new IllegalArgumentException("Key version/revision is invalid");
        Objects.requireNonNull(status, "Trust status must not be null");
        Objects.requireNonNull(enrolledAt, "Enrollment time must not be null");
        Objects.requireNonNull(updatedAt, "Update time must not be null");
        if (updatedAt.isBefore(enrolledAt)) throw new IllegalArgumentException("Update time precedes enrollment");
    }

    public DeviceTrustRecord activate(Instant at) {
        if (status != DeviceTrustStatus.PENDING_ENROLLMENT && status != DeviceTrustStatus.SUSPENDED) {
            throw new IllegalStateException("Only pending or suspended device trust can be activated");
        }
        return copy(keyFingerprint, keyReference, keyVersion, DeviceTrustStatus.ACTIVE, at);
    }

    public DeviceTrustRecord suspend(Instant at) {
        if (status != DeviceTrustStatus.ACTIVE) throw new IllegalStateException("Only active device trust can be suspended");
        return copy(keyFingerprint, keyReference, keyVersion, DeviceTrustStatus.SUSPENDED, at);
    }

    public DeviceTrustRecord rotateKey(DeviceKeyFingerprint fingerprint, String reference, int version, Instant at) {
        if (status == DeviceTrustStatus.REVOKED) throw new IllegalStateException("Revoked device trust cannot rotate keys");
        if (version <= keyVersion) throw new IllegalArgumentException("Key version must increase monotonically");
        return copy(fingerprint, reference, version, status, at);
    }

    public DeviceTrustRecord revoke(Instant at) {
        if (status == DeviceTrustStatus.REVOKED) throw new IllegalStateException("Device trust is already revoked");
        return copy(keyFingerprint, keyReference, keyVersion, DeviceTrustStatus.REVOKED, at);
    }

    private DeviceTrustRecord copy(DeviceKeyFingerprint fingerprint, String reference, int version,
                                   DeviceTrustStatus nextStatus, Instant at) {
        Objects.requireNonNull(at, "Transition time must not be null");
        if (at.isBefore(updatedAt)) throw new IllegalArgumentException("Trust transitions cannot move backwards in time");
        return new DeviceTrustRecord(tenantId, deviceId, fingerprint, reference, version,
            nextStatus, enrolledAt, at, revision + 1);
    }
}
