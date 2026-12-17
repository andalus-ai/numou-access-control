package tech.kayys.numou.accesscontrol.application.port;
import io.smallrye.mutiny.Uni;
import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Compatibility handler for the reactive M1.16 path. Prefer JdbcAccessInboundEventHandler
 * for new PostgreSQL integrations so inbox completion and domain effects share a transaction.
 * Host-owned handlers for authenticated physical-device events.
 * Implementations must atomically persist their domain effect with a unique
 * (tenant, eventId) receipt, closing the crash window before inbox completion.
 */
@Deprecated(forRemoval = false, since = "M1.18")
public interface AccessInboundEventHandler {
 Uni<Void> handleControllerAcknowledgement(TenantId tenantId, ControllerAccessAcknowledged event);
 Uni<Void> handleAccessPointObservation(TenantId tenantId, AccessPointStateObserved event);
}
