package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Immutable, append-only provenance for a device-key trust transition. */
public record DeviceTrustLifecycleAudit(
        UUID id,
        TenantId tenantId,
        AccessDeviceId deviceId,
        String actorReference,
        DeviceTrustLifecycleAction action,
        Long previousGeneration,
        DeviceTrustStatus previousStatus,
        long resultingGeneration,
        DeviceTrustStatus resultingStatus,
        Instant occurredAt,
        String reason) {
    public DeviceTrustLifecycleAudit {
        Objects.requireNonNull(id);
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(deviceId);
        actorReference = token(actorReference, "Actor reference");
        Objects.requireNonNull(action);
        if (previousGeneration != null && previousGeneration < 1)
            throw new IllegalArgumentException("Previous generation must be positive");
        if (previousGeneration == null && previousStatus != null)
            throw new IllegalArgumentException("Previous status requires a previous generation");
        if (previousGeneration != null && previousStatus == null)
            throw new IllegalArgumentException("Previous generation requires a previous status");
        if (resultingGeneration < 1) throw new IllegalArgumentException("Resulting generation must be positive");
        Objects.requireNonNull(resultingStatus);
        Objects.requireNonNull(occurredAt);
        reason = token(reason, "Reason");
        switch (action) {
            case ROTATED -> {
                if (previousGeneration == null
                        || (previousStatus != DeviceTrustStatus.TRUSTED && previousStatus != DeviceTrustStatus.SUSPENDED)
                        || resultingGeneration != previousGeneration + 1
                        || resultingStatus != DeviceTrustStatus.TRUSTED)
                    throw new IllegalArgumentException("Rotation audit must replace the prior trusted/suspended generation with its next trusted generation");
            }
            case SUSPENDED -> {
                if (previousGeneration == null || previousStatus != DeviceTrustStatus.TRUSTED
                        || resultingGeneration != previousGeneration || resultingStatus != DeviceTrustStatus.SUSPENDED)
                    throw new IllegalArgumentException("Suspension audit must record TRUSTED to SUSPENDED for the same generation");
            }
            case RESUMED -> {
                if (previousGeneration == null || previousStatus != DeviceTrustStatus.SUSPENDED
                        || resultingGeneration != previousGeneration || resultingStatus != DeviceTrustStatus.TRUSTED)
                    throw new IllegalArgumentException("Resumption audit must record SUSPENDED to TRUSTED for the same generation");
            }
            case REVOKED -> {
                if (previousGeneration == null
                        || (previousStatus != DeviceTrustStatus.TRUSTED
                            && previousStatus != DeviceTrustStatus.SUSPENDED
                            && previousStatus != DeviceTrustStatus.PENDING_VERIFICATION)
                        || resultingGeneration != previousGeneration || resultingStatus != DeviceTrustStatus.REVOKED)
                    throw new IllegalArgumentException("Revocation audit must record an existing generation becoming REVOKED");
            }
        }
    }
    private static String token(String value, String label) {
        Objects.requireNonNull(value, label + " must not be null");
        String normalized = value.trim();
        if (normalized.isEmpty() || normalized.length() > 512
                || normalized.chars().anyMatch(Character::isISOControl))
            throw new IllegalArgumentException(label + " must be bounded non-blank text");
        return normalized;
    }
}
