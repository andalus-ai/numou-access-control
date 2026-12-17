package tech.kayys.numou.accesscontrol.application.port;
import io.smallrye.mutiny.Uni;
import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
/** Host-owned transactional handlers for authenticated physical-device events.
 * Implementations must atomically persist their domain effect with a unique
 * (tenant, eventId) receipt, closing the crash window before inbox completion.
 */
public interface AccessInboundEventHandler {
 Uni<Void> handleControllerAcknowledgement(TenantId tenantId, ControllerAccessAcknowledged event);
 Uni<Void> handleAccessPointObservation(TenantId tenantId, AccessPointStateObserved event);
}
