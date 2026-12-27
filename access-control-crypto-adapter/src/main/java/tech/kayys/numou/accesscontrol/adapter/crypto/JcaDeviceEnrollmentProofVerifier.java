package tech.kayys.numou.accesscontrol.adapter.crypto;
import java.security.MessageDigest;
import java.security.PublicKey;
import java.security.Signature;
import java.time.Clock;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentProofVerifier;
import tech.kayys.numou.accesscontrol.application.port.EnrollmentNonceVault;
import tech.kayys.numou.accesscontrol.application.port.EnrollmentPublicKeyResolver;
import tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallenge;
/** JCA proof verifier. Algorithm selection is trusted deployment configuration, never request data. */
public final class JcaDeviceEnrollmentProofVerifier implements DeviceEnrollmentProofVerifier {
    private final String algorithm; private final EnrollmentPublicKeyResolver keys; private final EnrollmentNonceVault nonces; private final Clock clock;
    public JcaDeviceEnrollmentProofVerifier(String algorithm, EnrollmentPublicKeyResolver keys, EnrollmentNonceVault nonces, Clock clock) {
        this.algorithm=requireAlgorithm(algorithm); this.keys=Objects.requireNonNull(keys); this.nonces=Objects.requireNonNull(nonces); this.clock=Objects.requireNonNull(clock);
    }
    @Override public boolean verify(DeviceEnrollmentChallenge challenge, byte[] signatureBytes) {
        Objects.requireNonNull(challenge); Objects.requireNonNull(signatureBytes);
        if(!challenge.isPendingAt(clock.instant())||signatureBytes.length==0) return false;
        Optional<byte[]> value=nonces.resolve(challenge.nonceReference(),clock.instant());
        if(value.isEmpty()) return false;
        byte[] nonce=value.get();
        try {
            byte[] expected=java.util.HexFormat.of().parseHex(challenge.nonceDigest().substring("sha256:".length()));
            byte[] actual=MessageDigest.getInstance("SHA-256").digest(nonce);
            if(!challenge.nonceDigest().matches("sha256:[0-9a-f]{64}")||!MessageDigest.isEqual(expected,actual)) return false;
            Optional<PublicKey> key=keys.resolve(challenge); if(key.isEmpty()) return false;
            Signature verifier=Signature.getInstance(algorithm); verifier.initVerify(key.get());
            verifier.update(CanonicalEnrollmentChallenge.encode(challenge,nonce)); return verifier.verify(signatureBytes);
        } catch(Exception invalidProofOrProviderFailure) { return false; }
        finally { Arrays.fill(nonce,(byte)0); }
    }
    private static String requireAlgorithm(String v) {
        Objects.requireNonNull(v); String s=v.trim();
        if(s.isEmpty()||s.length()>64||!s.matches("[A-Za-z0-9-]+")) throw new IllegalArgumentException("Invalid JCA signature algorithm");
        return s;
    }
}
