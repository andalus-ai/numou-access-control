-- M1.26: immutable provenance for key rotation, suspension, resumption and revocation.
CREATE TABLE access_control_device_trust_lifecycle_audit (
    audit_id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    device_id uuid NOT NULL,
    actor_reference varchar(512) NOT NULL,
    action varchar(24) NOT NULL CHECK (action IN ('ROTATED','SUSPENDED','RESUMED','REVOKED')),
    previous_generation bigint,
    previous_status varchar(32),
    resulting_generation bigint NOT NULL CHECK (resulting_generation > 0),
    resulting_status varchar(32) NOT NULL CHECK (resulting_status IN ('PENDING_VERIFICATION','TRUSTED','SUSPENDED','REVOKED')),
    occurred_at timestamptz NOT NULL,
    reason varchar(512) NOT NULL,
    CHECK ((previous_generation IS NULL AND previous_status IS NULL)
        OR (previous_generation > 0 AND previous_status IN ('PENDING_VERIFICATION','TRUSTED','SUSPENDED','REVOKED'))),
    FOREIGN KEY (tenant_id, device_id)
        REFERENCES access_control_device (tenant_id, device_id)
);

CREATE INDEX access_control_device_trust_audit_timeline_idx
    ON access_control_device_trust_lifecycle_audit (tenant_id, device_id, occurred_at DESC, audit_id);

ALTER TABLE access_control_device_trust_lifecycle_audit ENABLE ROW LEVEL SECURITY;
ALTER TABLE access_control_device_trust_lifecycle_audit FORCE ROW LEVEL SECURITY;
CREATE POLICY access_control_device_trust_audit_tenant_policy
    ON access_control_device_trust_lifecycle_audit
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);

CREATE OR REPLACE FUNCTION access_control_device_trust_audit_immutable() RETURNS trigger AS $$
BEGIN
    RAISE EXCEPTION 'access_control_device_trust_lifecycle_audit is append-only'
        USING ERRCODE = 'integrity_constraint_violation';
END;
$$ LANGUAGE plpgsql;

CREATE TRIGGER access_control_device_trust_audit_no_mutation
    BEFORE UPDATE OR DELETE ON access_control_device_trust_lifecycle_audit
    FOR EACH ROW EXECUTE FUNCTION access_control_device_trust_audit_immutable();
CREATE TRIGGER access_control_device_trust_audit_no_truncate
    BEFORE TRUNCATE ON access_control_device_trust_lifecycle_audit
    FOR EACH STATEMENT EXECUTE FUNCTION access_control_device_trust_audit_immutable();
