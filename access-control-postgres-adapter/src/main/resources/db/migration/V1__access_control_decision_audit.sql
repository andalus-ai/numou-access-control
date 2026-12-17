-- M1.14: tenant-scoped, append-only decision history.
-- Caller-facing idempotency is stored in Numou Core's shared platform_idempotency table.
CREATE TABLE IF NOT EXISTS access_control_decision_audit (
    audit_id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    correlation_id varchar(256) NOT NULL,
    idempotency_key varchar(256) NOT NULL,
    policy_id uuid NOT NULL,
    policy_version integer NOT NULL CHECK (policy_version > 0),
    assignment_id uuid,
    credential_id uuid,
    access_point_id uuid,
    outcome varchar(32) NOT NULL CHECK (outcome IN ('GRANTED', 'DENIED', 'INDETERMINATE')),
    reason_code varchar(96) NOT NULL,
    evaluated_at timestamptz NOT NULL,
    context_freshness varchar(24) NOT NULL CHECK (context_freshness IN ('FRESH', 'STALE', 'UNKNOWN')),
    scope_resolution varchar(24) NOT NULL CHECK (scope_resolution IN ('MATCH', 'MISMATCH', 'UNRESOLVED')),
    context_snapshot_ref varchar(256),
    scope_evidence_ref varchar(256),
    actuation_request_ref varchar(256),
    CONSTRAINT access_control_decision_audit_grant_shape CHECK (
        (outcome = 'GRANTED' AND assignment_id IS NOT NULL AND credential_id IS NOT NULL AND access_point_id IS NOT NULL)
        OR outcome <> 'GRANTED'
    ),
    CONSTRAINT access_control_decision_audit_actuation_grant CHECK (
        actuation_request_ref IS NULL OR outcome = 'GRANTED'
    )
);

CREATE INDEX IF NOT EXISTS access_control_decision_audit_tenant_time_idx
    ON access_control_decision_audit (tenant_id, evaluated_at DESC, audit_id);
CREATE INDEX IF NOT EXISTS access_control_decision_audit_policy_idx
    ON access_control_decision_audit (tenant_id, policy_id, evaluated_at DESC);

ALTER TABLE access_control_decision_audit ENABLE ROW LEVEL SECURITY;
ALTER TABLE access_control_decision_audit FORCE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS access_control_decision_audit_tenant_policy ON access_control_decision_audit;
CREATE POLICY access_control_decision_audit_tenant_policy
    ON access_control_decision_audit
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);

-- Reject UPDATE, DELETE and TRUNCATE. Corrections are new audit facts.
CREATE OR REPLACE FUNCTION access_control_decision_audit_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'access_control_decision_audit is append-only'
        USING ERRCODE = 'integrity_constraint_violation';
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS access_control_decision_audit_no_mutation ON access_control_decision_audit;
CREATE TRIGGER access_control_decision_audit_no_mutation
    BEFORE UPDATE OR DELETE ON access_control_decision_audit
    FOR EACH ROW EXECUTE FUNCTION access_control_decision_audit_immutable();
DROP TRIGGER IF EXISTS access_control_decision_audit_no_truncate ON access_control_decision_audit;
CREATE TRIGGER access_control_decision_audit_no_truncate
    BEFORE TRUNCATE ON access_control_decision_audit
    FOR EACH STATEMENT EXECUTE FUNCTION access_control_decision_audit_immutable();
