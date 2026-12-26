package tech.kayys.numou.accesscontrol.adapter.postgres;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.postgresql.ds.PGSimpleDataSource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import tech.kayys.numou.accesscontrol.application.port.*;
import tech.kayys.numou.accesscontrol.application.usecase.ExecuteAuthenticatedDeviceEvent;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.accesscontrol.domain.event.ControllerAccessAcknowledged;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import tech.kayys.numou.reliability.adapter.postgres.JdbcInboxCompletionAdapter;

import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** PostgreSQL proof that device-session validation, event effects and inbox completion share one transaction. */
@Testcontainers(disabledWithoutDocker = true)
class JdbcAccessInboundEventTransactionPostgresTest {
    @Container
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>("postgres:16-alpine")
            .withDatabaseName("access_control")
            .withUsername("access_control")
            .withPassword("access_control");

    private static final UUID TENANT = UUID.fromString("a8f1c1a2-7d31-4d2c-8c51-8d14e9a81234");
    private static final UUID DEVICE = UUID.fromString("d8f1c1a2-7d31-4d2c-8c51-8d14e9a81234");
    private static final UUID CLAIM = UUID.fromString("7e0f1d3a-5f8c-4e73-a0e2-3b5c7d9f1a20");
    private static final String EVENT_KEY = TENANT + ":access-control:event-1";
    private static final Instant NOW = Instant.parse("2026-12-26T00:00:00Z");
    private static final DeviceKeyFingerprint FINGERPRINT = new DeviceKeyFingerprint("sha256:" + "a".repeat(64));
    private static final VerifiedDeviceSession SESSION = new VerifiedDeviceSession(
            TenantId.of(TENANT), AccessDeviceId.of(DEVICE), 7, FINGERPRINT,
            "session:integration", "tls-exporter:integration", NOW.minusSeconds(10), NOW.plusSeconds(300));
    private JdbcAccessInboundEventTransaction transaction;
    private DeviceTrustStatus trustStatus = DeviceTrustStatus.TRUSTED;

    @BeforeEach
    void prepare() throws Exception {
        try (Connection connection = connection(); Statement statement = connection.createStatement()) {
            statement.execute("DROP TABLE IF EXISTS access_event_effect");
            statement.execute("DROP TABLE IF EXISTS platform_inbox");
            statement.execute("CREATE TABLE access_event_effect(event_id uuid PRIMARY KEY, tenant_id uuid NOT NULL)");
            statement.execute("""
                CREATE TABLE platform_inbox(
                    entry_id uuid PRIMARY KEY, event_id text NOT NULL UNIQUE,
                    event_type text NOT NULL, received_at timestamptz NOT NULL,
                    handled boolean NOT NULL DEFAULT false, processing_token uuid, locked_until timestamptz
                )
                """);
        }
        seedInbox(CLAIM);
        var dataSource = new PGSimpleDataSource();
        dataSource.setUrl(POSTGRES.getJdbcUrl());
        dataSource.setUser(POSTGRES.getUsername());
        dataSource.setPassword(POSTGRES.getPassword());
        var unitOfWork = new JdbcAccessControlUnitOfWork(dataSource);
        JdbcAccessInboundEventHandler handler = (tenantId, event, connection) -> {
            var acknowledgement = (ControllerAccessAcknowledged) event;
            try (PreparedStatement insert = connection.prepareStatement(
                    "INSERT INTO access_event_effect(event_id, tenant_id) VALUES (?, ?)")) {
                insert.setObject(1, acknowledgement.eventId());
                insert.setObject(2, tenantId.value());
                insert.executeUpdate();
            }
        };
        var device = AccessDevice.draft(AccessDeviceId.of(DEVICE), FacilityId.of(UUID.randomUUID()),
                "Controller", Set.of(DeviceCapability.CONTROLLER), Set.of()).activate();
        DeviceSessionTrustStateRepository trustStates = (tenantId, deviceId, generation) ->
                Optional.of(new DeviceSessionTrustState(device, DeviceTrustBinding.restore(
                        deviceId, new DeviceKeyReference("kms://device/key/7"), FINGERPRINT,
                        7, trustStatus, NOW.minusSeconds(30), null)));
        var gate = new ExecuteAuthenticatedDeviceEvent(trustStates, unitOfWork,
                Clock.fixed(NOW, ZoneOffset.UTC));
        transaction = new JdbcAccessInboundEventTransaction(
                unitOfWork, handler, new JdbcInboxCompletionAdapter(), gate);
    }

    @Test
    void domainEffectAndInboxCompletionCommitTogetherAfterTrustValidation() throws Exception {
        transaction.applyAndComplete(TenantId.of(TENANT), EVENT_KEY, CLAIM, event(), SESSION,
                "tls-exporter:integration");
        assertThat(effectExists()).isTrue();
        assertThat(inboxHandled()).isTrue();
    }

    @Test
    void lostClaimRollsBackDomainEffect() throws Exception {
        assertThatThrownBy(() -> transaction.applyAndComplete(
                TenantId.of(TENANT), EVENT_KEY, UUID.randomUUID(), event(), SESSION,
                "tls-exporter:integration"))
                .isInstanceOf(JdbcAccessInboundEventTransaction.InboxClaimLostException.class);
        assertThat(effectExists()).isFalse();
        assertThat(inboxHandled()).isFalse();
    }

    @Test
    void revokedExistingSessionCannotApplyEffectOrCompleteInbox() throws Exception {
        trustStatus = DeviceTrustStatus.REVOKED;
        assertThatThrownBy(() -> transaction.applyAndComplete(
                TenantId.of(TENANT), EVENT_KEY, CLAIM, event(), SESSION, "tls-exporter:integration"))
                .isInstanceOf(SecurityException.class);
        assertThat(effectExists()).isFalse();
        assertThat(inboxHandled()).isFalse();
    }

    private ControllerAccessAcknowledged event() {
        Instant now = NOW;
        return new ControllerAccessAcknowledged(UUID.fromString("b8f1c1a2-7d31-4d2c-8c51-8d14e9a81234"),
                TENANT, UUID.randomUUID(), DEVICE, "controller-event-1", "ACKNOWLEDGED",
                "correlation-1", now.minusSeconds(1), now);
    }

    private void seedInbox(UUID token) throws Exception {
        try (Connection connection = connection();
             PreparedStatement insert = connection.prepareStatement("""
                INSERT INTO platform_inbox(entry_id,event_id,event_type,received_at,handled,processing_token,locked_until)
                VALUES (?,?,?,?,false,?, now() + interval '5 minutes')
                """)) {
            insert.setObject(1, UUID.randomUUID());
            insert.setString(2, EVENT_KEY);
            insert.setString(3, ControllerAccessAcknowledged.TYPE);
            insert.setTimestamp(4, java.sql.Timestamp.from(Instant.now()));
            insert.setObject(5, token);
            insert.executeUpdate();
        }
    }

    private Connection connection() throws Exception {
        return DriverManager.getConnection(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword());
    }

    private boolean effectExists() throws Exception {
        try (Connection connection = connection(); Statement statement = connection.createStatement();
             ResultSet rows = statement.executeQuery("SELECT count(*) FROM access_event_effect")) {
            rows.next();
            return rows.getLong(1) == 1;
        }
    }

    private boolean inboxHandled() throws Exception {
        try (Connection connection = connection();
             PreparedStatement query = connection.prepareStatement("SELECT handled FROM platform_inbox WHERE event_id=?")) {
            query.setString(1, EVENT_KEY);
            try (ResultSet rows = query.executeQuery()) { rows.next(); return rows.getBoolean(1); }
        }
    }
}
