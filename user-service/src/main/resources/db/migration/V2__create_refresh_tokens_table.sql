-- V2: refresh_tokens table (Feature 1: refresh token, see docs/features/refresh-token.md)
-- One row = one login on one device. A user can have many rows (phone + laptop).
-- Never edit this file after it has run. For changes, add V3__...

CREATE TABLE refresh_tokens (
    id          UUID         PRIMARY KEY DEFAULT gen_random_uuid(),

    -- Whose token is this?
    -- ON DELETE CASCADE: if the user is deleted, all their tokens are deleted too.
    user_id     UUID         NOT NULL REFERENCES users(id) ON DELETE CASCADE,

    -- [IMPORTANT] We store only the SHA-256 hash, never the real token.
    -- If the DB leaks, the hashes are useless. We find a row by hashing what the client sends.
    token_hash  TEXT         NOT NULL,

    -- When the token stops working (login time + 7 days).
    expires_at  TIMESTAMPTZ  NOT NULL,

    -- NULL = active. A date = revoked (used for refresh, logged out, or stolen).
    revoked_at  TIMESTAMPTZ,

    created_at  TIMESTAMPTZ  NOT NULL DEFAULT now(),

    -- UNIQUE also creates an index, so the lookup by hash is fast.
    CONSTRAINT uk_refresh_tokens_hash UNIQUE (token_hash)
);

-- For "revoke all tokens of this user" (logout from all devices, stolen token detected).
CREATE INDEX idx_refresh_tokens_user_id ON refresh_tokens (user_id);
