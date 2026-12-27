-- M1.32: one-time gateway enrollment challenges and durable signed-attestation nonce claims.
CREATE TABLE access_control_gateway_enrollment_challenge (
 tenant_id uuid NOT NULL,gateway_id varchar(512) NOT NULL,challenge_id uuid NOT NULL,
 key_id varchar(512) NOT NULL,key_generation bigint NOT NULL CHECK(key_generation=1),
 fingerprint varchar(71) NOT NULL CHECK(fingerprint ~ '^sha256:[0-9a-f]{64}$'),
 key_algorithm varchar(32) NOT NULL CHECK(key_algorithm IN ('Ed25519','EC','RSA')),
 public_key_spki bytea NOT NULL CHECK(octet_length(public_key_spki) BETWEEN 32 AND 8192),
 operator_reference varchar(512) NOT NULL CHECK(length(btrim(operator_reference))>0),
 nonce_reference varchar(512) NOT NULL,nonce_digest varchar(71) NOT NULL CHECK(nonce_digest ~ '^sha256:[0-9a-f]{64}$'),
 issued_at timestamptz NOT NULL,expires_at timestamptz NOT NULL,status varchar(16) NOT NULL CHECK(status IN ('PENDING','CONSUMED')),
 consumed_at timestamptz,PRIMARY KEY(tenant_id,challenge_id),
 CHECK(expires_at>issued_at),
 CHECK((status='PENDING' AND consumed_at IS NULL) OR (status='CONSUMED' AND consumed_at IS NOT NULL))
);
CREATE INDEX access_control_gateway_enrollment_expiry ON access_control_gateway_enrollment_challenge(tenant_id,expires_at) WHERE status='PENDING';
CREATE INDEX access_control_gateway_enrollment_principal ON access_control_gateway_enrollment_challenge(tenant_id,gateway_id,key_generation,expires_at) WHERE status='PENDING';

CREATE TABLE access_control_gateway_attestation_nonce (
 tenant_id uuid NOT NULL,gateway_id varchar(512) NOT NULL,nonce_digest varchar(71) NOT NULL CHECK(nonce_digest ~ '^sha256:[0-9a-f]{64}$'),
 event_id uuid NOT NULL,assertion_digest varchar(71) NOT NULL CHECK(assertion_digest ~ '^sha256:[0-9a-f]{64}$'),
 first_seen_at timestamptz NOT NULL DEFAULT clock_timestamp(),expires_at timestamptz NOT NULL,
 retain_until timestamptz NOT NULL,PRIMARY KEY(tenant_id,gateway_id,nonce_digest),
 FOREIGN KEY(tenant_id,gateway_id) REFERENCES access_control_gateway(tenant_id,gateway_id),
 CHECK(retain_until>=expires_at)
);
CREATE INDEX access_control_gateway_nonce_retention ON access_control_gateway_attestation_nonce(retain_until);

DO $$ DECLARE t text; BEGIN
 FOREACH t IN ARRAY ARRAY['access_control_gateway_enrollment_challenge','access_control_gateway_attestation_nonce']
 LOOP
  EXECUTE format('ALTER TABLE %I ENABLE ROW LEVEL SECURITY',t);
  EXECUTE format('ALTER TABLE %I FORCE ROW LEVEL SECURITY',t);
  EXECUTE format('CREATE POLICY %I ON %I USING (tenant_id=nullif(current_setting(''app.tenant_id'',true),'''')::uuid) WITH CHECK (tenant_id=nullif(current_setting(''app.tenant_id'',true),'''')::uuid)',t||'_tenant_policy',t);
 END LOOP;
END $$;
