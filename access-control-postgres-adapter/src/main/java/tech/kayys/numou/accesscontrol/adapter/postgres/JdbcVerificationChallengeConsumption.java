package tech.kayys.numou.accesscontrol.adapter.postgres;

import tech.kayys.numou.accesscontrol.application.port.VerificationChallengeConsumptionPort;
import tech.kayys.numou.accesscontrol.domain.VerificationChallenge;
import tech.kayys.numou.foundation.domain.tenant.TenantId;

import java.sql.SQLException;
import java.sql.Timestamp;
import java.util.Objects;

/** PostgreSQL implementation. Row locking and unique constraints serialize cross-process replay. */
public final class JdbcVerificationChallengeConsumption implements VerificationChallengeConsumptionPort {
    private final JdbcAccessControlUnitOfWork unitOfWork;

    public JdbcVerificationChallengeConsumption(JdbcAccessControlUnitOfWork unitOfWork) {
        this.unitOfWork = Objects.requireNonNull(unitOfWork);
    }

    @Override
    public void registerPending(VerificationChallenge challenge, String subjectKind, String subjectReference) {
        Objects.requireNonNull(challenge);
        require(subjectKind, "Subject kind");
        require(subjectReference, "Subject reference");
        var connection = unitOfWork.currentConnection(challenge.tenantId());
        try (var insert = connection.prepareStatement("""
            INSERT INTO access_control_verification_challenge
                (tenant_id, challenge_id, attempt_id, subject_kind, subject_reference,
                 required_factor, nonce_digest, provider_challenge_ref, issued_at, expires_at, status)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, 'PENDING')
            ON CONFLICT (tenant_id, challenge_id) DO NOTHING
            """)) {
            insert.setObject(1, challenge.tenantId().value());
            insert.setObject(2, challenge.id().value());
            insert.setObject(3, challenge.attemptId().value());
            insert.setString(4, subjectKind);
            insert.setString(5, subjectReference);
            insert.setString(6, challenge.requiredFactor().name());
            insert.setString(7, challenge.nonceDigest());
            insert.setString(8, challenge.providerChallengeRef());
            insert.setTimestamp(9, Timestamp.from(challenge.issuedAt()));
            insert.setTimestamp(10, Timestamp.from(challenge.expiresAt()));
            if (insert.executeUpdate() != 1) {
                throw new IllegalStateException("Verification challenge already exists");
            }
        } catch (SQLException failure) {
            throw persistenceFailure("register verification challenge", failure);
        }
    }

    @Override
    public ConsumptionResult consume(ConsumeVerificationChallenge command) {
        Objects.requireNonNull(command);
        var connection = unitOfWork.currentConnection(command.tenantId());
        try {
            try (var query = connection.prepareStatement("""
                SELECT attempt_id, subject_kind, subject_reference, required_factor,
                       nonce_digest, expires_at, status, consumed_assertion_id,
                       consume_idempotency_key, consume_request_fingerprint
                  FROM access_control_verification_challenge
                 WHERE tenant_id = ? AND challenge_id = ?
                 FOR UPDATE
                """)) {
                query.setObject(1, command.tenantId().value());
                query.setObject(2, java.util.UUID.fromString(command.challengeId()));
                try (var row = query.executeQuery()) {
                    if (!row.next()) return ConsumptionResult.NOT_FOUND;
                    String existingKey = row.getString("consume_idempotency_key");
                    if (existingKey != null && existingKey.equals(command.idempotencyKey())) {
                        return row.getString("consume_request_fingerprint").equals(command.requestFingerprint())
                            ? ConsumptionResult.IDEMPOTENT_REPLAY : ConsumptionResult.IDEMPOTENCY_CONFLICT;
                    }
                    if (!row.getString("attempt_id").equals(command.attemptId())
                        || !row.getString("subject_kind").equals(command.subjectKind())
                        || !row.getString("subject_reference").equals(command.subjectReference())
                        || !row.getString("required_factor").equals(command.factor())
                        || !constantTimeEquals(row.getString("nonce_digest"), command.nonceDigest())) {
                        return ConsumptionResult.BINDING_MISMATCH;
                    }
                    if (!"PENDING".equals(row.getString("status"))) {
                        return ConsumptionResult.ALREADY_CONSUMED;
                    }
                    if (!command.completedAt().isBefore(row.getTimestamp("expires_at").toInstant())) {
                        return ConsumptionResult.EXPIRED;
                    }
                }
            }

            try (var claim = connection.prepareStatement("""
                INSERT INTO access_control_verification_consumption_idempotency
                    (tenant_id, idempotency_key, challenge_id, request_fingerprint, claimed_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (tenant_id, idempotency_key) DO NOTHING
                """)) {
                claim.setObject(1, command.tenantId().value());
                claim.setString(2, command.idempotencyKey());
                claim.setObject(3, java.util.UUID.fromString(command.challengeId()));
                claim.setString(4, command.requestFingerprint());
                claim.setTimestamp(5, Timestamp.from(command.completedAt()));
                if (claim.executeUpdate() != 1) {
                    try (var existing = connection.prepareStatement("""
                        SELECT challenge_id, request_fingerprint
                          FROM access_control_verification_consumption_idempotency
                         WHERE tenant_id = ? AND idempotency_key = ?
                        """)) {
                        existing.setObject(1, command.tenantId().value());
                        existing.setString(2, command.idempotencyKey());
                        try (var row = existing.executeQuery()) {
                            if (row.next()
                                && row.getObject("challenge_id", java.util.UUID.class)
                                    .equals(java.util.UUID.fromString(command.challengeId()))
                                && row.getString("request_fingerprint").equals(command.requestFingerprint())) {
                                return ConsumptionResult.IDEMPOTENT_REPLAY;
                            }
                            return ConsumptionResult.IDEMPOTENCY_CONFLICT;
                        }
                    }
                }
            }

            try (var assertion = connection.prepareStatement("""
                INSERT INTO access_control_verification_assertion
                    (tenant_id, assertion_id, challenge_id, attempt_id, consumed_at)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT (tenant_id, assertion_id) DO NOTHING
                """)) {
                assertion.setObject(1, command.tenantId().value());
                assertion.setString(2, command.assertionId());
                assertion.setObject(3, java.util.UUID.fromString(command.challengeId()));
                assertion.setObject(4, java.util.UUID.fromString(command.attemptId()));
                assertion.setTimestamp(5, Timestamp.from(command.completedAt()));
                if (assertion.executeUpdate() != 1) {
                    try (var release = connection.prepareStatement("""
                        DELETE FROM access_control_verification_consumption_idempotency
                         WHERE tenant_id = ? AND idempotency_key = ?
                        """)) {
                        release.setObject(1, command.tenantId().value());
                        release.setString(2, command.idempotencyKey());
                        release.executeUpdate();
                    }
                    return ConsumptionResult.ASSERTION_REPLAY;
                }
            }

            try (var update = connection.prepareStatement("""
                UPDATE access_control_verification_challenge
                   SET status = 'COMPLETED', consumed_assertion_id = ?,
                       completed_at = ?, consume_idempotency_key = ?,
                       consume_request_fingerprint = ?
                 WHERE tenant_id = ? AND challenge_id = ? AND status = 'PENDING'
                """)) {
                update.setString(1, command.assertionId());
                update.setTimestamp(2, Timestamp.from(command.completedAt()));
                update.setString(3, command.idempotencyKey());
                update.setString(4, command.requestFingerprint());
                update.setObject(5, command.tenantId().value());
                update.setObject(6, java.util.UUID.fromString(command.challengeId()));
                if (update.executeUpdate() != 1) throw new IllegalStateException("Challenge state changed while locked");
            }
            return ConsumptionResult.CONSUMED;
        } catch (SQLException failure) {
            throw persistenceFailure("consume verification challenge", failure);
        }
    }

    private static boolean constantTimeEquals(String left, String right) {
        if (left == null || right == null) return false;
        return java.security.MessageDigest.isEqual(
            left.getBytes(java.nio.charset.StandardCharsets.UTF_8),
            right.getBytes(java.nio.charset.StandardCharsets.UTF_8));
    }

    private static void require(String value, String label) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(label + " must not be blank");
    }

    private static IllegalStateException persistenceFailure(String operation, SQLException cause) {
        return new IllegalStateException("Could not " + operation, cause);
    }
}
