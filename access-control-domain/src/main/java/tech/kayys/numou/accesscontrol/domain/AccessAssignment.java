package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * Tenant-scoped authorization relationship between a credential and its
 * canonical subject for one explicit physical scope. It is not a credential
 * and does not replace policy evaluation.
 */
public final class AccessAssignment {
    private final AccessAssignmentId id;
    private final TenantId tenantId;
    private final CredentialId credentialId;
    private final AccessSubjectRef subject;
    private final AccessScope scope;
    private final Instant validFrom;
    private final Instant expiresAt;
    private final AccessAssignmentStatus status;

    private AccessAssignment(AccessAssignmentId id, TenantId tenantId, CredentialId credentialId,
                             AccessSubjectRef subject, AccessScope scope, Instant validFrom,
                             Instant expiresAt, AccessAssignmentStatus status) {
        this.id = Objects.requireNonNull(id, "Assignment id must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant id must not be null");
        this.credentialId = Objects.requireNonNull(credentialId, "Credential id must not be null");
        this.subject = Objects.requireNonNull(subject, "Assignment subject must not be null");
        this.scope = Objects.requireNonNull(scope, "Assignment scope must not be null");
        this.validFrom = Objects.requireNonNull(validFrom, "Assignment valid-from must not be null");
        if (expiresAt != null && !expiresAt.isAfter(validFrom)) {
            throw new IllegalArgumentException("Assignment expiry must be after its valid-from instant");
        }
        this.expiresAt = expiresAt;
        this.status = Objects.requireNonNull(status, "Assignment status must not be null");
    }

    public static AccessAssignment provisioned(AccessAssignmentId id, Credential credential,
                                                AccessScope scope, Instant validFrom, Instant expiresAt) {
        Objects.requireNonNull(credential, "Credential must not be null");
        if (!credential.tenantId().equals(scopeTenantPlaceholder(credential, scope))) {
            throw new IllegalArgumentException("Credential and assignment scope tenant mismatch");
        }
        if (credential.status() == CredentialStatus.REVOKED || credential.status() == CredentialStatus.EXPIRED
                || credential.status() == CredentialStatus.REPLACED) {
            throw new IllegalArgumentException("A terminal credential cannot receive a new assignment");
        }
        if (validFrom.isBefore(credential.validFrom())
                || (credential.expiresAt() != null
                    && (expiresAt == null || expiresAt.isAfter(credential.expiresAt())))) {
            throw new IllegalArgumentException("Assignment validity must fit within credential validity");
        }
        return new AccessAssignment(id, credential.tenantId(), credential.id(), credential.subject(),
            scope, validFrom, expiresAt, AccessAssignmentStatus.PROVISIONED);
    }

    /**
     * Tenant is checked by the application boundary against the authoritative
     * facility record. This overload requires the tenant explicitly to avoid
     * treating a facility identifier as proof of tenant ownership.
     */
    public static AccessAssignment provisioned(AccessAssignmentId id, TenantId tenantId,
                                                Credential credential, AccessScope scope,
                                                Instant validFrom, Instant expiresAt) {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(credential, "Credential must not be null");
        Objects.requireNonNull(scope, "Assignment scope must not be null");
        if (!credential.tenantId().equals(tenantId)) {
            throw new IllegalArgumentException("Credential does not belong to the requested tenant");
        }
        if (credential.status() == CredentialStatus.REVOKED || credential.status() == CredentialStatus.EXPIRED
                || credential.status() == CredentialStatus.REPLACED) {
            throw new IllegalArgumentException("A terminal credential cannot receive a new assignment");
        }
        Objects.requireNonNull(validFrom, "Assignment valid-from must not be null");
        if (validFrom.isBefore(credential.validFrom())
                || (credential.expiresAt() != null
                    && (expiresAt == null || expiresAt.isAfter(credential.expiresAt())))) {
            throw new IllegalArgumentException("Assignment validity must fit within credential validity");
        }
        return new AccessAssignment(id, tenantId, credential.id(), credential.subject(),
            scope, validFrom, expiresAt, AccessAssignmentStatus.PROVISIONED);
    }

    private static TenantId scopeTenantPlaceholder(Credential credential, AccessScope scope) {
        throw new IllegalArgumentException("Use provisioned(id, tenantId, credential, scope, validFrom, expiresAt); facility tenant must be verified by the application boundary");
    }

    public static AccessAssignment provisioned(TenantId tenantId, Credential credential,
                                                AccessScope scope, Instant validFrom, Instant expiresAt) {
        return provisioned(AccessAssignmentId.generate(), tenantId, credential, scope, validFrom, expiresAt);
    }

    public AccessAssignmentId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public CredentialId credentialId() { return credentialId; }
    public AccessSubjectRef subject() { return subject; }
    public AccessScope scope() { return scope; }
    public Instant validFrom() { return validFrom; }
    public Instant expiresAt() { return expiresAt; }
    public AccessAssignmentStatus status() { return status; }

    public boolean isEffectiveAt(Instant at, Credential credential) {
        Objects.requireNonNull(at, "Evaluation instant must not be null");
        return status == AccessAssignmentStatus.ACTIVE
            && matchesCredential(credential)
            && credential.isUsableAt(at)
            && !at.isBefore(validFrom)
            && (expiresAt == null || at.isBefore(expiresAt));
    }

    public AccessAssignment activate(Credential credential, Instant at) {
        Objects.requireNonNull(at, "Activation instant must not be null");
        if (status != AccessAssignmentStatus.PROVISIONED && status != AccessAssignmentStatus.SUSPENDED) {
            throw new IllegalStateException("Only provisioned or suspended assignments can be activated");
        }
        if (!matchesCredential(credential) || !credential.isUsableAt(at)) {
            throw new IllegalStateException("The referenced credential must be active and valid at activation");
        }
        if (at.isBefore(validFrom) || (expiresAt != null && !at.isBefore(expiresAt))) {
            throw new IllegalStateException("Assignment is outside its validity interval");
        }
        return copy(AccessAssignmentStatus.ACTIVE);
    }

    public AccessAssignment suspend() {
        if (status != AccessAssignmentStatus.ACTIVE) {
            throw new IllegalStateException("Only active assignments can be suspended");
        }
        return copy(AccessAssignmentStatus.SUSPENDED);
    }

    public AccessAssignment revoke() {
        if (status == AccessAssignmentStatus.REVOKED || status == AccessAssignmentStatus.EXPIRED) {
            throw new IllegalStateException("Assignment is already terminal");
        }
        return copy(AccessAssignmentStatus.REVOKED);
    }

    public AccessAssignment expire(Instant at) {
        Objects.requireNonNull(at, "Expiry evaluation instant must not be null");
        if (expiresAt == null || at.isBefore(expiresAt)) {
            throw new IllegalStateException("Assignment has not reached its configured expiry");
        }
        if (status == AccessAssignmentStatus.REVOKED || status == AccessAssignmentStatus.EXPIRED) {
            throw new IllegalStateException("Terminal assignments cannot expire again");
        }
        return copy(AccessAssignmentStatus.EXPIRED);
    }

    private boolean matchesCredential(Credential credential) {
        return credential != null && credentialId.equals(credential.id())
            && tenantId.equals(credential.tenantId()) && subject.equals(credential.subject());
    }

    private AccessAssignment copy(AccessAssignmentStatus nextStatus) {
        return new AccessAssignment(id, tenantId, credentialId, subject, scope,
            validFrom, expiresAt, nextStatus);
    }
}
