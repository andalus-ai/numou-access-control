package tech.kayys.numou.accesscontrol.application.port;

import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.util.UUID;

/** Atomically applies one inbound access event and completes its shared inbox claim. */
@FunctionalInterface
public interface AccessInboundEventTransaction {
    void applyAndComplete(TenantId tenantId, String tenantQualifiedEventKey,
                          UUID claimToken, BusinessEvent event);
}
