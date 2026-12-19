-- M1.21: tenant-scoped one-time enrollment challenges and verified device key generations.
CREATE TABLE access_control_device_enrollment_challenge (
    tenant_id uuid NOT NULL, challenge_id uuid NOT NULL, device_id uuid NOT NULL,
    key_reference varchar(512) NOT NULL,
    key_fingerprint varchar(71) NOT NULL CHECK (key_fingerprint ~ '^sha256:[0-9a-f]{64}$'),
    key_generation bigint NOT NULL CHECK (key_generation > 0),
    operator_reference varchar(512) NOT NULL, nonce_reference varchar(512) NOT NULL,
    nonce_digest varchar(71) NOT NULL CHECK (nonce_digest ~ '^sha256:[0-9a-f]{64}$'),
    issued_at timestamptz NOT NULL, expires_at timestamptz NOT NULL,
    status varchar(16) NOT NULL CHECK (status IN ('PENDING','CONSUMED')), consumed_at timestamptz,
    PRIMARY KEY (tenant_id, challenge_id), CHECK (expires_at > issued_at),
    CHECK ((status='PENDING' AND consumed_at IS NULL) OR (status='CONSUMED' AND consumed_at IS NOT NULL))
);
-- Expired challenges remain PENDING until consumed/cleaned, so this is intentionally non-unique.
CREATE INDEX access_control_enrollment_device_generation_idx
    ON access_control_device_enrollment_challenge (tenant_id, device_id, key_generation, expires_at)
    WHERE status='PENDING';
CREATE INDEX access_control_enrollment_expiry_idx
    ON access_control_device_enrollment_challenge (tenant_id, expires_at)
    WHERE status='PENDING';

CREATE TABLE access_control_device_trust_binding (
    tenant_id uuid NOT NULL, device_id uuid NOT NULL, key_generation bigint NOT NULL CHECK (key_generation > 0),
    key_reference varchar(512) NOT NULL,
    key_fingerprint varchar(71) NOT NULL CHECK (key_fingerprint ~ '^sha256:[0-9a-f]{64}$'),
    status varchar(32) NOT NULL CHECK (status IN ('PENDING_VERIFICATION','TRUSTED','SUSPENDED','REVOKED')),
    valid_from timestamptz NOT NULL, expires_at timestamptz,
    PRIMARY KEY (tenant_id, device_id, key_generation),
    CHECK (expires_at IS NULL OR expires_at > valid_from)
);
CREATE UNIQUE INDEX access_control_device_one_trusted_generation
    ON access_control_device_trust_binding (tenant_id, device_id) WHERE status='TRUSTED';
CREATE UNIQUE INDEX access_control_device_key_fingerprint_unique
    ON access_control_device_trust_binding (tenant_id, key_fingerprint);
CREATE INDEX access_control_device_trust_status_idx
    ON access_control_device_trust_binding (tenant_id, device_id, status);

ALTER TABLE access_control_device_enrollment_challenge ENABLE ROW LEVEL SECURITY;
ALTER TABLE access_control_device_enrollment_challenge FORCE ROW LEVEL SECURITY;
CREATE POLICY access_control_enrollment_tenant_policy ON access_control_device_enrollment_challenge
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);

ALTER TABLE access_control_device_trust_binding ENABLE ROW LEVEL SECURITY;
ALTER TABLE access_control_device_trust_binding FORCE ROW LEVEL SECURITY;
CREATE POLICY access_control_device_trust_tenant_policy ON access_control_device_trust_binding
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
