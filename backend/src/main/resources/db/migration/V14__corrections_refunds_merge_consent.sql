-- Corrections, refunds, GST papers, duplicate patients, consent and late entry (ADR-0021).

------------------------------------------------------------------------------
-- Corrections: the record shows the right values, the wrong ones stay readable
------------------------------------------------------------------------------
CREATE TABLE eyecare.record_correction (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    visit_id      UUID NOT NULL REFERENCES eyecare.visit (id),
    section       TEXT NOT NULL CHECK (section IN ('OPTOMETRY', 'CONSULTATION')),
    reason        TEXT NOT NULL,
    before_values JSONB NOT NULL,
    after_values  JSONB NOT NULL,
    corrected_by  UUID NOT NULL REFERENCES iam.user_account (id),
    corrected_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX record_correction_visit_ix ON eyecare.record_correction (visit_id, corrected_at);

-- A visit written on paper while the system was not reachable, typed in later under its real date.
ALTER TABLE eyecare.visit ADD COLUMN entered_late BOOLEAN NOT NULL DEFAULT false;

------------------------------------------------------------------------------
-- Credit notes and refunds
------------------------------------------------------------------------------
CREATE TABLE billing.credit_note (
    id              UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id       UUID NOT NULL REFERENCES org.tenant (id),
    centre_id       UUID NOT NULL REFERENCES org.centre (id),
    bill_id         UUID NOT NULL REFERENCES billing.bill (id),
    credit_note_no  TEXT,          -- given on approval
    issue_date      DATE,
    amount          NUMERIC(12,2) NOT NULL CHECK (amount > 0),   -- tax included
    reason          TEXT NOT NULL,
    status          TEXT NOT NULL DEFAULT 'REQUESTED' CHECK (status IN ('REQUESTED', 'APPROVED', 'REJECTED')),
    requested_by    UUID NOT NULL REFERENCES iam.user_account (id),
    requested_at    TIMESTAMPTZ NOT NULL DEFAULT now(),
    decided_by      UUID REFERENCES iam.user_account (id),
    decided_at      TIMESTAMPTZ,
    decision_note   TEXT,
    UNIQUE (tenant_id, credit_note_no),
    CHECK (decided_by IS NULL OR decided_by <> requested_by),
    CHECK ((status = 'APPROVED') = (credit_note_no IS NOT NULL AND issue_date IS NOT NULL))
);
CREATE UNIQUE INDEX credit_note_open_ux ON billing.credit_note (bill_id) WHERE status = 'REQUESTED';
CREATE INDEX credit_note_day_ix ON billing.credit_note (centre_id, issue_date);

-- An approved credit lowers what the bill is worth. Until the money is handed back, more is paid than due.
ALTER TABLE billing.bill ADD COLUMN credited_amount NUMERIC(12,2) NOT NULL DEFAULT 0;
DO $$
DECLARE c TEXT;
BEGIN
    SELECT conname INTO STRICT c FROM pg_constraint
    WHERE conrelid = 'billing.bill'::regclass AND contype = 'c' AND pg_get_constraintdef(oid) LIKE '%paid_amount <= net_amount%';
    EXECUTE format('ALTER TABLE billing.bill DROP CONSTRAINT %I', c);
END $$;
ALTER TABLE billing.bill
    ADD CONSTRAINT bill_paid_ck CHECK (paid_amount >= 0 AND paid_amount <= net_amount + credited_amount),
    ADD CONSTRAINT bill_credited_ck CHECK (credited_amount >= 0 AND net_amount >= 0);

-- Money given back is a payment with a minus sign, so collections and the day close stay right.
ALTER TABLE billing.payment DROP CONSTRAINT payment_amount_check;
ALTER TABLE billing.payment
    ADD COLUMN refund BOOLEAN NOT NULL DEFAULT false,
    ADD CONSTRAINT payment_amount_ck CHECK ((refund AND amount < 0) OR (NOT refund AND amount > 0));

UPDATE iam.permission SET description = 'Approve or reject discounts and refunds requested by others' WHERE code = 'billing.discount.approve';

-- HSN or SAC code, printed on GST papers.
ALTER TABLE billing.tariff_item ADD COLUMN hsn_sac TEXT CHECK (hsn_sac IS NULL OR hsn_sac ~ '^[0-9]{4,8}$');
ALTER TABLE billing.bill_line ADD COLUMN hsn_sac TEXT;
UPDATE billing.tariff_item SET hsn_sac = '9993'
WHERE gst_rate = 0 AND category IN ('REGISTRATION', 'CONSULTATION', 'INVESTIGATION', 'PROCEDURE', 'SURGERY_PACKAGE');

------------------------------------------------------------------------------
-- Duplicate patient records and consent
------------------------------------------------------------------------------
ALTER TABLE patient.patient DROP CONSTRAINT patient_status_check;
ALTER TABLE patient.patient
    ADD COLUMN merged_into_id UUID REFERENCES patient.patient (id),
    ADD CONSTRAINT patient_status_ck CHECK (status IN ('ACTIVE', 'INACTIVE', 'MERGED')),
    ADD CONSTRAINT patient_merged_ck CHECK ((status = 'MERGED') = (merged_into_id IS NOT NULL) AND merged_into_id IS DISTINCT FROM id);

CREATE TABLE patient.merge (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    from_id       UUID NOT NULL REFERENCES patient.patient (id),
    into_id       UUID NOT NULL REFERENCES patient.patient (id),
    reason        TEXT NOT NULL,
    before_from   JSONB NOT NULL,   -- both records as they were, and which rows moved: enough to undo by hand
    before_into   JSONB NOT NULL,
    moved         TEXT NOT NULL,
    merged_by     UUID NOT NULL REFERENCES iam.user_account (id),
    merged_at     TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE TABLE patient.consent (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    patient_id    UUID NOT NULL REFERENCES patient.patient (id),
    kind          TEXT NOT NULL CHECK (kind IN ('CARE_AND_RECORDS', 'MESSAGES')),
    granted       BOOLEAN NOT NULL,
    method        TEXT NOT NULL CHECK (method IN ('SIGNED_PAPER', 'VERBAL')),
    given_by      TEXT,             -- empty = the patient; otherwise the guardian's name
    recorded_by   UUID NOT NULL REFERENCES iam.user_account (id),
    recorded_at   TIMESTAMPTZ NOT NULL DEFAULT now()
);
CREATE INDEX consent_patient_ix ON patient.consent (patient_id, recorded_at DESC);

INSERT INTO iam.permission (code, module, description, tenant_only) VALUES
  ('patient.merge', 'patient', 'Join two records of the same patient into one', false);

------------------------------------------------------------------------------
-- Shared computers
------------------------------------------------------------------------------
ALTER TABLE org.centre ADD COLUMN idle_minutes INT NOT NULL DEFAULT 30 CHECK (idle_minutes BETWEEN 5 AND 120);

DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY['eyecare.record_correction', 'billing.credit_note', 'patient.merge', 'patient.consent']
    LOOP
        EXECUTE format('ALTER TABLE %s ENABLE ROW LEVEL SECURITY', t);
        EXECUTE format(
            'CREATE POLICY tenant_isolation ON %s USING (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid) '
            || 'WITH CHECK (tenant_id = nullif(current_setting(''app.tenant_id'', true), '''')::uuid)', t);
    END LOOP;
END $$;
