package tech.kayys.numou.accesscontrol.application.port;
import java.time.Instant;import tech.kayys.numou.foundation.domain.tenant.TenantId;
@FunctionalInterface public interface GatewayEnrollmentChallengeMaterialProvider {
 GatewayEnrollmentChallengeMaterial issue(TenantId tenantId,Instant expiresAt);
}
