package tech.kayys.numou.accesscontrol.application.usecase;

import tech.kayys.numou.accesscontrol.application.port.*;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;

/** Issues a short-lived challenge after a host-authorized operator requests device enrollment. */
public final class IssueDeviceEnrollmentChallenge {
    private final DeviceEnrollmentAuthorization authorization;
    private final EnrollmentChallengeMaterialProvider materialProvider;
    private final DeviceEnrollmentChallengeRepository challenges;
    private final DeviceEnrollmentTransaction transaction;
    private final Duration challengeLifetime;
    private final Clock clock;

    public IssueDeviceEnrollmentChallenge(DeviceEnrollmentAuthorization authorization,
            EnrollmentChallengeMaterialProvider materialProvider, DeviceEnrollmentChallengeRepository challenges,
            DeviceEnrollmentTransaction transaction, Duration challengeLifetime, Clock clock) {
        this.authorization = Objects.requireNonNull(authorization);
        this.materialProvider = Objects.requireNonNull(materialProvider);
        this.challenges = Objects.requireNonNull(challenges);
        this.transaction = Objects.requireNonNull(transaction);
        this.challengeLifetime = Objects.requireNonNull(challengeLifetime);
        this.clock = Objects.requireNonNull(clock);
        if (challengeLifetime.isZero() || challengeLifetime.isNegative())
            throw new IllegalArgumentException("Challenge lifetime must be positive");
    }

    public IssuedChallenge issue(Command command) {
        Objects.requireNonNull(command);
        authorization.authorize(command.tenantId(), command.operatorReference(), command.deviceId());
        Instant issuedAt = clock.instant();
        Instant expiresAt = issuedAt.plus(challengeLifetime);
        EnrollmentChallengeMaterial material = materialProvider.issue();
        DeviceEnrollmentChallenge challenge = DeviceEnrollmentChallenge.issue(command.tenantId(),
            DeviceEnrollmentChallengeId.generate(), command.deviceId(), command.keyReference(),
            command.fingerprint(), command.generation(), command.operatorReference(),
            material.nonceReference(), material.nonceDigest(), issuedAt, expiresAt);
        transaction.execute(command.tenantId(), () -> {
            challenges.insert(challenge);
            return null;
        });
        return new IssuedChallenge(challenge.id(), material.nonce(), challenge.expiresAt());
    }

    public record Command(TenantId tenantId, String operatorReference, AccessDeviceId deviceId,
            DeviceKeyReference keyReference, DeviceKeyFingerprint fingerprint, long generation) {
        public Command {
            Objects.requireNonNull(tenantId); Objects.requireNonNull(deviceId);
            Objects.requireNonNull(keyReference); Objects.requireNonNull(fingerprint);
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