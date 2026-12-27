package tech.kayys.numou.accesscontrol.transport.tls;

/** Revocation lookup result. UNKNOWN is deliberately distinct from GOOD. */
public enum CertificateRevocationStatus {
    GOOD,
    REVOKED,
    UNKNOWN
}
