package tech.kayys.numou.accesscontrol.adapter.crypto;

import static org.junit.jupiter.api.Assertions.*;
import java.security.KeyPairGenerator;import java.security.Signature;import java.security.MessageDigest;import java.time.Clock;import java.time.Instant;import java.time.ZoneOffset;import java.util.HexFormat;import java.util.Optional;import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.GatewayEnrollmentNonceVault;
import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class JcaGatewayEnrollmentProofVerifierTest {
 @Test void verifiesProofAgainstExactTenantBoundChallengeAndProposedKey() throws Exception {
  var now=Instant.parse("2026-12-27T11:00:00Z");var clock=Clock.fixed(now,ZoneOffset.UTC);var pair=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();byte[] spki=pair.getPublic().getEncoded();byte[] nonce=new byte[32];new java.security.SecureRandom().nextBytes(nonce);
  String fingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(spki));String nonceDigest="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(nonce));
  var tenant=TenantId.of(UUID.randomUUID());var challenge=GatewayEnrollmentChallenge.issue(tenant,UUID.randomUUID(),"gateway-1","key-1",1,fingerprint,"Ed25519",spki,"operator:1","vault-ref:1",nonceDigest,now.minusSeconds(5),now.plusSeconds(60));
  GatewayEnrollmentNonceVault vault=new GatewayEnrollmentNonceVault(){public String store(TenantId t,byte[] n,Instant e){throw new UnsupportedOperationException();}public Optional<byte[]> resolve(TenantId t,String ref,Instant at){assertEquals(tenant,t);return Optional.of(nonce.clone());}};
  var verifier=new JcaGatewayEnrollmentProofVerifier("Ed25519",vault,clock);var signer=Signature.getInstance("Ed25519");signer.initSign(pair.getPrivate());signer.update(CanonicalGatewayEnrollmentChallenge.encode(challenge,nonce));byte[] proof=signer.sign();
  assertTrue(verifier.verify(challenge,proof));proof[0]^=1;assertFalse(verifier.verify(challenge,proof));
 }

 @Test void rejectsNonceDigestMismatchForAnOtherwiseLiveChallenge() throws Exception {
  var now=Instant.parse("2026-12-27T11:00:00Z");var pair=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();byte[] spki=pair.getPublic().getEncoded();byte[] nonce=new byte[32];
  String fingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(spki));
  var challenge=GatewayEnrollmentChallenge.issue(TenantId.of(UUID.randomUUID()),UUID.randomUUID(),"gateway-1","key-1",1,fingerprint,"Ed25519",spki,"operator:1","vault-ref:1","sha256:"+"0".repeat(64),now.minusSeconds(5),now.plusSeconds(60));
  GatewayEnrollmentNonceVault vault=new GatewayEnrollmentNonceVault(){public String store(TenantId t,byte[] n,Instant e){throw new UnsupportedOperationException();}public Optional<byte[]> resolve(TenantId t,String ref,Instant at){return Optional.of(nonce.clone());}};
  var verifier=new JcaGatewayEnrollmentProofVerifier("Ed25519",vault,Clock.fixed(now,ZoneOffset.UTC));
  assertFalse(verifier.verify(challenge,new byte[]{1}));
 }


 @Test void rejectsRsaEnrollmentKeyBelowMinimumStrength() throws Exception {
  var now=Instant.parse("2026-12-27T11:00:00Z");var generator=KeyPairGenerator.getInstance("RSA");generator.initialize(1024);var pair=generator.generateKeyPair();byte[] spki=pair.getPublic().getEncoded();byte[] nonce=new byte[32];new java.security.SecureRandom().nextBytes(nonce);
  String fingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(spki));String nonceDigest="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(nonce));
  var challenge=GatewayEnrollmentChallenge.issue(TenantId.of(UUID.randomUUID()),UUID.randomUUID(),"gateway-rsa","key-rsa",1,fingerprint,"RSA",spki,"operator:1","vault-ref:rsa",nonceDigest,now.minusSeconds(5),now.plusSeconds(60));
  GatewayEnrollmentNonceVault vault=new GatewayEnrollmentNonceVault(){public String store(TenantId t,byte[] n,Instant e){throw new UnsupportedOperationException();}public Optional<byte[]> resolve(TenantId t,String ref,Instant at){return Optional.of(nonce.clone());}};
  var signer=Signature.getInstance("SHA256withRSA");signer.initSign(pair.getPrivate());signer.update(CanonicalGatewayEnrollmentChallenge.encode(challenge,nonce));byte[] proof=signer.sign();
  assertFalse(new JcaGatewayEnrollmentProofVerifier("SHA256withRSA",vault,Clock.fixed(now,ZoneOffset.UTC)).verify(challenge,proof));
 }

 @Test void rejectsWrongNonceDigestAndExpiredChallenge() throws Exception {
  var now=Instant.parse("2026-12-27T11:00:00Z");var pair=KeyPairGenerator.getInstance("Ed25519").generateKeyPair();byte[] spki=pair.getPublic().getEncoded();byte[] nonce=new byte[32];String fingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(spki));
  var challenge=GatewayEnrollmentChallenge.issue(TenantId.of(UUID.randomUUID()),UUID.randomUUID(),"gateway-1","key-1",1,fingerprint,"Ed25519",spki,"operator:1","vault-ref:1","sha256:"+"0".repeat(64),now.minusSeconds(120),now.minusSeconds(60));
  GatewayEnrollmentNonceVault vault=new GatewayEnrollmentNonceVault(){public String store(TenantId t,byte[] n,Instant e){throw new UnsupportedOperationException();}public Optional<byte[]> resolve(TenantId t,String ref,Instant at){return Optional.of(nonce.clone());}};
  var verifier=new JcaGatewayEnrollmentProofVerifier("Ed25519",vault,Clock.fixed(now,ZoneOffset.UTC));assertFalse(verifier.verify(challenge,new byte[]{1}));
 }
}
