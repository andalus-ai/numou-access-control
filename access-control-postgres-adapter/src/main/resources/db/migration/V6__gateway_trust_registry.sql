-- M1.31: tenant-bound gateway principals and independently versioned signing keys.
CREATE TABLE access_control_gateway (
    tenant_id uuid NOT NULL,
    gateway_id varchar(512) NOT NULL,
    display_name varchar(256) NOT NULL CHECK (length(btrim(display_name)) > 0),
    status varchar(16) NOT NULL CHECK (status IN ('ACTIVE','SUSPENDED','REVOKED')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (tenant_id, gateway_id)
);

CREATE TABLE access_control_gateway_signing_key (
    tenant_id uuid NOT NULL,
    gateway_id varchar(512) NOT NULL,
    key_id varchar(512) NOT NULL,
    generation bigint NOT NULL CHECK (generation > 0),
    key_algorithm varchar(32) NOT NULL CHECK (key_algorithm IN ('Ed25519','EC','RSA')),
    fingerprint varchar(71) NOT NULL CHECK (fingerprint ~ '^sha256:[0-9a-f]{64}$'),
    public_key_spki bytea NOT NULL CHECK (octet_length(public_key_spki) BETWEEN 32 AND 8192),
    status varchar(24) NOT NULL CHECK (status IN ('TRUSTED','SUSPENDED','REVOKED')),
    valid_from timestamptz NOT NULL,
    expires_at timestamptz,
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (tenant_id, gateway_id, key_id, generation),
    UNIQUE (tenant_id, gateway_id, key_id),
    UNIQUE (tenant_id, fingerprint),
    FOREIGN KEY (tenant_id, gateway_id)
      REFERENCES access_control_gateway (tenant_id, gateway_id),
    CHECK (expires_at IS NULL OR expires_at > valid_from)
);
CREATE UNIQUE INDEX access_control_gateway_one_trusted_key
    ON access_control_gateway_signing_key (tenant_id, gateway_id) WHERE status='TRUSTED';
CREATE INDEX access_control_gateway_key_lookup
    ON access_control_gateway_signing_key (tenant_id, gateway_id, key_id, generation, status);

CREATE TABLE access_control_gateway_trust_audit (
    audit_id uuid PRIMARY KEY,
    tenant_id uuid NOT NULL,
    gateway_id varchar(512) NOT NULL,
    key_id varchar(512) NOT NULL,
    generation bigint NOT NULL,
    actor_reference varchar(512) NOT NULL CHECK (length(btrim(actor_reference)) > 0),
    action varchar(24) NOT NULL CHECK (action IN ('REGISTERED','SUSPENDED','RESUMED','REVOKED','ROTATED')),
    previous_status varchar(24),
    resulting_status varchar(24) NOT NULL CHECK (resulting_status IN ('TRUSTED','SUSPENDED','REVOKED')),
    occurred_at timestamptz NOT NULL,
    reason varchar(512) NOT NULL CHECK (length(btrim(reason)) > 0),
    FOREIGN KEY (tenant_id, gateway_id) REFERENCES access_control_gateway (tenant_id, gateway_id)
);
CREATE INDEX access_control_gateway_trust_audit_timeline
    ON access_control_gateway_trust_audit (tenant_id, gateway_id, occurred_at DESC, audit_id);

DO $$
DECLARE t text;
BEGIN
  FOREACH t IN ARRAY ARRAY['access_control_gateway','access_control_gateway_signing_key','access_control_gateway_trust_audit']
  LOOP
    EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY', t);
    EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY', t);
    EXECUTE format('CREATE POLICY %I ON %I USING (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) WITH CHECK (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t || '_tenant_policy', t);
  END LOOP;
END $$;

CREATE OR REPLACE FUNCTION access_control_gateway_audit_immutable() RETURNS trigger AS $$
BEGIN
  RAISE EXCEPTION 'access_control_gateway_trust_audit is append-only'
    USING ERRCODE = 'integrity_constraint_violation';
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER access_control_gateway_audit_no_mutation
  BEFORE UPDATE OR DELETE ON access_control_gateway_trust_audit
  FOR EACH ROW EXECUTE FUNCTION access_control_gateway_audit_immutable();
CREATE TRIGGER access_control_gateway_audit_no_truncate
  BEFORE TRUNCATE ON access_control_gateway_trust_audit
  FOR EACH STATEMENT EXECUTE FUNCTION access_control_gateway_audit_immutable();
