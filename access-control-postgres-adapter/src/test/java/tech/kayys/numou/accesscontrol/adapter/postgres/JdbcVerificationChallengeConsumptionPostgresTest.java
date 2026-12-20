package tech.kayys.numou.accesscontrol.adapter.postgres;

import static org.junit.jupiter.api.Assertions.*;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import javax.sql.DataSource;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tech.kayys.numou.accesscontrol.application.port.VerificationChallengeConsumptionPort;
import tech.kayys.numou.accesscontrol.application.port.VerificationChallengeConsumptionPort.ConsumeVerificationChallenge;
import tech.kayys.numou.accesscontrol.application.port.VerificationChallengeConsumptionPort.ConsumptionResult;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/**
 * Exercises the real PostgreSQL row locks, unique constraints, transaction
 * rollback and forced RLS using a non-owner application role.
 */
@Testcontainers(disabledWithoutDocker = true)
class JdbcVerificationChallengeConsumptionPostgresTest {
    @Container
    private static final PostgreSQLContainer<?> POSTGRES =
        new PostgreSQLContainer<>("postgres:16-alpine");

    private static DataSource adminDataSource;
    private static DataSource applicationDataSource;

    @BeforeAll
    static void initializeDatabase() throws Exception {
        PGSimpleDataSource admin = new PGSimpleDataSource();
        admin.setURL(POSTGRES.getJdbcUrl());
        admin.setUser(POSTGRES.getUsername());
        admin.setPassword(POSTGRES.getPassword());
        adminDataSource = admin;

        try (Connection connection = adminDataSource.getConnection();
             Statement statement = connection.createStatement();
             var input = JdbcVerificationChallengeConsumptionPostgresTest.class
                 .getResourceAsStream("/db/migration/V3__verification_challenge_consumption.sql")) {
            String migration = new String(input.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)
                .replaceAll("(?m)^\\s*--.*$", "");
            for (String sql : migration.split(";")) {
                if (!sql.isBlank()) statement.execute(sql);
            }
            statement.execute("CREATE ROLE access_control_test LOGIN PASSWORD 'access_control_test' NOBYPASSRLS");
            statement.execute("GRANT USAGE ON SCHEMA public TO access_control_test");
            statement.execute("GRANT SELECT, INSERT, UPDATE, DELETE ON "
                + "access_control_verification_challenge, access_control_verification_assertion, "
                + "access_control_verification_consumption_idempotency TO access_control_test");
        }

        PGSimpleDataSource app = new PGSimpleDataSource();
        app.setURL(POSTGRES.getJdbcUrl());
        app.setUser("access_control_test");
        app.setPassword("access_control_test");
        applicationDataSource = app;
    }

    private JdbcAccessControlUnitOfWork unitOfWork;
    private JdbcVerificationChallengeConsumption adapter;

    @BeforeEach
    void resetTables() throws Exception {
        try (Connection connection = adminDataSource.getConnection();
             Statement statement = connection.createStatement()) {
            statement.execute("TRUNCATE access_control_verification_consumption_idempotency, "
                + "access_control_verification_assertion, access_control_verification_challenge");
        }
        unitOfWork = new JdbcAccessControlUnitOfWork(applicationDataSource);
        adapter = new JdbcVerificationChallengeConsumption(unitOfWork);
    }

    @Test
    void concurrentSameChallengeConsumeIsSerializedAndIdempotent() throws Exception {
        Fixture fixture = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        register(fixture);
        CountDownLatch ready = new CountDownLatch(2);
        CountDownLatch start = new CountDownLatch(1);
        try (var executor = Executors.newFixedThreadPool(2)) {
            List<java.util.concurrent.Future<ConsumptionResult>> futures = new ArrayList<>();
            for (int i = 0; i < 2; i++) {
                futures.add(executor.submit(() -> {
                    ready.countDown();
                    assertTrue(start.await(10, TimeUnit.SECONDS));
                    return unitOfWork.execute(fixture.tenant(), () -> adapter.consume(fixture.command(
                        "assertion-one", "same-key", "same-fingerprint", Instant.now())));
                }));
            }
            assertTrue(ready.await(10, TimeUnit.SECONDS));
            start.countDown();
            List<ConsumptionResult> results = List.of(
                futures.get(0).get(20, TimeUnit.SECONDS), futures.get(1).get(20, TimeUnit.SECONDS));
            assertEquals(1, results.stream().filter(r -> r == ConsumptionResult.CONSUMED).count());
            assertEquals(1, results.stream().filter(r -> r == ConsumptionResult.IDEMPOTENT_REPLAY).count());
        }
    }

    @Test
    void tenantWideIdempotencyKeyCannotBeReusedForAnotherChallenge() {
        Fixture first = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        Fixture second = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        register(first);
        register(second);
        assertEquals(ConsumptionResult.CONSUMED, consume(first, "assertion-one", "shared-key", "fingerprint-one"));
        assertEquals(ConsumptionResult.IDEMPOTENCY_CONFLICT,
            consume(second, "assertion-two", "shared-key", "fingerprint-two"));
    }

    @Test
    void sameChallengeKeyWithChangedFingerprintIsRejected() {
        Fixture fixture = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        register(fixture);
        assertEquals(ConsumptionResult.CONSUMED,
            consume(fixture, "assertion-original", "stable-key", "original-fingerprint"));
        assertEquals(ConsumptionResult.IDEMPOTENCY_CONFLICT,
            consume(fixture, "assertion-changed", "stable-key", "changed-fingerprint"));
    }

    @Test
    void assertionCannotBeConsumedByTwoDifferentChallenges() {
        Fixture first = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        Fixture second = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        register(first);
        register(second);
        assertEquals(ConsumptionResult.CONSUMED, consume(first, "same-assertion", "key-one", "fp-one"));
        assertEquals(ConsumptionResult.ASSERTION_REPLAY,
            consume(second, "same-assertion", "key-two", "fp-two"));
        assertEquals(ConsumptionResult.CONSUMED,
            consume(second, "new-assertion", "key-two", "fp-two"));
    }

    @Test
    void bindingMismatchAndExpiryNeverConsumeChallenge() {
        Fixture expired = fixture(Instant.now().minusSeconds(600), Instant.now().minusSeconds(300));
        register(expired);
        assertEquals(ConsumptionResult.EXPIRED,
            consume(expired, "assertion-expired", "expired-key", "expired-fp"));

        Fixture valid = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        register(valid);
        ConsumeVerificationChallenge wrongSubject = valid.command(
            "assertion-mismatch", "mismatch-key", "mismatch-fp", Instant.now());
        wrongSubject = new ConsumeVerificationChallenge(wrongSubject.tenantId(), wrongSubject.challengeId(),
            wrongSubject.attemptId(), wrongSubject.subjectKind(), "person:other", wrongSubject.factor(),
            wrongSubject.nonceDigest(), wrongSubject.assertionId(), wrongSubject.idempotencyKey(),
            wrongSubject.requestFingerprint(), wrongSubject.completedAt());
        ConsumeVerificationChallenge finalWrongSubject = wrongSubject;
        assertEquals(ConsumptionResult.BINDING_MISMATCH,
            unitOfWork.execute(valid.tenant(), () -> adapter.consume(finalWrongSubject)));
        assertEquals(ConsumptionResult.CONSUMED,
            consume(valid, "assertion-valid", "valid-key", "valid-fp"));
    }

    @Test
    void rollbackRestoresPendingChallengeAndIdempotencyClaim() {
        Fixture fixture = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        register(fixture);
        assertThrows(IllegalStateException.class, () -> unitOfWork.execute(fixture.tenant(), () -> {
            assertEquals(ConsumptionResult.CONSUMED,
                adapter.consume(fixture.command("assertion-rollback", "rollback-key", "rollback-fp", Instant.now())));
            throw new IllegalStateException("force rollback");
        }));
        assertEquals(ConsumptionResult.CONSUMED,
            consume(fixture, "assertion-after-rollback", "rollback-key", "rollback-fp"));
    }

    @Test
    void forcedRlsHidesOtherTenantRows() {
        Fixture fixture = fixture(Instant.now().minusSeconds(5), Instant.now().plusSeconds(300));
        register(fixture);
        TenantId otherTenant = TenantId.generate();
        assertEquals(ConsumptionResult.NOT_FOUND, unitOfWork.execute(otherTenant,
            () -> adapter.consume(fixture.command("assertion-cross-tenant", "cross-key", "cross-fp", Instant.now()))));
    }

    private void register(Fixture fixture) {
        try (Connection connection = adminDataSource.getConnection();
             var insert = connection.prepareStatement("""
                 INSERT INTO access_control_verification_challenge
                 (tenant_id, challenge_id, attempt_id, subject_kind, subject_reference, required_factor,
                  nonce_digest, provider_challenge_ref, issued_at, expires_at, status)
                 VALUES (?, ?, ?, 'PERSON', 'person:opaque', 'POSSESSION', ?, 'provider-ref', ?, ?, 'PENDING')
                 """)) {
            insert.setObject(1, fixture.tenant().value());
            insert.setObject(2, fixture.challengeId());
            insert.setObject(3, fixture.attemptId());
            insert.setString(4, fixture.nonceDigest());
            insert.setTimestamp(5, java.sql.Timestamp.from(fixture.issuedAt()));
            insert.setTimestamp(6, java.sql.Timestamp.from(fixture.expiresAt()));
            insert.executeUpdate();
        } catch (Exception failure) {
            throw new IllegalStateException(failure);
        }
    }

    private ConsumptionResult consume(Fixture fixture, String assertion, String key, String fingerprint) {
        return unitOfWork.execute(fixture.tenant(),
            () -> adapter.consume(fixture.command(assertion, key, fingerprint, Instant.now())));
    }

    private static Fixture fixture(Instant issuedAt, Instant expiresAt) {
        return new Fixture(TenantId.generate(), UUID.randomUUID(), UUID.randomUUID(),
            "sha256:" + UUID.randomUUID(), issuedAt, expiresAt);
    }

    private record Fixture(TenantId tenant, UUID challengeId, UUID attemptId, String nonceDigest,
                           Instant issuedAt, Instant expiresAt) {
        ConsumeVerificationChallenge command(String assertion, String key, String fingerprint, Instant at) {
            return new ConsumeVerificationChallenge(tenant, challengeId.toString(), attemptId.toString(),
                "PERSON", "person:opaque", "POSSESSION", nonceDigest, assertion, key, fingerprint, at);
        }
    }
}
