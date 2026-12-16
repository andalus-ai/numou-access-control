package tech.kayys.numou.accesscontrol.domain;
import java.util.*;
/** OR-of-AND factor requirement: any complete alternative satisfies the policy. */
public final class FactorRequirement {
 private final Set<Set<VerificationFactor>> alternatives;
 private FactorRequirement(Set<Set<VerificationFactor>> alternatives) {
  Objects.requireNonNull(alternatives, "Alternatives must not be null");
  Set<Set<VerificationFactor>> copy = new HashSet<>();
  for (Set<VerificationFactor> clause : alternatives) {
   Set<VerificationFactor> c = Set.copyOf(Objects.requireNonNull(clause, "Clause must not be null"));
   if (c.isEmpty()) throw new IllegalArgumentException("A factor alternative must not be empty");
   copy.add(c);
  }
  if (copy.isEmpty()) throw new IllegalArgumentException("At least one factor alternative is required");
  this.alternatives = Set.copyOf(copy);
 }
 @SafeVarargs public static FactorRequirement anyOf(Set<VerificationFactor>... alternatives) {
  Objects.requireNonNull(alternatives, "Alternatives must not be null");
  return new FactorRequirement(Set.of(alternatives));
 }
 public Set<Set<VerificationFactor>> alternatives() { return alternatives; }
 public boolean isSatisfiedBy(Set<VerificationFactor> verified) {
  Objects.requireNonNull(verified, "Verified factors must not be null");
  return alternatives.stream().anyMatch(verified::containsAll);
 }
}
