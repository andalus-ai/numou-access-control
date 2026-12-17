package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import java.time.Instant;
import java.util.UUID;
import static org.junit.jupiter.api.Assertions.*;

class DeviceTrustRecordTest {
    private final Instant enrolled = Instant.parse("2026-01-01T00:00:00Z");
    private DeviceTrustRecord pending() {
        return new DeviceTrustRecord(UUID.randomUUID(), AccessDeviceId.generate(),
            new DeviceKeyFingerprint("a".repeat(64)), "kms://tenant/device/key", 1,
            DeviceTrustStatus.PENDING_ENROLLMENT, enrolled, enrolled, 0);
    }

    @Test void enforcesExplicitTrustLifecycleAndMonotonicRevision() {
        DeviceTrustRecord active = pending().activate(enrolled.plusSeconds(1));
        assertEquals(DeviceTrustStatus.ACTIVE, active.status());
        assertEquals(1, active.revision());
        DeviceTrustRecord suspended = active.suspend(enrolled.plusSeconds(2));
        assertEquals(DeviceTrustStatus.SUSPENDED, suspended.status());
        DeviceTrustRecord revoked = suspended.revoke(enrolled.plusSeconds(3));
        assertEquals(DeviceTrustStatus.REVOKED, revoked.status());
        assertThrows(IllegalStateException.class, () -> revoked.activate(enrolled.plusSeconds(4)));
    }

    @Test void requiresKeyRotationToAdvanceVersion() {
        DeviceTrustRecord active = pending().activate(enrolled.plusSeconds(1));
        assertThrows(IllegalArgumentException.class, () -> active.rotateKey(
            new DeviceKeyFingerprint("b".repeat(64)), "kms://tenant/device/key-v2", 1, enrolled.plusSeconds(2)));
        DeviceTrustRecord rotated = active.rotateKey(
            new DeviceKeyFingerprint("b".repeat(64)), "kms://tenant/device/key-v2", 2, enrolled.plusSeconds(2));
        assertEquals(2, rotated.keyVersion());
        assertEquals(2, rotated.revision());
    }

    @Test void rejectsBackdatedTransitions() {
        DeviceTrustRecord active = pending().activate(enrolled.plusSeconds(2));
        assertThrows(IllegalArgumentException.class, () -> active.suspend(enrolled.plusSeconds(1)));
    }
}
