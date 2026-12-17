package tech.kayys.numou.accesscontrol.domain.event;
import tech.kayys.numou.accesscontrol.domain.AccessDecisionAudit;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
/** Public fact that an immutable physical-access decision audit was recorded. */
public record AccessDecisionRecorded(UUID eventId, UUID tenantId, UUID auditId, String policyId,
        int policyVersion, String outcome, String reasonCode, String correlationId, Instant evaluatedAt)
        implements BusinessEvent {
    public static final String TYPE = "access-control.decision.recorded";
    public AccessDecisionRecorded {
        Objects.requireNonNull(eventId); Objects.requireNonNull(tenantId); Objects.requireNonNull(auditId);
        requireText(policyId, "policyId");
        if (policyVersion < 1) throw new IllegalArgumentException("policyVersion must be positive");
        requireText(outcome, "outcome"); requireText(reasonCode, "reasonCode");
        requireText(correlationId, "correlationId"); Objects.requireNonNull(evaluatedAt);
    }
    /** Event identity equals the immutable audit identity, stable across retries. */
    public static AccessDecisionRecorded from(AccessDecisionAudit audit) {
        Objects.requireNonNull(audit);
        return new AccessDecisionRecorded(audit.id().value(), audit.tenantId().value(), audit.id().value(),
                audit.policyId().value().toString(), audit.policyVersion(), audit.outcome().name(),
                audit.reasonCode().name(), audit.correlationId(), audit.evaluatedAt());
    }
    @Override public String eventType() { return TYPE; }
    @Override public EventVersion eventVersion() { return EventVersion.V1; }
    private static void requireText(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        if (value.isBlank() || value.length() > 256) throw new IllegalArgumentException(label + " is invalid");
    }
}
