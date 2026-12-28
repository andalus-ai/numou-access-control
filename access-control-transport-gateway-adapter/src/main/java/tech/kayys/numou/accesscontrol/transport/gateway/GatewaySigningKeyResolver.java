package tech.kayys.numou.accesscontrol.transport.gateway;

import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Resolves a tenant-bound, currently trusted gateway signing-key generation. */
@FunctionalInterface
public interface GatewaySigningKeyResolver {
    Optional<GatewayKeyTrustState> resolve(TenantId tenantId, String gatewayId, String signingKeyId);
}
