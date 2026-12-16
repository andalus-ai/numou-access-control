package tech.kayys.numou.accesscontrol.domain;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Objects;
/**
 * Sanitized assertion emitted only after adapter validation of provider signature,
 * issuer trust and assertion semantics. Never bind this factory to untrusted input.
 */
public record VerificationEvidence(String assertionId, String issuer, String opaqueEvidenceRef,
 TenantId tenantId, AccessSubjectRef subject, AccessAttemptId attemptId,
 VerificationFactor factor, VerificationMethod method, VerificationResult result,
 Instant issuedAt, Instant expiresAt, EvidenceTrust trust) {
 public VerificationEvidence {
  requireText(assertionId, "Assertion id"); requireText(issuer, "Issuer"); requireText(opaqueEvidenceRef, "Opaque evidence reference");
  Objects.requireNonNull(tenantId); Objects.requireNonNull(subject); Objects.requireNonNull(attemptId);
  Objects.requireNonNull(factor); Objects.requireNonNull(method); Objects.requireNonNull(result);
  Objects.requireNonNull(issuedAt); Objects.requireNonNull(expiresAt); Objects.requireNonNull(trust);
  if (!expiresAt.isAfter(issuedAt)) throw new IllegalArgumentException("Evidence expiry must follow issue time");
 }
 /** Call only inside a trusted provider adapter after cryptographic/provider validation. */
 public static VerificationEvidence fromTrustedVerifier(String assertionId, String issuer, String opaqueEvidenceRef,
  TenantId tenantId, AccessSubjectRef subject, AccessAttemptId attemptId, VerificationFactor factor,
  VerificationMethod method, VerificationResult result, Instant issuedAt, Instant expiresAt) {
  return new VerificationEvidence(assertionId, issuer, opaqueEvidenceRef, tenantId, subject, attemptId,
   factor, method, result, issuedAt, expiresAt, EvidenceTrust.TRUSTED);
 }
 private static void requireText(String value, String label) {
  if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " must not be blank");
 }
}
