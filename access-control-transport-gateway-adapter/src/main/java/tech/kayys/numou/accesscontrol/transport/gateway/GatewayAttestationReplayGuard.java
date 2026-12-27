package tech.kayys.numou.accesscontrol.transport.gateway;

import java.time.Instant;
import java.util.UUID;

/**
 * Durable atomic nonce guard. SAME_ASSERTION is idempotent retry of the exact
 * signed assertion; REPLAY means the nonce was reused for different content.
 */
@FunctionalInterface
public interface GatewayAttestationReplayGuard {
    ClaimResult claim(String gatewayId, String nonce, UUID eventId, String assertionDigest, Instant expiresAt);

    enum ClaimResult { NEW, SAME_ASSERTION, REPLAY }
}
