package tech.kayys.numou.accesscontrol.application.usecase;

import io.smallrye.mutiny.Uni;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.AccessInboundEventHandler;
import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.CorrelationId;
import tech.kayys.numou.event.domain.identifier.EventId;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.inbox.InboxArrival;
import tech.kayys.numou.reliability.inbox.InboxEntry;
import tech.kayys.numou.reliability.spi.port.InboxStorePort;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import static org.junit.jupiter.api.Assertions.*;

class ProcessAccessInboundEventTest {
    private static final TenantId TENANT = TenantId.of(UUID.fromString("11111111-1111-1111-1111-111111111111"));
    private static final Instant NOW = Instant.parse("2026-12-17T00:00:00Z");

    @Test void processesThenMarksHandled() {
        UUID id = UUID.randomUUID();
        FakeInbox inbox = new FakeInbox();
        AtomicBoolean invoked = new AtomicBoolean();
        var processor = processor(inbox, handler(invoked));
        assertEquals(InboundEventProcessingResult.PROCESSED,
                processor.process(TENANT, envelope(id, TENANT.value())).await().indefinitely());
        assertTrue(invoked.get());
        assertTrue(inbox.marked);
        assertEquals(TENANT.value() + ":" + id, inbox.key);
    }

    @Test void handledDuplicateDoesNotInvokeHandler() {
        FakeInbox inbox = new FakeInbox();
        inbox.handled = true;
        AtomicBoolean invoked = new AtomicBoolean();
        assertEquals(InboundEventProcessingResult.DUPLICATE,
                processor(inbox, handler(invoked)).process(TENANT,
                        envelope(UUID.randomUUID(), TENANT.value())).await().indefinitely());
        assertFalse(invoked.get());
    }

    @Test void tenantMismatchFailsBeforeInboxAccess() {
        FakeInbox inbox = new FakeInbox();
        assertThrows(SecurityException.class, () -> processor(inbox, handler(new AtomicBoolean()))
                .process(TENANT, envelope(UUID.randomUUID(), UUID.randomUUID())));
        assertNull(inbox.key);
    }

    @Test void handlerFailureReleasesLeaseForRetry() {
        FakeInbox inbox = new FakeInbox();
        AccessInboundEventHandler failing = new AccessInboundEventHandler() {
            public Uni<Void> handleControllerAcknowledgement(TenantId tenant, ControllerAccessAcknowledged event) {
                return Uni.createFrom().failure(new IllegalStateException("persistence failed"));
            }
            public Uni<Void> handleAccessPointObservation(TenantId tenant, AccessPointStateObserved event) {
                return Uni.createFrom().voidItem();
            }
        };
        assertThrows(RuntimeException.class, () -> processor(inbox, failing)
                .process(TENANT, envelope(UUID.randomUUID(), TENANT.value())).await().indefinitely());
        assertTrue(inbox.released);
        assertFalse(inbox.marked);
    }

    private static ProcessAccessInboundEvent processor(FakeInbox inbox, AccessInboundEventHandler handler) {
        return new ProcessAccessInboundEvent(inbox, handler, Clock.fixed(NOW, ZoneOffset.UTC), Duration.ofSeconds(30));
    }
    private static AccessInboundEventHandler handler(AtomicBoolean invoked) {
        return new AccessInboundEventHandler() {
            public Uni<Void> handleControllerAcknowledgement(TenantId tenant, ControllerAccessAcknowledged event) {
                invoked.set(true); return Uni.createFrom().voidItem();
            }
            public Uni<Void> handleAccessPointObservation(TenantId tenant, AccessPointStateObserved event) {
                invoked.set(true); return Uni.createFrom().voidItem();
            }
        };
    }
    private static EventEnvelope<ControllerAccessAcknowledged> envelope(UUID id, UUID tenant) {
        var event = new ControllerAccessAcknowledged(id, tenant, UUID.randomUUID(), UUID.randomUUID(),
                "provider-event-1", "ACCEPTED", "corr-1", NOW, NOW);
        var metadata = new EventMetadata(EventId.of(id), CorrelationId.of("corr-1"), null,
                tenant, null, null, NOW.toString(), null);
        return EventEnvelope.of(metadata, event);
    }

    private static final class FakeInbox implements InboxStorePort {
        String key; boolean handled; boolean marked; boolean released;
        public Uni<InboxArrival> recordArrival(String eventId, String eventType) {
            key = eventId;
            return Uni.createFrom().item(new InboxArrival(
                    new InboxEntry(UUID.randomUUID(), eventId, eventType, NOW, handled), true));
        }
        public Uni<Boolean> alreadyHandled(String eventId) { return Uni.createFrom().item(handled); }
        public Uni<Boolean> claim(String eventId, UUID token, Instant now, Instant until) {
            return Uni.createFrom().item(!handled);
        }
        public Uni<Void> releaseClaim(String eventId, UUID token) {
            released = true; return Uni.createFrom().voidItem();
        }
        public Uni<Boolean> markHandled(String eventId, UUID token) {
            marked = true; handled = true; return Uni.createFrom().item(true);
        }
        public Uni<InboxEntry> findById(UUID id) { return Uni.createFrom().nullItem(); }
    }
}
