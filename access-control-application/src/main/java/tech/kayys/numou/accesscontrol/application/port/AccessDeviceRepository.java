package tech.kayys.numou.accesscontrol.application.port;

import java.util.Optional;
import tech.kayys.numou.accesscontrol.domain.AccessDevice;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Tenant-scoped persistence for the canonical physical-device registration. */
public interface AccessDeviceRepository {
    /** Insert or replace the authoritative registration within the caller's transaction. */
    void save(TenantId tenantId, AccessDevice device);

    Optional<AccessDevice> find(TenantId tenantId, AccessDeviceId deviceId);
}
