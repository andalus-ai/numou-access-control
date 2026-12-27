package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
public interface DeviceTrustBindingRepository {
    /** Inserts a new trusted key generation; tenant/device/generation uniqueness is enforced by persistence. */
    void insert(TenantId tenantId, DeviceTrustBinding binding);
}