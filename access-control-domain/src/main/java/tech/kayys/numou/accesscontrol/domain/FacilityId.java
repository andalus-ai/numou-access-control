package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Stable identifier for a managed physical facility or site. */
public record FacilityId(UUID value) implements DomainId<UUID>, Serializable {
  public FacilityId { Objects.requireNonNull(value, "FacilityId value must not be null"); }
  public static FacilityId of(UUID value) { return new FacilityId(value); }
  public static FacilityId of(String value) { return new FacilityId(UUID.fromString(value)); }
  public static FacilityId generate() { return new FacilityId(UUID.randomUUID()); }
}
