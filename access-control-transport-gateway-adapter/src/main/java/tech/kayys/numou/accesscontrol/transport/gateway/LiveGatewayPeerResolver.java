package tech.kayys.numou.accesscontrol.transport.gateway;

import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;

/**
 * Host adapter validates the gateway's actual service-side mTLS connection,
 * certificate chain, tenant-bound gateway registration, live gateway session reference and channel binding.
 */
@FunctionalInterface
public interface LiveGatewayPeerResolver {
    Optional<AuthenticatedGatewayPeer> resolve(TransportConnectionContext connection);
}
