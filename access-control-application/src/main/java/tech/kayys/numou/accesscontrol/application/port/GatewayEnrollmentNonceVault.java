package tech.kayys.numou.accesscontrol.application.port;
import java.time.Instant;import java.util.Optional;import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Tenant-bound protected storage for raw enrollment nonces; implementations encrypt at rest and enforce expiry. */
public interface GatewayEnrollmentNonceVault {
 String store(TenantId tenantId,byte[] nonce,Instant expiresAt);
 /** Returns a caller-owned copy; caller zeroes it after use. */\n Optional<byte[]> resolve(TenantId tenantId,String nonceReference,Instant now);
}
