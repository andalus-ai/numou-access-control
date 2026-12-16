package tech.kayys.numou.accesscontrol.domain;

/** Latest operational observation; UNKNOWN is not evidence that a device is safe or healthy. */
public enum DeviceOperationalState { ONLINE, OFFLINE, DEGRADED, FAULT, UNKNOWN }
