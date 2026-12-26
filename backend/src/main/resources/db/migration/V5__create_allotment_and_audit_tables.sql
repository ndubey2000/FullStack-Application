-- V5__create_allotment_and_audit_tables.sql
CREATE TABLE allotment_rounds (
    round_id BIGSERIAL PRIMARY KEY,
    institution_id BIGINT NOT NULL REFERENCES institutions(institution_id),
    status VARCHAR(32) NOT NULL,
    approved_by BIGINT REFERENCES user_data(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_allotment_rounds_institution ON allotment_rounds(institution_id);

CREATE TABLE seat_matrix (
    matrix_id BIGSERIAL PRIMARY KEY,
    branch_id BIGINT NOT NULL REFERENCES branches(branch_id),
    round_id BIGINT NOT NULL REFERENCES allotment_rounds(round_id),
    category VARCHAR(64) NOT NULL,
    total_seats INT NOT NULL CHECK (total_seats >= 0),
    vacant_seats INT NOT NULL CHECK (vacant_seats >= 0),
    CHECK (vacant_seats <= total_seats),
    UNIQUE (branch_id, round_id, category)
);

CREATE TABLE branch_preferences (
    pref_id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES applications(application_id),
    branch_id BIGINT NOT NULL REFERENCES branches(branch_id),
    pref_order INT NOT NULL CHECK (pref_order > 0),
    UNIQUE (application_id, pref_order),
    UNIQUE (application_id, branch_id)
);

CREATE TABLE applicant_documents (
    doc_id BIGSERIAL PRIMARY KEY,
    application_id BIGINT NOT NULL REFERENCES applications(application_id),
    doc_type VARCHAR(64) NOT NULL,
    file_ref TEXT NOT NULL,
    status VARCHAR(32) NOT NULL,
    rejection_reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE merit_records (
    merit_id BIGSERIAL PRIMARY KEY,
    round_id BIGINT NOT NULL REFERENCES allotment_rounds(round_id),
    application_id BIGINT NOT NULL REFERENCES applications(application_id),
    rank INT NOT NULL CHECK (rank > 0),
    cet_percentile NUMERIC(7,4),
    UNIQUE (round_id, application_id)
);

CREATE TABLE allotments (
    allotment_id BIGSERIAL PRIMARY KEY,
    round_id BIGINT NOT NULL REFERENCES allotment_rounds(round_id),
    application_id BIGINT NOT NULL REFERENCES applications(application_id),
    branch_id BIGINT NOT NULL REFERENCES branches(branch_id),
    category VARCHAR(64) NOT NULL,
    status VARCHAR(32) NOT NULL,
    reason TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (round_id, application_id)
);

CREATE INDEX idx_allotments_round ON allotments(round_id);
CREATE INDEX idx_merit_records_round ON merit_records(round_id);

CREATE TABLE fee_receipts (
    receipt_id BIGSERIAL PRIMARY KEY,
    institution_id BIGINT NOT NULL REFERENCES institutions(institution_id),
    allotment_id BIGINT NOT NULL REFERENCES allotments(allotment_id),
    receipt_no VARCHAR(64) NOT NULL,
    amount NUMERIC(12,2),
    raw_fee_value VARCHAR(64),
    recorded_by BIGINT REFERENCES user_data(user_id),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (institution_id, receipt_no)
);

CREATE INDEX idx_fee_receipts_institution ON fee_receipts(institution_id);

CREATE TABLE import_jobs (
    job_id BIGSERIAL PRIMARY KEY,
    institution_id BIGINT NOT NULL REFERENCES institutions(institution_id),
    source_file_version VARCHAR(128),
    is_dry_run BOOLEAN NOT NULL DEFAULT TRUE,
    status VARCHAR(32) NOT NULL,
    total_rows INT NOT NULL DEFAULT 0,
    success_rows INT NOT NULL DEFAULT 0,
    error_rows INT NOT NULL DEFAULT 0,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_import_jobs_institution ON import_jobs(institution_id);

CREATE TABLE audit_events (
    event_id BIGSERIAL PRIMARY KEY,
    institution_id BIGINT NOT NULL REFERENCES institutions(institution_id),
    actor_id BIGINT REFERENCES user_data(user_id),
    action VARCHAR(128) NOT NULL,
    entity_type VARCHAR(64) NOT NULL,
    entity_id BIGINT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_audit_events_institution ON audit_events(institution_id);