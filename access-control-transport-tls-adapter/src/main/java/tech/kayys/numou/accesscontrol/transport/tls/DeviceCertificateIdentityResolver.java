package tech.kayys.numou.accesscontrol.transport.tls;

import java.security.cert.X509Certificate;
import java.util.Optional;

/**
 * Resolves a validated leaf certificate to the registered device key identity.
 * Implementations should use an authoritative tenant-scoped registry; subject
 * names, SAN strings and caller-provided identifiers are not sufficient alone.
 */
@FunctionalInterface
public interface DeviceCertificateIdentityResolver {
    Optional<DeviceCertificateIdentity> resolve(X509Certificate leafCertificate);
}
