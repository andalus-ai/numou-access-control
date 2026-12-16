package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.ref.PersonRef;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Set;
import static org.junit.jupiter.api.Assertions.*;

class AccessPolicyEvaluatorTest {
    private static final Instant NOW = Instant.parse("2026-06-01T10:00:00Z");
    private static final Instant END = Instant.parse("2027-01-01T00:00:00Z");
    private final TenantId tenant = TenantId.generate();
    private final AccessSubjectRef subject = AccessSubjectRef.person(PersonRef.generate());
    private record Fixture(AccessPolicy policy, AccessEvaluationInput input) {}

    private Fixture fixture() {
        Facility facility = Facility.draft(tenant, "HQ")
            .registerSpace(new Space(SpaceId.generate(), "Building", SpaceType.BUILDING, null)).activate();
        AccessPoint point = AccessPoint.draft(facility.id(), facility.spaces().keySet().iterator().next(),
            "Main entrance", AccessPointType.DOOR, AccessDirection.BIDIRECTIONAL,
            ReleaseSafetyMode.SITE_ENGINEERED).activate();
        Credential credential = Credential.provisioned(tenant, subject, CredentialType.PHYSICAL_CARD,
            new CredentialMaterialRef("vault://opaque/card"), NOW.minusSeconds(60), END).activate(NOW);
        AccessAssignment assignment = AccessAssignment.provisioned(tenant, credential,
            AccessScope.accessPoint(point), NOW.minusSeconds(30), END).activate(credential, NOW);
        AccessPolicy policy = AccessPolicy.active(tenant, point.id(), 3, NOW.minusSeconds(10), END,
            Set.of(CredentialType.PHYSICAL_CARD), Set.of(AccessDirection.ENTRY), Set.of(subject));
        AccessEvaluationInput input = new AccessEvaluationInput(tenant, NOW, assignment, credential,
            point, AccessDirection.ENTRY, EvaluationContextFreshness.FRESH, AssignmentScopeResolution.MATCH);
        return new Fixture(policy, input);
    }

    @Test void grantsOnlyWhenPolicyAndAllInputsMatchAndPreservesVersion() {
        Fixture f = fixture();
        AccessDecision decision = new AccessPolicyEvaluator().evaluate(f.policy(), f.input());
        assertEquals(AccessDecisionOutcome.GRANTED, decision.outcome());
        assertEquals(AccessDecisionReasonCode.POLICY_GRANTED, decision.reasonCode());
        assertEquals(3, decision.policyVersion());
        assertEquals(f.policy().id(), decision.policyId());
        assertEquals(NOW, decision.evaluatedAt());
    }

    @Test void staleUnknownOrMissingContextNeverGrants() {
        Fixture f = fixture();
        AccessEvaluationInput stale = new AccessEvaluationInput(tenant, NOW, f.input().assignment(),
            f.input().credential(), f.input().accessPoint(), AccessDirection.ENTRY,
            EvaluationContextFreshness.STALE, AssignmentScopeResolution.MATCH);
        assertEquals(AccessDecisionReasonCode.STALE_CONTEXT,
            new AccessPolicyEvaluator().evaluate(f.policy(), stale).reasonCode());

        AccessEvaluationInput unknown = new AccessEvaluationInput(tenant, NOW, f.input().assignment(),
            f.input().credential(), f.input().accessPoint(), AccessDirection.ENTRY,
            EvaluationContextFreshness.UNKNOWN, AssignmentScopeResolution.MATCH);
        assertEquals(AccessDecisionOutcome.INDETERMINATE,
            new AccessPolicyEvaluator().evaluate(f.policy(), unknown).outcome());

        AccessEvaluationInput missing = new AccessEvaluationInput(tenant, NOW, null, null,
            f.input().accessPoint(), AccessDirection.ENTRY, EvaluationContextFreshness.FRESH,
            AssignmentScopeResolution.MATCH);
        assertEquals(AccessDecisionReasonCode.MISSING_CONTEXT,
            new AccessPolicyEvaluator().evaluate(f.policy(), missing).reasonCode());
    }

    @Test void unresolvedScopeIsIndeterminateAndMismatchIsDenied() {
        Fixture f = fixture();
        AccessEvaluationInput unresolved = new AccessEvaluationInput(tenant, NOW, f.input().assignment(),
            f.input().credential(), f.input().accessPoint(), AccessDirection.ENTRY,
            EvaluationContextFreshness.FRESH, AssignmentScopeResolution.UNRESOLVED);
        AccessDecision unresolvedDecision = new AccessPolicyEvaluator().evaluate(f.policy(), unresolved);
        assertEquals(AccessDecisionOutcome.INDETERMINATE, unresolvedDecision.outcome());
        assertEquals(AccessDecisionReasonCode.SCOPE_RESOLUTION_UNAVAILABLE, unresolvedDecision.reasonCode());

        AccessEvaluationInput mismatch = new AccessEvaluationInput(tenant, NOW, f.input().assignment(),
            f.input().credential(), f.input().accessPoint(), AccessDirection.ENTRY,
            EvaluationContextFreshness.FRESH, AssignmentScopeResolution.MISMATCH);
        assertEquals(AccessDecisionReasonCode.ASSIGNMENT_SCOPE_NOT_MATCHED,
            new AccessPolicyEvaluator().evaluate(f.policy(), mismatch).reasonCode());
    }

    @Test void deniesDirectionMismatchAndDisabledPolicy() {
        Fixture f = fixture();
        AccessEvaluationInput wrongDirection = new AccessEvaluationInput(tenant, NOW, f.input().assignment(),
            f.input().credential(), f.input().accessPoint(), AccessDirection.EXIT,
            EvaluationContextFreshness.FRESH, AssignmentScopeResolution.MATCH);
        assertEquals(AccessDecisionReasonCode.DIRECTION_NOT_ALLOWED,
            new AccessPolicyEvaluator().evaluate(f.policy(), wrongDirection).reasonCode());
        assertThrows(IllegalArgumentException.class, () -> AccessPolicy.active(tenant,
            f.input().accessPoint().id(), 0, NOW, END, Set.of(CredentialType.PIN),
            Set.of(AccessDirection.ENTRY), Set.of()));
        AccessDecision disabled = new AccessPolicyEvaluator().evaluate(f.policy().disabled(), f.input());
        assertEquals(AccessDecisionReasonCode.POLICY_DISABLED, disabled.reasonCode());
    }

    @Test void mfaAcceptsAnyCompleteAlternativeAndRejectsMissingOrMismatchedEvidence() {
        Fixture f = fixture();
        FactorRequirement requirement = FactorRequirement.anyOf(
            Set.of(VerificationFactor.POSSESSION, VerificationFactor.KNOWLEDGE),
            Set.of(VerificationFactor.POSSESSION, VerificationFactor.INHERENCE));
        AccessPolicy policy = AccessPolicy.activeWithRequirements(AccessPolicyId.generate(), tenant,
            f.input().accessPoint().id(), 4, NOW.minusSeconds(10), END,
            Set.of(CredentialType.PHYSICAL_CARD), Set.of(AccessDirection.ENTRY), Set.of(subject), requirement);
        AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator();
        assertEquals(AccessDecisionReasonCode.MFA_EVIDENCE_MISSING,
            evaluator.evaluate(policy, f.input()).reasonCode());

        AccessAttemptId attempt = AccessAttemptId.generate();
        VerificationEvidence card = VerificationEvidence.fromTrustedVerifier("assertion-1", "reader-provider",
            "vault://evidence/1", tenant, subject, attempt, VerificationFactor.POSSESSION,
            VerificationMethod.CARD_OR_FOB, VerificationResult.VERIFIED, NOW.minusSeconds(2), NOW.plusSeconds(30));
        VerificationEvidence pin = VerificationEvidence.fromTrustedVerifier("assertion-2", "pin-provider",
            "vault://evidence/2", tenant, subject, attempt, VerificationFactor.KNOWLEDGE,
            VerificationMethod.PIN, VerificationResult.VERIFIED, NOW.minusSeconds(2), NOW.plusSeconds(30));
        VerificationContext context = new VerificationContext(attempt, java.util.List.of(card, pin), true);
        assertEquals(AccessDecisionOutcome.GRANTED, evaluator.evaluate(policy, f.input(), context).outcome());
        assertEquals(AccessDecisionOutcome.INDETERMINATE, evaluator.evaluate(policy, f.input(),
            new VerificationContext(attempt, java.util.List.of(card), true, false)).outcome());
        assertEquals(AccessDecisionReasonCode.MFA_ATTEMPT_MISMATCH,
            evaluator.evaluate(policy, f.input(), new VerificationContext(AccessAttemptId.generate(),
                java.util.List.of(card, pin), true)).reasonCode());
        assertEquals(AccessDecisionReasonCode.MFA_EVIDENCE_REPLAYED,
            evaluator.evaluate(policy, f.input(), new VerificationContext(attempt,
                java.util.List.of(card, card), true)).reasonCode());
        assertEquals(requirement, policy.disabled().factorRequirement());
    }

    @Test void mfaRejectsExpiredAndUntrustedEvidence() {
        Fixture f = fixture();
        FactorRequirement requirement = FactorRequirement.anyOf(Set.of(VerificationFactor.POSSESSION));
        AccessPolicy policy = AccessPolicy.activeWithRequirements(tenant, f.input().accessPoint().id(), 5,
            NOW.minusSeconds(10), END, Set.of(CredentialType.PHYSICAL_CARD),
            Set.of(AccessDirection.ENTRY), Set.of(subject), requirement);
        AccessAttemptId attempt = AccessAttemptId.generate();
        VerificationEvidence expired = VerificationEvidence.fromTrustedVerifier("expired", "provider",
            "opaque:expired", tenant, subject, attempt, VerificationFactor.POSSESSION,
            VerificationMethod.CARD_OR_FOB, VerificationResult.VERIFIED, NOW.minusSeconds(60), NOW.minusSeconds(1));
        AccessPolicyEvaluator evaluator = new AccessPolicyEvaluator();
        assertEquals(AccessDecisionReasonCode.MFA_EVIDENCE_EXPIRED,
            evaluator.evaluate(policy, f.input(), new VerificationContext(attempt, java.util.List.of(expired), true)).reasonCode());
        VerificationEvidence untrusted = new VerificationEvidence("untrusted", "provider", "opaque:ref",
            tenant, subject, attempt, VerificationFactor.POSSESSION, VerificationMethod.CARD_OR_FOB,
            VerificationResult.VERIFIED, NOW.minusSeconds(2), NOW.plusSeconds(30), EvidenceTrust.UNTRUSTED);
        assertEquals(AccessDecisionReasonCode.MFA_EVIDENCE_UNTRUSTED,
            evaluator.evaluate(policy, f.input(), new VerificationContext(attempt, java.util.List.of(untrusted), true)).reasonCode());
        assertEquals(AccessDecisionReasonCode.MFA_PROVIDER_UNAVAILABLE,
            evaluator.evaluate(policy, f.input(), VerificationContext.unavailable(attempt)).reasonCode());
    }

}
