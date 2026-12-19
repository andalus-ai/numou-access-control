package tech.kayys.numou.accesscontrol.domain;
import java.util.Objects;
import java.util.UUID;
public record DeviceEnrollmentChallengeId(UUID value) {
    public DeviceEnrollmentChallengeId { Objects.requireNonNull(value, "Challenge id must not be null"); }
    public static DeviceEnrollmentChallengeId generate() { return new DeviceEnrollmentChallengeId(UUID.randomUUID()); }
}