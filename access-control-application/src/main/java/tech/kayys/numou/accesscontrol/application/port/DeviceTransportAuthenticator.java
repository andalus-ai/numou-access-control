package tech.kayys.numou.accesscontrol.application.port;

import java.util.Optional;

/**
 * Host adapter validates the actual transport peer (certificate path, identity
 * mapping, revocation, handshake and channel binding) and returns a verified
 * identity. Implementations must not derive identity from request payload fields.
 */
@FunctionalInterface
public interface DeviceTransportAuthenticator {
    Optional<AuthenticatedDevicePeer> authenticate(TransportConnectionContext connection);
}
