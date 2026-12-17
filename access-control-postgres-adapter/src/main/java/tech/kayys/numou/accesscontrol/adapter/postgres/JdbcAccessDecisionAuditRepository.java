package tech.kayys.numou.accesscontrol.adapter.postgres;

import tech.kayys.numou.accesscontrol.application.port.AccessDecisionAuditRepository;
import tech.kayys.numou.accesscontrol.domain.*;
import tech.kayys.numou.foundation.domain.tenant.TenantId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.sql.Timestamp;
import java.util.Optional;
import java.util.UUID;

/**
 * Persists access decision audit records and claims in Numou Core's canonical
 * platform_idempotency table. All operations require the shared JDBC unit of work.
 */
public final class JdbcAccessDecisionAuditRepository implements AccessDecisionAuditRepository {
    private static final String SCOPE_SUFFIX = ":access-control.evaluate";
    private final JdbcAccessControlUnitOfWork unitOfWork;

    public JdbcAccessDecisionAuditRepository(JdbcAccessControlUnitOfWork unitOfWork) {
        this.unitOfWork = java.util.Objects.requireNonNull(unitOfWork);
    }

    @Override
    public IdempotencyClaim claimOrFind(TenantId tenantId, String idempotencyKey) {
        var connection = unitOfWork.currentConnection(tenantId);
        String scope = scope(tenantId);
        try (var insert = connection.prepareStatement("""
                INSERT INTO platform_idempotency(scope, idem_key)
                VALUES (?, ?) ON CONFLICT (scope, idem_key) DO NOTHING
                """)) {
            insert.setString(1, scope);
            insert.setString(2, idempotencyKey);
            if (insert.executeUpdate() == 1) return IdempotencyClaim.claimed();
        } catch (SQLException failure) {
            throw persistenceFailure("claim idempotency key", failure);
        }

        try (var select = connection.prepareStatement("""
                SELECT result_ref FROM platform_idempotency WHERE scope = ? AND idem_key = ?
                """)) {
            select.setString(1, scope);
            select.setString(2, idempotencyKey);
            try (ResultSet row = select.executeQuery()) {
                if (!row.next()) throw new IllegalStateException("Idempotency row disappeared after conflict");
                String resultRef = row.getString("result_ref");
                if (resultRef == null || resultRef.isBlank()) {
                    throw new IdempotencyInProgressException("An operation with this idempotency key is still in progress");
                }
                AccessDecisionAudit audit = findById(tenantId, UUID.fromString(resultRef))
                    .orElseThrow(() -> new IllegalStateException("Idempotency result points to a missing decision audit"));
                return IdempotencyClaim.existing(audit);
            }
        } catch (SQLException | IllegalArgumentException failure) {
            throw persistenceFailure("load idempotent decision result", failure);
        }
    }

    @Override
    public void append(AccessDecisionAudit audit) {
        var connection = unitOfWork.currentConnection(audit.tenantId());
        try (var insert = connection.prepareStatement("""
                INSERT INTO access_control_decision_audit (
                    audit_id, tenant_id, correlation_id, idempotency_key, policy_id, policy_version,
                    assignment_id, credential_id, access_point_id, outcome, reason_code, evaluated_at,
                    context_freshness, scope_resolution, context_snapshot_ref, scope_evidence_ref,
                    actuation_request_ref
                ) VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)
                """)) {
            int i = 1;
            insert.setObject(i++, audit.id().value());
            insert.setObject(i++, audit.tenantId().value());
            insert.setString(i++, audit.correlationId());
            insert.setString(i++, audit.idempotencyKey());
            insert.setObject(i++, audit.policyId().value());
            insert.setInt(i++, audit.policyVersion());
            setUuid(insert, i++, audit.assignmentId() == null ? null : audit.assignmentId().value());
            setUuid(insert, i++, audit.credentialId() == null ? null : audit.credentialId().value());
            setUuid(insert, i++, audit.accessPointId() == null ? null : audit.accessPointId().value());
            insert.setString(i++, audit.outcome().name());
            insert.setString(i++, audit.reasonCode().name());
            insert.setTimestamp(i++, Timestamp.from(audit.evaluatedAt()));
            insert.setString(i++, audit.contextFreshness().name());
            insert.setString(i++, audit.scopeResolution().name());
            insert.setString(i++, audit.contextSnapshotRef());
            insert.setString(i++, audit.scopeEvidenceRef());
            insert.setString(i, audit.actuationRequestRef());
            insert.executeUpdate();
        } catch (SQLException failure) {
            throw persistenceFailure("append access decision audit", failure);
        }

        try (var update = connection.prepareStatement("""
                UPDATE platform_idempotency SET result_ref = ?
                 WHERE scope = ? AND idem_key = ? AND result_ref IS NULL
                """)) {
            update.setString(1, audit.id().value().toString());
            update.setString(2, scope(audit.tenantId()));
            update.setString(3, audit.idempotencyKey());
            if (update.executeUpdate() != 1) {
                throw new IllegalStateException("Could not complete the claimed idempotency record");
            }
        } catch (SQLException failure) {
            throw persistenceFailure("complete idempotency result", failure);
        }
    }

    private Optional<AccessDecisionAudit> findById(TenantId tenantId, UUID auditId) {
        var connection = unitOfWork.currentConnection(tenantId);
        try (var query = connection.prepareStatement("""
                SELECT * FROM access_control_decision_audit WHERE tenant_id = ? AND audit_id = ?
                """)) {
            query.setObject(1, tenantId.value());
            query.setObject(2, auditId);
            try (ResultSet row = query.executeQuery()) {
                return row.next() ? Optional.of(map(row)) : Optional.empty();
            }
        } catch (SQLException failure) {
            throw persistenceFailure("load access decision audit", failure);
        }
    }

    private static AccessDecisionAudit map(ResultSet row) throws SQLException {
        return new AccessDecisionAudit(
            AccessDecisionAuditId.of(row.getObject("audit_id", UUID.class)),
            TenantId.of(row.getObject("tenant_id", UUID.class)),
            row.getString("correlation_id"), row.getString("idempotency_key"),
            AccessPolicyId.of(row.getObject("policy_id", UUID.class)), row.getInt("policy_version"),
            nullableId(row, "assignment_id", AccessAssignmentId::of),
            nullableId(row, "credential_id", CredentialId::of),
            nullableId(row, "access_point_id", AccessPointId::of),
            AccessDecisionOutcome.valueOf(row.getString("outcome")),
            AccessDecisionReasonCode.valueOf(row.getString("reason_code")),
            row.getTimestamp("evaluated_at").toInstant(),
            EvaluationContextFreshness.valueOf(row.getString("context_freshness")),
            AssignmentScopeResolution.valueOf(row.getString("scope_resolution")),
            row.getString("context_snapshot_ref"), row.getString("scope_evidence_ref"),
            row.getString("actuation_request_ref"));
    }

    private interface IdFactory<T> { T create(UUID value); }
    private static <T> T nullableId(ResultSet row, String column, IdFactory<T> factory) throws SQLException {
        UUID value = row.getObject(column, UUID.class);
        return value == null ? null : factory.create(value);
    }
    private static void setUuid(java.sql.PreparedStatement statement, int index, UUID value) throws SQLException {
        if (value == null) statement.setNull(index, Types.OTHER);
        else statement.setObject(index, value);
    }
    private static String scope(TenantId tenantId) {
        return tenantId.value() + SCOPE_SUFFIX;
    }
    private static IllegalStateException persistenceFailure(String operation, Exception cause) {
        return new IllegalStateException("Failed to " + operation, cause);
    }

    public static final class IdempotencyInProgressException extends IllegalStateException {
        public IdempotencyInProgressException(String message) { super(message); }
    }
}
