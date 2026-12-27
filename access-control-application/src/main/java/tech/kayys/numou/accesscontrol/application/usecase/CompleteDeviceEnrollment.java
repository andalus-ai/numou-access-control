package tech.kayys.numou.accesscontrol.application.usecase;
import tech.kayys.numou.accesscontrol.application.port.*;import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Clock;import java.time.Instant;import java.util.Objects;
/** Verifies proof of possession and atomically consumes the challenge while recording trust. */
public final class CompleteDeviceEnrollment {
    private final DeviceEnrollmentAuthorization authorization;private final DeviceEnrollmentChallengeRepository challenges;
    private final DeviceEnrollmentProofVerifier proofVerifier;private final DeviceTrustBindingRepository bindings;
    private final DeviceEnrollmentTransaction transaction;private final Clock clock;
    public CompleteDeviceEnrollment(DeviceEnrollmentAuthorization authorization,DeviceEnrollmentChallengeRepository challenges,
            DeviceEnrollmentProofVerifier proofVerifier,DeviceTrustBindingRepository bindings,
            DeviceEnrollmentTransaction transaction,Clock clock){
        this.authorization=Objects.requireNonNull(authorization);this.challenges=Objects.requireNonNull(challenges);
        this.proofVerifier=Objects.requireNonNull(proofVerifier);this.bindings=Objects.requireNonNull(bindings);
        this.transaction=Objects.requireNonNull(transaction);this.clock=Objects.requireNonNull(clock);
    }
    public DeviceTrustBinding complete(Command command){
        Objects.requireNonNull(command);
        DeviceEnrollmentChallenge challenge=transaction.execute(command.tenantId(),
            ()->challenges.find(command.tenantId(),command.challengeId())
                .orElseThrow(()->new IllegalArgumentException("Enrollment challenge not found")));
        if(!challenge.tenantId().equals(command.tenantId())||!challenge.deviceId().equals(command.deviceId())
                ||!challenge.fingerprint().equals(command.fingerprint())||!challenge.operatorReference().equals(command.operatorReference()))
            throw new SecurityException("Enrollment challenge binding mismatch");
        authorization.authorize(command.tenantId(),command.operatorReference(),command.deviceId());
        if(!challenge.isPendingAt(clock.instant()))
            throw new IllegalStateException("Enrollment challenge is expired, consumed or not yet valid");
        if(!proofVerifier.verify(challenge,command.signature()))
            throw new SecurityException("Device proof of possession was not verified");
        Instant completedAt=clock.instant();
        if(!challenge.isPendingAt(completedAt))
            throw new IllegalStateException("Enrollment challenge expired during proof verification");
        return transaction.execute(command.tenantId(),()->{
            if(!challenges.consumeIfPending(command.tenantId(),command.challengeId(),completedAt))
                throw new IllegalStateException("Enrollment challenge was already consumed or expired");
            DeviceTrustBinding trusted=DeviceTrustBinding.pending(challenge.deviceId(),challenge.keyReference(),
                challenge.fingerprint(),challenge.generation(),completedAt,null).trust();
            bindings.insert(command.tenantId(),trusted);return trusted;
        });
    }
    public record Command(TenantId tenantId,String operatorReference,AccessDeviceId deviceId,
            DeviceEnrollmentChallengeId challengeId,DeviceKeyFingerprint fingerprint,byte[] signature){
        public Command{
            Objects.requireNonNull(tenantId);Objects.requireNonNull(deviceId);Objects.requireNonNull(challengeId);
            Objects.requireNonNull(fingerprint);Objects.requireNonNull(signature);signature=signature.clone();
            if(operatorReference==null||operatorReference.isBlank())throw new IllegalArgumentException("Operator reference must not be blank");
            if(signature.length==0)throw new IllegalArgumentException("Signature must not be empty");
        }
        @Override public byte[] signature(){return signature.clone();}
    }
}