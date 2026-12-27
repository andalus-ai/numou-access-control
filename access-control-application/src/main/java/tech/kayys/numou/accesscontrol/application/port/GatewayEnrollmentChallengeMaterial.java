package tech.kayys.numou.accesscontrol.application.port;
import java.util.Objects;
public final class GatewayEnrollmentChallengeMaterial {
 private final byte[] nonce;private final String nonceReference,nonceDigest;
 public GatewayEnrollmentChallengeMaterial(byte[] nonce,String reference,String digest){Objects.requireNonNull(nonce);if(nonce.length<32)throw new IllegalArgumentException("Nonce must contain at least 256 bits");this.nonce=nonce.clone();this.nonceReference=Objects.requireNonNull(reference);this.nonceDigest=Objects.requireNonNull(digest);if(reference.isBlank()||!digest.matches("sha256:[0-9a-f]{64}"))throw new IllegalArgumentException("Invalid nonce metadata");}
 public byte[] nonce(){return nonce.clone();}
 public void destroy(){java.util.Arrays.fill(nonce,(byte)0);}
 public String nonceReference(){return nonceReference;}public String nonceDigest(){return nonceDigest;}
}
