package tech.kayys.numou.accesscontrol.application.usecase;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.*;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class ExecuteAuthenticatedDeviceEventTest {
    private static final Instant NOW = Instant.parse("2026-12-26T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final TenantId TENANT = TenantId.of(UUID.randomUUID());
    private static final AccessDeviceId DEVICE = AccessDeviceId.generate();
    private static final DeviceKeyFingerprint FINGERPRINT = new DeviceKeyFingerprint("sha256:" + "a".repeat(64));

    private static VerifiedDeviceSession session() {
        return new VerifiedDeviceSession(TENANT, DEVICE, 7, FINGERPRINT, "session:1",
                "tls-exporter:connection-1", NOW.minusSeconds(5), NOW.plusSeconds(60));
    }

    private static DeviceSessionTrustState state(DeviceTrustStatus status, AccessDeviceStatus deviceStatus) {
        AccessDevice device = AccessDevice.draft(DEVICE, FacilityId.generate(), "Controller",
                Set.of(DeviceCapability.CONTROLLER), Set.of()).activate();
        if (deviceStatus == AccessDeviceStatus.SUSPENDED) device = device.suspend();
        if (deviceStatus == AccessDeviceStatus.RETIRED) device = device.retire();
        DeviceTrustBinding binding = DeviceTrustBinding.restore(DEVICE,
                new DeviceKeyReference("kms://device/key/7"), FINGERPRINT, 7, status,
                NOW.minusSeconds(30), null);
        return new DeviceSessionTrustState(device, binding);
    }

    private static ExecuteAuthenticatedDeviceEvent useCase(DeviceSessionTrustState state,
            AtomicBoolean insideTransaction) {
        DeviceSessionTrustStateRepository repository = new DeviceSessionTrustStateRepository() {
            @Override public Optional<DeviceSessionTrustState> find(TenantId tenant, AccessDeviceId device, long generation) {
                return Optional.of(state);
            }
            @Override public Optional<DeviceSessionTrustState> findForEvent(TenantId tenant, AccessDeviceId device, long generation) {
                assertEquals(TENANT, tenant);
                assertEquals(DEVICE, device);
                assertEquals(7, generation);
                return Optional.of(state);
            }
        };
        DeviceEnrollmentTransaction tx = new DeviceEnrollmentTransaction() {
            @Override public <T> T execute(TenantId tenant, Supplier<T> work) {
                assertEquals(TENANT, tenant);
                insideTransaction.set(true);
                try { return work.get(); } finally { insideTransaction.set(false); }
            }
        };
        return new ExecuteAuthenticatedDeviceEvent(repository, tx, CLOCK);
    }

    @Test void executesEventEffectInsideTenantTransactionWhenExactKeyRemainsTrusted() {
        AtomicBoolean inside = new AtomicBoolean();
        var useCase = useCase(state(DeviceTrustStatus.TRUSTED, AccessDeviceStatus.ACTIVE), inside);
        String result = useCase.execute(session(), "tls-exporter:connection-1", () -> {
            assertTrue(inside.get());
            return "processed";
        });
        assertEquals("processed", result);
        assertFalse(inside.get());
    }

    @Test void revokedOrSuspendedKeyCannotUseAnAlreadyAuthenticatedSession() {
        for (DeviceTrustStatus status : Set.of(DeviceTrustStatus.REVOKED, DeviceTrustStatus.SUSPENDED)) {
            AtomicBoolean effectRan = new AtomicBoolean();
            var useCase = useCase(state(status, AccessDeviceStatus.ACTIVE), new AtomicBoolean());
            assertThrows(SecurityException.class, () -> useCase.execute(session(), "tls-exporter:connection-1",
                    () -> { effectRan.set(true); return null; }));
            assertFalse(effectRan.get());
        }
    }

    @Test void inactiveDeviceAndWrongLiveChannelAreRejected() {
        var inactive = useCase(state(DeviceTrustStatus.TRUSTED, AccessDeviceStatus.SUSPENDED), new AtomicBoolean());
        assertThrows(SecurityException.class, () -> inactive.execute(session(), "tls-exporter:connection-1", () -> null));
        var active = useCase(state(DeviceTrustStatus.TRUSTED, AccessDeviceStatus.ACTIVE), new AtomicBoolean());
        assertThrows(SecurityException.class, () -> active.execute(session(), "tls-exporter:other-connection", () -> null));
    }

    @Test void missingRegistrationOrGenerationFailsClosed() {
        DeviceSessionTrustStateRepository missing = (tenant, device, generation) -> Optional.empty();
        DeviceEnrollmentTransaction tx = new DeviceEnrollmentTransaction() {
            @Override public <T> T execute(TenantId tenant, Supplier<T> work) { return work.get(); }
        };
        var useCase = new ExecuteAuthenticatedDeviceEvent(missing, tx, CLOCK);
        assertThrows(SecurityException.class, () -> useCase.execute(session(), "tls-exporter:connection-1", () -> null));
    }
}
