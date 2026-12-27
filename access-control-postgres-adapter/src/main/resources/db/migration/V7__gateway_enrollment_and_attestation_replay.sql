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

-- Challenge claims are immutable; only the one-time PENDING -> CONSUMED transition is allowed.
CREATE OR REPLACE FUNCTION access_control_gateway_enrollment_challenge_guard() RETURNS trigger AS $$
BEGIN
 IF TG_OP='DELETE' THEN
  IF OLD.expires_at <= clock_timestamp() THEN RETURN OLD; END IF;
  RAISE EXCEPTION 'unexpired gateway enrollment challenges cannot be deleted';
 END IF;
 IF (NEW.tenant_id,NEW.gateway_id,NEW.challenge_id,NEW.key_id,NEW.key_generation,NEW.fingerprint,
     NEW.key_algorithm,NEW.public_key_spki,NEW.operator_reference,NEW.nonce_reference,NEW.nonce_digest,
     NEW.issued_at,NEW.expires_at)
    IS DISTINCT FROM
    (OLD.tenant_id,OLD.gateway_id,OLD.challenge_id,OLD.key_id,OLD.key_generation,OLD.fingerprint,
     OLD.key_algorithm,OLD.public_key_spki,OLD.operator_reference,OLD.nonce_reference,OLD.nonce_digest,
     OLD.issued_at,OLD.expires_at)
    OR OLD.status<>'PENDING' OR NEW.status<>'CONSUMED' OR NEW.consumed_at IS NULL
    OR NEW.consumed_at<NEW.issued_at OR NEW.consumed_at>=NEW.expires_at THEN
  RAISE EXCEPTION 'gateway enrollment challenge permits only a valid one-time consumption';
 END IF;
 RETURN NEW;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER access_control_gateway_enrollment_challenge_guard
 BEFORE UPDATE OR DELETE ON access_control_gateway_enrollment_challenge
 FOR EACH ROW EXECUTE FUNCTION access_control_gateway_enrollment_challenge_guard();
CREATE TRIGGER access_control_gateway_enrollment_challenge_no_truncate
 BEFORE TRUNCATE ON access_control_gateway_enrollment_challenge
 FOR EACH STATEMENT EXECUTE FUNCTION access_control_gateway_audit_immutable();

-- Replay claims are immutable; privileged retention cleanup may delete only rows past retain_until.
CREATE OR REPLACE FUNCTION access_control_gateway_nonce_claim_guard() RETURNS trigger AS $
BEGIN
 IF TG_OP='DELETE' AND OLD.retain_until <= clock_timestamp() THEN RETURN OLD; END IF;
 RAISE EXCEPTION 'gateway replay claims are immutable until retention expires'
   USING ERRCODE = 'integrity_constraint_violation';
END;
$ LANGUAGE plpgsql;
CREATE TRIGGER access_control_gateway_nonce_no_mutation
 BEFORE UPDATE OR DELETE ON access_control_gateway_attestation_nonce
 FOR EACH ROW EXECUTE FUNCTION access_control_gateway_nonce_claim_guard();
CREATE TRIGGER access_control_gateway_nonce_no_truncate
 BEFORE TRUNCATE ON access_control_gateway_attestation_nonce
 FOR EACH STATEMENT EXECUTE FUNCTION access_control_gateway_audit_immutable();
