-- One system for real and test patients (ADR-0023). Every row that belongs to a patient, or counts
-- patients or money, says whether it is test data, and a session sees only one of the two kinds.

-- The session works with test patients: switched on for it, or the whole organisation is sample data.
CREATE FUNCTION org.test_mode() RETURNS BOOLEAN LANGUAGE sql STABLE AS $$
    SELECT coalesce(nullif(current_setting('app.test', true), '')::boolean, false)
        OR coalesce((SELECT t.is_demo FROM org.tenant t WHERE t.id = nullif(current_setting('app.tenant_id', true), '')::uuid), false)
$$;

-- Test patients inside an organisation with real ones: real settings, staff and stock must not change.
CREATE FUNCTION org.practising() RETURNS BOOLEAN LANGUAGE sql STABLE AS $$
    SELECT coalesce(nullif(current_setting('app.test', true), '')::boolean, false)
       AND NOT coalesce((SELECT t.is_demo FROM org.tenant t WHERE t.id = nullif(current_setting('app.tenant_id', true), '')::uuid), false)
$$;

ALTER TABLE patient.patient ALTER COLUMN is_demo SET DEFAULT org.test_mode();
DO $$
DECLARE t TEXT;
BEGIN
    FOREACH t IN ARRAY ARRAY[
        'patient.patient', 'patient.uhid_counter', 'patient.merge', 'patient.consent',
        'eyecare.daily_counter', 'eyecare.appointment', 'eyecare.visit', 'eyecare.optometry_record', 'eyecare.consultation',
        'eyecare.surgery_case', 'eyecare.follow_up_closure', 'eyecare.record_correction',
        'billing.counter', 'billing.bill', 'billing.bill_line', 'billing.payment', 'billing.day_close', 'billing.credit_note',
        'pharmacy.prescription', 'pharmacy.prescription_line', 'pharmacy.sale', 'pharmacy.sale_line', 'pharmacy.sale_return',
        'optical.spectacle_order', 'optical.lab_job', 'optical.lab_job_event',
        'diagnostics.diagnostic_order', 'diagnostics.lab_result']
    LOOP
        IF t <> 'patient.patient' THEN
            EXECUTE format('ALTER TABLE %s ADD COLUMN is_demo BOOLEAN NOT NULL DEFAULT org.test_mode()', t);
        END IF;
        EXECUTE format('UPDATE %s SET is_demo = true WHERE NOT is_demo AND tenant_id IN (SELECT id FROM org.tenant WHERE is_demo)', t);
        -- Restrictive: on top of the separation of organisations. New rows get the kind of the session and keep it.
        EXECUTE format('CREATE POLICY test_data ON %s AS RESTRICTIVE USING (is_demo = (SELECT org.test_mode())) '
            || 'WITH CHECK (is_demo = (SELECT org.test_mode()))', t);
    END LOOP;
END $$;

-- Own numbers: the real series stay without gaps.
ALTER TABLE patient.uhid_counter DROP CONSTRAINT uhid_counter_pkey, ADD PRIMARY KEY (tenant_id, is_demo);
ALTER TABLE patient.uhid_counter ALTER COLUMN prefix SET DEFAULT 'VEC';
UPDATE patient.uhid_counter SET prefix = CASE WHEN is_demo THEN 'TEST' ELSE 'VEC' END WHERE prefix = 'NH';
ALTER TABLE billing.counter DROP CONSTRAINT counter_pkey, ADD PRIMARY KEY (centre_id, is_demo, period);
ALTER TABLE eyecare.daily_counter DROP CONSTRAINT daily_counter_pkey, ADD PRIMARY KEY (centre_id, business_date, is_demo, kind);
ALTER TABLE eyecare.visit DROP CONSTRAINT visit_centre_id_visit_date_token_no_key, ADD UNIQUE (centre_id, visit_date, is_demo, token_no);
DROP INDEX billing.day_close_open_ux;
CREATE UNIQUE INDEX day_close_open_ux ON billing.day_close (centre_id, business_date, is_demo) WHERE status <> 'REJECTED';

-- Test staff have their own code: T10001. Codes already given stay.
CREATE SEQUENCE workforce.test_employee_no_seq START WITH 10001 MINVALUE 10001;

-- What works with test patients. Everything else changes real settings, staff or stock, or shows real records.
ALTER TABLE iam.permission ADD COLUMN with_test_patients BOOLEAN NOT NULL DEFAULT false;
UPDATE iam.permission SET with_test_patients = true
WHERE (module IN ('patient', 'eyecare', 'billing') AND code <> 'billing.tariff.manage')
   OR code IN ('org.centre.read', 'pharmacy.prescribe', 'pharmacy.read');
