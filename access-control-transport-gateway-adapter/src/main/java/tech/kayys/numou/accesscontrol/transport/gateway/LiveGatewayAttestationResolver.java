package tech.kayys.numou.accesscontrol.transport.gateway;

import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;

/**
 * Resolves the signed assertion from trusted gateway ingress state. Implementations
 * must not read identity claims or signatures from untrusted forwarded headers.
 */
@FunctionalInterface
public interface LiveGatewayAttestationResolver {
    Optional<GatewayAttestationEvidence> resolve(TransportConnectionContext connection);
}
