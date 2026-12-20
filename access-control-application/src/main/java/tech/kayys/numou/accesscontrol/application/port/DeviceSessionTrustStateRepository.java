package tech.kayys.numou.accesscontrol.application.port;

import java.util.Optional;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/**
 * Loads the canonical device registration and exact key generation in one
 * tenant-scoped lookup. Host implementation must enforce tenant isolation.
 */
@FunctionalInterface
public interface DeviceSessionTrustStateRepository {
    Optional<DeviceSessionTrustState> find(TenantId tenantId, AccessDeviceId deviceId, long keyGeneration);
}
