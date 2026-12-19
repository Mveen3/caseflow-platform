-- V1__init.sql: Core case management schema (PostgreSQL 16 & H2 PostgreSQL-mode compatible)

CREATE TABLE cases (
    id          UUID                     PRIMARY KEY,
    title       VARCHAR(160)             NOT NULL,
    description VARCHAR(2000),
    case_type   VARCHAR(40)              NOT NULL,
    priority    VARCHAR(20)              NOT NULL,
    status      VARCHAR(20)              NOT NULL,
    assignee    VARCHAR(100),
    version     BIGINT                   NOT NULL DEFAULT 0,
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL,
    updated_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_cases_status ON cases (status);
CREATE INDEX idx_cases_created_at ON cases (created_at DESC);

CREATE TABLE case_audit_events (
    id          UUID                     PRIMARY KEY,
    case_id     UUID                     NOT NULL REFERENCES cases (id) ON DELETE CASCADE,
    from_status VARCHAR(20),
    to_status   VARCHAR(20)              NOT NULL,
    actor       VARCHAR(100)             NOT NULL,
    note        VARCHAR(500),
    created_at  TIMESTAMP WITH TIME ZONE NOT NULL
);

CREATE INDEX idx_audit_case_created ON case_audit_events (case_id, created_at);
