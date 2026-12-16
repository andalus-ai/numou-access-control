package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Stable identifier for a room, zone, floor or other logical space. */
public record SpaceId(UUID value) implements DomainId<UUID>, Serializable {
  public SpaceId { Objects.requireNonNull(value, "SpaceId value must not be null"); }
  public static SpaceId of(UUID value) { return new SpaceId(value); }
  public static SpaceId of(String value) { return new SpaceId(UUID.fromString(value)); }
  public static SpaceId generate() { return new SpaceId(UUID.randomUUID()); }
}
