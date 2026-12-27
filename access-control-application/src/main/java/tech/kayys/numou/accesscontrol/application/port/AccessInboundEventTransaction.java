package tech.kayys.numou.accesscontrol.application.port;

import java.util.UUID;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Atomically applies one authenticated inbound event and completes its shared inbox claim. */
@FunctionalInterface
public interface AccessInboundEventTransaction {
    void applyAndComplete(TenantId tenantId, String tenantQualifiedEventKey,
            UUID claimToken, BusinessEvent event, VerifiedDeviceSession session,
            String currentChannelBindingReference);
}
