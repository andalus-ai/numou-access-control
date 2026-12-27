package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.accesscontrol.domain.VerificationChallenge;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/**
 * Transactional boundary for persisting and consuming one-time verification challenges.
 * Implementations must be called inside the tenant-scoped unit of work.
 */
public interface VerificationChallengeConsumptionPort {
    void registerPending(VerificationChallenge challenge, String subjectKind, String subjectReference);

    ConsumptionResult consume(ConsumeVerificationChallenge command);

    record ConsumeVerificationChallenge(
        TenantId tenantId,
        String challengeId,
        String attemptId,
        String subjectKind,
        String subjectReference,
        String factor,
        String nonceDigest,
        String assertionId,
        String idempotencyKey,
        String requestFingerprint,
        Instant completedAt
    ) {
        public ConsumeVerificationChallenge {
            Objects.requireNonNull(tenantId);
            require(challengeId, "Challenge id");
            require(attemptId, "Attempt id");
            require(subjectKind, "Subject kind");
            require(subjectReference, "Subject reference");
            require(factor, "Factor");
            require(nonceDigest, "Nonce digest");
            require(assertionId, "Assertion id");
            require(idempotencyKey, "Idempotency key");
            require(requestFingerprint, "Request fingerprint");
            Objects.requireNonNull(completedAt);
        }
    }

    enum ConsumptionResult {
        CONSUMED,
        IDEMPOTENT_REPLAY,
        NOT_FOUND,
        BINDING_MISMATCH,
        EXPIRED,
        ALREADY_CONSUMED,
        ASSERTION_REPLAY,
        IDEMPOTENCY_CONFLICT
    }

    private static void require(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " must not be blank");
    }
}
