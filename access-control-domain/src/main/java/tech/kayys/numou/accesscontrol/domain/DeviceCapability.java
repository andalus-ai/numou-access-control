package tech.kayys.numou.accesscontrol.domain;

/** Explicit roles a physical unit implements; one unit may implement several roles. */
public enum DeviceCapability {
    READER,
    CONTROLLER,
    LOCK_ACTUATOR,
    DOOR_SENSOR,
    GATEWAY,
    BIOMETRIC_VERIFIER
}
