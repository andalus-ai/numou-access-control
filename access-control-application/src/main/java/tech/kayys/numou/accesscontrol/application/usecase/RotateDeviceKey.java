package tech.kayys.numou.accesscontrol.application.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentAuthorization;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentChallengeRepository;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentProofVerifier;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentTransaction;
import tech.kayys.numou.accesscontrol.application.port.DeviceTrustBindingRepository;
import tech.kayys.numou.accesscontrol.application.port.DeviceTrustLifecycleRepository;
import tech.kayys.numou.accesscontrol.application.port.AccessDeviceRepository;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/**
 * Rotates a device key only after proof of possession. Challenge consumption,
 * old-generation revocation, new-generation activation and audit append commit
 * as one tenant-scoped transaction.
 */
public final class RotateDeviceKey {
    private final DeviceEnrollmentAuthorization authorization;
    private final DeviceEnrollmentChallengeRepository challenges;
    private final DeviceEnrollmentProofVerifier proofVerifier;
    private final AccessDeviceRepository devices;
    private final DeviceTrustBindingRepository bindings;
    private final DeviceTrustLifecycleRepository lifecycle;
    private final DeviceEnrollmentTransaction transaction;
    private final Clock clock;

    public RotateDeviceKey(DeviceEnrollmentAuthorization authorization,
            DeviceEnrollmentChallengeRepository challenges, DeviceEnrollmentProofVerifier proofVerifier,
            AccessDeviceRepository devices, DeviceTrustBindingRepository bindings,
            DeviceTrustLifecycleRepository lifecycle, DeviceEnrollmentTransaction transaction, Clock clock) {
        this.authorization = Objects.requireNonNull(authorization);
        this.challenges = Objects.requireNonNull(challenges);
        this.proofVerifier = Objects.requireNonNull(proofVerifier);
        this.devices = Objects.requireNonNull(devices);
        this.bindings = Objects.requireNonNull(bindings);
        this.lifecycle = Objects.requireNonNull(lifecycle);
        this.transaction = Objects.requireNonNull(transaction);
        this.clock = Objects.requireNonNull(clock);
    }

    public DeviceTrustBinding rotate(Command command) {
        Objects.requireNonNull(command);
        DeviceEnrollmentChallenge challenge = transaction.execute(command.tenantId(),
                () -> challenges.find(command.tenantId(), command.challengeId())
                        .orElseThrow(() -> new IllegalArgumentException("Rotation challenge not found")));
        if (!challenge.tenantId().equals(command.tenantId())
                || !challenge.deviceId().equals(command.deviceId())
                || !challenge.fingerprint().equals(command.fingerprint())
                || !challenge.operatorReference().equals(command.operatorReference()))
            throw new SecurityException("Rotation challenge binding mismatch");
        authorization.authorize(command.tenantId(), command.operatorReference(), command.deviceId());
        if (!challenge.isPendingAt(clock.instant()))
            throw new IllegalStateException("Rotation challenge is expired or consumed");
        if (!proofVerifier.verify(challenge, command.signature()))
            throw new SecurityException("New device key proof of possession was not verified");
        Instant completedAt = clock.instant();
        if (!challenge.isPendingAt(completedAt))
            throw new IllegalStateException("Rotation challenge expired during proof verification");

        return transaction.execute(command.tenantId(), () -> {
            if (!challenges.consumeIfPending(command.tenantId(), command.challengeId(), completedAt))
                throw new IllegalStateException("Rotation challenge was already consumed or expired");
            AccessDevice device = devices.find(command.tenantId(), command.deviceId())
                    .orElseThrow(() -> new IllegalStateException("Registered device not found"));
            if (device.status() != AccessDeviceStatus.ACTIVE)
                throw new IllegalStateException("Only an active device can rotate its key");
            DeviceTrustBinding previous = lifecycle.findTrusted(command.tenantId(), command.deviceId())
                    .orElseThrow(() -> new IllegalStateException("No currently trusted key generation"));
            if (challenge.generation() != previous.generation() + 1)
                throw new IllegalStateException("Rotation generation must be exactly the next generation");
            if (!lifecycle.transition(command.tenantId(), command.deviceId(), previous.generation(),
                    DeviceTrustStatus.TRUSTED, DeviceTrustStatus.REVOKED, completedAt))
                throw new IllegalStateException("Current key generation changed concurrently");
            DeviceTrustBinding next = DeviceTrustBinding.pending(command.deviceId(), challenge.keyReference(),
                    challenge.fingerprint(), challenge.generation(), completedAt, null).trust();
            bindings.insert(command.tenantId(), next);
            lifecycle.append(new DeviceTrustLifecycleAudit(UUID.randomUUID(), command.tenantId(),
                    command.deviceId(), command.operatorReference(), DeviceTrustLifecycleAction.ROTATED,
                    previous.generation(), DeviceTrustStatus.TRUSTED, next.generation(),
                    DeviceTrustStatus.TRUSTED, completedAt, command.reason()));
            return next;
        });
    }

    public record Command(TenantId tenantId, String operatorReference, AccessDeviceId deviceId,
            DeviceEnrollmentChallengeId challengeId, DeviceKeyFingerprint fingerprint,
            byte[] signature, String reason) {
        public Command {
            Objects.requireNonNull(tenantId); Objects.requireNonNull(deviceId);
            Objects.requireNonNull(challengeId); Objects.requireNonNull(fingerprint);
            Objects.requireNonNull(signature); signature = signature.clone();
            if (operatorReference == null || operatorReference.isBlank())
                throw new IllegalArgumentException("Operator reference must not be blank");
            if (signature.length == 0) throw new IllegalArgumentException("Signature must not be empty");
            if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Rotation reason is required");
        }
        @Override public byte[] signature() { return signature.clone(); }
    }
}
