package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.util.function.Supplier;
/** Executes challenge consumption and trust-binding insertion on one tenant-scoped transaction. */
@FunctionalInterface
public interface DeviceEnrollmentTransaction {
    <T> T execute(TenantId tenantId, Supplier<T> work);
}