package tech.kayys.numou.accesscontrol.domain;

/**
 * Presentation/verification modes supported by a reader. BIOMETRIC_ASSERTION
 * represents a result/reference, never a centrally stored biometric sample/template.
 */
public enum CredentialPresentationMode {
    CARD,
    NFC,
    BLE,
    QR,
    PIN,
    MOBILE_CREDENTIAL,
    BIOMETRIC_ASSERTION
}
