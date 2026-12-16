package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Unique correlation identity for one physical access attempt. */
public record AccessAttemptId(UUID value) implements DomainId<UUID>, Serializable {
 public AccessAttemptId { Objects.requireNonNull(value, "Attempt id must not be null"); }
 public static AccessAttemptId generate() { return new AccessAttemptId(UUID.randomUUID()); }
 public static AccessAttemptId of(UUID value) { return new AccessAttemptId(value); }
}
