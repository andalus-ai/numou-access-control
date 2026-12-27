-- M1.32: tenant-scoped encrypted nonce envelopes; plaintext nonce material never enters PostgreSQL.
CREATE TABLE access_control_gateway_enrollment_nonce_vault (
 tenant_id uuid NOT NULL,
 nonce_reference varchar(512) NOT NULL,
 key_reference varchar(512) NOT NULL CHECK(length(btrim(key_reference))>0),
 ciphertext bytea NOT NULL CHECK(octet_length(ciphertext) BETWEEN 32 AND 8192),
 expires_at timestamptz NOT NULL,
 created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
 PRIMARY KEY(tenant_id,nonce_reference)
);
CREATE INDEX access_control_gateway_nonce_vault_expiry
 ON access_control_gateway_enrollment_nonce_vault(tenant_id,expires_at);

ALTER TABLE access_control_gateway_enrollment_nonce_vault ENABLE ROW LEVEL SECURITY;
ALTER TABLE access_control_gateway_enrollment_nonce_vault FORCE ROW LEVEL SECURITY;
CREATE POLICY access_control_gateway_nonce_vault_tenant_policy
 ON access_control_gateway_enrollment_nonce_vault
 USING(tenant_id=nullif(current_setting('app.tenant_id',true),'')::uuid)
 WITH CHECK(tenant_id=nullif(current_setting('app.tenant_id',true),'')::uuid);

CREATE OR REPLACE FUNCTION access_control_gateway_nonce_vault_immutable() RETURNS trigger AS $$
BEGIN
 IF TG_OP='UPDATE' THEN
  RAISE EXCEPTION 'gateway nonce envelopes are immutable';
 END IF;
 IF TG_OP='DELETE' AND OLD.expires_at > clock_timestamp() THEN
  RAISE EXCEPTION 'unexpired gateway nonce envelopes cannot be deleted';
 END IF;
 RETURN OLD;
END;
$$ LANGUAGE plpgsql;
CREATE TRIGGER access_control_gateway_nonce_vault_no_update
 BEFORE UPDATE ON access_control_gateway_enrollment_nonce_vault
 FOR EACH ROW EXECUTE FUNCTION access_control_gateway_nonce_vault_immutable();
CREATE TRIGGER access_control_gateway_nonce_vault_expiry_delete_only
 BEFORE DELETE ON access_control_gateway_enrollment_nonce_vault
 FOR EACH ROW EXECUTE FUNCTION access_control_gateway_nonce_vault_immutable();
CREATE TRIGGER access_control_gateway_nonce_vault_no_truncate
 BEFORE TRUNCATE ON access_control_gateway_enrollment_nonce_vault
 FOR EACH STATEMENT EXECUTE FUNCTION access_control_gateway_audit_immutable();
