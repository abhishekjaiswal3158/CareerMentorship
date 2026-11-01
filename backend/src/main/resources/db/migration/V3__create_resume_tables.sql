-- V3: Create Resume and Assessment Tables

CREATE TABLE resume_files (
    id BIGSERIAL PRIMARY KEY,
    file_name VARCHAR(255) NOT NULL,
    file_type VARCHAR(100) NOT NULL,
    file_size BIGINT NOT NULL,
    storage_key VARCHAR(255),
    text_content TEXT,
    processing_status VARCHAR(50) NOT NULL DEFAULT 'COMPLETED',
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE TABLE resume_assessments (
    id BIGSERIAL PRIMARY KEY,
    resume_file_id BIGINT REFERENCES resume_files(id) ON DELETE CASCADE,
    target_role VARCHAR(150) NOT NULL,
    job_description TEXT,
    overall_score INTEGER NOT NULL,
    structure_score INTEGER NOT NULL,
    skills_score INTEGER NOT NULL,
    experience_score INTEGER NOT NULL,
    projects_score INTEGER NOT NULL,
    alignment_score INTEGER NOT NULL,
    completeness_score INTEGER NOT NULL,
    feedback_json TEXT NOT NULL,
    recommended_program_id BIGINT REFERENCES programs(id) ON DELETE SET NULL,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
);

CREATE INDEX idx_resume_assessments_role ON resume_assessments(target_role);
CREATE INDEX idx_resume_assessments_score ON resume_assessments(overall_score);
CREATE INDEX idx_resume_assessments_created ON resume_assessments(created_at);

