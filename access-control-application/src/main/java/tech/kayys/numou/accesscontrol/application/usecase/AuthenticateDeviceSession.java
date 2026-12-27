package tech.kayys.numou.accesscontrol.application.usecase;

import java.time.Clock;
import java.time.Instant;
import java.util.Objects;
import tech.kayys.numou.accesscontrol.application.port.AuthenticatedDevicePeer;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustState;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustStateRepository;
import tech.kayys.numou.accesscontrol.application.port.DeviceTransportAuthenticator;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;
import tech.kayys.numou.accesscontrol.application.port.VerifiedDeviceSession;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceStatus;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Resolves a verified transport peer against current tenant-scoped device and key trust state. */
public final class AuthenticateDeviceSession {
    private final DeviceTransportAuthenticator authenticator;
    private final DeviceSessionTrustStateRepository trustStates;
    private final Clock clock;

    public AuthenticateDeviceSession(DeviceTransportAuthenticator authenticator,
            DeviceSessionTrustStateRepository trustStates, Clock clock) {
        this.authenticator=Objects.requireNonNull(authenticator);
        this.trustStates=Objects.requireNonNull(trustStates);
        this.clock=Objects.requireNonNull(clock);
    }

    public VerifiedDeviceSession authenticate(TenantId expectedTenant, TransportConnectionContext connection) {
        Objects.requireNonNull(expectedTenant); Objects.requireNonNull(connection);
        Instant now=clock.instant();
        if (authenticator instanceof tech.kayys.numou.accesscontrol.application.port.EventBoundDeviceTransportAuthenticator
                && !connection.hasEventBinding()) {
            throw new SecurityException("This transport requires a proof bound to the exact inbound event");
        }
        AuthenticatedDevicePeer peer=authenticator.authenticate(connection)
                .orElseThrow(()->new SecurityException("Device transport authentication failed"));
        if(!expectedTenant.equals(peer.tenantId()))
            throw new SecurityException("Authenticated device belongs to a different tenant");
        if(peer.authenticatedAt().isAfter(now)||!peer.expiresAt().isAfter(now))
            throw new SecurityException("Authenticated device session is not currently valid");
        if(!connection.channelBindingReference().equals(peer.channelBindingReference()))
            throw new SecurityException("Authenticated peer is not bound to the current transport connection");

        DeviceSessionTrustState state=trustStates.find(peer.tenantId(),peer.deviceId(),peer.keyGeneration())
                .orElseThrow(()->new SecurityException("Device registration or key generation is not trusted"));
        if(state.device().status()!=AccessDeviceStatus.ACTIVE)
            throw new SecurityException("Device registration is not active");
        DeviceTrustBinding binding=state.binding();
        if(!binding.deviceId().equals(peer.deviceId())
                ||binding.generation()!=peer.keyGeneration()
                ||!binding.keyReference().equals(peer.keyReference())
                ||!binding.fingerprint().equals(peer.fingerprint())
                ||!binding.isTrustedAt(now))
            throw new SecurityException("Transport identity does not match the active trusted key binding");

        return new VerifiedDeviceSession(peer.tenantId(),peer.deviceId(),peer.keyGeneration(),
                peer.fingerprint(),peer.sessionReference(),peer.channelBindingReference(),
                peer.authenticatedAt(),peer.expiresAt());
    }
}
