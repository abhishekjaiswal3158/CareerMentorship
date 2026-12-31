-- Accounts are no longer tied to Microsoft. One account can be opened with several sign-in services.
ALTER TABLE users RENAME COLUMN entra_subject TO subject;
ALTER INDEX idx_users_entra_subject RENAME TO idx_users_subject;

CREATE TABLE user_identities (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    provider VARCHAR(50) NOT NULL,
    provider_subject VARCHAR(255) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_user_identities UNIQUE (provider, provider_subject)
);

CREATE INDEX idx_user_identities_user ON user_identities(user_id);
