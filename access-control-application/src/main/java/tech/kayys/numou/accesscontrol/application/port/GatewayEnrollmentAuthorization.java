package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
@FunctionalInterface public interface GatewayEnrollmentAuthorization {
 void authorize(TenantId tenantId,String operatorReference,String gatewayId);
}
