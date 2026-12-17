package tech.kayys.numou.accesscontrol.domain;

import java.time.Instant;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class DeviceTrustBindingTest {
    private static final Instant START = Instant.parse("2026-01-01T00:00:00Z");
    private static final Instant END = Instant.parse("2027-01-01T00:00:00Z");
    private static final DeviceKeyFingerprint FINGERPRINT =
        new DeviceKeyFingerprint("sha256:" + "a".repeat(64));

    @Test
    void requiresVerificationBeforeTrustAndPreservesImmutableHistory() {
        var pending = DeviceTrustBinding.pending(AccessDeviceId.generate(),
            new DeviceKeyReference("kms://access/devices/reader-1/key/1"),
            FINGERPRINT, 1, START, END);
        var trusted = pending.trust();
        assertEquals(DeviceTrustStatus.PENDING_VERIFICATION, pending.status());
        assertEquals(DeviceTrustStatus.TRUSTED, trusted.status());
        assertTrue(trusted.isTrustedAt(START));
        assertFalse(trusted.isTrustedAt(END));
        assertFalse(pending.isTrustedAt(START));
    }

    @Test
    void supportsSuspensionResumptionAndTerminalRevocation() {
        var trusted = DeviceTrustBinding.pending(AccessDeviceId.generate(),
            new DeviceKeyReference("hsm://partition/device-key-1"),
            FINGERPRINT, 2, START, null).trust();
        var suspended = trusted.suspend();
        assertFalse(suspended.isTrustedAt(START));
        var resumed = suspended.resume();
        assertTrue(resumed.isTrustedAt(START));
        var revoked = resumed.revoke();
        assertFalse(revoked.isTrustedAt(START));
        assertThrows(IllegalStateException.class, revoked::resume);
        assertThrows(IllegalStateException.class, revoked::revoke);
    }

    @Test
    void validatesGenerationReferenceFingerprintAndValidityWindow() {
        var deviceId = AccessDeviceId.generate();
        var keyRef = new DeviceKeyReference("vault://device/key");
        assertThrows(IllegalArgumentException.class, () -> new DeviceKeyReference(" "));
        assertThrows(IllegalArgumentException.class, () -> new DeviceKeyFingerprint("not-a-fingerprint"));
        assertThrows(IllegalArgumentException.class, () -> DeviceTrustBinding.pending(
            deviceId, keyRef, FINGERPRINT, 0, START, END));
        assertThrows(IllegalArgumentException.class, () -> DeviceTrustBinding.pending(
            deviceId, keyRef, FINGERPRINT, 1, END, START));
    }

    @Test
    void validityStartIsInclusiveAndExpiryIsExclusive() {
        var binding = DeviceTrustBinding.pending(AccessDeviceId.generate(),
            new DeviceKeyReference("kms://key/3"), FINGERPRINT, 3, START, END).trust();
        assertFalse(binding.isTrustedAt(START.minusNanos(1)));
        assertTrue(binding.isTrustedAt(START));
        assertTrue(binding.isTrustedAt(END.minusNanos(1)));
        assertFalse(binding.isTrustedAt(END));
    }
}
