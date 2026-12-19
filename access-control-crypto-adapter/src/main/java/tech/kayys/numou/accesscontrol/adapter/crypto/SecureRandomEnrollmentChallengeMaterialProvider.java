package tech.kayys.numou.accesscontrol.adapter.crypto;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.HexFormat;
import java.util.Objects;
import tech.kayys.numou.accesscontrol.application.port.EnrollmentChallengeMaterial;
import tech.kayys.numou.accesscontrol.application.port.EnrollmentChallengeMaterialProvider;
import tech.kayys.numou.accesscontrol.application.port.EnrollmentNonceVault;
/** Issues 256-bit CSPRNG nonces; raw material is held only by the protected vault and returned once. */
public final class SecureRandomEnrollmentChallengeMaterialProvider implements EnrollmentChallengeMaterialProvider {
    private final SecureRandom random; private final EnrollmentNonceVault vault; private final Clock clock; private final Duration lifetime;
    public SecureRandomEnrollmentChallengeMaterialProvider(SecureRandom random, EnrollmentNonceVault vault, Clock clock, Duration lifetime) {
        this.random=Objects.requireNonNull(random); this.vault=Objects.requireNonNull(vault); this.clock=Objects.requireNonNull(clock); this.lifetime=Objects.requireNonNull(lifetime);
        if(lifetime.isZero()||lifetime.isNegative()) throw new IllegalArgumentException("Nonce lifetime must be positive");
    }
    @Override public EnrollmentChallengeMaterial issue() {
        byte[] nonce=new byte[32]; random.nextBytes(nonce); Instant expires=clock.instant().plus(lifetime);
        try {
            byte[] vaultCopy=nonce.clone();
            String ref;
            try { ref=vault.store(vaultCopy,expires); }
            finally { Arrays.fill(vaultCopy,(byte)0); }
            String digest="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(nonce));
            return new EnrollmentChallengeMaterial(nonce,ref,digest);
        } catch(NoSuchAlgorithmException impossible) { throw new IllegalStateException("SHA-256 is required",impossible); }
        finally { Arrays.fill(nonce,(byte)0); }
    }
}
