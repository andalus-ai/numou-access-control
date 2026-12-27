package tech.kayys.numou.accesscontrol.adapter.crypto;

import java.security.KeyFactory;import java.security.MessageDigest;import java.security.Signature;import java.security.spec.X509EncodedKeySpec;
import java.security.interfaces.RSAKey;
import java.security.interfaces.ECPublicKey;import java.time.Clock;import java.util.Arrays;import java.util.HexFormat;import java.util.Objects;
import tech.kayys.numou.accesscontrol.application.port.*;import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;
/** Verifies proof against the exact proposed SPKI bound into the challenge, not a caller-supplied key. */
public final class JcaGatewayEnrollmentProofVerifier implements GatewayEnrollmentProofVerifier {
 private final String signatureAlgorithm;private final GatewayEnrollmentNonceVault nonces;private final Clock clock;
 public JcaGatewayEnrollmentProofVerifier(String signatureAlgorithm,GatewayEnrollmentNonceVault nonces,Clock clock){this.signatureAlgorithm=allow(signatureAlgorithm);this.nonces=Objects.requireNonNull(nonces);this.clock=Objects.requireNonNull(clock);}
 @Override public boolean verify(GatewayEnrollmentChallenge challenge,byte[] signatureBytes){Objects.requireNonNull(challenge);Objects.requireNonNull(signatureBytes);if(signatureBytes.length==0||signatureBytes.length>8192||!challenge.pendingAt(clock.instant()))return false;
  var value=nonces.resolve(challenge.tenantId(),challenge.nonceReference(),clock.instant());if(value.isEmpty())return false;byte[] nonce=value.get();
  try{byte[] expected=HexFormat.of().parseHex(challenge.nonceDigest().substring(7));byte[] actual=MessageDigest.getInstance("SHA-256").digest(nonce);if(!MessageDigest.isEqual(expected,actual))return false;
   String keyFingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(challenge.subjectPublicKeyInfo()));if(!MessageDigest.isEqual(keyFingerprint.getBytes(java.nio.charset.StandardCharsets.US_ASCII),challenge.fingerprint().getBytes(java.nio.charset.StandardCharsets.US_ASCII)))return false;
   var key=KeyFactory.getInstance(challenge.keyAlgorithm()).generatePublic(new X509EncodedKeySpec(challenge.subjectPublicKeyInfo()));
   if ("RSA".equals(challenge.keyAlgorithm())
           && (!(key instanceof RSAKey rsa) || rsa.getModulus().bitLength() < 2048)) return false;
   if ("EC".equals(challenge.keyAlgorithm())
           && (!(key instanceof ECPublicKey ec) || ec.getParams().getCurve().getField().getFieldSize() < 256)) return false;
   if ("Ed25519".equals(challenge.keyAlgorithm())
           && !("EdDSA".equalsIgnoreCase(key.getAlgorithm()) || "Ed25519".equalsIgnoreCase(key.getAlgorithm()))) return false;
   Signature verifier=Signature.getInstance(signatureAlgorithm);verifier.initVerify(key);verifier.update(CanonicalGatewayEnrollmentChallenge.encode(challenge,nonce));return verifier.verify(signatureBytes);
  }catch(Exception invalid){return false;}finally{Arrays.fill(nonce,(byte)0);}}
 private static String allow(String v){Objects.requireNonNull(v);String s=v.trim();if(!java.util.Set.of("Ed25519","SHA256withECDSA","SHA384withECDSA","SHA256withRSA","SHA384withRSA").contains(s))throw new IllegalArgumentException("Unsupported gateway enrollment signature algorithm");return s;}
}
