package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/**
 * Immutable, privacy-minimizing record of one authorization evaluation.
 * It records references and provenance, never credential material or biometric data.
 * Actuation is only correlated by reference; this record does not claim the door moved.
 */
public record AccessDecisionAudit(
    AccessDecisionAuditId id,
    TenantId tenantId,
    String correlationId,
    String idempotencyKey,
    AccessPolicyId policyId,
    int policyVersion,
    AccessAssignmentId assignmentId,
    CredentialId credentialId,
    AccessPointId accessPointId,
    AccessDecisionOutcome outcome,
    AccessDecisionReasonCode reasonCode,
    Instant evaluatedAt,
    EvaluationContextFreshness contextFreshness,
    AssignmentScopeResolution scopeResolution,
    String contextSnapshotRef,
    String scopeEvidenceRef,
    String actuationRequestRef
) {
    public AccessDecisionAudit {
        Objects.requireNonNull(id, "Audit id must not be null");
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        correlationId = requireToken(correlationId, "Correlation id");
        idempotencyKey = requireToken(idempotencyKey, "Idempotency key");
        Objects.requireNonNull(policyId, "Policy id must not be null");
        if (policyVersion < 1) throw new IllegalArgumentException("Policy version must be positive");
        Objects.requireNonNull(outcome, "Outcome must not be null");
        Objects.requireNonNull(reasonCode, "Reason code must not be null");
        Objects.requireNonNull(evaluatedAt, "Evaluation instant must not be null");
        Objects.requireNonNull(contextFreshness, "Context freshness must not be null");
        Objects.requireNonNull(scopeResolution, "Scope resolution must not be null");
        contextSnapshotRef = optionalToken(contextSnapshotRef, "Context snapshot reference");
        scopeEvidenceRef = optionalToken(scopeEvidenceRef, "Scope evidence reference");
        actuationRequestRef = optionalToken(actuationRequestRef, "Actuation request reference");
        if ((outcome == AccessDecisionOutcome.GRANTED) != (reasonCode == AccessDecisionReasonCode.POLICY_GRANTED)) {
            throw new IllegalArgumentException("Granted outcome and POLICY_GRANTED reason must agree");
        }
        if (outcome == AccessDecisionOutcome.GRANTED
                && (assignmentId == null || credentialId == null || accessPointId == null)) {
            throw new IllegalArgumentException("Granted decisions require assignment, credential and access point references");
        }
        if (actuationRequestRef != null && outcome != AccessDecisionOutcome.GRANTED) {
            throw new IllegalArgumentException("Only a granted decision may reference an actuation request");
        }
    }

    public static AccessDecisionAudit from(AccessDecisionAuditId id, AccessDecision decision,
                                           AccessEvaluationInput input, String correlationId,
                                           String idempotencyKey, String contextSnapshotRef,
                                           String scopeEvidenceRef) {
        Objects.requireNonNull(decision, "Decision must not be null");
        Objects.requireNonNull(input, "Evaluation input must not be null");
        if (!decision.evaluatedAt().equals(input.evaluatedAt())) {
            throw new IllegalArgumentException("Decision and input evaluation instants must match");
        }
        return new AccessDecisionAudit(id, input.tenantId(), correlationId, idempotencyKey,
            decision.policyId(), decision.policyVersion(),
            input.assignment() == null ? null : input.assignment().id(),
            input.credential() == null ? null : input.credential().id(),
            input.accessPoint() == null ? null : input.accessPoint().id(),
            decision.outcome(), decision.reasonCode(), decision.evaluatedAt(),
            input.contextFreshness(), input.scopeResolution(),
            contextSnapshotRef, scopeEvidenceRef, null);
    }

    /** Links a separately persisted actuation request; it is not an actuation result. */
    public AccessDecisionAudit withActuationRequest(String requestRef) {
        if (outcome != AccessDecisionOutcome.GRANTED) {
            throw new IllegalStateException("A denied or indeterminate decision cannot request actuation");
        }
        return new AccessDecisionAudit(id, tenantId, correlationId, idempotencyKey, policyId,
            policyVersion, assignmentId, credentialId, accessPointId, outcome, reasonCode,
            evaluatedAt, contextFreshness, scopeResolution, contextSnapshotRef, scopeEvidenceRef,
            requireToken(requestRef, "Actuation request reference"));
    }

    private static String requireToken(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 256) {
            throw new IllegalArgumentException(label + " must contain 1 to 256 characters");
        }
        return normalized;
    }

    private static String optionalToken(String value, String label) {
        return value == null ? null : requireToken(value, label);
    }
}
