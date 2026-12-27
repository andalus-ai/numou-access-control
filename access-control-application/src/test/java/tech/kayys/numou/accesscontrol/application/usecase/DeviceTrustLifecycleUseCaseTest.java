package tech.kayys.numou.accesscontrol.application.usecase;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.*;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.*;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class DeviceTrustLifecycleUseCaseTest {
    private static final Instant NOW = Instant.parse("2026-12-21T00:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final TenantId TENANT = TenantId.of(UUID.randomUUID());
    private static final AccessDeviceId DEVICE = AccessDeviceId.generate();
    private static final String ACTOR = "operator:42";
    private static DeviceTrustBinding binding(long generation, String fingerprint) {
        return DeviceTrustBinding.pending(DEVICE, new DeviceKeyReference("kms://device/key/" + generation),
                new DeviceKeyFingerprint("sha256:" + fingerprint.repeat(64).substring(0, 64)),
                generation, NOW.minusSeconds(30), null).trust();
    }
    private static AccessDevice activeDevice() {
        return AccessDevice.draft(DEVICE, FacilityId.generate(), "Lobby controller",
                Set.of(DeviceCapability.CONTROLLER), Set.of()).activate();
    }
    private static DeviceEnrollmentTransaction transaction() {
        return new DeviceEnrollmentTransaction() {
            @Override public <T> T execute(TenantId tenantId, Supplier<T> work) { return work.get(); }
        };
    }

    @Test void rotationConsumesChallengeRevokesOldKeyAndAuditsNewGenerationAtomically() {
        var challenges = new Challenges();
        var challenge = DeviceEnrollmentChallenge.issue(TENANT, DeviceEnrollmentChallengeId.generate(), DEVICE,
                new DeviceKeyReference("kms://device/key/2"), new DeviceKeyFingerprint("sha256:" + "b".repeat(64)),
                2, ACTOR, "nonce-ref:2", "sha256:" + "c".repeat(64),
                NOW.minusSeconds(5), NOW.plusSeconds(60));
        challenges.insert(challenge);
        var state = new Lifecycle();
        state.rows.put(1L, binding(1, "a"));
        var useCase = new RotateDeviceKey((tenant, actor, device) -> assertEquals(ACTOR, actor),
                challenges, (candidate, signature) -> signature.length == 1,
                new tech.kayys.numou.accesscontrol.application.port.AccessDeviceRepository() {
                    @Override public void save(TenantId tenant, AccessDevice device) {}
                    @Override public Optional<AccessDevice> find(TenantId tenant, AccessDeviceId id) { return Optional.of(activeDevice()); }
                },
                (tenant, value) -> state.rows.put(value.generation(), value),
                state, transaction(), CLOCK);

        DeviceTrustBinding next = useCase.rotate(new RotateDeviceKey.Command(TENANT, ACTOR, DEVICE,
                challenge.id(), challenge.fingerprint(), new byte[]{7}, "scheduled key rotation"));

        assertEquals(DeviceTrustStatus.REVOKED, state.rows.get(1L).status());
        assertEquals(DeviceTrustStatus.TRUSTED, next.status());
        assertEquals(2, next.generation());
        assertTrue(challenges.consumed);
        assertEquals(1, state.audits.size());
        assertEquals(DeviceTrustLifecycleAction.ROTATED, state.audits.get(0).action());
    }

    @Test void invalidProofLeavesOldGenerationAndChallengeUntouched() {
        var challenges = new Challenges();
        var challenge = DeviceEnrollmentChallenge.issue(TENANT, DeviceEnrollmentChallengeId.generate(), DEVICE,
                new DeviceKeyReference("kms://device/key/2"), new DeviceKeyFingerprint("sha256:" + "b".repeat(64)),
                2, ACTOR, "nonce-ref:2", "sha256:" + "c".repeat(64),
                NOW.minusSeconds(5), NOW.plusSeconds(60));
        challenges.insert(challenge);
        var state = new Lifecycle();
        state.rows.put(1L, binding(1, "a"));
        var useCase = new RotateDeviceKey((tenant, actor, device) -> {}, challenges,
                (candidate, signature) -> false, new tech.kayys.numou.accesscontrol.application.port.AccessDeviceRepository() {
                    @Override public void save(TenantId tenant, AccessDevice device) {}
                    @Override public Optional<AccessDevice> find(TenantId tenant, AccessDeviceId id) { return Optional.of(activeDevice()); }
                },
                (tenant, value) -> fail("New binding must not be inserted"), state, transaction(), CLOCK);
        assertThrows(SecurityException.class, () -> useCase.rotate(new RotateDeviceKey.Command(TENANT, ACTOR,
                DEVICE, challenge.id(), challenge.fingerprint(), new byte[]{7}, "compromised key")));
        assertEquals(DeviceTrustStatus.TRUSTED, state.rows.get(1L).status());
        assertFalse(challenges.consumed);
        assertTrue(state.audits.isEmpty());
    }

    @Test void lifecycleCommandsRequireValidTransitionsAndAppendAudit() {
        var state = new Lifecycle();
        state.rows.put(1L, binding(1, "a"));
        var useCase = new ChangeDeviceKeyTrustStatus((tenant, actor, device) -> {},
                state, transaction(), CLOCK);
        var suspended = useCase.change(new ChangeDeviceKeyTrustStatus.Command(TENANT, ACTOR, DEVICE,
                1, ChangeDeviceKeyTrustStatus.Operation.SUSPEND, "investigation"));
        assertEquals(DeviceTrustStatus.SUSPENDED, suspended.status());
        var revoked = useCase.change(new ChangeDeviceKeyTrustStatus.Command(TENANT, ACTOR, DEVICE,
                1, ChangeDeviceKeyTrustStatus.Operation.REVOKE, "confirmed compromise"));
        assertEquals(DeviceTrustStatus.REVOKED, revoked.status());
        assertEquals(2, state.audits.size());
        assertThrows(IllegalStateException.class, () -> useCase.change(
                new ChangeDeviceKeyTrustStatus.Command(TENANT, ACTOR, DEVICE, 1,
                        ChangeDeviceKeyTrustStatus.Operation.RESUME, "cannot resume revoked key")));
    }

    private static final class Challenges implements DeviceEnrollmentChallengeRepository {
        DeviceEnrollmentChallenge value; boolean consumed;
        @Override public void insert(DeviceEnrollmentChallenge challenge) { value = challenge; }
        @Override public Optional<DeviceEnrollmentChallenge> find(TenantId tenantId, DeviceEnrollmentChallengeId id) {
            return value != null && value.tenantId().equals(tenantId) && value.id().equals(id)
                    ? Optional.of(value) : Optional.empty();
        }
        @Override public boolean consumeIfPending(TenantId tenantId, DeviceEnrollmentChallengeId id, Instant at) {
            if (consumed || value == null || !value.tenantId().equals(tenantId) || !value.id().equals(id)
                    || !value.isPendingAt(at)) return false;
            consumed = true; return true;
        }
    }

    private static final class Lifecycle implements DeviceTrustLifecycleRepository {
        final Map<Long, DeviceTrustBinding> rows = new HashMap<>();
        final List<DeviceTrustLifecycleAudit> audits = new ArrayList<>();
        @Override public Optional<DeviceTrustBinding> find(TenantId tenantId, AccessDeviceId deviceId, long generation) {
            return Optional.ofNullable(rows.get(generation));
        }
        @Override public Optional<DeviceTrustBinding> findCurrentForRotation(TenantId tenantId, AccessDeviceId deviceId) {
            return rows.values().stream().filter(row -> row.status() == DeviceTrustStatus.TRUSTED || row.status() == DeviceTrustStatus.SUSPENDED).max(Comparator.comparingLong(DeviceTrustBinding::generation));
        }
        @Override public boolean transition(TenantId tenantId, AccessDeviceId deviceId, long generation,
                DeviceTrustStatus expected, DeviceTrustStatus next, Instant at) {
            DeviceTrustBinding row = rows.get(generation);
            if (row == null || row.status() != expected) return false;
            rows.put(generation, DeviceTrustBinding.restore(deviceId, row.keyReference(), row.fingerprint(),
                    generation, next, row.validFrom(), row.expiresAt().orElse(null)));
            return true;
        }
        @Override public void append(DeviceTrustLifecycleAudit audit) { audits.add(audit); }
    }
}
