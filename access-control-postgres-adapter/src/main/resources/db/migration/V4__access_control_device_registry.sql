-- M1.25: authoritative tenant-scoped physical device registrations.
CREATE TABLE access_control_device (
    tenant_id uuid NOT NULL,
    device_id uuid NOT NULL,
    facility_id uuid NOT NULL,
    name varchar(256) NOT NULL CHECK (length(btrim(name)) > 0),
    capabilities text[] NOT NULL CHECK (cardinality(capabilities) > 0),
    presentation_modes text[] NOT NULL DEFAULT '{}',
    status varchar(16) NOT NULL CHECK (status IN ('DRAFT','ACTIVE','SUSPENDED','RETIRED')),
    created_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    updated_at timestamptz NOT NULL DEFAULT clock_timestamp(),
    PRIMARY KEY (tenant_id, device_id),
    CHECK (
        ('READER' = ANY(capabilities) AND cardinality(presentation_modes) > 0)
        OR ('READER' <> ALL(capabilities) AND cardinality(presentation_modes) = 0)
    )
);

CREATE INDEX access_control_device_facility_status_idx
    ON access_control_device (tenant_id, facility_id, status, device_id);

ALTER TABLE access_control_device ENABLE ROW LEVEL SECURITY;
ALTER TABLE access_control_device FORCE ROW LEVEL SECURITY;
CREATE POLICY access_control_device_tenant_policy ON access_control_device
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);

-- Enrollment challenges and key bindings must reference a canonical registration.
-- NOT VALID preserves legacy rows created before the device registry was persisted;
-- PostgreSQL still enforces both constraints for all new/changed rows.
ALTER TABLE access_control_device_enrollment_challenge
    ADD CONSTRAINT access_control_enrollment_device_fk
    FOREIGN KEY (tenant_id, device_id)
    REFERENCES access_control_device (tenant_id, device_id)
    DEFERRABLE INITIALLY IMMEDIATE NOT VALID;

ALTER TABLE access_control_device_trust_binding
    ADD CONSTRAINT access_control_device_trust_binding_device_fk
    FOREIGN KEY (tenant_id, device_id)
    REFERENCES access_control_device (tenant_id, device_id)
    DEFERRABLE INITIALLY IMMEDIATE NOT VALID;
