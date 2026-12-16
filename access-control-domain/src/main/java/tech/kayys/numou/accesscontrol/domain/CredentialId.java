package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Opaque identifier for a physical or mobile access credential. */
public record CredentialId(UUID value) implements DomainId<UUID>, Serializable {
  public CredentialId { Objects.requireNonNull(value, "CredentialId value must not be null"); }
  public static CredentialId of(UUID value) { return new CredentialId(value); }
  public static CredentialId of(String value) { return new CredentialId(UUID.fromString(value)); }
  public static CredentialId generate() { return new CredentialId(UUID.randomUUID()); }
}
