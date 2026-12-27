package tech.kayys.numou.accesscontrol.transport.tls;

import java.time.Clock;
import java.util.Objects;
import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.AuthenticatedDevicePeer;
import tech.kayys.numou.accesscontrol.application.port.DeviceTransportAuthenticator;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;

/** Adapts live TLS peer evidence into the existing application authentication port. */
public final class X509DeviceTransportAuthenticator implements DeviceTransportAuthenticator {
    private final LiveTlsConnectionEvidenceResolver connections;
    private final X509DeviceCertificateValidator certificateValidator;
    private final DeviceCertificateIdentityResolver identities;
    private final Clock clock;

    public X509DeviceTransportAuthenticator(LiveTlsConnectionEvidenceResolver connections,
            X509DeviceCertificateValidator certificateValidator,
            DeviceCertificateIdentityResolver identities, Clock clock) {
        this.connections = Objects.requireNonNull(connections);
        this.certificateValidator = Objects.requireNonNull(certificateValidator);
        this.identities = Objects.requireNonNull(identities);
        this.clock = Objects.requireNonNull(clock);
    }

    @Override
    public Optional<AuthenticatedDevicePeer> authenticate(TransportConnectionContext connection) {
        Objects.requireNonNull(connection);
        TlsConnectionEvidence evidence = connections.resolve(connection).orElse(null);
        if (evidence == null || !evidence.connectionReference().equals(connection.connectionReference())
                || !evidence.channelBindingReference().equals(connection.channelBindingReference())
                || !evidence.expiresAt().isAfter(clock.instant())
                || evidence.authenticatedAt().isAfter(clock.instant())) {
            return Optional.empty();
        }
        certificateValidator.validate(evidence.peerCertificateChain());
        var identity = identities.resolve(evidence.peerCertificateChain().get(0)).orElse(null);
        if (identity == null) return Optional.empty();
        return Optional.of(new AuthenticatedDevicePeer(identity.tenantId(), identity.deviceId(),
                identity.keyReference(), identity.fingerprint(), identity.keyGeneration(),
                evidence.sessionReference(), evidence.channelBindingReference(),
                evidence.authenticatedAt(), evidence.expiresAt()));
    }
}
