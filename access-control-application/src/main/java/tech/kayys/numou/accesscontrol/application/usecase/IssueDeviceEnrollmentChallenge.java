package tech.kayys.numou.accesscontrol.application.usecase;
import tech.kayys.numou.accesscontrol.application.port.*;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
/** Issues a short-lived challenge after a host-authorized operator requests device enrollment. */
public final class IssueDeviceEnrollmentChallenge {
    private final DeviceEnrollmentAuthorization authorization;
    private final EnrollmentChallengeMaterialProvider materialProvider;
    private final DeviceEnrollmentChallengeRepository challenges;
    private final Duration maximumLifetime;
    public IssueDeviceEnrollmentChallenge(DeviceEnrollmentAuthorization authorization,
            EnrollmentChallengeMaterialProvider materialProvider, DeviceEnrollmentChallengeRepository challenges,
            Duration maximumLifetime) {
        this.authorization = Objects.requireNonNull(authorization);
        this.materialProvider = Objects.requireNonNull(materialProvider);
        this.challenges = Objects.requireNonNull(challenges);
        this.maximumLifetime = Objects.requireNonNull(maximumLifetime);
        if (maximumLifetime.isZero() || maximumLifetime.isNegative())
            throw new IllegalArgumentException("Maximum challenge lifetime must be positive");
    }
    public IssuedChallenge issue(Command command) {
        Objects.requireNonNull(command, "Command must not be null");
        if (!command.expiresAt().isAfter(command.issuedAt())
                || Duration.between(command.issuedAt(), command.expiresAt()).compareTo(maximumLifetime) > 0)
            throw new IllegalArgumentException("Challenge lifetime is outside the configured bound");
        authorization.authorize(command.tenantId(), command.operatorReference(), command.deviceId());
        EnrollmentChallengeMaterial material = materialProvider.issue();
        DeviceEnrollmentChallenge challenge = DeviceEnrollmentChallenge.issue(command.tenantId(),
            DeviceEnrollmentChallengeId.generate(), command.deviceId(), command.keyReference(),
            command.fingerprint(), command.generation(), command.operatorReference(), material.nonceReference(),
            material.nonceDigest(), command.issuedAt(), command.expiresAt());
        challenges.insert(challenge);
        return new IssuedChallenge(challenge.id(), material.nonce(), challenge.expiresAt());
    }
    public record Command(TenantId tenantId, String operatorReference, AccessDeviceId deviceId,
            DeviceKeyReference keyReference, DeviceKeyFingerprint fingerprint, long generation,
            Instant issuedAt, Instant expiresAt) {
        public Command {
            Objects.requireNonNull(tenantId); Objects.requireNonNull(deviceId); Objects.requireNonNull(keyReference);
            Objects.requireNonNull(fingerprint); Objects.requireNonNull(issuedAt); Objects.requireNonNull(expiresAt);
            if (operatorReference == null || operatorReference.isBlank())
                throw new IllegalArgumentException("Operator reference must not be blank");
        }
    }
    public record IssuedChallenge(DeviceEnrollmentChallengeId challengeId, byte[] nonce, Instant expiresAt) {
        public IssuedChallenge {
            Objects.requireNonNull(challengeId); nonce = nonce.clone(); Objects.requireNonNull(expiresAt);
        }
        @Override public byte[] nonce() { return nonce.clone(); }
    }
}