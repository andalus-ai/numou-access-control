package tech.kayys.numou.accesscontrol.domain;

import java.util.Objects;

/**
 * Deterministic evaluator for a single policy and a trusted input snapshot.
 * It has no clock, persistence, framework, hardware or network dependency.
 */
public final class AccessPolicyEvaluator {
    public AccessDecision evaluate(AccessPolicy policy, AccessEvaluationInput input) {
        return evaluate(policy, input, null);
    }

    public AccessDecision evaluate(AccessPolicy policy, AccessEvaluationInput input, VerificationContext verification) {
        Objects.requireNonNull(policy, "Policy must not be null");
        Objects.requireNonNull(input, "Evaluation input must not be null");

        if (input.contextFreshness() == EvaluationContextFreshness.STALE) {
            return decision(policy, input, AccessDecisionOutcome.INDETERMINATE,
                AccessDecisionReasonCode.STALE_CONTEXT);
        }
        if (input.contextFreshness() == EvaluationContextFreshness.UNKNOWN) {
            return decision(policy, input, AccessDecisionOutcome.INDETERMINATE,
                AccessDecisionReasonCode.CONTEXT_FRESHNESS_UNKNOWN);
        }
        if (input.assignment() == null || input.credential() == null || input.accessPoint() == null
                || input.requestedDirection() == null) {
            return decision(policy, input, AccessDecisionOutcome.INDETERMINATE,
                AccessDecisionReasonCode.MISSING_CONTEXT);
        }
        if (!policy.tenantId().equals(input.tenantId())
                || !input.tenantId().equals(input.assignment().tenantId())
                || !input.tenantId().equals(input.credential().tenantId())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.TENANT_MISMATCH);
        }
        if (!policy.accessPointId().equals(input.accessPoint().id())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.ACCESS_POINT_MISMATCH);
        }
        if (policy.status() != AccessPolicyStatus.ACTIVE) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.POLICY_DISABLED);
        }
        if (input.evaluatedAt().isBefore(policy.validFrom())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.POLICY_NOT_YET_VALID);
        }
        if (policy.expiresAt() != null && !input.evaluatedAt().isBefore(policy.expiresAt())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.POLICY_EXPIRED);
        }
        if (input.accessPoint().status() != AccessPointStatus.ACTIVE) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.ACCESS_POINT_NOT_ACTIVE);
        }
        if (!input.assignment().isEffectiveAt(input.evaluatedAt(), input.credential())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.ASSIGNMENT_NOT_EFFECTIVE);
        }
        if (input.scopeResolution() == AssignmentScopeResolution.UNRESOLVED) {
            return decision(policy, input, AccessDecisionOutcome.INDETERMINATE,
                AccessDecisionReasonCode.SCOPE_RESOLUTION_UNAVAILABLE);
        }
        if (input.scopeResolution() == AssignmentScopeResolution.MISMATCH) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.ASSIGNMENT_SCOPE_NOT_MATCHED);
        }
        if (!policy.allowedCredentialTypes().contains(input.credential().type())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.CREDENTIAL_TYPE_NOT_ALLOWED);
        }
        if (!policy.allowedSubjects().isEmpty()
                && !policy.allowedSubjects().contains(input.assignment().subject())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.SUBJECT_NOT_ALLOWED);
        }
        if (!policy.allowedDirections().contains(input.requestedDirection())
                || (input.accessPoint().direction() != AccessDirection.BIDIRECTIONAL
                    && input.accessPoint().direction() != input.requestedDirection())) {
            return decision(policy, input, AccessDecisionOutcome.DENIED,
                AccessDecisionReasonCode.DIRECTION_NOT_ALLOWED);
        }
        if (policy.schedule() != null) {
            if (input.facilityTimeZone() == null) {
                return decision(policy, input, AccessDecisionOutcome.INDETERMINATE,
                    AccessDecisionReasonCode.MISSING_FACILITY_TIME_ZONE);
            }
            AccessScheduleDecision scheduleDecision = new AccessScheduleEvaluator().evaluate(
                policy.schedule(), input.accessPoint().facilityId(), input.facilityTimeZone(), input.evaluatedAt());
            if (scheduleDecision.reason() == AccessScheduleReason.FACILITY_MISMATCH) {
                return decision(policy, input, AccessDecisionOutcome.INDETERMINATE,
                    AccessDecisionReasonCode.SCHEDULE_FACILITY_MISMATCH);
            }
            if (!scheduleDecision.allowed()) {
                return decision(policy, input, AccessDecisionOutcome.DENIED,
                    AccessDecisionReasonCode.OUTSIDE_SCHEDULE);
            }
        }
        if (policy.factorRequirement() != null) {
            AccessDecisionReasonCode failure = verifyFactors(policy, input, verification);
            if (failure != null) {
                AccessDecisionOutcome outcome = (failure == AccessDecisionReasonCode.MFA_VERIFICATION_FAILED || failure == AccessDecisionReasonCode.MFA_REQUIREMENT_NOT_MET) ? AccessDecisionOutcome.DENIED : AccessDecisionOutcome.INDETERMINATE;
                return decision(policy, input, outcome, failure);
            }
        }
        return decision(policy, input, AccessDecisionOutcome.GRANTED, AccessDecisionReasonCode.POLICY_GRANTED);
    }

    private static AccessDecisionReasonCode verifyFactors(AccessPolicy policy, AccessEvaluationInput input, VerificationContext context) {
        if (context == null) return AccessDecisionReasonCode.MFA_EVIDENCE_MISSING;
        if (!context.providerAvailable()) return AccessDecisionReasonCode.MFA_PROVIDER_UNAVAILABLE;
        if (context.evidence().isEmpty()) return AccessDecisionReasonCode.MFA_EVIDENCE_MISSING;
        if (input.assignment() == null) return AccessDecisionReasonCode.MFA_EVIDENCE_MISSING;
        java.util.Set<String> assertionIds = new java.util.HashSet<>();
        java.util.Set<VerificationFactor> verified = new java.util.HashSet<>();
        for (VerificationEvidence evidence : context.evidence()) {
            if (!assertionIds.add(evidence.assertionId()) || evidence.trust() == EvidenceTrust.REPLAYED) return AccessDecisionReasonCode.MFA_EVIDENCE_REPLAYED;
            if (evidence.trust() == EvidenceTrust.PROVIDER_UNAVAILABLE) return AccessDecisionReasonCode.MFA_PROVIDER_UNAVAILABLE;
            if (evidence.trust() != EvidenceTrust.TRUSTED) return AccessDecisionReasonCode.MFA_EVIDENCE_UNTRUSTED;
            if (!context.attemptId().equals(evidence.attemptId())) return AccessDecisionReasonCode.MFA_ATTEMPT_MISMATCH;
            if (!input.tenantId().equals(evidence.tenantId())) return AccessDecisionReasonCode.MFA_TENANT_MISMATCH;
            if (!input.assignment().subject().equals(evidence.subject())) return AccessDecisionReasonCode.MFA_SUBJECT_MISMATCH;
            if (evidence.issuedAt().isAfter(input.evaluatedAt())) return AccessDecisionReasonCode.MFA_EVIDENCE_NOT_YET_VALID;
            if (!input.evaluatedAt().isBefore(evidence.expiresAt())) return AccessDecisionReasonCode.MFA_EVIDENCE_EXPIRED;
            if (evidence.result() == VerificationResult.FAILED) return AccessDecisionReasonCode.MFA_VERIFICATION_FAILED;
            verified.add(evidence.factor());
        }
        if (policy.factorRequirement().isSatisfiedBy(verified)) return null;
        return context.verificationComplete() ? AccessDecisionReasonCode.MFA_REQUIREMENT_NOT_MET
            : AccessDecisionReasonCode.MFA_EVIDENCE_MISSING;
    }

    private static AccessDecision decision(AccessPolicy policy, AccessEvaluationInput input,
                                           AccessDecisionOutcome outcome, AccessDecisionReasonCode reason) {
        return new AccessDecision(policy.id(), policy.version(), outcome, reason, input.evaluatedAt());
    }
}
