package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Reuses the host's tenant-scoped JDBC transaction for atomic nonce claim operations. */
public interface GatewayAttestationReplayClaimTransaction {
 <T> T execute(TenantId tenantId,java.util.function.Supplier<T> work);
}
