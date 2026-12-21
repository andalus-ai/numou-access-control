package tech.kayys.numou.accesscontrol.application.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentAuthorization;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentTransaction;
import tech.kayys.numou.accesscontrol.application.port.DeviceTrustLifecycleRepository;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Audited, compare-and-set suspension, resumption or revocation of one key generation. */
public final class ChangeDeviceKeyTrustStatus {
    public enum Operation { SUSPEND, RESUME, REVOKE }

    private final DeviceEnrollmentAuthorization authorization;
    private final DeviceTrustLifecycleRepository lifecycle;
    private final DeviceEnrollmentTransaction transaction;
    private final Clock clock;

    public ChangeDeviceKeyTrustStatus(DeviceEnrollmentAuthorization authorization,
            DeviceTrustLifecycleRepository lifecycle, DeviceEnrollmentTransaction transaction, Clock clock) {
        this.authorization = Objects.requireNonNull(authorization);
        this.lifecycle = Objects.requireNonNull(lifecycle);
        this.transaction = Objects.requireNonNull(transaction);
        this.clock = Objects.requireNonNull(clock);
    }

    public DeviceTrustBinding change(Command command) {
        Objects.requireNonNull(command);
        authorization.authorize(command.tenantId(), command.operatorReference(), command.deviceId());
        Instant at = clock.instant();
        return transaction.execute(command.tenantId(), () -> {
            DeviceTrustBinding current = lifecycle.find(command.tenantId(), command.deviceId(), command.generation())
                    .orElseThrow(() -> new IllegalArgumentException("Device key generation not found"));
            DeviceTrustBinding changed = switch (command.operation()) {
                case SUSPEND -> current.suspend();
                case RESUME -> current.resume();
                case REVOKE -> current.revoke();
            };
            if (!lifecycle.transition(command.tenantId(), command.deviceId(), command.generation(),
                    current.status(), changed.status(), at))
                throw new IllegalStateException("Device key state changed concurrently");
            DeviceTrustLifecycleAction action = switch (command.operation()) {
                case SUSPEND -> DeviceTrustLifecycleAction.SUSPENDED;
                case RESUME -> DeviceTrustLifecycleAction.RESUMED;
                case REVOKE -> DeviceTrustLifecycleAction.REVOKED;
            };
            lifecycle.append(new DeviceTrustLifecycleAudit(UUID.randomUUID(), command.tenantId(),
                    command.deviceId(), command.operatorReference(), action, current.generation(),
                    current.status(), changed.generation(), changed.status(), at, command.reason()));
            return changed;
        });
    }

    public record Command(TenantId tenantId, String operatorReference, AccessDeviceId deviceId,
            long generation, Operation operation, String reason) {
        public Command {
            Objects.requireNonNull(tenantId); Objects.requireNonNull(deviceId); Objects.requireNonNull(operation);
            if (generation < 1) throw new IllegalArgumentException("Generation must be positive");
            if (operatorReference == null || operatorReference.isBlank())
                throw new IllegalArgumentException("Operator reference must not be blank");
            if (reason == null || reason.isBlank()) throw new IllegalArgumentException("Lifecycle reason is required");
        }
    }
}
