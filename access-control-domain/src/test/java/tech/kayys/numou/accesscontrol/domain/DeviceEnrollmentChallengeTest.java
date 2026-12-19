package tech.kayys.numou.accesscontrol.domain;
import static org.junit.jupiter.api.Assertions.*;
import java.time.Instant; import java.util.UUID;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
class DeviceEnrollmentChallengeTest {
    private static final Instant ISSUED=Instant.parse("2026-12-19T10:00:00Z");
    private DeviceEnrollmentChallenge challenge(){
        return DeviceEnrollmentChallenge.issue(TenantId.of(UUID.randomUUID()),DeviceEnrollmentChallengeId.generate(),
            AccessDeviceId.generate(),new DeviceKeyReference("kms://access/device-key/1"),
            new DeviceKeyFingerprint("sha256:"+"a".repeat(64)),1,"operator:42","challenge-ref:123",
            "sha256:"+"b".repeat(64),ISSUED,ISSUED.plusSeconds(120));
    }
    @Test void challengeUsesHalfOpenValidityWindow(){
        var c=challenge(); assertFalse(c.isPendingAt(ISSUED.minusNanos(1)));
        assertTrue(c.isPendingAt(ISSUED)); assertTrue(c.isPendingAt(ISSUED.plusSeconds(119)));
        assertFalse(c.isPendingAt(ISSUED.plusSeconds(120)));
    }
    @Test void challengeBindsTenantDeviceOperatorAndKeyGeneration(){
        var c=challenge(); assertEquals(1,c.generation()); assertEquals("operator:42",c.operatorReference());
        assertEquals("challenge-ref:123",c.nonceReference()); assertTrue(c.nonceDigest().startsWith("sha256:"));
    }
    @Test void rejectsInvalidNonceDigestAndExpiry(){
        assertThrows(IllegalArgumentException.class,()->DeviceEnrollmentChallenge.issue(TenantId.of(UUID.randomUUID()),
            DeviceEnrollmentChallengeId.generate(),AccessDeviceId.generate(),new DeviceKeyReference("kms://key/1"),
            new DeviceKeyFingerprint("sha256:"+"c".repeat(64)),1,"operator:42","challenge-ref:123","bad",
            ISSUED,ISSUED.plusSeconds(60)));
        assertThrows(IllegalArgumentException.class,()->DeviceEnrollmentChallenge.issue(TenantId.of(UUID.randomUUID()),
            DeviceEnrollmentChallengeId.generate(),AccessDeviceId.generate(),new DeviceKeyReference("kms://key/1"),
            new DeviceKeyFingerprint("sha256:"+"c".repeat(64)),1,"operator:42","challenge-ref:123",
            "sha256:"+"b".repeat(64),ISSUED,ISSUED));
    }
}