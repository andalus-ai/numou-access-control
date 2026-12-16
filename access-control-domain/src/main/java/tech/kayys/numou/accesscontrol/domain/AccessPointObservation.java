package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;

/**
 * Immutable sensor-reported state snapshot. It is telemetry, not an authorization
 * decision, controller acknowledgement, or proof that a person passed.
 */
public record AccessPointObservation(
    String providerEventRef,
    TenantId tenantId,
    AccessPointId accessPointId,
    AccessDeviceId sourceDeviceId,
    LockActuatorState lockState,
    DoorContactState doorState,
    Instant observedAt,
    Instant receivedAt
) {
    public AccessPointObservation {
        providerEventRef = requireToken(providerEventRef, "Provider event reference");
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(accessPointId, "Access point id must not be null");
        Objects.requireNonNull(sourceDeviceId, "Source device id must not be null");
        Objects.requireNonNull(lockState, "Lock state must not be null");
        Objects.requireNonNull(doorState, "Door state must not be null");
        Objects.requireNonNull(observedAt, "Observation instant must not be null");
        Objects.requireNonNull(receivedAt, "Receipt instant must not be null");
        if (receivedAt.isBefore(observedAt)) {
            throw new IllegalArgumentException("Receipt instant cannot precede observation instant");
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
