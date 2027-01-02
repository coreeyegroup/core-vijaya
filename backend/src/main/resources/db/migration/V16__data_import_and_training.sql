-- Phase 7: lists from Excel (prices, staff, old patients) with undo, and checklists for training and opening (ADR-0024).
CREATE SCHEMA setup;
GRANT USAGE ON SCHEMA setup TO core_vijaya_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA setup GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO core_vijaya_app;

-- The file number a patient had before this system. Two branches may have used the same numbers.
ALTER TABLE patient.patient ADD COLUMN old_number TEXT CHECK (length(old_number) BETWEEN 1 AND 40);
CREATE UNIQUE INDEX patient_old_number_ux ON patient.patient (tenant_id, registered_centre_id, is_demo, upper(old_number)) WHERE old_number IS NOT NULL;
CREATE INDEX patient_old_number_ix ON patient.patient (tenant_id, upper(old_number)) WHERE old_number IS NOT NULL;

CREATE TABLE setup.import_batch (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    kind          TEXT NOT NULL CHECK (kind IN ('PRICES', 'STAFF', 'PATIENTS')),
    file_name     TEXT NOT NULL,
    created_by    UUID NOT NULL REFERENCES iam.user_account (id),
    created_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    undone_by     UUID REFERENCES iam.user_account (id),
    undone_at     TIMESTAMPTZ
);
CREATE INDEX import_batch_ix ON setup.import_batch (tenant_id, created_at DESC);

-- What each row did, and for a changed price what it was before: enough to take the file back.
CREATE TABLE setup.import_item (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    batch_id      UUID NOT NULL REFERENCES setup.import_batch (id),
    centre_id     UUID NOT NULL REFERENCES org.centre (id),
    line          INT NOT NULL,
    label         TEXT NOT NULL,
    action        TEXT NOT NULL CHECK (action IN ('CREATED', 'CHANGED')),
    entity_id     UUID NOT NULL,        -- price list item, login or patient; no foreign key: undo may delete it
    before_data   JSONB,
    after_version INT,
    undone        BOOLEAN NOT NULL DEFAULT false
);
CREATE INDEX import_item_ix ON setup.import_item (batch_id);

-- Ticks on the lists in setup/checklists.json. The person, branch and day are filled as the list needs them.
CREATE TABLE setup.check_mark (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    list_code     TEXT NOT NULL,
    item_code     TEXT NOT NULL,
    person_id     UUID REFERENCES workforce.person (id),
    centre_id     UUID REFERENCES org.centre (id),
    day           DATE,
    status        TEXT NOT NULL CHECK (status IN ('DONE', 'PROBLEM')),
    note          TEXT CHECK (length(note) <= 500),
    marked_by     UUID NOT NULL REFERENCES iam.user_account (id),
    marked_at     TIMESTAMPTZ NOT NULL DEFAULT now(),
    UNIQUE NULLS NOT DISTINCT (tenant_id, list_code, item_code, person_id, centre_id, day)
);

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['setup.import_batch', 'setup.import_item', 'setup.check_mark']
    LOOP
        EXECUTE format('ALTER TABLE %s ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format(
            'CREATE POLICY tenant_isolation ON %s USING (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) '
            || 'WITH CHECK (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    END LOOP;
END $$;

INSERT INTO iam.permission (code, module, description, tenant_only) VALUES
  ('patient.import', 'patient', 'Bring in old patients from a list, and take such a list back', false),
  ('org.golive.manage', 'org', 'Confirm training, the opening checks and the problem list of a branch', false);
-- The system administrator role has every administration permission.
INSERT INTO iam.role_version_grant (role_version_id, permission_code, tenant_id)
SELECT v.id, 'org.golive.manage', v.tenant_id FROM iam.role_version v JOIN iam.role r ON r.id = v.role_id
WHERE r.is_system AND v.status = 'PUBLISHED' ON CONFLICT DO NOTHING;
