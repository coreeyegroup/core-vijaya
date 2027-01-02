-- Phase 8: printers of a branch, and the problem list (ADR-0024).
ALTER TABLE org.centre
    ADD COLUMN token_paper   TEXT NOT NULL DEFAULT 'MM80' CHECK (token_paper IN ('MM58', 'MM80', 'A5', 'A4')),
    ADD COLUMN sheet_paper   TEXT NOT NULL DEFAULT 'A4' CHECK (sheet_paper IN ('A4', 'A5')),
    -- Height of the clinic's own pre-printed heading; 0 = the program prints the heading.
    ADD COLUMN letterhead_mm INT NOT NULL DEFAULT 0 CHECK (letterhead_mm BETWEEN 0 AND 90);

CREATE TABLE setup.problem (
    id            UUID PRIMARY KEY DEFAULT uuidv7(),
    tenant_id     UUID NOT NULL REFERENCES org.tenant (id),
    centre_id     UUID NOT NULL REFERENCES org.centre (id),
    title         TEXT NOT NULL CHECK (length(title) BETWEEN 1 AND 200),
    details       TEXT CHECK (length(details) <= 2000),
    urgency       TEXT NOT NULL CHECK (urgency IN ('STOPS_WORK', 'SLOWS_WORK', 'WISH')),
    status        TEXT NOT NULL DEFAULT 'OPEN' CHECK (status IN ('OPEN', 'CLOSED')),
    reported_by   UUID NOT NULL REFERENCES iam.user_account (id),
    reported_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    answer        TEXT CHECK (length(answer) <= 1000),
    closed_by     UUID REFERENCES iam.user_account (id),
    closed_at     TIMESTAMPTZ
);
CREATE INDEX problem_ix ON setup.problem (centre_id, status, reported_at DESC);
ALTER TABLE setup.problem ENABLE ROW LEVEL SECURITY;
CREATE POLICY tenant_isolation ON setup.problem USING (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid)
    WITH CHECK (tenant_id = nullif(current_setting('app.tenant_id', true), '')::uuid);
