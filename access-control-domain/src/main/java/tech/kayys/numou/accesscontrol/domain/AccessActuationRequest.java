package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/**
 * Immutable request to a controller to release one access point after a grant.
 * Construction is restricted to the granted-audit factory so callers cannot
 * manufacture an actuation request from an unverified decision reference.
 */
public final class AccessActuationRequest {
    private final ActuationRequestId id;
    private final TenantId tenantId;
    private final AccessDecisionAuditId decisionAuditId;
    private final AccessPointId accessPointId;
    private final AccessDeviceId controllerDeviceId;
    private final ActuationCommand command;
    private final String correlationId;
    private final String idempotencyKey;
    private final Instant requestedAt;

    private AccessActuationRequest(ActuationRequestId id, TenantId tenantId,
            AccessDecisionAuditId decisionAuditId, AccessPointId accessPointId,
            AccessDeviceId controllerDeviceId, ActuationCommand command,
            String correlationId, String idempotencyKey, Instant requestedAt) {
        this.id = Objects.requireNonNull(id, "Request id must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant id must not be null");
        this.decisionAuditId = Objects.requireNonNull(decisionAuditId, "Decision audit id must not be null");
        this.accessPointId = Objects.requireNonNull(accessPointId, "Access point id must not be null");
        this.controllerDeviceId = Objects.requireNonNull(controllerDeviceId, "Controller device id must not be null");
        this.command = Objects.requireNonNull(command, "Command must not be null");
        this.correlationId = requireToken(correlationId, "Correlation id");
        this.idempotencyKey = requireToken(idempotencyKey, "Idempotency key");
        this.requestedAt = Objects.requireNonNull(requestedAt, "Requested instant must not be null");
    }

    public static AccessActuationRequest release(ActuationRequestId id,
            AccessDecisionAudit audit, AccessDeviceId controllerDeviceId,
            String correlationId, String idempotencyKey, Instant requestedAt) {
        Objects.requireNonNull(audit, "Decision audit must not be null");
        String normalizedCorrelation = requireToken(correlationId, "Correlation id");
        String normalizedIdempotency = requireToken(idempotencyKey, "Idempotency key");
        Objects.requireNonNull(requestedAt, "Requested instant must not be null");
        if (audit.outcome() != AccessDecisionOutcome.GRANTED) {
            throw new IllegalArgumentException("Actuation requires a granted decision");
        }
        if (audit.accessPointId() == null) {
            throw new IllegalArgumentException("Granted decision must identify an access point");
        }
        if (!audit.correlationId().equals(normalizedCorrelation)
                || !audit.idempotencyKey().equals(normalizedIdempotency)) {
            throw new IllegalArgumentException("Request correlation and idempotency must match the decision audit");
        }
        if (requestedAt.isBefore(audit.evaluatedAt())) {
            throw new IllegalArgumentException("Actuation cannot be requested before the decision");
        }
        return new AccessActuationRequest(id, audit.tenantId(), audit.id(), audit.accessPointId(),
            controllerDeviceId, ActuationCommand.RELEASE_ACCESS, normalizedCorrelation,
            normalizedIdempotency, requestedAt);
    }

    public ActuationRequestId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public AccessDecisionAuditId decisionAuditId() { return decisionAuditId; }
    public AccessPointId accessPointId() { return accessPointId; }
    public AccessDeviceId controllerDeviceId() { return controllerDeviceId; }
    public ActuationCommand command() { return command; }
    public String correlationId() { return correlationId; }
    public String idempotencyKey() { return idempotencyKey; }
    public Instant requestedAt() { return requestedAt; }

    private static String requireToken(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 256) {
            throw new IllegalArgumentException(label + " must contain 1 to 256 characters");
        }
        return normalized;
    }
}
