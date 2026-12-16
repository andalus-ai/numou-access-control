package tech.kayys.numou.accesscontrol.domain;

import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;

/** Stable identifier for one requested physical release command. */
public record ActuationRequestId(UUID value) implements DomainId<UUID>, Serializable {
    public ActuationRequestId { Objects.requireNonNull(value, "Actuation request id must not be null"); }
    public static ActuationRequestId generate() { return new ActuationRequestId(UUID.randomUUID()); }
    public static ActuationRequestId of(UUID value) { return new ActuationRequestId(value); }
    public static ActuationRequestId of(String value) { return new ActuationRequestId(UUID.fromString(value)); }
}
