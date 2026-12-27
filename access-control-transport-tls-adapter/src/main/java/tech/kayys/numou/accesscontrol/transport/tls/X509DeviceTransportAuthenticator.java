package tech.kayys.numou.accesscontrol.transport.tls;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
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
        var now = clock.instant();
        TlsConnectionEvidence evidence = connections.resolve(connection).orElse(null);
        if (evidence == null
                || !evidence.connectionReference().equals(connection.connectionReference())
                || !evidence.certificateChainReference().equals(connection.peerCertificateChainReference())
                || !evidence.channelBindingReference().equals(connection.channelBindingReference())
                || !evidence.expiresAt().isAfter(now)
                || evidence.authenticatedAt().isAfter(now)) {
            return Optional.empty();
        }
        certificateValidator.validate(evidence.peerCertificateChain());
        var leaf = evidence.peerCertificateChain().get(0);
        var identity = identities.resolve(leaf).orElse(null);
        if (identity == null || !identity.fingerprint().value().equals(publicKeyFingerprint(leaf))) {
            return Optional.empty();
        }
        return Optional.of(new AuthenticatedDevicePeer(identity.tenantId(), identity.deviceId(),
                identity.keyReference(), identity.fingerprint(), identity.keyGeneration(),
                evidence.sessionReference(), evidence.channelBindingReference(),
                evidence.authenticatedAt(), evidence.expiresAt()));
    }

    private static String publicKeyFingerprint(java.security.cert.X509Certificate certificate) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(certificate.getPublicKey().getEncoded());
            return "sha256:" + HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("JVM does not provide SHA-256", impossible);
        }
    }
}
