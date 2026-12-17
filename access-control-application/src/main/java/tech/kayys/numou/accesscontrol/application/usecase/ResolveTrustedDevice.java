package tech.kayys.numou.accesscontrol.application.usecase;

import tech.kayys.numou.accesscontrol.application.port.DeviceTrustRegistry;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustRecord;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustStatus;

import java.util.Objects;
import java.util.UUID;

/** Resolves an active tenant-bound device registration; does not verify a signature. */
public final class ResolveTrustedDevice {
    private final DeviceTrustRegistry registry;

    public ResolveTrustedDevice(DeviceTrustRegistry registry) {
        this.registry = Objects.requireNonNull(registry);
    }

    public DeviceTrustRecord resolve(UUID trustedTenantId, AccessDeviceId deviceId) {
        Objects.requireNonNull(trustedTenantId);
        Objects.requireNonNull(deviceId);
        DeviceTrustRecord record = registry.find(trustedTenantId, deviceId)
            .orElseThrow(() -> new SecurityException("Device is not registered in the trusted tenant"));
        if (!record.tenantId().equals(trustedTenantId)) {
            throw new SecurityException("Device registry returned a cross-tenant record");
        }
        if (record.status() != DeviceTrustStatus.ACTIVE) {
            throw new SecurityException("Device trust is not active");
        }
        return record;
    }
}
