package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.ref.PersonRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import static org.junit.jupiter.api.Assertions.*;

class VerificationChallengeTest {
    private static final Instant ISSUED = Instant.parse("2026-12-20T00:00:00Z");
    private static final Instant EXPIRES = ISSUED.plusSeconds(120);
    private final TenantId tenant = TenantId.generate();
    private final AccessSubjectRef subject = AccessSubjectRef.person(PersonRef.generate());

    private VerificationChallenge pending() {
        return VerificationChallenge.pending(VerificationChallengeId.generate(), tenant, subject,
            AccessAttemptId.generate(), VerificationFactor.KNOWLEDGE, "sha256:opaque-digest",
            "provider-challenge:opaque-ref", ISSUED, EXPIRES);
    }

    @Test void completesOnceWithinValidityWindowAndRetainsBinding() {
        VerificationChallenge challenge = pending();
        VerificationChallenge completed = challenge.complete("assertion-123", ISSUED.plusSeconds(30));
        assertEquals(VerificationChallengeStatus.COMPLETED, completed.status());
        assertEquals(challenge.tenantId(), completed.tenantId());
        assertEquals(challenge.subject(), completed.subject());
        assertEquals(challenge.attemptId(), completed.attemptId());
        assertEquals("assertion-123", completed.consumedByAssertionId());
        assertThrows(IllegalStateException.class,
            () -> completed.complete("assertion-456", ISSUED.plusSeconds(40)));
    }

    @Test void expiresOnlyAtOrAfterExpiry() {
        VerificationChallenge challenge = pending();
        assertThrows(IllegalStateException.class, () -> challenge.expire(EXPIRES.minusNanos(1)));
        assertEquals(VerificationChallengeStatus.EXPIRED, challenge.expire(EXPIRES).status());
    }

    @Test void cancelsOnlyPendingChallenge() {
        VerificationChallenge challenge = pending();
        assertEquals(VerificationChallengeStatus.CANCELLED,
            challenge.cancel(ISSUED.plusSeconds(5)).status());
        VerificationChallenge cancelled = challenge.cancel(ISSUED.plusSeconds(5));
        assertThrows(IllegalStateException.class,
            () -> cancelled.cancel(ISSUED.plusSeconds(6)));
    }

    @Test void rejectsInvalidWindowsAndCompletionTimes() {
        assertThrows(IllegalArgumentException.class, () -> VerificationChallenge.pending(
            VerificationChallengeId.generate(), tenant, subject, AccessAttemptId.generate(),
            VerificationFactor.POSSESSION, "digest", "provider-ref", ISSUED, ISSUED));
        VerificationChallenge challenge = pending();
        assertThrows(IllegalStateException.class,
            () -> challenge.complete("too-late", EXPIRES));
        assertThrows(IllegalArgumentException.class,
            () -> challenge.complete("before-issued", ISSUED.minusNanos(1)));
    }
}
