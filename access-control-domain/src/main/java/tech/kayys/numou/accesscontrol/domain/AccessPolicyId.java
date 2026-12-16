package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Stable identifier shared by all immutable revisions of one access policy. */
public record AccessPolicyId(UUID value) implements DomainId<UUID>, Serializable {
    public AccessPolicyId { Objects.requireNonNull(value, "Policy id value must not be null"); }
    public static AccessPolicyId of(UUID value) { return new AccessPolicyId(value); }
    public static AccessPolicyId of(String value) { return new AccessPolicyId(UUID.fromString(value)); }
    public static AccessPolicyId generate() { return new AccessPolicyId(UUID.randomUUID()); }
}
