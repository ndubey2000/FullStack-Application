CREATE TABLE branches (
    branch_id BIGSERIAL PRIMARY KEY,
    institution_id BIGINT NOT NULL REFERENCES institutions(institution_id),
    code VARCHAR(64) NOT NULL,
    name VARCHAR(255) NOT NULL,
    intake INT NOT NULL CHECK (intake >= 0),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    UNIQUE (institution_id, code)
);

CREATE INDEX idx_branches_institution ON branches(institution_id);