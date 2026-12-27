package tech.kayys.numou.accesscontrol.adapter.postgres;

import static org.junit.jupiter.api.Assertions.*;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.Statement;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import tech.kayys.numou.accesscontrol.application.port.VerifiedDeviceSession;
import tech.kayys.numou.accesscontrol.application.usecase.ExecuteAuthenticatedDeviceEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustState;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

@Testcontainers(disabledWithoutDocker = true)
class JdbcAccessDeviceRepositoryPostgresTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("access_control").withUsername("postgres").withPassword("postgres");

    private static final TenantId TENANT = TenantId.of(UUID.fromString("a8f1c1a2-7d31-4d2c-8c51-8d14e9a81234"));
    private static final TenantId OTHER = TenantId.of(UUID.fromString("b8f1c1a2-7d31-4d2c-8c51-8d14e9a81234"));
    private static final Instant NOW = Instant.parse("2026-12-20T10:00:00Z");

    private JdbcAccessControlUnitOfWork unitOfWork;
    private JdbcAccessDeviceRepository devices;
    private JdbcDeviceTrustBindingRepository bindings;

    @BeforeEach
    void prepare() throws Exception {
        try (Connection admin = adminConnection(); Statement statement = admin.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS access_control_gateway_enrollment_nonce_vault CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_gateway_attestation_nonce CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_gateway_enrollment_challenge CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_gateway_trust_audit CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_gateway_signing_key CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_gateway CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_device_trust_lifecycle_audit CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_device CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_device_enrollment_challenge CASCADE");
            statement.execute("DROP TABLE IF EXISTS access_control_device_trust_binding CASCADE");
            statement.execute("DROP ROLE IF EXISTS access_app");
            applyMigration(statement, "/db/migration/V2__device_enrollment_and_trust_bindings.sql");
            applyMigration(statement, "/db/migration/V4__access_control_device_registry.sql");
            applyMigrationAsScript(statement, "/db/migration/V5__device_key_lifecycle_audit.sql");
            applyMigrationAsScript(statement, "/db/migration/V6__gateway_trust_registry.sql");
            applyMigrationAsScript(statement, "/db/migration/V7__gateway_enrollment_and_attestation_replay.sql");
            applyMigrationAsScript(statement, "/db/migration/V8__gateway_enrollment_nonce_vault.sql");
            statement.execute("CREATE ROLE access_app LOGIN PASSWORD 'access_app'");
            statement.execute("GRANT SELECT, INSERT, UPDATE ON access_control_device, access_control_device_trust_binding TO access_app");
            statement.execute("GRANT SELECT, INSERT, UPDATE ON access_control_device_trust_lifecycle_audit TO access_app");
            statement.execute("GRANT SELECT, INSERT, UPDATE ON access_control_gateway, access_control_gateway_signing_key TO access_app");
            statement.execute("GRANT SELECT, INSERT ON access_control_gateway_trust_audit TO access_app");
            statement.execute("GRANT SELECT, INSERT, UPDATE ON access_control_gateway_enrollment_challenge TO access_app");
            statement.execute("GRANT SELECT, INSERT, UPDATE ON access_control_gateway_attestation_nonce TO access_app");
            statement.execute("GRANT SELECT, INSERT ON access_control_gateway_enrollment_nonce_vault TO access_app");
        }
        PGSimpleDataSource dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser("access_app");
        dataSource.setPassword("access_app");
        unitOfWork = new JdbcAccessControlUnitOfWork(dataSource);
        devices = new JdbcAccessDeviceRepository(unitOfWork);
        bindings = new JdbcDeviceTrustBindingRepository(unitOfWork);
    }

    @Test
    void resolvesExactTenantDeviceAndTrustedKeyGeneration() {
        AccessDevice device = activeDevice();
        DeviceTrustBinding binding = trustedBinding(device.id(), 1);
        unitOfWork.execute(TENANT, () -> {
            devices.save(TENANT, device);
            bindings.insert(TENANT, binding);
            return null;
        });

        DeviceSessionTrustState state = unitOfWork.execute(TENANT,
                () -> devices.find(TENANT, device.id(), 1).orElseThrow());
        assertEquals(device.id(), state.device().id());
        assertEquals(AccessDeviceStatus.ACTIVE, state.device().status());
        assertEquals(DeviceTrustStatus.TRUSTED, state.binding().status());
        assertEquals(1, state.binding().generation());
        assertTrue(state.binding().isTrustedAt(NOW));
    }

    @Test
    void doesNotResolveDifferentKeyGenerationOrTenant() {
        AccessDevice device = activeDevice();
        unitOfWork.execute(TENANT, () -> {
            devices.save(TENANT, device);
            bindings.insert(TENANT, trustedBinding(device.id(), 1));
            return null;
        });

        assertTrue(unitOfWork.execute(TENANT, () -> devices.find(TENANT, device.id(), 2).isEmpty()));
        assertTrue(unitOfWork.execute(OTHER, () -> devices.find(OTHER, device.id(), 1).isEmpty()));
        assertTrue(unitOfWork.execute(OTHER, () -> devices.find(OTHER, device.id()).isEmpty()));
    }

    @Test
    void returnsInactiveDeviceAndSuspendedBindingAsAuthoritativeNegativeState() {
        AccessDevice device = activeDevice().suspend();
        unitOfWork.execute(TENANT, () -> {
            devices.save(TENANT, device);
            // Insert as TRUSTED, then transition through the tenant-scoped lifecycle update.
            bindings.insert(TENANT, trustedBinding(device.id(), 1));
            try (var statement = unitOfWork.currentConnection(TENANT).prepareStatement("""
                    UPDATE access_control_device_trust_binding
                    SET status = 'SUSPENDED'
                    WHERE tenant_id = ? AND device_id = ? AND key_generation = ?
                    """)) {
                statement.setObject(1, TENANT.value());
                statement.setObject(2, device.id().value());
                statement.setLong(3, 1);
                statement.executeUpdate();
            } catch (Exception failure) {
                throw new IllegalStateException(failure);
            }
            return null;
        });

        var state = unitOfWork.execute(TENANT, () -> devices.find(TENANT, device.id(), 1).orElseThrow());
        assertEquals(AccessDeviceStatus.SUSPENDED, state.device().status());
        assertEquals(DeviceTrustStatus.SUSPENDED, state.binding().status());
        assertFalse(state.binding().isTrustedAt(NOW));
    }

    @Test
    void deviceAndTrustBindingMustShareTenantScopedRegistration() {
        AccessDevice device = activeDevice();
        assertThrows(IllegalStateException.class, () -> unitOfWork.execute(TENANT, () -> {
            bindings.insert(TENANT, trustedBinding(device.id(), 1));
            return null;
        }));
    }

    @Test
    void enrollmentChallengeMustReferenceRegisteredDevice() {
        var deviceId = AccessDeviceId.generate();
        var challenge = tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallenge.issue(
                TENANT, tech.kayys.numou.accesscontrol.domain.DeviceEnrollmentChallengeId.generate(),
                deviceId, new DeviceKeyReference("kms://access/unregistered"),
                new DeviceKeyFingerprint("sha256:" + "c".repeat(64)), 1,
                "operator:1", "nonce-ref:" + UUID.randomUUID(), "sha256:" + "d".repeat(64),
                NOW.minusSeconds(10), NOW.plusSeconds(120));
        var repository = new JdbcAccessEnrollmentChallengeRepository(unitOfWork);
        assertThrows(IllegalStateException.class, () -> unitOfWork.execute(TENANT, () -> {
            repository.insert(challenge);
            return null;
        }));
    }


    @Test
    void trustLifecycleCompareAndSetAndAuditAreTenantScopedAndAppendOnly() throws Exception {
        AccessDevice device = activeDevice();
        UUID auditId = UUID.randomUUID();
        JdbcDeviceTrustLifecycleRepository lifecycle = new JdbcDeviceTrustLifecycleRepository(unitOfWork);
        unitOfWork.execute(TENANT, () -> {
            devices.save(TENANT, device);
            bindings.insert(TENANT, trustedBinding(device.id(), 1));
            assertTrue(lifecycle.transition(TENANT, device.id(), 1,
                    DeviceTrustStatus.TRUSTED, DeviceTrustStatus.SUSPENDED, NOW));
            assertFalse(lifecycle.transition(TENANT, device.id(), 1,
                    DeviceTrustStatus.TRUSTED, DeviceTrustStatus.REVOKED, NOW));
            lifecycle.append(new DeviceTrustLifecycleAudit(auditId, TENANT, device.id(), "operator:9",
                    DeviceTrustLifecycleAction.SUSPENDED, 1L, DeviceTrustStatus.TRUSTED,
                    1, DeviceTrustStatus.SUSPENDED, NOW, "security review"));
            return null;
        });
        var persisted = unitOfWork.execute(TENANT, () -> lifecycle.find(TENANT, device.id(), 1).orElseThrow());
        assertEquals(DeviceTrustStatus.SUSPENDED, persisted.status());
        assertTrue(unitOfWork.execute(TENANT, () -> lifecycle.findCurrentForRotation(TENANT, device.id()).orElseThrow().status() == DeviceTrustStatus.SUSPENDED));
        assertTrue(unitOfWork.execute(OTHER, () -> lifecycle.find(OTHER, device.id(), 1).isEmpty()));

        assertThrows(java.sql.SQLException.class, () -> {
            try (Connection admin = adminConnection();
                 var statement = admin.prepareStatement("""
                    UPDATE access_control_device_trust_lifecycle_audit
                       SET reason = 'rewritten'
                     WHERE audit_id = ?
                    """)) {
                statement.setObject(1, auditId);
                statement.executeUpdate();
            }
        });
    }


    @Test
    void auditAppendFailureRollsBackTheTrustTransition() {
        AccessDevice device = activeDevice();
        UUID auditId = UUID.randomUUID();
        JdbcDeviceTrustLifecycleRepository lifecycle = new JdbcDeviceTrustLifecycleRepository(unitOfWork);
        DeviceTrustLifecycleAudit audit = new DeviceTrustLifecycleAudit(auditId, TENANT, device.id(),
                "operator:9", DeviceTrustLifecycleAction.SUSPENDED, 1L, DeviceTrustStatus.TRUSTED,
                1, DeviceTrustStatus.SUSPENDED, NOW, "security review");
        unitOfWork.execute(TENANT, () -> {
            devices.save(TENANT, device);
            bindings.insert(TENANT, trustedBinding(device.id(), 1));
            lifecycle.append(audit);
            return null;
        });

        assertThrows(IllegalStateException.class, () -> unitOfWork.execute(TENANT, () -> {
            assertTrue(lifecycle.transition(TENANT, device.id(), 1,
                    DeviceTrustStatus.TRUSTED, DeviceTrustStatus.REVOKED, NOW));
            lifecycle.append(audit); // duplicate audit ID forces the transaction to fail
            return null;
        }));

        var afterRollback = unitOfWork.execute(TENANT,
                () -> lifecycle.find(TENANT, device.id(), 1).orElseThrow());
        assertEquals(DeviceTrustStatus.TRUSTED, afterRollback.status());
    }

    @Test
    void eventTrustRowLockSerializesConcurrentKeyRevocation() throws Exception {
        AccessDevice device = activeDevice();
        DeviceKeyFingerprint fingerprint = new DeviceKeyFingerprint("sha256:" + String.format("%064x", 1));
        unitOfWork.execute(TENANT, () -> {
            devices.save(TENANT, device);
            bindings.insert(TENANT, trustedBinding(device.id(), 1));
            return null;
        });

        var session = new VerifiedDeviceSession(TENANT, device.id(), 1, fingerprint,
                "session:lock-test", "tls-exporter:lock-test",
                NOW.minusSeconds(5), NOW.plusSeconds(300));
        var gate = new ExecuteAuthenticatedDeviceEvent(devices, unitOfWork,
                java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC));
        var effectEntered = new CountDownLatch(1);
        var allowEffectCommit = new CountDownLatch(1);
        var revocationStarted = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var eventFuture = executor.submit(() -> gate.execute(session, "tls-exporter:lock-test", () -> {
                effectEntered.countDown();
                try {
                    if (!allowEffectCommit.await(5, TimeUnit.SECONDS))
                        throw new IllegalStateException("Timed out waiting to release event transaction");
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw new IllegalStateException(interrupted);
                }
                return "committed";
            }));
            assertTrue(effectEntered.await(5, TimeUnit.SECONDS));

            var lifecycle = new JdbcDeviceTrustLifecycleRepository(unitOfWork);
            var revokeFuture = executor.submit(() -> {
                revocationStarted.countDown();
                return unitOfWork.execute(TENANT, () -> lifecycle.transition(TENANT, device.id(), 1,
                        DeviceTrustStatus.TRUSTED, DeviceTrustStatus.REVOKED, NOW));
            });
            assertTrue(revocationStarted.await(5, TimeUnit.SECONDS));
            Thread.sleep(200);
            assertFalse(revokeFuture.isDone(),
                    "Revocation must wait while the inbound event holds FOR SHARE on the trust row");

            allowEffectCommit.countDown();
            assertEquals("committed", eventFuture.get(5, TimeUnit.SECONDS));
            assertTrue(revokeFuture.get(5, TimeUnit.SECONDS));

            assertThrows(SecurityException.class,
                    () -> gate.execute(session, "tls-exporter:lock-test", () -> "must not run"));
        } finally {
            allowEffectCommit.countDown();
            executor.shutdownNow();
        }
    }


    @Test
    void gatewaySigningKeysAreTenantScopedAndLifecycleAudited() throws Exception {
        var pair = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        byte[] spki = pair.getPublic().getEncoded();
        String fingerprint = "sha256:" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(spki));
        var registry = new JdbcGatewayKeyRegistry(unitOfWork);
        unitOfWork.execute(TENANT, () -> {
            registry.register(TENANT, "gateway-west", "signing-1", 1, fingerprint,
                    "Ed25519", spki, NOW.minusSeconds(10), null, "operator:17", "initial gateway enrollment");
            return null;
        });

        var resolved = unitOfWork.execute(TENANT,
                () -> registry.findForEvent(TENANT, "gateway-west", "signing-1", 1).orElseThrow());
        assertTrue(resolved.trustedAt(NOW));
        assertArrayEquals(pair.getPublic().getEncoded(), resolved.publicKey().getEncoded());
        assertTrue(unitOfWork.execute(OTHER,
                () -> registry.findForEvent(OTHER, "gateway-west", "signing-1", 1).isEmpty()));

        unitOfWork.execute(TENANT, () -> {
            assertTrue(registry.transition(TENANT, "gateway-west", "signing-1", 1,
                    "TRUSTED", "SUSPENDED", NOW, "operator:18", "gateway maintenance"));
            assertFalse(registry.transition(TENANT, "gateway-west", "signing-1", 1,
                    "TRUSTED", "REVOKED", NOW, "operator:18", "stale compare-and-set"));
            assertFalse(registry.transition(TENANT, "gateway-west", "signing-1", 1,
                    "REVOKED", "TRUSTED", NOW, "operator:18", "must never resurrect revoked key"));
            return null;
        });
        var suspended = unitOfWork.execute(TENANT,
                () -> registry.findForEvent(TENANT, "gateway-west", "signing-1", 1).orElseThrow());
        assertFalse(suspended.trustedAt(NOW));
    }

    @Test
    void gatewayKeyFingerprintMustMatchStoredPublicKeyBytes() throws Exception {
        var pair = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        var registry = new JdbcGatewayKeyRegistry(unitOfWork);
        assertThrows(IllegalArgumentException.class, () -> unitOfWork.execute(TENANT, () -> {
            registry.register(TENANT, "gateway-bad", "signing-1", 1, "sha256:" + "0".repeat(64),
                    "Ed25519", pair.getPublic().getEncoded(), NOW, null, "operator:1", "bad fingerprint");
            return null;
        }));
    }


    @Test
    void gatewayKeyRevocationSerializesAgainstInboundEventEffect() throws Exception {
        AccessDevice device = activeDevice();
        var pair = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        byte[] spki = pair.getPublic().getEncoded();
        String fingerprint = "sha256:" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(spki));
        var gateways = new JdbcGatewayKeyRegistry(unitOfWork);
        unitOfWork.execute(TENANT, () -> {
            devices.save(TENANT, device);
            bindings.insert(TENANT, trustedBinding(device.id(), 1));
            gateways.register(TENANT, "gateway-lock", "key-1", 1, fingerprint, "Ed25519",
                    spki, NOW.minusSeconds(10), null, "operator:1", "integration setup");
            return null;
        });
        var session = new VerifiedDeviceSession(TENANT, device.id(), 1,
                new DeviceKeyFingerprint("sha256:" + String.format("%064x", 1)),
                "gateway-session:lock", "tls-exporter:gateway-lock", NOW.minusSeconds(5),
                NOW.plusSeconds(300), new tech.kayys.numou.accesscontrol.application.port.GatewayKeySessionIdentity(
                        "gateway-lock", "key-1", 1));
        var gate = new ExecuteAuthenticatedDeviceEvent(devices, gateways, unitOfWork,
                java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC));
        var entered = new CountDownLatch(1);
        var release = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var event = executor.submit(() -> gate.execute(session, "tls-exporter:gateway-lock", () -> {
                entered.countDown();
                try {
                    if (!release.await(5, TimeUnit.SECONDS)) throw new IllegalStateException("Timed out");
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt(); throw new IllegalStateException(e);
                }
                return "committed";
            }));
            assertTrue(entered.await(5, TimeUnit.SECONDS));
            var revoke = executor.submit(() -> unitOfWork.execute(TENANT, () ->
                    gateways.transition(TENANT, "gateway-lock", "key-1", 1,
                            "TRUSTED", "REVOKED", NOW, "operator:2", "gateway compromised")));
            Thread.sleep(200);
            assertFalse(revoke.isDone(), "Gateway revocation must wait for the in-flight event trust lock");
            release.countDown();
            assertEquals("committed", event.get(5, TimeUnit.SECONDS));
            assertTrue(revoke.get(5, TimeUnit.SECONDS));
            assertThrows(SecurityException.class,
                    () -> gate.execute(session, "tls-exporter:gateway-lock", () -> "must not run"));
        } finally {
            release.countDown(); executor.shutdownNow();
        }
    }


    @Test
    void gatewayEnrollmentChallengeIsTenantBoundAndConsumedOnce() {
        var challenge = tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge.issue(
                TENANT, UUID.randomUUID(), "gateway-enroll", "signing-1", 1,
                "sha256:" + "a".repeat(64), "Ed25519", new byte[44],
                "operator:enroll", "vault-ref:tenant-nonce", "sha256:" + "b".repeat(64),
                NOW.minusSeconds(5), NOW.plusSeconds(90));
        var repository = new JdbcGatewayEnrollmentChallengeRepository(unitOfWork);
        unitOfWork.execute(TENANT, () -> { repository.insert(challenge); return null; });
        assertTrue(unitOfWork.execute(TENANT,
                () -> repository.find(TENANT, challenge.id()).isPresent()));
        assertTrue(unitOfWork.execute(OTHER,
                () -> repository.find(OTHER, challenge.id()).isEmpty()));
        assertTrue(unitOfWork.execute(TENANT,
                () -> repository.consumeIfPending(TENANT, challenge.id(), NOW)));
        assertFalse(unitOfWork.execute(TENANT,
                () -> repository.consumeIfPending(TENANT, challenge.id(), NOW)));
    }

    @Test
    void gatewayAttestationReplayGuardIsDurableTenantScopedAndIdempotent() throws Exception {
        var pair = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        byte[] spki = pair.getPublic().getEncoded();
        String fingerprint = "sha256:" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(spki));
        var registry = new JdbcGatewayKeyRegistry(unitOfWork);
        unitOfWork.execute(TENANT, () -> {
            registry.register(TENANT, "gateway-replay", "signing-1", 1, fingerprint,
                    "Ed25519", spki, NOW.minusSeconds(10), null, "operator:replay", "test enrollment");
            return null;
        });
        unitOfWork.execute(OTHER, () -> {
            registry.register(OTHER, "gateway-replay", "signing-1", 1, fingerprint,
                    "Ed25519", spki, NOW.minusSeconds(10), null, "operator:other", "other tenant enrollment");
            return null;
        });
        var guard = new JdbcGatewayAttestationReplayGuard(unitOfWork, unitOfWork,
                java.time.Duration.ofMinutes(10), java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC));
        UUID event = UUID.randomUUID();
        String assertion = "sha256:" + "c".repeat(64);
        assertEquals(tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.NEW,
                guard.claim(TENANT, "gateway-replay", "nonce-very-long-unique-123456789", event,
                        assertion, NOW.plusSeconds(60)));
        assertEquals(tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.SAME_ASSERTION,
                guard.claim(TENANT, "gateway-replay", "nonce-very-long-unique-123456789", event,
                        assertion, NOW.plusSeconds(60)));
        assertEquals(tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.REPLAY,
                guard.claim(TENANT, "gateway-replay", "nonce-very-long-unique-123456789", UUID.randomUUID(),
                        "sha256:" + "d".repeat(64), NOW.plusSeconds(60)));
        assertEquals(tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.NEW,
                guard.claim(OTHER, "gateway-replay", "nonce-very-long-unique-123456789", event,
                        assertion, NOW.plusSeconds(60)));
    }


    @Test
    void concurrentIdenticalGatewayAttestationsProduceOneNewClaimAndOneSafeRetry() throws Exception {
        var pair = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        byte[] spki = pair.getPublic().getEncoded();
        String fingerprint = "sha256:" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(spki));
        var registry = new JdbcGatewayKeyRegistry(unitOfWork);
        unitOfWork.execute(TENANT, () -> {
            registry.register(TENANT, "gateway-race", "signing-1", 1, fingerprint,
                    "Ed25519", spki, NOW.minusSeconds(10), null, "operator:race", "test enrollment");
            return null;
        });
        var guard = new JdbcGatewayAttestationReplayGuard(unitOfWork, unitOfWork,
                java.time.Duration.ofMinutes(10), java.time.Clock.fixed(NOW, java.time.ZoneOffset.UTC));
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        UUID event = UUID.randomUUID();
        String nonce = "same-random-nonce-12345678901234567890";
        String digest = "sha256:" + "e".repeat(64);
        try {
            var first = executor.submit(() -> { assertTrue(start.await(5, TimeUnit.SECONDS)); return guard.claim(
                    TENANT, "gateway-race", nonce, event, digest, NOW.plusSeconds(60)); });
            var second = executor.submit(() -> { assertTrue(start.await(5, TimeUnit.SECONDS)); return guard.claim(
                    TENANT, "gateway-race", nonce, event, digest, NOW.plusSeconds(60)); });
            start.countDown();
            var a = first.get(10, TimeUnit.SECONDS);
            var b = second.get(10, TimeUnit.SECONDS);
            assertTrue((a == tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.NEW
                    && b == tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.SAME_ASSERTION)
                    || (b == tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.NEW
                    && a == tech.kayys.numou.accesscontrol.application.port.GatewayAttestationReplayGuard.ClaimResult.SAME_ASSERTION));
        } finally { executor.shutdownNow(); }
    }


    @Test
    void failedGatewayKeyRegistrationRollsBackChallengeConsumption() throws Exception {
        var pair = java.security.KeyPairGenerator.getInstance("Ed25519").generateKeyPair();
        byte[] spki = pair.getPublic().getEncoded();
        String fingerprint = "sha256:" + java.util.HexFormat.of().formatHex(
                java.security.MessageDigest.getInstance("SHA-256").digest(spki));
        var registry = new JdbcGatewayKeyRegistry(unitOfWork);
        unitOfWork.execute(TENANT, () -> {
            registry.register(TENANT, "gateway-atomic", "signing-1", 1, fingerprint,
                    "Ed25519", spki, NOW.minusSeconds(10), null, "operator:1", "initial enrollment");
            return null;
        });
        var challenge = tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge.issue(
                TENANT, UUID.randomUUID(), "gateway-atomic", "signing-1", 1, fingerprint,
                "Ed25519", spki, "operator:2", "vault-ref:atomic", "sha256:" + "b".repeat(64),
                NOW.minusSeconds(5), NOW.plusSeconds(90));
        var challenges = new JdbcGatewayEnrollmentChallengeRepository(unitOfWork);
        unitOfWork.execute(TENANT, () -> { challenges.insert(challenge); return null; });
        assertThrows(IllegalStateException.class, () -> unitOfWork.execute(TENANT, () -> {
            assertTrue(challenges.consumeIfPending(TENANT, challenge.id(), NOW));
            registry.register(TENANT, "gateway-atomic", "signing-1", 1, fingerprint,
                    "Ed25519", spki, NOW, null, "operator:2", "should roll back");
            return null;
        }));
        assertEquals(tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallengeStatus.PENDING,
                unitOfWork.execute(TENANT, () -> challenges.find(TENANT, challenge.id()).orElseThrow().status()));
    }


    @Test
    void concurrentGatewayChallengeConsumptionHasExactlyOneWinner() throws Exception {
        var challenge = tech.kayys.numou.accesscontrol.domain.GatewayEnrollmentChallenge.issue(
                TENANT, UUID.randomUUID(), "gateway-consume-race", "signing-1", 1,
                "sha256:" + "a".repeat(64), "Ed25519", new byte[44],
                "operator:enroll", "vault-ref:race", "sha256:" + "b".repeat(64),
                NOW.minusSeconds(5), NOW.plusSeconds(90));
        var repository = new JdbcGatewayEnrollmentChallengeRepository(unitOfWork);
        unitOfWork.execute(TENANT, () -> { repository.insert(challenge); return null; });
        var start = new CountDownLatch(1);
        var executor = Executors.newFixedThreadPool(2);
        try {
            var a = executor.submit(() -> { assertTrue(start.await(5, TimeUnit.SECONDS)); return unitOfWork.execute(
                    TENANT, () -> repository.consumeIfPending(TENANT, challenge.id(), NOW)); });
            var b = executor.submit(() -> { assertTrue(start.await(5, TimeUnit.SECONDS)); return unitOfWork.execute(
                    TENANT, () -> repository.consumeIfPending(TENANT, challenge.id(), NOW)); });
            start.countDown();
            assertNotEquals(a.get(10, TimeUnit.SECONDS), b.get(10, TimeUnit.SECONDS));
        } finally { executor.shutdownNow(); }
    }


    @Test
    void gatewayEnrollmentNonceVaultPersistsOnlyTenantBoundCiphertext() throws Exception {
        var vault = new JdbcGatewayEnrollmentNonceVault(unitOfWork, unitOfWork,
                new TestGatewayEnrollmentNonceProtector());
        byte[] nonce = new byte[32];
        new java.security.SecureRandom().nextBytes(nonce);
        String reference = vault.store(TENANT, nonce, NOW.plusSeconds(90));
        var resolved = vault.resolve(TENANT, reference, NOW).orElseThrow();
        assertArrayEquals(nonce, resolved);
        assertTrue(vault.resolve(OTHER, reference, NOW).isEmpty());
        assertTrue(vault.resolve(TENANT, reference, NOW.plusSeconds(91)).isEmpty());
        unitOfWork.execute(TENANT, () -> {
            try (var statement = unitOfWork.currentConnection(TENANT).prepareStatement(
                    "SELECT ciphertext FROM access_control_gateway_enrollment_nonce_vault WHERE tenant_id=? AND nonce_reference=?")) {
                statement.setObject(1, TENANT.value());
                statement.setString(2, reference);
                try (var rows = statement.executeQuery()) {
                    assertTrue(rows.next());
                    assertFalse(java.util.Arrays.equals(nonce, rows.getBytes(1)));
                }
            } catch (Exception e) { throw new IllegalStateException(e); }
            return null;
        });
        java.util.Arrays.fill(nonce, (byte) 0);
        java.util.Arrays.fill(resolved, (byte) 0);
    }

    private AccessDevice activeDevice() {
        return AccessDevice.draft(AccessDeviceId.generate(), FacilityId.generate(), "North lobby controller",
                Set.of(DeviceCapability.CONTROLLER, DeviceCapability.DOOR_SENSOR), Set.of()).activate();
    }

    private DeviceTrustBinding trustedBinding(AccessDeviceId deviceId, long generation) {
        return DeviceTrustBinding.pending(deviceId, new DeviceKeyReference("kms://access/device/" + generation),
                new DeviceKeyFingerprint("sha256:" + String.format("%064x", generation)),
                generation, NOW.minusSeconds(60), null).trust();
    }

    private static void applyMigration(Statement statement, String resource) throws Exception {
        String sql;
        try (InputStream input = JdbcAccessDeviceRepositoryPostgresTest.class.getResourceAsStream(resource)) {
            assertNotNull(input, "Missing migration " + resource);
            sql = new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
        for (String command : sql.split(";")) {
            if (!command.isBlank()) statement.execute(command);
        }
    }


    private static void applyMigrationAsScript(Statement statement, String resource) throws Exception {
        try (InputStream input = JdbcAccessDeviceRepositoryPostgresTest.class.getResourceAsStream(resource)) {
            assertNotNull(input, "Missing migration " + resource);
            statement.execute(new String(input.readAllBytes(), StandardCharsets.UTF_8));
        }
    }


    private static final class TestGatewayEnrollmentNonceProtector
            implements tech.kayys.numou.accesscontrol.application.port.GatewayEnrollmentNonceProtector {
        private final byte[] key = new byte[32];
        private final java.security.SecureRandom random = new java.security.SecureRandom();
        private TestGatewayEnrollmentNonceProtector() { random.nextBytes(key); }
        @Override public tech.kayys.numou.accesscontrol.application.port.GatewayEnrollmentNonceProtector.EncryptedNonce encrypt(TenantId tenant, String reference, byte[] plaintext) {
            try {
                byte[] iv = new byte[12]; random.nextBytes(iv);
                var cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, new javax.crypto.spec.SecretKeySpec(key, "AES"),
                        new javax.crypto.spec.GCMParameterSpec(128, iv));
                cipher.updateAAD((tenant.value() + ":" + reference).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                byte[] encrypted = cipher.doFinal(plaintext);
                byte[] combined = new byte[iv.length + encrypted.length];
                System.arraycopy(iv, 0, combined, 0, iv.length);
                System.arraycopy(encrypted, 0, combined, iv.length, encrypted.length);
                java.util.Arrays.fill(encrypted, (byte) 0);
                return new tech.kayys.numou.accesscontrol.application.port.GatewayEnrollmentNonceProtector.EncryptedNonce("test-kms-key:v1", combined);
            } catch (Exception e) { throw new IllegalStateException(e); }
        }
        @Override public byte[] decrypt(TenantId tenant, String reference, String keyReference, byte[] ciphertext) {
            try {
                if (!"test-kms-key:v1".equals(keyReference) || ciphertext.length < 28)
                    throw new SecurityException("Invalid test envelope");
                byte[] iv = java.util.Arrays.copyOfRange(ciphertext, 0, 12);
                byte[] encrypted = java.util.Arrays.copyOfRange(ciphertext, 12, ciphertext.length);
                var cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
                cipher.init(javax.crypto.Cipher.DECRYPT_MODE, new javax.crypto.spec.SecretKeySpec(key, "AES"),
                        new javax.crypto.spec.GCMParameterSpec(128, iv));
                cipher.updateAAD((tenant.value() + ":" + reference).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                return cipher.doFinal(encrypted);
            } catch (Exception e) { throw new SecurityException("Test nonce envelope authentication failed", e); }
        }
    }

    private Connection adminConnection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }
}
