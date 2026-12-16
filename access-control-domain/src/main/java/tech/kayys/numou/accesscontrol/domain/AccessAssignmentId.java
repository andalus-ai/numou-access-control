package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Stable identifier for a subject-to-credential access grant. */
public record AccessAssignmentId(UUID value) implements DomainId<UUID>, Serializable {
    public AccessAssignmentId { Objects.requireNonNull(value, "Access assignment id must not be null"); }
    public static AccessAssignmentId generate() { return new AccessAssignmentId(UUID.randomUUID()); }
    public static AccessAssignmentId of(UUID value) { return new AccessAssignmentId(value); }
    public static AccessAssignmentId of(String value) { return new AccessAssignmentId(UUID.fromString(value)); }
}
