package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/**
 * Immutable request to a controller to release one access point after a grant.
 * Dispatch, acknowledgement and physical state are separate facts.
 */
public record AccessActuationRequest(
    ActuationRequestId id,
    TenantId tenantId,
    AccessDecisionAuditId decisionAuditId,
    AccessPointId accessPointId,
    AccessDeviceId controllerDeviceId,
    ActuationCommand command,
    String correlationId,
    String idempotencyKey,
    Instant requestedAt
) {
    public AccessActuationRequest {
        Objects.requireNonNull(id, "Request id must not be null");
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(decisionAuditId, "Decision audit id must not be null");
        Objects.requireNonNull(accessPointId, "Access point id must not be null");
        Objects.requireNonNull(controllerDeviceId, "Controller device id must not be null");
        Objects.requireNonNull(command, "Command must not be null");
        correlationId = requireToken(correlationId, "Correlation id");
        idempotencyKey = requireToken(idempotencyKey, "Idempotency key");
        Objects.requireNonNull(requestedAt, "Requested instant must not be null");
    }

    public static AccessActuationRequest release(ActuationRequestId id,
            AccessDecisionAudit audit, AccessDeviceId controllerDeviceId,
            String correlationId, String idempotencyKey, Instant requestedAt) {
        Objects.requireNonNull(audit, "Decision audit must not be null");
        if (audit.outcome() != AccessDecisionOutcome.GRANTED) {
            throw new IllegalArgumentException("Actuation requires a granted decision");
        }
        if (audit.accessPointId() == null) {
            throw new IllegalArgumentException("Granted decision must identify an access point");
        }
        if (!audit.correlationId().equals(correlationId.trim())
                || !audit.idempotencyKey().equals(idempotencyKey.trim())) {
            throw new IllegalArgumentException("Request correlation and idempotency must match the decision audit");
        }
        if (requestedAt.isBefore(audit.evaluatedAt())) {
            throw new IllegalArgumentException("Actuation cannot be requested before the decision");
        }
        return new AccessActuationRequest(id, audit.tenantId(), audit.id(), audit.accessPointId(),
            controllerDeviceId, ActuationCommand.RELEASE_ACCESS, correlationId,
            idempotencyKey, requestedAt);
    }

    private static String requireToken(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 256) {
            throw new IllegalArgumentException(label + " must contain 1 to 256 characters");
        }
        return normalized;
    }
}
