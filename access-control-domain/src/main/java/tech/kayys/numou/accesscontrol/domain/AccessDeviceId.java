package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Stable identifier for a registered physical access-control device. */
public record AccessDeviceId(UUID value) implements DomainId<UUID>, Serializable {
    public AccessDeviceId { Objects.requireNonNull(value, "AccessDeviceId value must not be null"); }
    public static AccessDeviceId of(UUID value) { return new AccessDeviceId(value); }
    public static AccessDeviceId of(String value) { return new AccessDeviceId(UUID.fromString(value)); }
    public static AccessDeviceId generate() { return new AccessDeviceId(UUID.randomUUID()); }
}
