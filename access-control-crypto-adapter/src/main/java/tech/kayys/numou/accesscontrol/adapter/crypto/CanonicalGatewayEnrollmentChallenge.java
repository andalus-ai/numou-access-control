package tech.kayys.numou.accesscontrol.adapter.crypto;

import java.io.ByteArrayOutputStream;import java.io.DataOutputStream;import java.nio.charset.StandardCharsets;import java.security.MessageDigest;import java.util.HexFormat;import java.util.Objects;
import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;
/** Versioned, domain-separated, length-prefixed gateway proof-of-possession encoding. */
public final class CanonicalGatewayEnrollmentChallenge {
 private static final byte[] DOMAIN="NUMOU-ACCESS-CONTROL-GATEWAY-ENROLLMENT-POP".getBytes(StandardCharsets.US_ASCII);
 private CanonicalGatewayEnrollmentChallenge(){}
 public static byte[] encode(GatewayEnrollmentChallenge c,byte[] nonce){Objects.requireNonNull(c);Objects.requireNonNull(nonce);if(nonce.length<32)throw new IllegalArgumentException("Nonce must contain at least 256 bits");
  try{var bytes=new ByteArrayOutputStream();var out=new DataOutputStream(bytes);write(out,DOMAIN);out.writeInt(1);text(out,c.tenantId().toString());text(out,c.id().toString());text(out,c.gatewayId());text(out,c.keyId());out.writeLong(c.generation());text(out,c.fingerprint());text(out,c.keyAlgorithm());write(out,MessageDigest.getInstance("SHA-256").digest(c.subjectPublicKeyInfo()));text(out,c.operatorReference());instant(out,c.issuedAt());instant(out,c.expiresAt());write(out,nonce);out.flush();return bytes.toByteArray();}
  catch(Exception e){throw new IllegalStateException("Unable to canonicalize gateway enrollment challenge",e);}}
 private static void instant(DataOutputStream out,java.time.Instant i)throws java.io.IOException{out.writeLong(i.getEpochSecond());out.writeInt(i.getNano());}
 private static void text(DataOutputStream out,String s)throws java.io.IOException{write(out,s.getBytes(StandardCharsets.UTF_8));}
 private static void write(DataOutputStream out,byte[] b)throws java.io.IOException{out.writeInt(b.length);out.write(b);}
}
