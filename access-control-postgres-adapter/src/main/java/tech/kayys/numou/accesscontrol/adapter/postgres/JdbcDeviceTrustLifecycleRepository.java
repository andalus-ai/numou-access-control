package tech.kayys.numou.accesscontrol.adapter.postgres;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.DeviceTrustLifecycleRepository;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** PostgreSQL compare-and-set trust transitions and append-only provenance. */
public final class JdbcDeviceTrustLifecycleRepository implements DeviceTrustLifecycleRepository {
    private final JdbcAccessControlUnitOfWork unitOfWork;

    public JdbcDeviceTrustLifecycleRepository(JdbcAccessControlUnitOfWork unitOfWork) {
        this.unitOfWork = java.util.Objects.requireNonNull(unitOfWork);
    }

    @Override
    public Optional<DeviceTrustBinding> find(TenantId tenantId, AccessDeviceId deviceId, long generation) {
        if (generation < 1) throw new IllegalArgumentException("Generation must be positive");
        var connection = unitOfWork.currentConnection(tenantId);
        try (var statement = connection.prepareStatement("""
                SELECT key_reference, key_fingerprint, key_generation, status, valid_from, expires_at
                  FROM access_control_device_trust_binding
                 WHERE tenant_id = ? AND device_id = ? AND key_generation = ?
                """)) {
            statement.setObject(1, tenantId.value());
            statement.setObject(2, deviceId.value());
            statement.setLong(3, generation);
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(map(deviceId, rows)) : Optional.empty();
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Failed to load device key lifecycle state", failure);
        }
    }

    @Override
    public Optional<DeviceTrustBinding> findCurrentForRotation(TenantId tenantId, AccessDeviceId deviceId) {
        var connection = unitOfWork.currentConnection(tenantId);
        try (var statement = connection.prepareStatement("""
                SELECT key_reference, key_fingerprint, key_generation, status, valid_from, expires_at
                  FROM access_control_device_trust_binding
                 WHERE tenant_id = ? AND device_id = ? AND status IN ('TRUSTED', 'SUSPENDED')
                 ORDER BY key_generation DESC
                 LIMIT 1
                 FOR UPDATE
                """)) {
            statement.setObject(1, tenantId.value());
            statement.setObject(2, deviceId.value());
            try (var rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(map(deviceId, rows)) : Optional.empty();
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Failed to load current trusted device key", failure);
        }
    }

    @Override
    public boolean transition(TenantId tenantId, AccessDeviceId deviceId, long generation,
            DeviceTrustStatus expectedStatus, DeviceTrustStatus nextStatus, java.time.Instant changedAt) {
        if (generation < 1) throw new IllegalArgumentException("Generation must be positive");
        if (expectedStatus == nextStatus) throw new IllegalArgumentException("Trust status must change");
        var connection = unitOfWork.currentConnection(tenantId);
        try (var statement = connection.prepareStatement("""
                UPDATE access_control_device_trust_binding
                   SET status = ?
                 WHERE tenant_id = ? AND device_id = ? AND key_generation = ? AND status = ?
                """)) {
            statement.setString(1, nextStatus.name());
            statement.setObject(2, tenantId.value());
            statement.setObject(3, deviceId.value());
            statement.setLong(4, generation);
            statement.setString(5, expectedStatus.name());
            return statement.executeUpdate() == 1;
        } catch (SQLException failure) {
            throw new IllegalStateException("Failed to transition device key trust state", failure);
        }
    }

    @Override
    public void append(DeviceTrustLifecycleAudit audit) {
        var connection = unitOfWork.currentConnection(audit.tenantId());
        try (var statement = connection.prepareStatement("""
                INSERT INTO access_control_device_trust_lifecycle_audit
                  (audit_id, tenant_id, device_id, actor_reference, action,
                   previous_generation, previous_status, resulting_generation,
                   resulting_status, occurred_at, reason)
                VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            statement.setObject(1, audit.id());
            statement.setObject(2, audit.tenantId().value());
            statement.setObject(3, audit.deviceId().value());
            statement.setString(4, audit.actorReference());
            statement.setString(5, audit.action().name());
            if (audit.previousGeneration() == null) statement.setNull(6, java.sql.Types.BIGINT);
            else statement.setLong(6, audit.previousGeneration());
            if (audit.previousStatus() == null) statement.setNull(7, java.sql.Types.VARCHAR);
            else statement.setString(7, audit.previousStatus().name());
            statement.setLong(8, audit.resultingGeneration());
            statement.setString(9, audit.resultingStatus().name());
            statement.setTimestamp(10, Timestamp.from(audit.occurredAt()));
            statement.setString(11, audit.reason());
            statement.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("Failed to append device trust lifecycle audit", failure);
        }
    }

    private static DeviceTrustBinding map(AccessDeviceId deviceId, java.sql.ResultSet row) throws SQLException {
        Timestamp expiry = row.getTimestamp("expires_at");
        return DeviceTrustBinding.restore(deviceId,
                new DeviceKeyReference(row.getString("key_reference")),
                new DeviceKeyFingerprint(row.getString("key_fingerprint")),
                row.getLong("key_generation"),
                DeviceTrustStatus.valueOf(row.getString("status")),
                row.getTimestamp("valid_from").toInstant(),
                expiry == null ? null : expiry.toInstant());
    }
}
