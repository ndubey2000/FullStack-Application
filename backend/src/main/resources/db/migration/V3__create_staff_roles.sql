CREATE TABLE user_data (
    user_id        BIGSERIAL PRIMARY KEY,
    institution_id BIGINT       REFERENCES institutions(institution_id),
    email          VARCHAR(255) NOT NULL,
    password_hash  VARCHAR(255) NOT NULL,
    role           VARCHAR(64)  NOT NULL,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT NOW(),
    last_login     TIMESTAMPTZ,

    CONSTRAINT uq_user_data_inst_email    UNIQUE (institution_id, email),
    CONSTRAINT chk_user_data_role CHECK (
        role IN ('APPLICANT', 'PRINCIPAL', 'ACCOUNTS', 'OFFICE_STAFF', 'ADMIN_STAFF', 'SUPER_ADMIN', 'STAFF_USER', 'ADMISSIONS_IN_CHARGE')
    )
);

CREATE INDEX IF NOT EXISTS idx_user_data_institution
    ON user_data(institution_id);