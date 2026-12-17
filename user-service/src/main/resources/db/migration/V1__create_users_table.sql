-- V1: users table
-- CITEXT = case-insensitive text (email ke liye)
CREATE EXTENSION IF NOT EXISTS citext;

CREATE TABLE users (
    id             UUID         PRIMARY KEY DEFAULT gen_random_uuid(),
    email          CITEXT       NOT NULL,
    password_hash  TEXT         NOT NULL,
    full_name      TEXT         NOT NULL,
    role           TEXT         NOT NULL DEFAULT 'USER',
    is_active      BOOLEAN      NOT NULL DEFAULT true,
    created_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),
    updated_at     TIMESTAMPTZ  NOT NULL DEFAULT now(),

    CONSTRAINT uk_users_email UNIQUE (email),
    CONSTRAINT ck_users_role  CHECK (role IN ('USER', 'ADMIN'))
);