package tech.kayys.numou.accesscontrol.application.port;

import java.util.Optional;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Loads and locks a gateway signing-key generation inside the caller's tenant transaction. */
@FunctionalInterface
public interface GatewaySessionTrustStateRepository {
    Optional<GatewayKeyTrustState> findForEvent(TenantId tenantId, String gatewayId,
            String keyId, long generation);
}
