package tech.kayys.numou.accesscontrol.application.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import java.util.function.Supplier;
import tech.kayys.numou.accesscontrol.application.port.*;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceStatus;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;

/** Locks every principal in the authenticated transport chain until the event effect commits. */
public final class ExecuteAuthenticatedDeviceEvent {
    private final DeviceSessionTrustStateRepository trustStates;
    private final GatewaySessionTrustStateRepository gatewayTrustStates;
    private final DeviceEnrollmentTransaction transaction;
    private final Clock clock;

    public ExecuteAuthenticatedDeviceEvent(DeviceSessionTrustStateRepository trustStates,
            DeviceEnrollmentTransaction transaction, Clock clock) {
        this(trustStates, null, transaction, clock);
    }
    public ExecuteAuthenticatedDeviceEvent(DeviceSessionTrustStateRepository trustStates,
            GatewaySessionTrustStateRepository gatewayTrustStates,
            DeviceEnrollmentTransaction transaction, Clock clock) {
        this.trustStates=Objects.requireNonNull(trustStates);
        this.gatewayTrustStates=gatewayTrustStates;
        this.transaction=Objects.requireNonNull(transaction);
        this.clock=Objects.requireNonNull(clock);
    }

    /** Callback must use the caller-owned transaction and must not commit or acquire another connection. */
    public <T> T execute(VerifiedDeviceSession session, String currentChannelBindingReference, Supplier<T> eventEffect) {
        Objects.requireNonNull(session); Objects.requireNonNull(eventEffect);
        if(!session.isBoundTo(currentChannelBindingReference,clock.instant()))
            throw new SecurityException("Device session is expired or not bound to the live connection");
        return transaction.execute(session.tenantId(),()->{
            DeviceSessionTrustState state=trustStates.findForEvent(session.tenantId(),session.deviceId(),session.keyGeneration())
                    .orElseThrow(()->new SecurityException("Device registration or key generation no longer exists"));
            if(state.device().status()!=AccessDeviceStatus.ACTIVE)
                throw new SecurityException("Device registration is not active");
            DeviceTrustBinding binding=state.binding();
            Instant now=clock.instant();
            if(!session.isBoundTo(currentChannelBindingReference,now)||!binding.deviceId().equals(session.deviceId())
                    ||binding.generation()!=session.keyGeneration()||!binding.fingerprint().equals(session.fingerprint())
                    ||!binding.isTrustedAt(now))
                throw new SecurityException("Authenticated device session has been suspended, revoked or expired");
            GatewayKeySessionIdentity gateway=session.gatewayKeyIdentity();
            if(gateway!=null){
                if(gatewayTrustStates==null) throw new SecurityException("Gateway trust gate is not configured");
                GatewayKeyTrustState gatewayState=gatewayTrustStates.findForEvent(session.tenantId(),
                        gateway.gatewayId(),gateway.keyId(),gateway.generation())
                        .orElseThrow(()->new SecurityException("Gateway signing key is no longer registered"));
                if(!gatewayState.tenantId().equals(session.tenantId())||!gatewayState.gatewayId().equals(gateway.gatewayId())
                        ||!gatewayState.keyId().equals(gateway.keyId())||gatewayState.generation()!=gateway.generation()
                        ||!gatewayState.trustedAt(now))
                    throw new SecurityException("Gateway signing key has been suspended, revoked or expired");
            }
            return eventEffect.get();
        });
    }
}
