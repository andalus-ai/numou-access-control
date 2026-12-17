package tech.kayys.numou.accesscontrol.domain;

/** Administrative lifecycle of one device key generation; not runtime proof of possession. */
public enum DeviceTrustStatus {
    PENDING_VERIFICATION, TRUSTED, SUSPENDED, REVOKED
}
