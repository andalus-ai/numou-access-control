package tech.kayys.numou.accesscontrol.application.port;

import java.time.Instant;
import java.util.Optional;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Tenant-scoped administrative persistence contract for gateway signing keys. */
public interface GatewayKeyRegistry extends GatewaySessionTrustStateRepository {
    Optional<GatewayKeyTrustState> find(TenantId tenantId, String gatewayId, String keyId);
    void register(TenantId tenantId, String gatewayId, String keyId, long generation,
            String fingerprint, String keyAlgorithm, byte[] subjectPublicKeyInfo, Instant validFrom, Instant expiresAt, String actorReference, String reason);
    boolean transition(TenantId tenantId, String gatewayId, String keyId, long generation,
            String expectedStatus, String nextStatus, Instant changedAt, String actorReference, String reason);
}
