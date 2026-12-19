package tech.kayys.numou.accesscontrol.application.usecase;

import static org.junit.jupiter.api.Assertions.*;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;
import org.junit.jupiter.api.Test;
import tech.kayys.numou.accesscontrol.application.port.*;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

class DeviceEnrollmentUseCaseTest {
    private static final Instant NOW = Instant.parse("2026-12-19T10:00:00Z");
    private static final Clock CLOCK = Clock.fixed(NOW, ZoneOffset.UTC);
    private static final TenantId TENANT = TenantId.of(UUID.randomUUID());
    private static final AccessDeviceId DEVICE = AccessDeviceId.generate();
    private static final DeviceKeyFingerprint FINGERPRINT = new DeviceKeyFingerprint("sha256:" + "a".repeat(64));
    private static final DeviceKeyReference KEY = new DeviceKeyReference("kms://access/device-key/1");
    private static final String DIGEST = "sha256:" + "b".repeat(64);

    @Test void issueAuthorizesOperatorAndPersistsOnlyDigestAndOpaqueNonceReference() {
        var repository = new InMemoryChallenges();
        var issue = new IssueDeviceEnrollmentChallenge((tenant, actor, device) -> {
            assertEquals(TENANT, tenant); assertEquals("operator:7", actor); assertEquals(DEVICE, device);
        }, () -> new EnrollmentChallengeMaterial(new byte[32], "nonce-ref:1", DIGEST),
            repository, Duration.ofMinutes(2), CLOCK);

        var issued = issue.issue(new IssueDeviceEnrollmentChallenge.Command(
            TENANT, "operator:7", DEVICE, KEY, FINGERPRINT, 1));

        assertEquals(NOW.plus(Duration.ofMinutes(2)), issued.expiresAt());
        assertArrayEquals(new byte[32], issued.nonce());
        var stored = repository.find(TENANT, issued.challengeId()).orElseThrow();
        assertEquals(DIGEST, stored.nonceDigest());
        assertEquals("nonce-ref:1", stored.nonceReference());
        assertEquals("operator:7", stored.operatorReference());
    }

    @Test void completionConsumesChallengeAndPersistsTrustedBindingInTransaction() {
        var challenge = DeviceEnrollmentChallenge.issue(TENANT, DeviceEnrollmentChallengeId.generate(),
            DEVICE, KEY, FINGERPRINT, 1, "operator:7", "nonce-ref:1", DIGEST,
            NOW.minusSeconds(5), NOW.plusSeconds(60));
        var repository = new InMemoryChallenges();
        repository.insert(challenge);
        var binding = new AtomicReference<DeviceTrustBinding>();
        var transactionCalls = new AtomicReference<TenantId>();
        DeviceEnrollmentTransaction transaction = new DeviceEnrollmentTransaction() {
            @Override public <T> T execute(TenantId tenantId, Supplier<T> work) {
                transactionCalls.set(tenantId);
                return work.get();
            }
        };
        var complete = new CompleteDeviceEnrollment((tenant, actor, device) -> {},
            repository, (candidate, signature) -> signature.length == 2,
            (tenant, value) -> binding.set(value), transaction, CLOCK);

        var trusted = complete.complete(new CompleteDeviceEnrollment.Command(
            TENANT, "operator:7", DEVICE, challenge.id(), FINGERPRINT, new byte[] {1, 2}));

        assertEquals(TENANT, transactionCalls.get());
        assertSame(trusted, binding.get());
        assertEquals(DeviceTrustStatus.TRUSTED, trusted.status());
        assertTrue(repository.consumed);
    }

    @Test void failedProofDoesNotConsumeChallengeOrCreateTrust() {
        var challenge = DeviceEnrollmentChallenge.issue(TENANT, DeviceEnrollmentChallengeId.generate(),
            DEVICE, KEY, FINGERPRINT, 1, "operator:7", "nonce-ref:1", DIGEST,
            NOW.minusSeconds(5), NOW.plusSeconds(60));
        var repository = new InMemoryChallenges();
        repository.insert(challenge);
        var complete = new CompleteDeviceEnrollment((tenant, actor, device) -> {},
            repository, (candidate, signature) -> false, (tenant, value) -> {
                fail("Trust binding must not be inserted when proof fails");
            }, new DeviceEnrollmentTransaction() {
                @Override public <T> T execute(TenantId tenantId, Supplier<T> work) { return work.get(); }
            }, CLOCK);

        assertThrows(SecurityException.class, () -> complete.complete(new CompleteDeviceEnrollment.Command(
            TENANT, "operator:7", DEVICE, challenge.id(), FINGERPRINT, new byte[] {1})));
        assertFalse(repository.consumed);
    }

    private static final class InMemoryChallenges implements DeviceEnrollmentChallengeRepository {
        private DeviceEnrollmentChallenge challenge;
        private boolean consumed;
        @Override public void insert(DeviceEnrollmentChallenge value) { challenge = value; }
        @Override public Optional<DeviceEnrollmentChallenge> find(TenantId tenantId, DeviceEnrollmentChallengeId id) {
            if (challenge == null || !challenge.tenantId().equals(tenantId) || !challenge.id().equals(id))
                return Optional.empty();
            return Optional.of(consumed ? DeviceEnrollmentChallenge.restore(challenge.tenantId(), challenge.id(),
                challenge.deviceId(), challenge.keyReference(), challenge.fingerprint(), challenge.generation(),
                challenge.operatorReference(), challenge.nonceReference(), challenge.nonceDigest(),
                challenge.issuedAt(), challenge.expiresAt(), DeviceEnrollmentChallengeStatus.CONSUMED) : challenge);
        }
        @Override public boolean consumeIfPending(TenantId tenantId, DeviceEnrollmentChallengeId id, Instant consumedAt) {
            if (consumed || challenge == null || !challenge.tenantId().equals(tenantId)
                    || !challenge.id().equals(id) || !challenge.isPendingAt(consumedAt)) return false;
            consumed = true;
            return true;
        }
    }
}