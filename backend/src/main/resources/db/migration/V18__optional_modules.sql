-- Phase 10: allergies, purchase orders, insurance claims and reminders (ADR-0025).
ALTER TABLE org.tenant_module DROP CONSTRAINT tenant_module_module_code_check, ADD CONSTRAINT tenant_module_code_ck CHECK (module_code IN
    ('EYE_CARE', 'BILLING', 'INVENTORY', 'PHARMACY', 'OPTICAL', 'OPTICAL_LAB', 'LABORATORY', 'RADIOLOGY', 'INSURANCE', 'MESSAGES'));
CREATE OR REPLACE FUNCTION org.permission_module(p_code TEXT) RETURNS TEXT
    LANGUAGE sql IMMUTABLE SET search_path = pg_catalog
AS $$
    SELECT CASE split_part(p_code, '.', 1)
        WHEN 'eye' THEN 'EYE_CARE'
        WHEN 'billing' THEN 'BILLING'
        WHEN 'inventory' THEN 'INVENTORY'
        WHEN 'pharmacy' THEN 'PHARMACY'
        WHEN 'optical' THEN 'OPTICAL'
        WHEN 'opticallab' THEN 'OPTICAL_LAB'
        WHEN 'lab' THEN 'LABORATORY'
        WHEN 'radiology' THEN 'RADIOLOGY'
        WHEN 'insurance' THEN 'INSURANCE'
        WHEN 'messages' THEN 'MESSAGES'
        ELSE 'CORE' END
$$;

CREATE SCHEMA insurance;
CREATE SCHEMA messages;
GRANT USAGE ON SCHEMA insurance, messages TO core_vijaya_app;
ALTER DEFAULT PRIVILEGES IN SCHEMA insurance, messages GRANT SELECT, INSERT, UPDATE, DELETE ON TABLES TO core_vijaya_app;

-- What the doctor must know before giving a medicine. NONE_KNOWN: somebody asked and the patient said no.
CREATE TABLE patient.allergy (
    id          UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id   UUID NOT NULL REFERENCES org.tenant (id),
    patient_id  UUID NOT NULL REFERENCES patient.patient (id),
    kind        TEXT NOT NULL CHECK (kind IN ('ALLERGY', 'CONDITION', 'NONE_KNOWN')),
    name        TEXT NOT NULL CHECK (length(name) BETWEEN 1 AND 200),
    reaction    TEXT CHECK (length(reaction) <= 300),
    noted_by    UUID NOT NULL REFERENCES iam.user_account (id),
    noted_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    ended_by    UUID REFERENCES iam.user_account (id),
    ended_at    TIMESTAMPTZ,
    end_reason  TEXT
);
CREATE INDEX allergy_ix ON patient.allergy (patient_id);

CREATE TABLE inventory.supplier (
    id           UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id    UUID NOT NULL REFERENCES org.tenant (id),
    name         TEXT NOT NULL CHECK (length(name) BETWEEN 2 AND 200),
    phone        TEXT,
    email        TEXT,
    address      TEXT,
    gstin        TEXT,
    drug_licence TEXT,
    status       TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'RETIRED')),
    version      INT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX supplier_name_ux ON inventory.supplier (tenant_id, lower(name));

CREATE TABLE inventory.purchase_order (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    centre_id     UUID NOT NULL REFERENCES org.centre (id),
    store_id      UUID NOT NULL REFERENCES inventory.store (id),
    supplier_id   UUID NOT NULL REFERENCES inventory.supplier (id),
    order_no      TEXT NOT NULL,
    status        TEXT NOT NULL DEFAULT 'PENDING' CHECK (status IN ('PENDING', 'APPROVED', 'REJECTED', 'PARTLY_RECEIVED', 'RECEIVED', 'CANCELLED')),
    note          TEXT,
    total_cost    NUMERIC(14,2) NOT NULL,
    requested_by  UUID NOT NULL REFERENCES iam.user_account (id),
    requested_at  TIMESTAMPTZ NOT NULL DEFAULT now(),
    decided_by    UUID REFERENCES iam.user_account (id),
    decided_at    TIMESTAMPTZ,
    decision_note TEXT,
    version       INT NOT NULL DEFAULT 0,
    UNIQUE (tenant_id, order_no),
    CHECK (decided_by IS NULL OR decided_by <> requested_by)
);
CREATE INDEX purchase_order_ix ON inventory.purchase_order (centre_id, requested_at DESC);
CREATE TABLE inventory.purchase_order_line (
    id           UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id    UUID NOT NULL REFERENCES org.tenant (id),
    order_id     UUID NOT NULL REFERENCES inventory.purchase_order (id),
    item_id      UUID NOT NULL REFERENCES inventory.item (id),
    quantity     INT NOT NULL CHECK (quantity > 0),
    received_qty INT NOT NULL DEFAULT 0 CHECK (received_qty >= 0),
    unit_cost    NUMERIC(12,2) NOT NULL CHECK (unit_cost >= 0),
    UNIQUE (order_id, item_id)
);
ALTER TABLE inventory.receipt ADD COLUMN purchase_order_id UUID REFERENCES inventory.purchase_order (id);

CREATE TABLE insurance.payer (
    id         UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id  UUID NOT NULL REFERENCES org.tenant (id),
    name       TEXT NOT NULL CHECK (length(name) BETWEEN 2 AND 200),
    kind       TEXT NOT NULL CHECK (kind IN ('INSURER', 'TPA', 'CORPORATE', 'GOVERNMENT')),
    contact    TEXT,
    status     TEXT NOT NULL DEFAULT 'ACTIVE' CHECK (status IN ('ACTIVE', 'RETIRED')),
    version    INT NOT NULL DEFAULT 0
);
CREATE UNIQUE INDEX payer_name_ux ON insurance.payer (tenant_id, lower(name));
CREATE TABLE insurance.claim (
    id              UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id       UUID NOT NULL REFERENCES org.tenant (id),
    centre_id       UUID NOT NULL REFERENCES org.centre (id),
    patient_id      UUID NOT NULL REFERENCES patient.patient (id),
    surgery_ref     UUID,
    bill_ref        UUID,
    payer_id        UUID NOT NULL REFERENCES insurance.payer (id),
    policy_no       TEXT,
    claim_no        TEXT,
    treatment       TEXT NOT NULL CHECK (length(treatment) BETWEEN 2 AND 300),
    status          TEXT NOT NULL CHECK (status IN ('PREAUTH_SENT', 'QUERY', 'PREAUTH_APPROVED', 'PREAUTH_REFUSED', 'CLAIM_SENT', 'SETTLED', 'REFUSED', 'CANCELLED')),
    asked_amount    NUMERIC(12,2) NOT NULL CHECK (asked_amount >= 0),
    approved_amount NUMERIC(12,2) CHECK (approved_amount >= 0),
    settled_amount  NUMERIC(12,2) CHECK (settled_amount >= 0),
    act_on          DATE,
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT now(),
    version         INT NOT NULL DEFAULT 0
);
CREATE INDEX claim_ix ON insurance.claim (centre_id, status);
CREATE TABLE insurance.claim_event (
    id        UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id UUID NOT NULL REFERENCES org.tenant (id),
    claim_id  UUID NOT NULL REFERENCES insurance.claim (id),
    status    TEXT NOT NULL,
    amount    NUMERIC(12,2),
    note      TEXT,
    by_user   UUID NOT NULL REFERENCES iam.user_account (id),
    at        TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX claim_event_ix ON insurance.claim_event (claim_id, at);

-- The clinic's own words per branch; without a row the built-in text is used.
CREATE TABLE messages.template (
    tenant_id  UUID NOT NULL REFERENCES org.tenant (id),
    centre_id  UUID NOT NULL REFERENCES org.centre (id),
    kind       TEXT NOT NULL CHECK (kind IN ('APPOINTMENT', 'FOLLOW_UP')),
    body       TEXT NOT NULL CHECK (length(body) BETWEEN 10 AND 600),
    PRIMARY KEY (centre_id, kind)
);
-- channel: today a person sends it by hand; a provider can fill the same table later.
CREATE TABLE messages.sent (
    id          UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id   UUID NOT NULL REFERENCES org.tenant (id),
    centre_id   UUID NOT NULL REFERENCES org.centre (id),
    patient_id  UUID NOT NULL REFERENCES patient.patient (id),
    kind        TEXT NOT NULL CHECK (kind IN ('APPOINTMENT', 'FOLLOW_UP')),
    source_ref  UUID NOT NULL,
    channel     TEXT NOT NULL CHECK (channel IN ('WHATSAPP', 'SMS', 'CALL')),
    sent_by     UUID NOT NULL REFERENCES iam.user_account (id),
    sent_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX sent_ix ON messages.sent (source_ref);

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['patient.allergy', 'inventory.supplier', 'inventory.purchase_order', 'inventory.purchase_order_line', 'insurance.payer',
                             'insurance.claim', 'insurance.claim_event', 'messages.template', 'messages.sent']
    LOOP
        EXECUTE format('ALTER TABLE %s ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format(
            'CREATE POLICY tenant_isolation ON %s USING (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) '
            || 'WITH CHECK (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    END LOOP;
    FOREACH t IN ARRAY ARRAY['patient.allergy', 'insurance.claim', 'insurance.claim_event', 'messages.sent']
    LOOP
        EXECUTE format('ALTER TABLE %s ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT org.test_mode()', t);
        EXECUTE format('CREATE POLICY test_data ON %s AS RESTRICTIVE USING (is_demo = (SELECT org.test_mode())) '
            || 'WITH CHECK (is_demo = (SELECT org.test_mode()))', t);
    END LOOP;
END $$;

-- Reminders go to real phones, so they do not work with test patients.
INSERT INTO iam.permission (code, module, description, tenant_only, with_test_patients) VALUES
  ('inventory.purchase.request', 'inventory', 'Write purchase orders and keep the supplier list', false, false),
  ('inventory.purchase.approve', 'inventory', 'Approve or refuse purchase orders written by someone else', false, false),
  ('insurance.read', 'insurance', 'See insurance claims', false, true),
  ('insurance.manage', 'insurance', 'Write and follow insurance claims', false, true),
  ('messages.send', 'messages', 'Send reminders to patients who agreed to messages', false, false);
