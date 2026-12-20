package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.identifier.DomainId;
import java.io.Serializable;
import java.util.Objects;
import java.util.UUID;
/** Stable identity of one single-use verification challenge. */
public record VerificationChallengeId(UUID value) implements DomainId<UUID>, Serializable {
 public VerificationChallengeId { Objects.requireNonNull(value, "Challenge id must not be null"); }
 public static VerificationChallengeId generate() { return new VerificationChallengeId(UUID.randomUUID()); }
 public static VerificationChallengeId of(UUID value) { return new VerificationChallengeId(value); }
}
