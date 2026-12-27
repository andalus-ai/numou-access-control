package tech.kayys.numou.accesscontrol.application.usecase;

import java.security.MessageDigest;import java.time.Clock;import java.time.Duration;import java.time.Instant;import java.util.HexFormat;import java.util.Objects;import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.*;import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Creates a one-time challenge bound to an exact proposed gateway public key and authorized operator. */
public final class IssueGatewayEnrollmentChallenge {
 private final GatewayEnrollmentAuthorization authorization;private final GatewayEnrollmentChallengeMaterialProvider materials;
 private final GatewayEnrollmentChallengeRepository challenges;private final DeviceEnrollmentTransaction transaction;private final Duration lifetime;private final Clock clock;
 public IssueGatewayEnrollmentChallenge(GatewayEnrollmentAuthorization authorization,GatewayEnrollmentChallengeMaterialProvider materials,GatewayEnrollmentChallengeRepository challenges,DeviceEnrollmentTransaction transaction,Duration lifetime,Clock clock){
  this.authorization=Objects.requireNonNull(authorization);this.materials=Objects.requireNonNull(materials);this.challenges=Objects.requireNonNull(challenges);this.transaction=Objects.requireNonNull(transaction);this.lifetime=Objects.requireNonNull(lifetime);this.clock=Objects.requireNonNull(clock);
  if(lifetime.isZero()||lifetime.isNegative()||lifetime.compareTo(Duration.ofMinutes(5))>0)throw new IllegalArgumentException("Gateway enrollment challenge lifetime must be positive and at most five minutes");
 }
 public Issued issue(Command c){Objects.requireNonNull(c);authorization.authorize(c.tenantId(),c.operatorReference(),c.gatewayId());
  String fingerprint;try{fingerprint="sha256:"+HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(c.subjectPublicKeyInfo()));}catch(Exception e){throw new IllegalStateException(e);}
  if(!fingerprint.equals(c.fingerprint()))throw new IllegalArgumentException("Fingerprint does not match exact SPKI bytes");
  Instant issued=clock.instant(),expires=issued.plus(lifetime);var material=materials.issue(c.tenantId(),expires);byte[] responseNonce=material.nonce();
  try {
   byte[] actual=MessageDigest.getInstance("SHA-256").digest(responseNonce);
   byte[] expected=HexFormat.of().parseHex(material.nonceDigest().substring(7));
   if(!MessageDigest.isEqual(actual,expected))throw new IllegalArgumentException("Nonce vault material digest does not match the returned nonce");
   var challenge=GatewayEnrollmentChallenge.issue(c.tenantId(),UUID.randomUUID(),c.gatewayId(),c.keyId(),c.generation(),fingerprint,c.keyAlgorithm(),c.subjectPublicKeyInfo(),c.operatorReference(),material.nonceReference(),material.nonceDigest(),issued,expires);
   transaction.execute(c.tenantId(),()->{challenges.insert(challenge);return null;});
   return new Issued(challenge.id(),responseNonce,expires);
  } catch(java.security.NoSuchAlgorithmException impossible){throw new IllegalStateException("SHA-256 is required",impossible);}
  finally { java.util.Arrays.fill(responseNonce,(byte)0); material.destroy(); }
 }
 public record Command(TenantId tenantId,String operatorReference,String gatewayId,String keyId,long generation,String fingerprint,String keyAlgorithm,byte[] subjectPublicKeyInfo){
  public Command{Objects.requireNonNull(tenantId);operatorReference=text(operatorReference);gatewayId=text(gatewayId);keyId=text(keyId);fingerprint=text(fingerprint);keyAlgorithm=text(keyAlgorithm);Objects.requireNonNull(subjectPublicKeyInfo);subjectPublicKeyInfo=subjectPublicKeyInfo.clone();if(subjectPublicKeyInfo.length<32||subjectPublicKeyInfo.length>8192)throw new IllegalArgumentException("Invalid public key encoding size");if(generation!=1)throw new IllegalArgumentException("Initial gateway enrollment must start at generation 1");}
  @Override public byte[] subjectPublicKeyInfo(){return subjectPublicKeyInfo.clone();}
  private static String text(String s){Objects.requireNonNull(s);String value=s.trim();if(value.isEmpty()||value.length()>512||value.chars().anyMatch(Character::isISOControl))throw new IllegalArgumentException("Required value must be bounded non-blank text");return value;}
 }
 public record Issued(UUID challengeId,byte[] nonce,Instant expiresAt){public Issued{nonce=nonce.clone();}@Override public byte[] nonce(){return nonce.clone();}public void destroy(){java.util.Arrays.fill(nonce,(byte)0);}}
}
