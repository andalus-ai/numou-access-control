package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustRecord;

import java.util.Optional;
import java.util.UUID;

/**
 * Tenant-scoped registry for device trust metadata. Implementations must enforce
 * optimistic revision checks and uniqueness of active fingerprints per tenant.
 */
public interface DeviceTrustRegistry {
    Optional<DeviceTrustRecord> find(UUID tenantId, AccessDeviceId deviceId);
    Optional<DeviceTrustRecord> findByFingerprint(UUID tenantId, DeviceKeyFingerprint fingerprint);
    void insert(DeviceTrustRecord record);
    boolean replace(DeviceTrustRecord record, long expectedRevision);
}
