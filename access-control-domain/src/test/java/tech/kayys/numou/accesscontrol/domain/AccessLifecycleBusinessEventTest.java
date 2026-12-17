package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.domain.event.AccessActuationRequested;
import tech.kayys.numou.accesscontrol.domain.event.AccessPointStateObserved;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.event.domain.BusinessEvent;
import tech.kayys.numou.event.domain.valueobject.EventVersion;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class AccessLifecycleBusinessEventTest {
    private static final Instant OCCURRED = Instant.parse("2026-12-17T00:00:00Z");
    private static final Instant RECEIVED = OCCURRED.plusSeconds(2);

    @Test void actuationRequestedIsVersionedAndDoesNotClaimDelivery() {
        AccessActuationRequested event = new AccessActuationRequested(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), UUID.randomUUID(), "RELEASE_ACCESS", "corr", "idem", OCCURRED);
        assertEquals("access-control.actuation.requested", event.eventType());
        assertEquals(EventVersion.V1, event.eventVersion());
        assertEquals(OCCURRED, event.occurredAt());
        assertTrue(event instanceof BusinessEvent);
    }

    @Test void controllerAcknowledgementPreservesEventAndReceiptTimes() {
        ControllerAcknowledgement acknowledgement = new ControllerAcknowledgement(
            "provider-event-1", TenantId.generate(), ActuationRequestId.generate(),
            AccessDeviceId.generate(), ControllerAcknowledgementOutcome.ACCEPTED,
            "corr", OCCURRED, RECEIVED);
        ControllerAccessAcknowledged event = ControllerAccessAcknowledged.from(acknowledgement);
        assertEquals(acknowledgement.occurredAt(), event.occurredAt());
        assertEquals(acknowledgement.receivedAt(), event.receivedAt());
        assertEquals("ACCEPTED", event.outcome());
        assertEquals(EventVersion.V1, event.eventVersion());
        assertEquals(event.eventId(), ControllerAccessAcknowledged.from(acknowledgement).eventId());
    }

    @Test void sensorEventPreservesUnknownAndIndependentStates() {
        AccessPointObservation observation = new AccessPointObservation("sensor-1",
            TenantId.generate(), AccessPointId.generate(), AccessDeviceId.generate(),
            LockActuatorState.UNKNOWN, DoorContactState.OPEN, OCCURRED, RECEIVED);
        AccessPointStateObserved event = AccessPointStateObserved.from(observation);
        assertEquals("UNKNOWN", event.lockState());
        assertEquals("OPEN", event.doorState());
        assertEquals(OCCURRED, event.occurredAt());
        assertEquals(RECEIVED, event.receivedAt());
        assertEquals(event.eventId(), AccessPointStateObserved.from(observation).eventId());
    }

    @Test void rejectsInvalidEventContractPayload() {
        assertThrows(IllegalArgumentException.class, () -> new AccessActuationRequested(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            UUID.randomUUID(), UUID.randomUUID(), " ", "corr", "idem", OCCURRED));
        assertThrows(IllegalArgumentException.class, () -> new ControllerAccessAcknowledged(
            UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(), UUID.randomUUID(),
            "provider", "ACCEPTED", "corr", RECEIVED, OCCURRED));
    }
}
