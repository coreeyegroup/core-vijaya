-- Daily workflow options (ADR-0020).
ALTER TABLE org.centre
    -- When a branch collects the consultation fee. BEFORE only marks unpaid visits; it never stops care.
    ADD COLUMN payment_timing TEXT NOT NULL DEFAULT 'AFTER_CONSULTATION'
        CHECK (payment_timing IN ('BEFORE_CONSULTATION', 'AFTER_CONSULTATION')),
    -- Printed at the foot of prescriptions (for example the emergency number).
    ADD COLUMN print_note TEXT,
    -- Lets the front desk print the patient's prescription (medicines, advice, glasses), without opening the notes.
    ADD COLUMN desk_prints BOOLEAN NOT NULL DEFAULT false;

-- Clinical staff of one centre may read the earlier eye records of their own patient from the other centres.
ALTER TABLE org.tenant ADD COLUMN shared_clinical_history BOOLEAN NOT NULL DEFAULT false;

-- A follow-up that will not be booked (patient declined, went elsewhere, could not be reached).
CREATE TABLE eyecare.follow_up_closure (
    visit_id   UUID PRIMARY KEY REFERENCES eyecare.visit (id),
    tenant_id  UUID NOT NULL REFERENCES org.tenant (id),
    reason     TEXT NOT NULL,
    closed_by  UUID NOT NULL REFERENCES iam.user_account (id),
    closed_at  TIMESTAMPTZ NOT NULL DEFAULT now()
);
ALTER TABLE eyecare.follow_up_closure ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON eyecare.follow_up_closure
    USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
