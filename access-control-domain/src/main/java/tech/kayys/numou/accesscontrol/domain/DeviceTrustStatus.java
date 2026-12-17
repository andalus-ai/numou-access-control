package tech.kayys.numou.accesscontrol.domain;

/** Administrative trust lifecycle; connectivity/health is modelled separately. */
public enum DeviceTrustStatus { PENDING_ENROLLMENT, ACTIVE, SUSPENDED, REVOKED }
