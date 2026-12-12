CREATE TABLE leads (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    email VARCHAR(150),
    phone VARCHAR(30),
    career_goal TEXT NOT NULL,
    target_role VARCHAR(150),
    preferred_method VARCHAR(30) NOT NULL DEFAULT 'EMAIL',
    marketing_consent BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT chk_lead_contact CHECK (email IS NOT NULL OR phone IS NOT NULL)
);

CREATE INDEX idx_leads_email ON leads(email);
CREATE INDEX idx_leads_phone ON leads(phone);
CREATE INDEX idx_leads_created_at ON leads(created_at);
