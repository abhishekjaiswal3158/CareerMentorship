-- V6: Create Users Table for Microsoft Entra External ID (MSAL) and link Resume Assessments

CREATE TABLE users (
    id BIGSERIAL PRIMARY KEY,
    entra_subject VARCHAR(150) NOT NULL UNIQUE,
    email VARCHAR(200),
    display_name VARCHAR(200),
    role VARCHAR(30) NOT NULL DEFAULT 'USER',
    last_login_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_users_entra_subject ON users(entra_subject);
CREATE INDEX idx_users_email ON users(email);

ALTER TABLE resume_assessments
    ADD COLUMN user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;

CREATE INDEX idx_resume_assessments_user_id ON resume_assessments(user_id);
