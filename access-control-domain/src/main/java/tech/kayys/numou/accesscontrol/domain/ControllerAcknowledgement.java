package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/**
 * Immutable normalized acknowledgement emitted by a trusted controller adapter.
 * occurredAt is controller event time; receivedAt is platform receipt time.
 * They may differ and are not required to be ordered relative to the request.
 */
public record ControllerAcknowledgement(
    String providerEventRef,
    TenantId tenantId,
    ActuationRequestId requestId,
    AccessDeviceId controllerDeviceId,
    ControllerAcknowledgementOutcome outcome,
    String correlationId,
    Instant occurredAt,
    Instant receivedAt
) {
    public ControllerAcknowledgement {
        providerEventRef = requireToken(providerEventRef, "Provider event reference");
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(requestId, "Request id must not be null");
        Objects.requireNonNull(controllerDeviceId, "Controller device id must not be null");
        Objects.requireNonNull(outcome, "Acknowledgement outcome must not be null");
        correlationId = requireToken(correlationId, "Correlation id");
        Objects.requireNonNull(occurredAt, "Controller event instant must not be null");
        Objects.requireNonNull(receivedAt, "Platform receipt instant must not be null");
        if (receivedAt.isBefore(occurredAt)) {
            throw new IllegalArgumentException("Receipt instant cannot precede controller event instant");
        }
    }

    public void validateAgainst(AccessActuationRequest request) {
        Objects.requireNonNull(request, "Actuation request must not be null");
        if (!tenantId.equals(request.tenantId())
                || !requestId.equals(request.id())
                || !controllerDeviceId.equals(request.controllerDeviceId())
                || !correlationId.equals(request.correlationId())) {
            throw new IllegalArgumentException("Acknowledgement does not match the actuation request scope");
        }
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
