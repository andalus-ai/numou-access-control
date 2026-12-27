package tech.kayys.numou.accesscontrol.transport.tls;

import java.security.cert.X509Certificate;

/** Host-provided CRL/OCSP or equivalent revocation authority. */
@FunctionalInterface
public interface CertificateRevocationChecker {
    CertificateRevocationStatus statusOf(X509Certificate certificate);
}
