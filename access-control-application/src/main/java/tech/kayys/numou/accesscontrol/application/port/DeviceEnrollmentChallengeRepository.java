package tech.kayys.numou.accesscontrol.application.port;
import tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallenge;
import tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallengeId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.time.Instant;
import java.util.Optional;
public interface DeviceEnrollmentChallengeRepository {
    void insert(DeviceEnrollmentChallenge challenge);
    Optional<DeviceEnrollmentChallenge> find(TenantId tenantId, DeviceEnrollmentChallengeId challengeId);
    /** Must atomically consume only a pending, unexpired challenge in the caller's transaction. */
    boolean consumeIfPending(TenantId tenantId, DeviceEnrollmentChallengeId challengeId, Instant consumedAt);
}