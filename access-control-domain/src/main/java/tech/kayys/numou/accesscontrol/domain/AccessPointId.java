package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Stable identifier for a controlled physical boundary such as a door or gate. */
public record AccessPointId(UUID value) implements DomainId<UUID>, Serializable {
  public AccessPointId { Objects.requireNonNull(value, "AccessPointId value must not be null"); }
  public static AccessPointId of(UUID value) { return new AccessPointId(value); }
  public static AccessPointId of(String value) { return new AccessPointId(UUID.fromString(value)); }
  public static AccessPointId generate() { return new AccessPointId(UUID.randomUUID()); }
}
