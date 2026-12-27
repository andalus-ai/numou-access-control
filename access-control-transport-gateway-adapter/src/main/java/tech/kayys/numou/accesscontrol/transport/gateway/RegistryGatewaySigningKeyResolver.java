package tech.kayys.numou.accesscontrol.transport.gateway;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyRegistry;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Resolves only currently trusted keys from the tenant-scoped authoritative registry. */
public final class RegistryGatewaySigningKeyResolver implements GatewaySigningKeyResolver {
    private final GatewayKeyRegistry registry;
    private final Clock clock;
    public RegistryGatewaySigningKeyResolver(GatewayKeyRegistry registry, Clock clock) {
        this.registry=Objects.requireNonNull(registry); this.clock=Objects.requireNonNull(clock);
    }
    @Override public Optional<GatewayKeyTrustState> resolve(TenantId tenantId,String gatewayId,String signingKeyId) {
        return registry.find(tenantId,gatewayId,signingKeyId).filter(key->key.trustedAt(clock.instant()));
    }
}
