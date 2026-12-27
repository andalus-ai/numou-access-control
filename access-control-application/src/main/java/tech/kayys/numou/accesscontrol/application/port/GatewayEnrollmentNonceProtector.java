package tech.kayys.numou.accesscontrol.application.port;

import java.util.Objects;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Host KMS/HSM boundary for authenticated encryption of short-lived gateway enrollment nonces. */
public interface GatewayEnrollmentNonceProtector {
    /** Must use authenticated encryption, bind tenantId and nonceReference as associated data, and not retain plaintext. */
    EncryptedNonce encrypt(TenantId tenantId, String nonceReference, byte[] plaintextNonce);

    /** Must authenticate associated data and reject ciphertext/key substitution; returns a caller-owned plaintext copy. */
    byte[] decrypt(TenantId tenantId, String nonceReference, String keyReference, byte[] ciphertext);

    final class EncryptedNonce {
        private final String keyReference;
        private final byte[] ciphertext;
        public EncryptedNonce(String keyReference, byte[] ciphertext) {
            this.keyReference = Objects.requireNonNull(keyReference);
            Objects.requireNonNull(ciphertext);
            if (keyReference.isBlank() || keyReference.length() > 512 || ciphertext.length < 32 || ciphertext.length > 8192)
                throw new IllegalArgumentException("Invalid encrypted nonce envelope");
            this.ciphertext = ciphertext.clone();
        }
        public String keyReference() { return keyReference; }
        public byte[] ciphertext() { return ciphertext.clone(); }
        public void destroy() { java.util.Arrays.fill(ciphertext, (byte) 0); }
    }
}
