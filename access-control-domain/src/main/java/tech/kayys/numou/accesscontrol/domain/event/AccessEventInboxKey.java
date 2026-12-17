package tech.kayys.numou.accesscontrol.domain.event;

import tech.kayys.numou.event.domain.identifier.EventId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.util.Objects;

/**
 * Tenant-qualified storage key for the shared InboxStorePort, whose current
 * API accepts an event key but no separate tenant argument.
 */
public record AccessEventInboxKey(TenantId tenantId, EventId eventId) {
    public AccessEventInboxKey {
        Objects.requireNonNull(tenantId, "Tenant id must not be null");
        Objects.requireNonNull(eventId, "Event id must not be null");
    }

    /** Stable, unambiguous key; never pass a bare event UUID to the shared inbox. */
    public String storageKey() {
        return tenantId.value() + ":" + eventId.value();
    }
}
