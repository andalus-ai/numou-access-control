package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.accesscontrol.application.usecase.EvaluateAccessCommand;
import tech.kayys.numou.accesscontrol.domain.AccessEvaluationInput;
import tech.kayys.numou.accesscontrol.domain.AccessPolicy;
import tech.kayys.numou.accesscontrol.domain.VerificationContext;

/**
 * Resolves policy and evaluation evidence from authoritative, tenant-scoped
 * sources. Implementations must not trust caller-supplied freshness or scope
 * resolution flags, and must validate provider assertions before returning them.
 */
@FunctionalInterface
public interface AccessEvaluationContextResolver {
    ResolvedAccessEvaluation resolve(EvaluateAccessCommand command);

    record ResolvedAccessEvaluation(
        AccessPolicy policy,
        AccessEvaluationInput input,
        VerificationContext verificationContext,
        String contextSnapshotRef,
        String scopeEvidenceRef
    ) {
        public ResolvedAccessEvaluation {
            java.util.Objects.requireNonNull(policy, "Policy must not be null");
            java.util.Objects.requireNonNull(input, "Evaluation input must not be null");
            if (contextSnapshotRef != null && contextSnapshotRef.isBlank()) {
                throw new IllegalArgumentException("Context snapshot reference must not be blank");
            }
            if (scopeEvidenceRef != null && scopeEvidenceRef.isBlank()) {
                throw new IllegalArgumentException("Scope evidence reference must not be blank");
            }
        }
    }
}
