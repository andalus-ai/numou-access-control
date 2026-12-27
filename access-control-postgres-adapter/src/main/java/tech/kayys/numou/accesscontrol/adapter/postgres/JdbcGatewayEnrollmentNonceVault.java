package tech.kayys.numou.accesscontrol.adapter.postgres;

import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.Instant;
import java.util.Arrays;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import tech.kayys.numou.accesscontrol.application.port.DeviceEnrollmentTransaction;
import tech.kayys.numou.accesscontrol.application.port.GatewayEnrollmentNonceProtector;
import tech.kayys.numou.accesscontrol.application.port.GatewayEnrollmentNonceVault;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

/** Persists only KMS-protected nonce envelopes; plaintext nonce bytes never enter PostgreSQL. */
public final class JdbcGatewayEnrollmentNonceVault implements GatewayEnrollmentNonceVault {
    private final JdbcAccessControlUnitOfWork unitOfWork;
    private final DeviceEnrollmentTransaction transaction;
    private final GatewayEnrollmentNonceProtector protector;

    public JdbcGatewayEnrollmentNonceVault(JdbcAccessControlUnitOfWork unitOfWork,
            DeviceEnrollmentTransaction transaction, GatewayEnrollmentNonceProtector protector) {
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
        this.transaction = Objects.requireNonNull(transaction);
        this.protector = Objects.requireNonNull(protector);
    }

    @Override
    public String store(TenantId tenantId, byte[] nonce, Instant expiresAt) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(nonce);
        Objects.requireNonNull(expiresAt);
        if (nonce.length != 32) throw new IllegalArgumentException("Gateway enrollment nonce must be exactly 256 bits");
        String reference = "gateway-enrollment-nonce:" + UUID.randomUUID();
        GatewayEnrollmentNonceProtector.EncryptedNonce envelope =
                protector.encrypt(tenantId, reference, nonce);
        byte[] ciphertext = envelope.ciphertext();
        try {
            transaction.execute(tenantId, () -> {
                var connection = unitOfWork.currentConnection(tenantId);
                try (var statement = connection.prepareStatement("""
                        INSERT INTO access_control_gateway_enrollment_nonce_vault
                          (tenant_id, nonce_reference, key_reference, ciphertext, expires_at)
                        VALUES (?, ?, ?, ?, ?)
                        """)) {
                    statement.setObject(1, tenantId.value());
                    statement.setString(2, reference);
                    statement.setString(3, envelope.keyReference());
                    statement.setBytes(4, ciphertext);
                    statement.setTimestamp(5, Timestamp.from(expiresAt));
                    statement.executeUpdate();
                    return null;
                } catch (SQLException failure) {
                    throw new IllegalStateException("Failed to persist protected gateway enrollment nonce", failure);
                }
            });
            return reference;
        } finally {
            Arrays.fill(ciphertext, (byte) 0);
            envelope.destroy();
        }
    }

    @Override
    public Optional<byte[]> resolve(TenantId tenantId, String nonceReference, Instant now) {
        Objects.requireNonNull(tenantId);
        Objects.requireNonNull(nonceReference);
        Objects.requireNonNull(now);
        StoredEnvelope stored = transaction.execute(tenantId, () -> {
            var connection = unitOfWork.currentConnection(tenantId);
            try (var statement = connection.prepareStatement("""
                    SELECT key_reference, ciphertext
                      FROM access_control_gateway_enrollment_nonce_vault
                     WHERE tenant_id = ? AND nonce_reference = ? AND expires_at > ?
                    """)) {
                statement.setObject(1, tenantId.value());
                statement.setString(2, nonceReference);
                statement.setTimestamp(3, Timestamp.from(now));
                try (ResultSet rows = statement.executeQuery()) {
                    return rows.next() ? new StoredEnvelope(rows.getString("key_reference"),
                            rows.getBytes("ciphertext")) : null;
                }
            } catch (SQLException failure) {
                throw new IllegalStateException("Failed to load protected gateway enrollment nonce", failure);
            }
        });
        if (stored == null) return Optional.empty();
        byte[] plaintext = null;
        byte[] ciphertext = stored.ciphertext();
        try {
            plaintext = protector.decrypt(tenantId, nonceReference, stored.keyReference(), ciphertext);
            if (plaintext == null || plaintext.length != 32)
                throw new SecurityException("Protected gateway nonce has an invalid plaintext length");
            return Optional.of(plaintext.clone());
        } finally {
            if (plaintext != null) Arrays.fill(plaintext, (byte) 0);
            Arrays.fill(ciphertext, (byte) 0);
            stored.destroy();
        }
    }

    private record StoredEnvelope(String keyReference, byte[] ciphertext) {
        private StoredEnvelope {
            Objects.requireNonNull(keyReference);
            ciphertext = Objects.requireNonNull(ciphertext).clone();
        }
        @Override public byte[] ciphertext() { return ciphertext.clone(); }
        private void destroy() { Arrays.fill(ciphertext, (byte) 0); }
    }
}
