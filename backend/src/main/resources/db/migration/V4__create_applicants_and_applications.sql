-- V4__create_applicants_and_applications.sql
CREATE TABLE applicants (
    applicant_id BIGSERIAL PRIMARY KEY,
    institution_id BIGINT NOT NULL REFERENCES institutions(institution_id),
    name VARCHAR(255) NOT NULL,
    dob DATE,
    mobile VARCHAR(32),
    email VARCHAR(255),
    cet_roll_no VARCHAR(64),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_applicants_institution ON applicants(institution_id);

CREATE TABLE applications (
    application_id BIGSERIAL PRIMARY KEY,
    institution_id BIGINT NOT NULL REFERENCES institutions(institution_id),
    applicant_id BIGINT NOT NULL REFERENCES applicants(applicant_id),
    application_no VARCHAR(64) NOT NULL,
    category VARCHAR(64),
    admission_type VARCHAR(64),
    cet_percentile NUMERIC(7,4),
    cet_raw_score VARCHAR(64),
    cet_raw_type VARCHAR(32),
    status VARCHAR(64) NOT NULL,
    remark TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (institution_id, application_no)
);

CREATE INDEX idx_applications_institution ON applications(institution_id);
CREATE INDEX idx_applications_applicant ON applications(applicant_id);