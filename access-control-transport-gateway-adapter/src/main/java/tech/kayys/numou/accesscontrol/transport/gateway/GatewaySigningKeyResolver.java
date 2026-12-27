package tech.kayys.numou.accesscontrol.transport.gateway;

import java.security.PublicKey;
import java.util.Optional;

/** Resolves an active gateway signing key from an authoritative trust registry. */
@FunctionalInterface
public interface GatewaySigningKeyResolver {
    Optional<PublicKey> resolve(String gatewayId, String signingKeyId);
}
