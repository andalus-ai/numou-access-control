package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Identifier of one immutable access-decision audit record. */
public record AccessDecisionAuditId(UUID value) implements DomainId<UUID>, Serializable {
    public AccessDecisionAuditId { Objects.requireNonNull(value, "Audit id must not be null"); }
    public static AccessDecisionAuditId generate() { return new AccessDecisionAuditId(UUID.randomUUID()); }
    public static AccessDecisionAuditId of(UUID value) { return new AccessDecisionAuditId(value); }
}
