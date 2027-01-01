-- Staff profiles and centre (branch) details, editable on screen (ADR-0018).
ALTER TABLE workforce.person
    ADD COLUMN title                   TEXT,
    ADD COLUMN mobile                  TEXT,
    ADD COLUMN alternate_phone         TEXT,
    ADD COLUMN address                 TEXT,
    ADD COLUMN emergency_contact_name  TEXT,
    ADD COLUMN emergency_contact_phone TEXT,
    ADD COLUMN qualification           TEXT,
    ADD COLUMN specialisation          TEXT,
    ADD COLUMN registration_no         TEXT,
    ADD COLUMN registration_council    TEXT,
    ADD COLUMN registration_valid_to   DATE,
    ADD COLUMN joined_on               DATE,
    -- Who added the person: may open and complete the record until the first posting.
    ADD COLUMN created_by              UUID;

ALTER TABLE org.centre
    ADD COLUMN is_main         BOOLEAN NOT NULL DEFAULT false,
    ADD COLUMN address_line1   TEXT,
    ADD COLUMN address_line2   TEXT,
    ADD COLUMN landmark        TEXT,
    ADD COLUMN city            TEXT,
    ADD COLUMN state           TEXT,
    ADD COLUMN pincode         TEXT,
    ADD COLUMN phone           TEXT,
    ADD COLUMN mobile          TEXT,
    ADD COLUMN email           TEXT,
    ADD COLUMN timings         TEXT,
    ADD COLUMN gstin           TEXT,
    ADD COLUMN registration_no TEXT;
CREATE UNIQUE INDEX centre_one_main_ux ON org.centre (tenant_id) WHERE is_main;
