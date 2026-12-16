package tech.kayys.numou.accesscontrol.domain;
import java.util.*;
/** Trusted, attempt-scoped verification snapshot supplied by orchestration. */
public record VerificationContext(AccessAttemptId attemptId, List<VerificationEvidence> evidence, boolean providerAvailable) {
 public VerificationContext {
  Objects.requireNonNull(attemptId, "Attempt id must not be null");
  evidence = List.copyOf(Objects.requireNonNull(evidence, "Evidence must not be null"));
 }
 public static VerificationContext unavailable(AccessAttemptId id) { return new VerificationContext(id, List.of(), false); }
 public static VerificationContext empty(AccessAttemptId id) { return new VerificationContext(id, List.of(), true); }
}
