CREATE TABLE institutions (
    institution_id BIGSERIAL PRIMARY KEY,
    code VARCHAR(64) NOT NULL UNIQUE,
    name VARCHAR(255) NOT NULL,
    status VARCHAR(32) NOT NULL DEFAULT 'ACTIVE',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),

    CONSTRAINT chk_institutions_status
        CHECK (status IN ('ACTIVE', 'INACTIVE', 'SUSPENDED'))
);