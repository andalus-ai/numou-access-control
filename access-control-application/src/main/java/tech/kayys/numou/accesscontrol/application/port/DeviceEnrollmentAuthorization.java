package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Delegates operator permission checks to Numou Security / the host authorization boundary. */
@FunctionalInterface
public interface DeviceEnrollmentAuthorization {
    void authorize(TenantId tenantId, String operatorReference, AccessDeviceId deviceId);
}