package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.domain.event.AccessEventInboxKey;
import tech.kayys.numou.event.domain.identifier.EventId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AccessEventInboxKeyTest {
    @Test void sameEventIdInDifferentTenantsHasDifferentInboxKeys() {
        EventId eventId = EventId.generate();
        AccessEventInboxKey tenantA = new AccessEventInboxKey(TenantId.generate(), eventId);
        AccessEventInboxKey tenantB = new AccessEventInboxKey(TenantId.generate(), eventId);
        assertNotEquals(tenantA.storageKey(), tenantB.storageKey());
    }

    @Test void keyIsStableForSameTenantAndEvent() {
        TenantId tenant = TenantId.of(UUID.fromString("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa"));
        EventId event = EventId.of(UUID.fromString("bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb"));
        assertEquals("aaaaaaaa-aaaa-aaaa-aaaa-aaaaaaaaaaaa:bbbbbbbb-bbbb-bbbb-bbbb-bbbbbbbbbbbb",
            new AccessEventInboxKey(tenant, event).storageKey());
    }
}
