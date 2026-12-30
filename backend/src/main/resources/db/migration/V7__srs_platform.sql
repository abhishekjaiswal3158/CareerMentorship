-- V7: SRS platform tables: private reports, lead management, accounts, mentors, orders,
-- payments, enrollments, five-stage progress, premium services, notifications, audit, privacy.

-- Private resume reports: the address uses a random token, never the row number
ALTER TABLE resume_assessments ADD COLUMN public_token VARCHAR(36);
UPDATE resume_assessments SET public_token = gen_random_uuid()::text;
ALTER TABLE resume_assessments ALTER COLUMN public_token SET NOT NULL;
ALTER TABLE resume_assessments ADD CONSTRAINT uq_resume_assessments_token UNIQUE (public_token);

-- Email and password accounts (Microsoft accounts leave these empty)
ALTER TABLE users ADD COLUMN local_email VARCHAR(200) UNIQUE;
ALTER TABLE users ADD COLUMN password_hash VARCHAR(100);

-- Program page content managed by admins
ALTER TABLE programs ADD COLUMN audience TEXT;
ALTER TABLE programs ADD COLUMN eligibility TEXT;
ALTER TABLE programs ADD COLUMN program_format TEXT;
ALTER TABLE programs ADD COLUMN sessions_info TEXT;
ALTER TABLE programs ADD COLUMN outcomes TEXT;
ALTER TABLE programs ADD COLUMN weekly_plan TEXT;
ALTER TABLE programs ADD COLUMN refund_terms TEXT;
ALTER TABLE programs ADD COLUMN study_resources TEXT;

-- Lead management
ALTER TABLE leads ADD COLUMN source VARCHAR(30) NOT NULL DEFAULT 'CHATBOT';
ALTER TABLE leads ADD COLUMN status VARCHAR(30) NOT NULL DEFAULT 'NEW';
ALTER TABLE leads ADD COLUMN contact_consent BOOLEAN NOT NULL DEFAULT FALSE;
ALTER TABLE leads ADD COLUMN experience_level VARCHAR(50);
ALTER TABLE leads ADD COLUMN preferred_time VARCHAR(100);
ALTER TABLE leads ADD COLUMN message TEXT;
ALTER TABLE leads ADD COLUMN program_id BIGINT REFERENCES programs(id) ON DELETE SET NULL;
ALTER TABLE leads ADD COLUMN user_id BIGINT REFERENCES users(id) ON DELETE SET NULL;
ALTER TABLE leads ADD COLUMN assigned_to VARCHAR(200);
ALTER TABLE leads ADD COLUMN follow_up_at TIMESTAMP;
ALTER TABLE leads ADD COLUMN counselling_at TIMESTAMP;
ALTER TABLE leads ADD COLUMN last_contact_at TIMESTAMP;
ALTER TABLE leads ADD COLUMN updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP;
CREATE INDEX idx_leads_status ON leads(status);
CREATE INDEX idx_leads_follow_up ON leads(follow_up_at);

CREATE TABLE lead_activities (
    id BIGSERIAL PRIMARY KEY,
    lead_id BIGINT NOT NULL REFERENCES leads(id) ON DELETE CASCADE,
    actor VARCHAR(200) NOT NULL,
    activity_type VARCHAR(30) NOT NULL,
    detail TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_lead_activities_lead ON lead_activities(lead_id, created_at);

CREATE TABLE mentors (
    id BIGSERIAL PRIMARY KEY,
    name VARCHAR(150) NOT NULL,
    job_title VARCHAR(150) NOT NULL,
    company VARCHAR(150),
    expertise VARCHAR(500),
    experience_years INTEGER,
    bio TEXT,
    photo_url VARCHAR(500),
    linkedin_url VARCHAR(500),
    published BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

-- Optional paid service. Price and publishing are decided by the team in the admin area.
CREATE TABLE premium_services (
    id BIGSERIAL PRIMARY KEY,
    code VARCHAR(60) NOT NULL UNIQUE,
    title VARCHAR(200) NOT NULL,
    description TEXT NOT NULL,
    content TEXT NOT NULL,
    price DECIMAL(10, 2) NOT NULL,
    currency VARCHAR(10) NOT NULL DEFAULT 'INR',
    access_days INTEGER,
    published BOOLEAN NOT NULL DEFAULT FALSE
);

CREATE TABLE enrollments (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT NOT NULL REFERENCES users(id),
    program_id BIGINT NOT NULL REFERENCES programs(id),
    mentor_user_id BIGINT REFERENCES users(id) ON DELETE SET NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    activated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    CONSTRAINT uq_enrollment_user_program UNIQUE (user_id, program_id)
);
CREATE INDEX idx_enrollments_mentor ON enrollments(mentor_user_id);

CREATE TABLE purchase_orders (
    id BIGSERIAL PRIMARY KEY,
    public_ref VARCHAR(36) NOT NULL UNIQUE,
    user_id BIGINT NOT NULL REFERENCES users(id),
    purchase_type VARCHAR(20) NOT NULL,
    program_id BIGINT REFERENCES programs(id),
    premium_service_id BIGINT REFERENCES premium_services(id),
    enrollment_id BIGINT REFERENCES enrollments(id),
    item_title VARCHAR(200) NOT NULL,
    terms_snapshot TEXT,
    amount_minor BIGINT NOT NULL,
    currency VARCHAR(10) NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    provider VARCHAR(30) NOT NULL,
    provider_order_id VARCHAR(100) NOT NULL UNIQUE,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_orders_user ON purchase_orders(user_id, created_at);

-- One row for each provider notification. The unique event id makes repeats harmless.
CREATE TABLE payments (
    id BIGSERIAL PRIMARY KEY,
    order_id BIGINT NOT NULL REFERENCES purchase_orders(id),
    event_id VARCHAR(100) NOT NULL UNIQUE,
    provider_payment_id VARCHAR(100),
    status VARCHAR(20) NOT NULL,
    amount_minor BIGINT NOT NULL,
    currency VARCHAR(10) NOT NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_payments_order ON payments(order_id);

CREATE TABLE milestones (
    id BIGSERIAL PRIMARY KEY,
    enrollment_id BIGINT NOT NULL REFERENCES enrollments(id) ON DELETE CASCADE,
    code VARCHAR(40) NOT NULL,
    sequence INTEGER NOT NULL,
    status VARCHAR(20) NOT NULL DEFAULT 'NOT_STARTED',
    started_at TIMESTAMP,
    completed_at TIMESTAMP,
    completed_by VARCHAR(200),
    student_note TEXT,
    student_link VARCHAR(500),
    submitted_at TIMESTAMP,
    feedback TEXT,
    session_at TIMESTAMP,
    meeting_link VARCHAR(500),
    version BIGINT NOT NULL DEFAULT 0,
    CONSTRAINT uq_milestone_code UNIQUE (enrollment_id, code)
);

CREATE TABLE premium_entitlements (
    id BIGSERIAL PRIMARY KEY,
    enrollment_id BIGINT NOT NULL REFERENCES enrollments(id) ON DELETE CASCADE,
    premium_service_id BIGINT NOT NULL REFERENCES premium_services(id),
    order_id BIGINT NOT NULL UNIQUE REFERENCES purchase_orders(id),
    activated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    expires_at TIMESTAMP
);
CREATE INDEX idx_entitlements_enrollment ON premium_entitlements(enrollment_id);

-- user_id empty means the notice is for the admin team
CREATE TABLE notifications (
    id BIGSERIAL PRIMARY KEY,
    user_id BIGINT REFERENCES users(id) ON DELETE CASCADE,
    title VARCHAR(200) NOT NULL,
    body TEXT,
    link VARCHAR(300),
    read_at TIMESTAMP,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_notifications_user ON notifications(user_id, created_at);

CREATE TABLE audit_events (
    id BIGSERIAL PRIMARY KEY,
    actor VARCHAR(200) NOT NULL,
    action VARCHAR(60) NOT NULL,
    entity_type VARCHAR(40) NOT NULL,
    entity_id VARCHAR(60),
    detail TEXT,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);
CREATE INDEX idx_audit_created ON audit_events(created_at);

CREATE TABLE privacy_requests (
    id BIGSERIAL PRIMARY KEY,
    email VARCHAR(200) NOT NULL,
    request_type VARCHAR(20) NOT NULL,
    details TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'OPEN',
    handled_by VARCHAR(200),
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    handled_at TIMESTAMP
);

INSERT INTO premium_services (code, title, description, content, price, published) VALUES (
    'REAL_TIME_INTERVIEW_ASSISTANCE',
    'Real-Time Interview Assistance',
    'Live, one-to-one practice before your interview: a mentor joins a practice session, stops you when an answer goes wrong and helps you fix it on the spot. For preparation only. It never includes hidden help during an employer''s interview or test.',
    'Your access is active. Use "Ask for a session" to tell us your interview date, the role and the round you want to practise. A mentor will confirm the time.',
    0, FALSE);
