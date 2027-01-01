-- Access levels and the branch switch (ADR-0019).

-- Which role may give which other roles, at the places where the giver holds their own role.
-- No rows for an organisation = the two-person rule only, as before.
CREATE TABLE iam.role_may_give (
    role_id        UUID NOT NULL REFERENCES iam.role (id),
    gives_role_id  UUID NOT NULL REFERENCES iam.role (id),
    tenant_id      UUID NOT NULL REFERENCES org.tenant (id),
    PRIMARY KEY (role_id, gives_role_id),
    CHECK (role_id <> gives_role_id)
);
ALTER TABLE iam.role_may_give ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON iam.role_may_give
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);

-- The position a person holds at a branch while this role is switched on there.
ALTER TABLE iam.role ADD COLUMN position_code TEXT;

ALTER TABLE iam.role_assignment
    -- Given in one step by somebody of a higher level, without a second approval.
    ADD COLUMN direct      BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN revoked_by  UUID REFERENCES iam.user_account (id),
    ADD COLUMN revoked_at  TIMESTAMPTZ,
    ADD CONSTRAINT role_assignment_direct_ck CHECK (NOT direct OR (requested_by <> user_id AND scope_type = 'CENTRE' AND kind = 'ACCESS'));

INSERT INTO iam.permission (code, module, description, tenant_only) VALUES
  ('eye.surgery.list', 'eyecare', 'See surgery bookings (patient, procedure, date, package) without diagnosis and medical notes', false);
