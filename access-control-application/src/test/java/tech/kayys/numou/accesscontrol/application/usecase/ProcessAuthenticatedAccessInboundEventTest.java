package tech.kayys.numou.accesscontrol.application.usecase;

import static org.junit.jupiter.api.Assertions.*;

import io.smallrye.mutiny.Uni;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.AuthenticatedDevicePeer;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustState;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustStateRepository;
import tech.kayys.numou.accesscontrol.application.port.DeviceTransportAuthenticator;
import tech.kayys.numou.accesscontrol.application.port.TransportConnectionContext;
import tech.kayys.numou.accesscontrol.domain.AccessDevice;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceStatus;
import tech.kayys.numou.accesscontrol.domain.CredentialPresentationMode;
import tech.kayys.numou.accesscontrol.domain.DeviceCapability;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustStatus;
import tech.kayys.numou.accesscontrol.domain.FacilityId;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.event.domain.EventEnvelope;
import tech.kayys.numou.event.domain.identifier.CorrelationId;
import tech.kayys.numou.event.domain.identifier.EventId;
import tech.kayys.numou.event.domain.valueobject.EventMetadata;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.inbox.InboxArrival;
import tech.kayys.numou.reliability.inbox.InboxEntry;
import tech.kayys.numou.reliability.spi.port.InboxStorePort;

class ProcessAuthenticatedAccessInboundEventTest {
    private static final Instant NOW = Instant.parse("2026-12-20T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final TenantId TENANT = TenantId.of(UUID.randomUUID());
    private static final AccessDeviceId DEVICE = AccessDeviceId.generate();
    private static final DeviceKeyReference KEY = new DeviceKeyReference("kms://device/key/4");
    private static final DeviceKeyFingerprint FINGERPRINT = new DeviceKeyFingerprint("sha256:" + "c".repeat(64));
    private static final String CHANNEL = "tls-exporter-ref:session-42";

    @Test
    void authenticatesLiveChannelAndProcessesMatchingDeviceEvent() {
        var fixture = fixture(DEVICE, AccessDeviceStatus.ACTIVE, DeviceTrustStatus.TRUSTED);
        var envelope = envelope(DEVICE.value(), TENANT.value());
        var result = fixture.useCase.process(TENANT, connection(), envelope).await().indefinitely();
        assertEquals(InboundEventProcessingResult.PROCESSED, result);
        assertTrue(fixture.transactionInvoked.get());
    }

    @Test
    void rejectsPayloadDeviceSubstitutionBeforeInboxOrTransaction() {
        var fixture = fixture(DEVICE, AccessDeviceStatus.ACTIVE, DeviceTrustStatus.TRUSTED);
        var envelope = envelope(UUID.randomUUID(), TENANT.value());
        assertThrows(SecurityException.class,
            () -> fixture.useCase.process(TENANT, connection(), envelope));
        assertFalse(fixture.transactionInvoked.get());
        assertFalse(fixture.inboxTouched.get());
    }

    @Test
    void rejectsSuspendedOrRevokedKeyBeforeInboxAccess() {
        var fixture = fixture(DEVICE, AccessDeviceStatus.ACTIVE, DeviceTrustStatus.SUSPENDED);
        assertThrows(SecurityException.class,
            () -> fixture.useCase.process(TENANT, connection(), envelope(DEVICE.value(), TENANT.value())));
        assertFalse(fixture.inboxTouched.get());
    }

    @Test
    void rejectsInactiveDeviceBeforeInboxAccess() {
        var fixture = fixture(DEVICE, AccessDeviceStatus.SUSPENDED, DeviceTrustStatus.TRUSTED);
        assertThrows(SecurityException.class,
            () -> fixture.useCase.process(TENANT, connection(), envelope(DEVICE.value(), TENANT.value())));
        assertFalse(fixture.inboxTouched.get());
    }

    @Test
    void rejectsCrossTenantTransportBeforeInboxAccess() {
        var fixture = fixture(DEVICE, AccessDeviceStatus.ACTIVE, DeviceTrustStatus.TRUSTED,
            TenantId.of(UUID.randomUUID()));
        assertThrows(SecurityException.class,
            () -> fixture.useCase.process(TENANT, connection(), envelope(DEVICE.value(), TENANT.value())));
        assertFalse(fixture.inboxTouched.get());
    }

    private static Fixture fixture(AccessDeviceId deviceId, AccessDeviceStatus deviceStatus,
                                   DeviceTrustStatus trustStatus) {
        return fixture(deviceId, deviceStatus, trustStatus, TENANT);
    }

    private static Fixture fixture(AccessDeviceId deviceId, AccessDeviceStatus deviceStatus,
                                   DeviceTrustStatus trustStatus, TenantId peerTenant) {
        var device = AccessDevice.draft(deviceId, FacilityId.generate(), "Reader",
            Set.of(DeviceCapability.READER), Set.of(CredentialPresentationMode.CARD));
        if (deviceStatus == AccessDeviceStatus.ACTIVE) device = device.activate();
        else if (deviceStatus == AccessDeviceStatus.SUSPENDED) device = device.activate().suspend();
        else if (deviceStatus == AccessDeviceStatus.RETIRED) device = device.retire();
        var binding = DeviceTrustBinding.restore(deviceId, KEY, FINGERPRINT, 4, trustStatus,
            NOW.minusSeconds(60), NOW.plusSeconds(600));
        AccessDevice registeredDevice = device;
        DeviceSessionTrustStateRepository repository = (tenant, id, generation) ->
            tenant.equals(TENANT) && id.equals(deviceId) && generation == 4
                ? Optional.of(new DeviceSessionTrustState(registeredDevice, binding)) : Optional.empty();
        DeviceTransportAuthenticator authenticator = ignored -> Optional.of(new AuthenticatedDevicePeer(
            peerTenant, deviceId, KEY, FINGERPRINT, 4, "session-42", CHANNEL,
            NOW.minusSeconds(1), NOW.plusSeconds(300)));
        var inboxTouched = new AtomicBoolean();
        var transactionInvoked = new AtomicBoolean();
        InboxStorePort inbox = new InboxStorePort() {
            public Uni<InboxArrival> recordArrival(String eventId, String eventType) {
                inboxTouched.set(true);
                return Uni.createFrom().item(new InboxArrival(
                    new InboxEntry(UUID.randomUUID(), eventId, eventType, NOW, false), true));
            }
            public Uni<Boolean> alreadyHandled(String eventId) { return Uni.createFrom().item(false); }
            public Uni<Boolean> claim(String eventId, UUID token, Instant now, Instant until) {
                return Uni.createFrom().item(true);
            }
            public Uni<Void> releaseClaim(String eventId, UUID token) { return Uni.createFrom().voidItem(); }
            public Uni<Boolean> markHandled(String eventId, UUID token) { return Uni.createFrom().item(true); }
            public Uni<InboxEntry> findById(UUID id) { return Uni.createFrom().nullItem(); }
        };
        var transaction = (tech.kayys.numou.accesscontrol.application.port.AccessInboundEventTransaction)
            (tenant, key, token, event, session, channelBinding) -> {
                assertEquals(TENANT, session.tenantId());
                assertEquals(deviceId, session.deviceId());
                assertEquals(4, session.keyGeneration());
                assertEquals(CHANNEL, channelBinding);
                transactionInvoked.set(true);
            };
        var processor = new ProcessAccessInboundEventTransactionally(inbox, transaction, CLOCK, Duration.ofSeconds(30));
        var useCase = new ProcessAuthenticatedAccessInboundEvent(
            new AuthenticateDeviceSession(authenticator, repository, CLOCK), processor, CLOCK);
        return new Fixture(useCase, inboxTouched, transactionInvoked);
    }

    private static TransportConnectionContext connection() {
        return new TransportConnectionContext("connection-42", "peer-cert-ref-42", CHANNEL);
    }

    private static EventEnvelope<ControllerAccessAcknowledged> envelope(UUID sourceDevice, UUID tenant) {
        UUID id = UUID.randomUUID();
        var event = new ControllerAccessAcknowledged(id, tenant, UUID.randomUUID(), sourceDevice,
            "provider-event-42", "ACCEPTED", "correlation-42", NOW, NOW);
        var metadata = new EventMetadata(EventId.of(id), CorrelationId.of("correlation-42"), null,
            tenant, null, null, NOW.toString(), null);
        return EventEnvelope.of(metadata, event);
    }

    private record Fixture(ProcessAuthenticatedAccessInboundEvent useCase,
                           AtomicBoolean inboxTouched, AtomicBoolean transactionInvoked) {}
}
