package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.Objects;
import java.util.Set;

/**
 * One immutable, explicitly versioned policy for one access point.
 * Policy composition/precedence is deliberately an application concern until
 * a deterministic multi-policy model is approved.
 */
public final class AccessPolicy {
    private final AccessPolicyId id;
    private final TenantId tenantId;
    private final AccessPointId accessPointId;
    private final int version;
    private final AccessPolicyStatus status;
    private final Instant validFrom;
    private final Instant expiresAt;
    private final Set<CredentialType> allowedCredentialTypes;
    private final Set<AccessDirection> allowedDirections;
    private final Set<AccessSubjectRef> allowedSubjects;
    private final AccessSchedule schedule;
    private final FactorRequirement factorRequirement;

    private AccessPolicy(AccessPolicyId id, TenantId tenantId, AccessPointId accessPointId,
                         int version, AccessPolicyStatus status, Instant validFrom,
                         Instant expiresAt, Set<CredentialType> allowedCredentialTypes,
                         Set<AccessDirection> allowedDirections, Set<AccessSubjectRef> allowedSubjects,
                         AccessSchedule schedule, FactorRequirement factorRequirement) {
        this.id = Objects.requireNonNull(id, "Policy id must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant id must not be null");
        this.accessPointId = Objects.requireNonNull(accessPointId, "Access point id must not be null");
        if (version < 1) throw new IllegalArgumentException("Policy version must be positive");
        this.version = version;
        this.status = Objects.requireNonNull(status, "Policy status must not be null");
        this.validFrom = Objects.requireNonNull(validFrom, "Policy valid-from must not be null");
        if (expiresAt != null && !expiresAt.isAfter(validFrom)) {
            throw new IllegalArgumentException("Policy expiry must be after valid-from");
        }
        this.expiresAt = expiresAt;
        this.allowedCredentialTypes = immutableNonEmpty(allowedCredentialTypes, "credential types");
        this.allowedDirections = immutableNonEmpty(allowedDirections, "directions");
        this.allowedSubjects = Set.copyOf(Objects.requireNonNull(allowedSubjects, "Allowed subjects must not be null"));
        this.schedule = schedule;
        this.factorRequirement = factorRequirement;
    }

    public static AccessPolicy active(AccessPolicyId id, TenantId tenantId, AccessPointId accessPointId,
                                      int version, Instant validFrom, Instant expiresAt,
                                      Set<CredentialType> allowedCredentialTypes,
                                      Set<AccessDirection> allowedDirections,
                                      Set<AccessSubjectRef> allowedSubjects) {
        return new AccessPolicy(id, tenantId, accessPointId, version, AccessPolicyStatus.ACTIVE,
            validFrom, expiresAt, allowedCredentialTypes, allowedDirections, allowedSubjects, null, null);
    }

    public static AccessPolicy active(TenantId tenantId, AccessPointId accessPointId, int version,
                                      Instant validFrom, Instant expiresAt,
                                      Set<CredentialType> allowedCredentialTypes,
                                      Set<AccessDirection> allowedDirections,
                                      Set<AccessSubjectRef> allowedSubjects) {
        return active(AccessPolicyId.generate(), tenantId, accessPointId, version, validFrom,
            expiresAt, allowedCredentialTypes, allowedDirections, allowedSubjects);
    }

    public static AccessPolicy activeScheduled(AccessPolicyId id, TenantId tenantId, AccessPointId accessPointId,
                                               int version, Instant validFrom, Instant expiresAt,
                                               Set<CredentialType> allowedCredentialTypes,
                                               Set<AccessDirection> allowedDirections,
                                               Set<AccessSubjectRef> allowedSubjects,
                                               AccessSchedule schedule) {
        return new AccessPolicy(id, tenantId, accessPointId, version, AccessPolicyStatus.ACTIVE,
            validFrom, expiresAt, allowedCredentialTypes, allowedDirections, allowedSubjects,
            Objects.requireNonNull(schedule, "Schedule must not be null"), null);
    }

    public static AccessPolicy activeScheduled(TenantId tenantId, AccessPointId accessPointId, int version,
                                               Instant validFrom, Instant expiresAt,
                                               Set<CredentialType> allowedCredentialTypes,
                                               Set<AccessDirection> allowedDirections,
                                               Set<AccessSubjectRef> allowedSubjects,
                                               AccessSchedule schedule) {
        return activeScheduled(AccessPolicyId.generate(), tenantId, accessPointId, version, validFrom,
            expiresAt, allowedCredentialTypes, allowedDirections, allowedSubjects, schedule);
    }

    public AccessPolicy disabled() {
        return new AccessPolicy(id, tenantId, accessPointId, version, AccessPolicyStatus.DISABLED,
            validFrom, expiresAt, allowedCredentialTypes, allowedDirections, allowedSubjects, schedule, factorRequirement);
    }

    public AccessPolicyId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public AccessPointId accessPointId() { return accessPointId; }
    public int version() { return version; }
    public AccessPolicyStatus status() { return status; }
    public Instant validFrom() { return validFrom; }
    public Instant expiresAt() { return expiresAt; }
    public Set<CredentialType> allowedCredentialTypes() { return allowedCredentialTypes; }
    public Set<AccessDirection> allowedDirections() { return allowedDirections; }
    /** Empty means any subject; non-empty is an explicit allowlist. */
    public Set<AccessSubjectRef> allowedSubjects() { return allowedSubjects; }
    public AccessSchedule schedule() { return schedule; }
    /** Null means this policy version imposes no additional MFA requirement. */
    public FactorRequirement factorRequirement() { return factorRequirement; }

    public static AccessPolicy activeWithRequirements(AccessPolicyId id, TenantId tenantId, AccessPointId accessPointId,
        int version, Instant validFrom, Instant expiresAt, Set<CredentialType> credentialTypes,
        Set<AccessDirection> directions, Set<AccessSubjectRef> subjects, FactorRequirement requirement) {
        return new AccessPolicy(id, tenantId, accessPointId, version, AccessPolicyStatus.ACTIVE,
            validFrom, expiresAt, credentialTypes, directions, subjects, null,
            Objects.requireNonNull(requirement, "Factor requirement must not be null"));
    }
    public static AccessPolicy activeWithRequirements(TenantId tenantId, AccessPointId accessPointId,
        int version, Instant validFrom, Instant expiresAt, Set<CredentialType> credentialTypes,
        Set<AccessDirection> directions, Set<AccessSubjectRef> subjects, FactorRequirement requirement) {
        return activeWithRequirements(AccessPolicyId.generate(), tenantId, accessPointId, version,
            validFrom, expiresAt, credentialTypes, directions, subjects, requirement);
    }

    public static AccessPolicy activeScheduledWithRequirements(TenantId tenantId, AccessPointId accessPointId,
        int version, Instant validFrom, Instant expiresAt, Set<CredentialType> credentialTypes,
        Set<AccessDirection> directions, Set<AccessSubjectRef> subjects, AccessSchedule schedule,
        FactorRequirement requirement) {
        return activeScheduledWithRequirements(AccessPolicyId.generate(), tenantId, accessPointId, version,
            validFrom, expiresAt, credentialTypes, directions, subjects, schedule, requirement);
    }

    public static AccessPolicy activeScheduledWithRequirements(AccessPolicyId id, TenantId tenantId, AccessPointId accessPointId,
        int version, Instant validFrom, Instant expiresAt, Set<CredentialType> credentialTypes,
        Set<AccessDirection> directions, Set<AccessSubjectRef> subjects, AccessSchedule schedule,
        FactorRequirement requirement) {
        return new AccessPolicy(id, tenantId, accessPointId, version, AccessPolicyStatus.ACTIVE,
            validFrom, expiresAt, credentialTypes, directions, subjects,
            Objects.requireNonNull(schedule, "Schedule must not be null"),
            Objects.requireNonNull(requirement, "Factor requirement must not be null"));
    }

    private static <T> Set<T> immutableNonEmpty(Set<T> values, String label) {
        Set<T> copy = Set.copyOf(Objects.requireNonNull(values, label + " must not be null"));
        if (copy.isEmpty()) throw new IllegalArgumentException("At least one allowed " + label + " is required");
        return copy;
    }
}
