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

    /**
     * Loads and locks the authoritative device + key rows for the duration of
     * the caller's transaction. The default is suitable only for non-mutating
     * test adapters; production JDBC adapters must override with a row lock.
     */
    default Optional<DeviceSessionTrustState> findForEvent(
            TenantId tenantId, AccessDeviceId deviceId, long keyGeneration) {
        return find(tenantId, deviceId, keyGeneration);
    }
}
