-- M1.19: tenant-scoped device trust metadata. Key material is held outside this database.
CREATE TABLE IF NOT EXISTS access_control_device_trust (
    tenant_id uuid NOT NULL,
    device_id uuid NOT NULL,
    key_fingerprint char(64) NOT NULL CHECK (key_fingerprint ~ '^[0-9a-f]{64}$'),
    key_reference varchar(512) NOT NULL,
    key_version integer NOT NULL CHECK (key_version > 0),
    trust_status varchar(32) NOT NULL CHECK (trust_status IN ('PENDING_ENROLLMENT', 'ACTIVE', 'SUSPENDED', 'REVOKED')),
    enrolled_at timestamptz NOT NULL,
    updated_at timestamptz NOT NULL,
    revision bigint NOT NULL DEFAULT 0 CHECK (revision >= 0),
    PRIMARY KEY (tenant_id, device_id),
    UNIQUE (tenant_id, key_fingerprint),
    CHECK (updated_at >= enrolled_at)
);

CREATE INDEX IF NOT EXISTS access_control_device_trust_status_idx
    ON access_control_device_trust (tenant_id, trust_status, updated_at DESC);

ALTER TABLE access_control_device_trust ENABLE ROW LEVEL SECURITY;
ALTER TABLE access_control_device_trust FORCE ROW LEVEL SECURITY;
DROP POLICY IF EXISTS access_control_device_trust_tenant_policy ON access_control_device_trust;
CREATE POLICY access_control_device_trust_tenant_policy
    ON access_control_device_trust
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
