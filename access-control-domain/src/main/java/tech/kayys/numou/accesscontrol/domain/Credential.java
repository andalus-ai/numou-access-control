package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.time.Instant;
import java.util.Objects;

/**
 * Tenant-owned registration of a credential. Verification material is externalized;
 * this object contains only an opaque provider reference and canonical subject reference.
 */
public final class Credential {
    private final CredentialId id;
    private final TenantId tenantId;
    private final AccessSubjectRef subject;
    private final CredentialType type;
    private final CredentialMaterialRef materialRef;
    private final Instant validFrom;
    private final Instant expiresAt;
    private final CredentialStatus status;
    private final CredentialId replacementId;

    private Credential(CredentialId id, TenantId tenantId, AccessSubjectRef subject,
                       CredentialType type, CredentialMaterialRef materialRef,
                       Instant validFrom, Instant expiresAt, CredentialStatus status,
                       CredentialId replacementId) {
        this.id = Objects.requireNonNull(id, "Credential id must not be null");
        this.tenantId = Objects.requireNonNull(tenantId, "Tenant id must not be null");
        this.subject = Objects.requireNonNull(subject, "Credential subject must not be null");
        this.type = Objects.requireNonNull(type, "Credential type must not be null");
        this.materialRef = Objects.requireNonNull(materialRef, "Credential material reference must not be null");
        this.validFrom = Objects.requireNonNull(validFrom, "Credential valid-from must not be null");
        if (expiresAt != null && !expiresAt.isAfter(validFrom)) {
            throw new IllegalArgumentException("Credential expiry must be after its valid-from instant");
        }
        this.expiresAt = expiresAt;
        this.status = Objects.requireNonNull(status, "Credential status must not be null");
        this.replacementId = replacementId;
        if ((status == CredentialStatus.REPLACED) != (replacementId != null)) {
            throw new IllegalArgumentException("Only replaced credentials must reference their replacement");
        }
        if (id.equals(replacementId)) {
            throw new IllegalArgumentException("A credential cannot replace itself");
        }
    }

    public static Credential provisioned(CredentialId id, TenantId tenantId, AccessSubjectRef subject,
                                          CredentialType type, CredentialMaterialRef materialRef,
                                          Instant validFrom, Instant expiresAt) {
        return new Credential(id, tenantId, subject, type, materialRef, validFrom, expiresAt,
            CredentialStatus.PROVISIONED, null);
    }

    public static Credential provisioned(TenantId tenantId, AccessSubjectRef subject,
                                          CredentialType type, CredentialMaterialRef materialRef,
                                          Instant validFrom, Instant expiresAt) {
        return provisioned(CredentialId.generate(), tenantId, subject, type, materialRef, validFrom, expiresAt);
    }

    public CredentialId id() { return id; }
    public TenantId tenantId() { return tenantId; }
    public AccessSubjectRef subject() { return subject; }
    public CredentialType type() { return type; }
    public CredentialMaterialRef materialRef() { return materialRef; }
    public Instant validFrom() { return validFrom; }
    public Instant expiresAt() { return expiresAt; }
    public CredentialStatus status() { return status; }
    public CredentialId replacementId() { return replacementId; }

    /** A pure temporal check; callers supply the authoritative evaluation instant. */
    public boolean isUsableAt(Instant instant) {
        Objects.requireNonNull(instant, "Evaluation instant must not be null");
        return status == CredentialStatus.ACTIVE
            && !instant.isBefore(validFrom)
            && (expiresAt == null || instant.isBefore(expiresAt));
    }

    public Credential activate(Instant at) {
        Objects.requireNonNull(at, "Activation instant must not be null");
        if (status != CredentialStatus.PROVISIONED && status != CredentialStatus.SUSPENDED) {
            throw new IllegalStateException("Only provisioned or suspended credentials can be activated");
        }
        if (at.isBefore(validFrom)) throw new IllegalStateException("Credential is not yet valid");
        if (expiresAt != null && !at.isBefore(expiresAt)) {
            throw new IllegalStateException("Expired credentials cannot be activated");
        }
        return copy(CredentialStatus.ACTIVE, null);
    }

    public Credential suspend() {
        if (status != CredentialStatus.ACTIVE) {
            throw new IllegalStateException("Only active credentials can be suspended");
        }
        return copy(CredentialStatus.SUSPENDED, null);
    }

    public Credential revoke() {
        if (status == CredentialStatus.REVOKED || status == CredentialStatus.EXPIRED
                || status == CredentialStatus.REPLACED) {
            throw new IllegalStateException("Credential is already terminal");
        }
        return copy(CredentialStatus.REVOKED, null);
    }

    public Credential expire(Instant at) {
        Objects.requireNonNull(at, "Expiry evaluation instant must not be null");
        if (expiresAt == null || at.isBefore(expiresAt)) {
            throw new IllegalStateException("Credential has not reached its configured expiry");
        }
        if (status == CredentialStatus.REVOKED || status == CredentialStatus.EXPIRED
                || status == CredentialStatus.REPLACED) {
            throw new IllegalStateException("Terminal credentials cannot expire again");
        }
        return copy(CredentialStatus.EXPIRED, null);
    }

    public Credential replaceWith(CredentialId newCredentialId) {
        Objects.requireNonNull(newCredentialId, "Replacement credential id must not be null");
        if (status == CredentialStatus.REVOKED || status == CredentialStatus.EXPIRED
                || status == CredentialStatus.REPLACED) {
            throw new IllegalStateException("Terminal credentials cannot be replaced");
        }
        if (id.equals(newCredentialId)) throw new IllegalArgumentException("A credential cannot replace itself");
        return copy(CredentialStatus.REPLACED, newCredentialId);
    }

    private Credential copy(CredentialStatus nextStatus, CredentialId nextReplacementId) {
        return new Credential(id, tenantId, subject, type, materialRef, validFrom, expiresAt,
            nextStatus, nextReplacementId);
    }
}
