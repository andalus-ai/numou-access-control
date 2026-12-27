package tech.kayys.numou.accesscontrol.application.port;
import java.time.Instant;import java.util.UUID;import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Durable atomic nonce claim; exact assertion retries are idempotent, changed content is replay. */
@FunctionalInterface public interface GatewayAttestationReplayGuard {
 ClaimResult claim(TenantId tenantId,String gatewayId,String nonce,UUID eventId,String assertionDigest,Instant expiresAt);
 enum ClaimResult { NEW, SAME_ASSERTION, REPLAY }
}
