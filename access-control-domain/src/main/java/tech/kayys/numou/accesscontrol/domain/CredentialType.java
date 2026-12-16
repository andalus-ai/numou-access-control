package tech.kayys.numou.accesscontrol.domain;

/** How a credential is verified; this is independent of the reader that presents it. */
public enum CredentialType {
    PHYSICAL_CARD,
    MOBILE,
    QR,
    PIN,
    BIOMETRIC_ASSERTION,
    EXTERNAL
}
