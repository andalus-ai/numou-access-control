package tech.kayys.numou.accesscontrol.application.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentTransaction;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustState;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustStateRepository;
import tech.kayys.numou.accesscontrol.application.port.VerifiedDeviceSession;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceStatus;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;

/**
 * Executes one authenticated device event only while the exact device/key
 * generation remains trusted. The authoritative rows are locked until the
 * event effect commits, serializing it with key/device suspension or revocation.
 */
public final class ExecuteAuthenticatedDeviceEvent {
    private final DeviceSessionTrustStateRepository trustStates;
    private final DeviceEnrollmentTransaction transaction;
    private final Clock clock;

    public ExecuteAuthenticatedDeviceEvent(DeviceSessionTrustStateRepository trustStates,
            DeviceEnrollmentTransaction transaction, Clock clock) {
        this.trustStates = Objects.requireNonNull(trustStates);
        this.transaction = Objects.requireNonNull(transaction);
        this.clock = Objects.requireNonNull(clock);
    }

    /**
     * Must wrap the complete inbound event domain effect, not merely a preflight
     * check. The callback must use the caller-owned transaction and must not
     * commit, roll back, or acquire another connection.
     */
    public <T> T execute(VerifiedDeviceSession session, String currentChannelBindingReference,
            Supplier<T> eventEffect) {
        Objects.requireNonNull(session);
        Objects.requireNonNull(eventEffect);
        Instant checkedAt = clock.instant();
        if (!session.isBoundTo(currentChannelBindingReference, checkedAt))
            throw new SecurityException("Device session is expired or not bound to the live connection");

        return transaction.execute(session.tenantId(), () -> {
            DeviceSessionTrustState state = trustStates.findForEvent(
                    session.tenantId(), session.deviceId(), session.keyGeneration())
                    .orElseThrow(() -> new SecurityException("Device registration or key generation no longer exists"));
            if (state.device().status() != AccessDeviceStatus.ACTIVE)
                throw new SecurityException("Device registration is not active");
            DeviceTrustBinding binding = state.binding();
            Instant now = clock.instant();
            if (!session.isBoundTo(currentChannelBindingReference, now)
                    || !binding.deviceId().equals(session.deviceId())
                    || binding.generation() != session.keyGeneration()
                    || !binding.fingerprint().equals(session.fingerprint())
                    || !binding.isTrustedAt(now))
                throw new SecurityException("Authenticated device session has been suspended, revoked or expired");
            return eventEffect.get();
        });
    }
}
