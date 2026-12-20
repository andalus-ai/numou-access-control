package tech.kayys.numou.accesscontrol.application.port;

import java.time.Instant;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustLifecycleAudit;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustStatus;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Compare-and-set trust lifecycle operations; every call uses the active tenant transaction. */
public interface DeviceTrustLifecycleRepository {
    Optional<DeviceTrustBinding> find(TenantId tenantId, AccessDeviceId deviceId, long generation);
    Optional<DeviceTrustBinding> findCurrentForRotation(TenantId tenantId, AccessDeviceId deviceId);

    /** Changes state only when the persisted state still equals expectedStatus. */
    boolean transition(TenantId tenantId, AccessDeviceId deviceId, long generation,
                       DeviceTrustStatus expectedStatus, DeviceTrustStatus nextStatus, Instant changedAt);

    /** Appends lifecycle provenance in the same transaction as the state transition. */
    void append(DeviceTrustLifecycleAudit audit);
}
