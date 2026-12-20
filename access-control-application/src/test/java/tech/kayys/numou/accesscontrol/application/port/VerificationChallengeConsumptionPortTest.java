package tech.kayys.numou.accesscontrol.application.port;

import static org.junit.jupiter.api.Assertions.*;

import java.time.Instant;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class VerificationChallengeConsumptionPortTest {
    private static VerificationChallengeConsumptionPort.ConsumeVerificationChallenge command() {
        return new VerificationChallengeConsumptionPort.ConsumeVerificationChallenge(
            TenantId.generate(), "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380a11",
            "b0eebc99-9c0b-4ef8-bb6d-6bb9bd380a12", "PERSON", "person:opaque-123",
            "POSSESSION", "sha256:opaque-digest", "provider-assertion-opaque",
            "mfa-consume-001", "sha256:request-fingerprint",
            Instant.parse("2026-12-20T00:00:00Z"));
    }

    @Test
    void acceptsCompleteTenantAndAttemptBoundCommand() {
        var command = command();
        assertNotNull(command.tenantId());
        assertEquals("PERSON", command.subjectKind());
        assertEquals("POSSESSION", command.factor());
    }

    @Test
    void rejectsMissingTenant() {
        var valid = command();
        assertThrows(NullPointerException.class, () ->
            new VerificationChallengeConsumptionPort.ConsumeVerificationChallenge(
                null, valid.challengeId(), valid.attemptId(), valid.subjectKind(),
                valid.subjectReference(), valid.factor(), valid.nonceDigest(),
                valid.assertionId(), valid.idempotencyKey(), valid.requestFingerprint(),
                valid.completedAt()));
    }

    @Test
    void rejectsBlankSecurityBindings() {
        var valid = command();
        assertThrows(IllegalArgumentException.class, () ->
            new VerificationChallengeConsumptionPort.ConsumeVerificationChallenge(
                valid.tenantId(), " ", valid.attemptId(), valid.subjectKind(),
                valid.subjectReference(), valid.factor(), valid.nonceDigest(),
                valid.assertionId(), valid.idempotencyKey(), valid.requestFingerprint(),
                valid.completedAt()));
        assertThrows(IllegalArgumentException.class, () ->
            new VerificationChallengeConsumptionPort.ConsumeVerificationChallenge(
                valid.tenantId(), valid.challengeId(), valid.attemptId(), valid.subjectKind(),
                valid.subjectReference(), valid.factor(), " ", valid.assertionId(),
                valid.idempotencyKey(), valid.requestFingerprint(), valid.completedAt()));
    }

    @Test
    void rejectsMissingCompletionInstant() {
        var valid = command();
        assertThrows(NullPointerException.class, () ->
            new VerificationChallengeConsumptionPort.ConsumeVerificationChallenge(
                valid.tenantId(), valid.challengeId(), valid.attemptId(), valid.subjectKind(),
                valid.subjectReference(), valid.factor(), valid.nonceDigest(),
                valid.assertionId(), valid.idempotencyKey(), valid.requestFingerprint(), null));
    }
}
