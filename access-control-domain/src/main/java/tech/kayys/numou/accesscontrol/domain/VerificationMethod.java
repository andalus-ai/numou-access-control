package tech.kayys.numou.accesscontrol.domain;
/** Method reported by a trusted verifier; never contains its secret material. */
public enum VerificationMethod { CARD_OR_FOB, MOBILE_AUTHENTICATOR, PIN, BIOMETRIC_MATCH, ONE_TIME_CODE, EXTERNAL_PROVIDER }
