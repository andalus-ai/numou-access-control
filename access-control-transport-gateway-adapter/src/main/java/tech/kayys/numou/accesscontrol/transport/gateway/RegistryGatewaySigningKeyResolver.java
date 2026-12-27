package tech.kayys.numou.accesscontrol.transport.gateway;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentTransaction;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyRegistry;
import tech.kayys.numou.accesscontrol.application.port.GatewayKeyTrustState;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Resolves a trusted key inside a short tenant-scoped read transaction. */
public final class RegistryGatewaySigningKeyResolver implements GatewaySigningKeyResolver {
    private final GatewayKeyRegistry registry;
    private final DeviceEnrollmentTransaction transaction;
    private final Clock clock;
    public RegistryGatewaySigningKeyResolver(GatewayKeyRegistry registry,
            DeviceEnrollmentTransaction transaction, Clock clock) {
        this.registry=Objects.requireNonNull(registry);
        this.transaction=Objects.requireNonNull(transaction);
        this.clock=Objects.requireNonNull(clock);
    }
    @Override public Optional<GatewayKeyTrustState> resolve(TenantId tenantId,String gatewayId,String signingKeyId) {
        return transaction.execute(tenantId,()->registry.find(tenantId,gatewayId,signingKeyId)
                .filter(key->key.trustedAt(clock.instant())));
    }
}
