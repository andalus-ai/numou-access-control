package tech.kayys.numou.accesscontrol.application.port;

/**
 * Marker contract for authenticators whose proof is bound to one exact inbound
 * event. Implementations must reject a connection context without event binding.
 */
public interface EventBoundDeviceTransportAuthenticator extends DeviceTransportAuthenticator {
}
