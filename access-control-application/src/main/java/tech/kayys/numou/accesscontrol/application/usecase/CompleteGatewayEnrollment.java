package tech.kayys.numou.accesscontrol.application.usecase;

import java.time.Clock;import java.time.Instant;import java.util.Objects;import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.*;import tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge;import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Verifies gateway key possession, then consumes challenge and establishes gateway trust atomically. */
public final class CompleteGatewayEnrollment {
 private final GatewayEnrollmentAuthorization authorization;private final GatewayEnrollmentChallengeRepository challenges;private final GatewayEnrollmentProofVerifier proofs;
 private final GatewayKeyRegistry keys;private final DeviceEnrollmentTransaction transaction;private final Clock clock;
 public CompleteGatewayEnrollment(GatewayEnrollmentAuthorization authorization,GatewayEnrollmentChallengeRepository challenges,GatewayEnrollmentProofVerifier proofs,GatewayKeyRegistry keys,DeviceEnrollmentTransaction transaction,Clock clock){this.authorization=Objects.requireNonNull(authorization);this.challenges=Objects.requireNonNull(challenges);this.proofs=Objects.requireNonNull(proofs);this.keys=Objects.requireNonNull(keys);this.transaction=Objects.requireNonNull(transaction);this.clock=Objects.requireNonNull(clock);}
 public void complete(Command c){Objects.requireNonNull(c);GatewayEnrollmentChallenge challenge=transaction.execute(c.tenantId(),()->challenges.find(c.tenantId(),c.challengeId()).orElseThrow(()->new IllegalArgumentException("Gateway enrollment challenge not found")));
  if(!challenge.tenantId().equals(c.tenantId())||!challenge.gatewayId().equals(c.gatewayId())||!challenge.keyId().equals(c.keyId())||!challenge.operatorReference().equals(c.operatorReference()))throw new SecurityException("Gateway enrollment challenge binding mismatch");
  authorization.authorize(c.tenantId(),c.operatorReference(),c.gatewayId());if(!challenge.pendingAt(clock.instant()))throw new IllegalStateException("Gateway enrollment challenge is expired or consumed");
  if(!proofs.verify(challenge,c.signature()))throw new SecurityException("Gateway proof of possession was not verified");Instant completedAt=clock.instant();if(!challenge.pendingAt(completedAt))throw new IllegalStateException("Gateway enrollment challenge expired during proof verification");
  transaction.execute(c.tenantId(),()->{if(!challenges.consumeIfPending(c.tenantId(),c.challengeId(),completedAt))throw new IllegalStateException("Gateway enrollment challenge was already consumed or expired");
   keys.register(c.tenantId(),challenge.gatewayId(),challenge.keyId(),challenge.generation(),challenge.fingerprint(),challenge.keyAlgorithm(),challenge.subjectPublicKeyInfo(),completedAt,null,c.operatorReference(),"Verified gateway enrollment proof of possession");return null;});
 }
 public record Command(TenantId tenantId,String operatorReference,String gatewayId,String keyId,UUID challengeId,byte[] signature){public Command{Objects.requireNonNull(tenantId);Objects.requireNonNull(challengeId);Objects.requireNonNull(signature);signature=signature.clone();if(operatorReference==null||operatorReference.isBlank()||gatewayId==null||gatewayId.isBlank()||keyId==null||keyId.isBlank()||(signature.length==0||signature.length>8192))throw new IllegalArgumentException("Invalid gateway enrollment completion request");}@Override public byte[] signature(){return signature.clone();}}
}
