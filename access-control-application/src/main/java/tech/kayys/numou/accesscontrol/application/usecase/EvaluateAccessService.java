package tech.kayys.numou.accesscontrol.application.usecase;
import tech.kayys.numou.accesscontrol.application.port.AccessDecisionAuditRepository;
import tech.kayys.numou.accesscontrol.application.port.AccessDecisionTransaction;
import tech.kayys.numou.accesscontrol.application.port.AccessEvaluationContextResolver;
import tech.kayys.numou.accesscontrol.application.port.AccessEventOutbox;
import tech.kayys.numou.accesscontrol.domain.AccessDecision;
import tech.kayys.numou.accesscontrol.domain.AccessDecisionAudit;
import tech.kayys.numou.accesscontrol.domain.AccessDecisionAuditId;
import tech.kayys.numou.accesscontrol.domain.AccessPolicyEvaluator;
import tech.kayys.numou.accesscontrol.domain.event.AccessDecisionRecorded;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.CorrelationId;
import tech.kayys.numou.event.domain.identifier.EventId;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.reliability.outbox.OutboxEntry;
import java.util.Objects;
/** Orchestrates tenant-scoped evaluation, durable idempotency, audit and outbox append. */
public final class EvaluateAccessService {
    private final AccessEvaluationContextResolver contextResolver;
    private final AccessDecisionAuditRepository auditRepository;
    private final AccessDecisionTransaction transaction;
    private final AccessEventOutbox eventOutbox;
    private final AccessPolicyEvaluator evaluator;
    public EvaluateAccessService(AccessEvaluationContextResolver contextResolver,
            AccessDecisionAuditRepository auditRepository, AccessDecisionTransaction transaction,
            AccessEventOutbox eventOutbox, AccessPolicyEvaluator evaluator) {
        this.contextResolver = Objects.requireNonNull(contextResolver);
        this.auditRepository = Objects.requireNonNull(auditRepository);
        this.transaction = Objects.requireNonNull(transaction);
        this.eventOutbox = Objects.requireNonNull(eventOutbox);
        this.evaluator = Objects.requireNonNull(evaluator);
    }
    public AccessDecisionAudit evaluate(EvaluateAccessCommand command) {
        Objects.requireNonNull(command, "Command must not be null");
        return transaction.execute(command.tenantId(), () -> {
            var claim = auditRepository.claimOrFind(command.tenantId(), command.idempotencyKey());
            if (!claim.claimed()) {
                AccessDecisionAudit audit = claim.existing().orElseThrow();
                if (!audit.correlationId().equals(command.correlationId()))
                    throw new IllegalStateException("Idempotency key was already used with a different correlation id");
                if (!audit.policyId().equals(command.policyId()))
                    throw new IllegalStateException("Idempotency key was already used for a different policy");
                return audit;
            }
            var resolved = contextResolver.resolve(command);
            if (!command.tenantId().equals(resolved.input().tenantId()))
                throw new IllegalStateException("Resolved evaluation context tenant does not match command tenant");
            if (!command.evaluatedAt().equals(resolved.input().evaluatedAt()))
                throw new IllegalStateException("Resolved evaluation instant does not match command");
            if (!command.policyId().equals(resolved.policy().id()))
                throw new IllegalStateException("Resolved policy does not match command policy");
            AccessDecision decision = evaluator.evaluate(resolved.policy(), resolved.input(), resolved.verificationContext());
            AccessDecisionAudit audit = AccessDecisionAudit.from(AccessDecisionAuditId.generate(), decision,
                    resolved.input(), command.correlationId(), command.idempotencyKey(),
                    resolved.contextSnapshotRef(), resolved.scopeEvidenceRef());
            auditRepository.append(audit);
            var event = AccessDecisionRecorded.from(audit);
            var metadata = new EventMetadata(EventId.of(event.eventId()), CorrelationId.of(audit.correlationId()),
                    null, audit.tenantId().value(), null, null, audit.evaluatedAt().toString(), null);
            eventOutbox.append(command.tenantId(), OutboxEntry.pending(EventEnvelope.of(metadata, event)));
            return audit;
        });
    }
}
