package tech.kayys.numou.accesscontrol.domain;
import java.util.*;
/** Trusted, attempt-scoped verification snapshot supplied by orchestration. */
public record VerificationContext(AccessAttemptId attemptId, List<VerificationEvidence> evidence,
                                  boolean providerAvailable, boolean verificationComplete) {
 public VerificationContext {
  Objects.requireNonNull(attemptId, "Attempt id must not be null");
  evidence = List.copyOf(Objects.requireNonNull(evidence, "Evidence must not be null"));
 }
 /** Compatibility constructor: supplied evidence represents a completed provider response. */
 public VerificationContext(AccessAttemptId id, List<VerificationEvidence> evidence, boolean available) {
  this(id, evidence, available, true);
 }
 public static VerificationContext unavailable(AccessAttemptId id) {
  return new VerificationContext(id, List.of(), false, false);
 }
 public static VerificationContext empty(AccessAttemptId id) {
  return new VerificationContext(id, List.of(), true, false);
 }
}