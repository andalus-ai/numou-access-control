package tech.kayys.numou.accesscontrol.application.port;
import java.time.Instant;
import java.util.Optional;
/** Protected storage for short-lived enrollment nonces; references must be tenant-bound and expire. */
public interface EnrollmentNonceVault {
    String store(byte[] nonce, Instant expiresAt);
    Optional<byte[]> resolve(String nonceReference, Instant now);
}
