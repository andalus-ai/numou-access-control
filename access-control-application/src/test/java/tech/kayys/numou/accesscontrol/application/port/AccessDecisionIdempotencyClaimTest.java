package tech.kayys.numou.accesscontrol.application.port;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class AccessDecisionIdempotencyClaimTest {
    @Test
    void newClaimHasNoExistingAudit() {
        var claim = AccessDecisionAuditRepository.IdempotencyClaim.newClaim();
        assertTrue(claim.claimed());
        assertTrue(claim.existing().isEmpty());
    }

    @Test
    void replayRequiresAnExistingAudit() {
        var tenant = TenantId.generate();
        var audit = new AccessDecisionAudit(
            AccessDecisionAuditId.generate(), tenant, "correlation-1", "key-1",
            AccessPolicyId.generate(), 1, null, null, null,
            AccessDecisionOutcome.DENIED, AccessDecisionReasonCode.POLICY_DISABLED,
            Instant.parse("2026-12-17T00:00:00Z"),
            EvaluationContextFreshness.FRESH, AssignmentScopeResolution.MATCH,
            null, null, null);

        var claim = AccessDecisionAuditRepository.IdempotencyClaim.replay(audit);

        assertFalse(claim.claimed());
        assertSame(audit, claim.existing().orElseThrow());
    }

    @Test
    void rejectsContradictoryClaimState() {
        assertThrows(IllegalArgumentException.class,
            () -> new AccessDecisionAuditRepository.IdempotencyClaim(true, java.util.Optional.of(
                new AccessDecisionAudit(
                    AccessDecisionAuditId.generate(), TenantId.generate(), "correlation-2", "key-2",
                    AccessPolicyId.generate(), 1, null, null, null,
                    AccessDecisionOutcome.DENIED, AccessDecisionReasonCode.POLICY_DISABLED,
                    Instant.parse("2026-12-17T00:00:00Z"),
                    EvaluationContextFreshness.FRESH, AssignmentScopeResolution.MATCH,
                    null, null, null))));
    }
}
