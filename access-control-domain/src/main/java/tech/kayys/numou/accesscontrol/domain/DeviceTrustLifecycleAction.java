package tech.kayys.numou.accesscontrol.domain;

/** Auditable administrative operations on one physical device's key trust. */
public enum DeviceTrustLifecycleAction {
    ROTATED, SUSPENDED, RESUMED, REVOKED
}
