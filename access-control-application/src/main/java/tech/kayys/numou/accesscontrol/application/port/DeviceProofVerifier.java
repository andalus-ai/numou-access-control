package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.accesscontrol.domain.DeviceTrustRecord;

import java.time.Instant;

/**
 * Adapter boundary for cryptographic device-proof verification.
 * Implementations resolve keyReference from protected key custody and verify
 * signatures over the canonical, versioned event bytes. Never return key bytes.
 */
@FunctionalInterface
public interface DeviceProofVerifier {
    VerificationResult verify(DeviceTrustRecord trustedDevice, byte[] canonicalPayload,
                               byte[] signature, Instant receivedAt);

    record VerificationResult(boolean valid, String algorithm, String keyVersionRef,
                              Instant verifiedAt, String failureCode) {
        public VerificationResult {
            if (valid && (algorithm == null || algorithm.isBlank()
                    || keyVersionRef == null || keyVersionRef.isBlank()
                    || verifiedAt == null || failureCode != null)) {
                throw new IllegalArgumentException("Successful verification requires provenance and no failure code");
            }
            if (!valid && (failureCode == null || failureCode.isBlank())) {
                throw new IllegalArgumentException("Failed verification requires a failure code");
            }
        }
    }
}
