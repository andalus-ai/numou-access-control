package tech.kayys.numou.accesscontrol.transport.tls;

import java.util.Optional;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;

/**
 * Host integration that resolves opaque references against the actual live TLS
 * connection. Implementations must reject closed/replaced connections and must
 * not reconstruct evidence from HTTP headers or serialized request data.
 */
@FunctionalInterface
public interface LiveTlsConnectionEvidenceResolver {
    Optional<TlsConnectionEvidence> resolve(TransportConnectionContext connection);
}
