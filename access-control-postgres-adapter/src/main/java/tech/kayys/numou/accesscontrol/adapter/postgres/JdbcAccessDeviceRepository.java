package tech.kayys.numou.accesscontrol.adapter.postgres;

import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Arrays;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;
import tech.kayys.numou.accesscontrol.application.port.AccessDeviceRepository;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustState;
import tech.kayys.numou.accesscontrol.application.port.DeviceSessionTrustStateRepository;
import tech.kayys.numou.accesscontrol.domain.AccessDevice;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceId;
import tech.kayys.numou.accesscontrol.domain.AccessDeviceStatus;
import tech.kayys.numou.accesscontrol.domain.CredentialPresentationMode;
import tech.kayys.numou.accesscontrol.domain.DeviceCapability;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyFingerprint;
import tech.kayys.numou.accesscontrol.domain.DeviceKeyReference;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustBinding;
import tech.kayys.numou.accesscontrol.domain.DeviceTrustStatus;
import tech.kayys.numou.accesscontrol.domain.FacilityId;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/**
 * PostgreSQL adapter for canonical device registration and key-trust state.
 * Every operation requires the caller's tenant-bound JDBC unit of work.
 */
public final class JdbcAccessDeviceRepository
        implements AccessDeviceRepository, DeviceSessionTrustStateRepository {
    private final JdbcAccessControlUnitOfWork unitOfWork;

    public JdbcAccessDeviceRepository(JdbcAccessControlUnitOfWork unitOfWork) {
        this.unitOfWork = java.util.Objects.requireNonNull(unitOfWork);
    }

    @Override
    public void save(TenantId tenantId, AccessDevice device) {
        java.util.Objects.requireNonNull(device);
        var connection = unitOfWork.currentConnection(tenantId);
        try (var statement = connection.prepareStatement("""
                INSERT INTO access_control_device
                  (tenant_id, device_id, facility_id, name, capabilities, presentation_modes, status, updated_at)
                VALUES (?, ?, ?, ?, ?, ?, ?, clock_timestamp())
                ON CONFLICT (tenant_id, device_id) DO UPDATE SET
                  facility_id = EXCLUDED.facility_id,
                  name = EXCLUDED.name,
                  capabilities = EXCLUDED.capabilities,
                  presentation_modes = EXCLUDED.presentation_modes,
                  status = EXCLUDED.status,
                  updated_at = clock_timestamp()
                """)) {
            statement.setObject(1, tenantId.value());
            statement.setObject(2, device.id().value());
            statement.setObject(3, device.facilityId().value());
            statement.setString(4, device.name());
            statement.setArray(5, connection.createArrayOf("text",
                    device.capabilities().stream().map(Enum::name).toArray(String[]::new)));
            statement.setArray(6, connection.createArrayOf("text",
                    device.presentationModes().stream().map(Enum::name).toArray(String[]::new)));
            statement.setString(7, device.status().name());
            statement.executeUpdate();
        } catch (SQLException failure) {
            throw new IllegalStateException("Failed to persist access device registration", failure);
        }
    }

    @Override
    public Optional<AccessDevice> find(TenantId tenantId, AccessDeviceId deviceId) {
        var connection = unitOfWork.currentConnection(tenantId);
        try (var statement = connection.prepareStatement("""
                SELECT device_id, facility_id, name, capabilities, presentation_modes, status
                FROM access_control_device
                WHERE tenant_id = ? AND device_id = ?
                """)) {
            statement.setObject(1, tenantId.value());
            statement.setObject(2, deviceId.value());
            try (ResultSet rows = statement.executeQuery()) {
                return rows.next() ? Optional.of(readDevice(rows)) : Optional.empty();
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Failed to load access device registration", failure);
        }
    }

    @Override
    public Optional<DeviceSessionTrustState> find(TenantId tenantId, AccessDeviceId deviceId,
                                                    long keyGeneration) {
        return findState(tenantId, deviceId, keyGeneration, false);
    }

    @Override
    public Optional<DeviceSessionTrustState> findForEvent(TenantId tenantId, AccessDeviceId deviceId,
                                                           long keyGeneration) {
        return findState(tenantId, deviceId, keyGeneration, true);
    }

    private Optional<DeviceSessionTrustState> findState(TenantId tenantId, AccessDeviceId deviceId,
            long keyGeneration, boolean lockForEvent) {
        if (keyGeneration < 1) throw new IllegalArgumentException("Key generation must be positive");
        var connection = unitOfWork.currentConnection(tenantId);
        String sql = """
                SELECT d.device_id, d.facility_id, d.name, d.capabilities, d.presentation_modes, d.status,
                       b.key_reference, b.key_fingerprint, b.key_generation, b.status AS binding_status,
                       b.valid_from, b.expires_at
                FROM access_control_device d
                JOIN access_control_device_trust_binding b
                  ON b.tenant_id = d.tenant_id AND b.device_id = d.device_id
                WHERE d.tenant_id = ? AND d.device_id = ? AND b.key_generation = ?
                """ + (lockForEvent ? " FOR SHARE OF d, b" : "");
        try (var statement = connection.prepareStatement(sql)) {
            statement.setObject(1, tenantId.value());
            statement.setObject(2, deviceId.value());
            statement.setLong(3, keyGeneration);
            try (ResultSet rows = statement.executeQuery()) {
                if (!rows.next()) return Optional.empty();
                AccessDevice device = readDevice(rows);
                Timestamp expiry = rows.getTimestamp("expires_at");
                DeviceTrustBinding binding = DeviceTrustBinding.restore(
                        deviceId,
                        new DeviceKeyReference(rows.getString("key_reference")),
                        new DeviceKeyFingerprint(rows.getString("key_fingerprint")),
                        rows.getLong("key_generation"),
                        DeviceTrustStatus.valueOf(rows.getString("binding_status")),
                        rows.getTimestamp("valid_from").toInstant(),
                        expiry == null ? null : expiry.toInstant());
                return Optional.of(new DeviceSessionTrustState(device, binding));
            }
        } catch (SQLException failure) {
            throw new IllegalStateException("Failed to resolve device session trust state", failure);
        }
    }

    private static AccessDevice readDevice(ResultSet rows) throws SQLException {
        String[] capabilityNames = (String[]) rows.getArray("capabilities").getArray();
        String[] modeNames = (String[]) rows.getArray("presentation_modes").getArray();
        Set<DeviceCapability> capabilities = Arrays.stream(capabilityNames)
                .map(DeviceCapability::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(DeviceCapability.class)));
        Set<CredentialPresentationMode> modes = Arrays.stream(modeNames)
                .map(CredentialPresentationMode::valueOf)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(CredentialPresentationMode.class)));
        return AccessDevice.restore(
                AccessDeviceId.of(rows.getObject("device_id", java.util.UUID.class)),
                FacilityId.of(rows.getObject("facility_id", java.util.UUID.class)),
                rows.getString("name"), capabilities, modes,
                AccessDeviceStatus.valueOf(rows.getString("status")));
    }
}
