package tech.kayys.numou.accesscontrol.application.port;
import java.time.Instant;import java.util.Optional;import java.util.UUID;
import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;import tech.kayys.numou.foundation.domain.tenant.TenantId;
public interface GatewayEnrollmentChallengeRepository {
 void insert(GatewayEnrollmentChallenge challenge);
 Optional<GatewayEnrollmentChallenge> find(TenantId tenantId,UUID challengeId);
 boolean consumeIfPending(TenantId tenantId,UUID challengeId,Instant consumedAt);
}
