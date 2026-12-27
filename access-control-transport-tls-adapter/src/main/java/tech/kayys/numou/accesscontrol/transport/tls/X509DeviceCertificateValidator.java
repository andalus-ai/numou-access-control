package tech.kayys.numou.accesscontrol.transport.tls;

import java.security.cert.CertPath;
import java.security.cert.CertificateFactory;
import java.security.cert.PKIXParameters;
import java.security.cert.TrustAnchor;
import java.security.cert.X509Certificate;
import java.time.Clock;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Strict X.509 client-certificate validation. Trust anchors and revocation
 * lookup are supplied by the deployment; unknown revocation state fails closed.
 */
public final class X509DeviceCertificateValidator {
    private static final String CLIENT_AUTH_EKU = "1.3.6.1.5.5.7.3.2";
    private final Set<TrustAnchor> trustAnchors;
    private final CertificateRevocationChecker revocationChecker;
    private final Clock clock;

    public X509DeviceCertificateValidator(Set<TrustAnchor> trustAnchors,
            CertificateRevocationChecker revocationChecker, Clock clock) {
        this.trustAnchors = Set.copyOf(Objects.requireNonNull(trustAnchors));
        if (this.trustAnchors.isEmpty()) throw new IllegalArgumentException("At least one TLS trust anchor is required");
        this.revocationChecker = Objects.requireNonNull(revocationChecker);
        this.clock = Objects.requireNonNull(clock);
    }

    public void validate(List<X509Certificate> peerChain) {
        Objects.requireNonNull(peerChain);
        if (peerChain.isEmpty() || peerChain.size() > 8) {
            throw new SecurityException("Invalid device certificate chain length");
        }
        try {
            var now = java.util.Date.from(clock.instant());
            for (X509Certificate certificate : peerChain) {
                certificate.checkValidity(now);
                List<String> eku = certificate.getExtendedKeyUsage();
                if (eku == null || !(eku.contains(CLIENT_AUTH_EKU) || eku.contains("2.5.29.37.0"))) {
                    throw new SecurityException("Device certificate is not valid for TLS client authentication");
                }
                boolean[] usage = certificate.getKeyUsage();
                if (usage == null || usage.length == 0 || !usage[0]) {
                    throw new SecurityException("Device certificate lacks digitalSignature key usage");
                }
                CertificateRevocationStatus status = revocationChecker.statusOf(certificate);
                if (status != CertificateRevocationStatus.GOOD) {
                    throw new SecurityException("Device certificate revocation status is not GOOD");
                }
            }

            List<X509Certificate> pathCertificates = peerChain;
            X509Certificate last = peerChain.get(peerChain.size() - 1);
            if (trustAnchors.stream().anyMatch(anchor -> anchor.getTrustedCert() != null
                    && anchor.getTrustedCert().equals(last))) {
                pathCertificates = peerChain.subList(0, peerChain.size() - 1);
            }
            if (pathCertificates.isEmpty()) {
                if (trustAnchors.stream().noneMatch(anchor -> anchor.getTrustedCert() != null
                        && anchor.getTrustedCert().equals(peerChain.get(0)))) {
                    throw new SecurityException("Peer certificate chain does not terminate at a configured trust anchor");
                }
                return;
            }
            CertPath path = CertificateFactory.getInstance("X.509").generateCertPath(pathCertificates);
            PKIXParameters parameters = new PKIXParameters(trustAnchors);
            parameters.setDate(now);
            parameters.setRevocationEnabled(false); // explicit checker above has fail-closed semantics
            java.security.cert.CertPathValidator.getInstance("PKIX").validate(path, parameters);
        } catch (SecurityException e) {
            throw e;
        } catch (Exception e) {
            throw new SecurityException("Device certificate path validation failed", e);
        }
    }
}
