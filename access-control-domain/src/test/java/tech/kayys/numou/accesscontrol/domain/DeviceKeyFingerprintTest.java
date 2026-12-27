package tech.kayys.numou.accesscontrol.domain;

import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class DeviceKeyFingerprintTest {
    @Test void normalizesHexFingerprint() {
        String digest = "A".repeat(64);
        assertEquals("a".repeat(64), new DeviceKeyFingerprint(digest).value());
    }

    @Test void rejectsNonSha256Fingerprint() {
        assertThrows(IllegalArgumentException.class, () -> new DeviceKeyFingerprint("not-a-fingerprint"));
    }
}
