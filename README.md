# CareerMentor - IT Career Mentorship & ATS Platform

An end-to-end full-stack platform designed to help freshers and experienced software engineers optimize their resumes for enterprise ATS systems, receive AI-powered career mentorship, and enroll in specialized career transition programs.

---

## 🌟 Key Features

### 1. ATS Resume Assessment Engine (Section 5.2)
- **Multi-Format Extraction:** High-fidelity text extraction supporting `.pdf` (Apache PDFBox 3.0) and `.docx` (Apache POI 5.3).
- **Scanned Document Detection (FR-016):** Gracefully detects image-only/scanned resumes and informs candidates with clear guidance.
- **6-Dimension Rubric Scoring (0–100):**
  1. *Structure & Readability (20 pts)* — Section hierarchy, word count optimization.
  2. *Technical Skills & Keywords (25 pts)* — Dynamic role keyword libraries (*Full Stack, Backend, Frontend, DevOps, Data/AI, Leadership*).
  3. *Experience & Measurable Impact (20 pts)* — Quantified metrics detection (`%`, latency reductions, scale) & action verbs.
  4. *Projects & Practical Evidence (15 pts)* — Clickable GitHub repositories and live deployments.
  5. *Role & Job Description Alignment (15 pts)* — Benchmarking against standard profiles or custom job descriptions.
  6. *Completeness & Consistency (5 pts)* — Contact channels, LinkedIn, GitHub, education.
- **Threshold-Driven Guidance (FR-013):** Dynamic guidance highlighting top 3 critical fixes for scores `< 75` vs. strengths and polish for scores `≥ 75`.

### 2. Hybrid 2-Tier AI Architecture
- **Tier 1 (Deterministic Heuristic Engine):** Zero-latency, explainable rubric scoring, and fallback rule transformers.
- **Tier 2 (Pluggable LLM Integration):** Integrates with Google Gemini, OpenAI, or local Ollama to generate Google XYZ format (*"Accomplished [X] as measured by [Y], by doing [Z]"*) before/after bullet point makeovers.
- **Resilience / Circuit Breaker:** Gracefully falls back to heuristic transformers if external AI services are offline or rate-limited.

### 3. Mentorship Programs & Discovery (Section 5.1)
- **Browsing Without Registration (FR-003):** Public discovery of curated tracks:
  - *First IT Job Program* (Freshers & career switchers)
  - *Job Switch Accelerator* (Working professionals transitioning to product companies)
  - *Career Growth Masterclass* (Tech Leads & Senior Engineers targeting Staff/Managerial roles)
- **Program Details & Deep Linking (FR-004):** Interactive modals and dedicated shareable URLs (`/programs/:id`).
- **Admin Management (FR-005):** RESTful endpoints for program creation, updates, and availability toggles.

---

## 🛠️ Tech Stack

- **Backend:** Java 21, Spring Boot 3.3.5, Spring Data JPA, Flyway Migrations, PostgreSQL 16 (with H2 in-memory test fallback).
- **Frontend:** Angular 17 (Standalone Components), TypeScript, SCSS, Responsive Web Design.
- **Document Processing:** Apache PDFBox 3.0, Apache POI 5.3.

---

## 🚀 Getting Started

### Prerequisites
- **Java 21** (`openjdk@21`)
- **Maven 3.9+**
- **Node.js 18+** & **npm**
- **PostgreSQL 16**

### 1. Database Setup
```sql
CREATE USER ats_user WITH PASSWORD 'ats_password' CREATEDB;
CREATE DATABASE ats_db OWNER ats_user;
GRANT ALL PRIVILEGES ON DATABASE ats_db TO ats_user;
```

### 2. Run Backend (Spring Boot)
```bash
cd backend
mvn spring-boot:run
# Server runs on http://localhost:8080
```
*(Optional: Run with H2 in-memory database without PostgreSQL using `mvn spring-boot:run -Dspring-boot.run.profiles=h2`)*

### 3. Run Frontend (Angular)
```bash
cd frontend
npm install
npm start
# App runs on http://localhost:4200
```

---

## 📋 API Endpoints

| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/programs` | List all published programs (optional `?category=`) |
| `GET` | `/api/v1/programs/{id}` | Get detailed program information |
| `POST` | `/api/v1/resume-assessments` | Upload resume (`.pdf`/`.docx`) for diagnostic assessment |
| `GET` | `/api/v1/resume-assessments/{id}` | Retrieve stored assessment report by ID |
| `POST` | `/api/v1/admin/programs` | Create mentorship program (Admin) |
| `PUT` | `/api/v1/admin/programs/{id}` | Update program details (Admin) |
| `PATCH` | `/api/v1/admin/programs/{id}/publish` | Toggle publish status (Admin) |

---

## 📄 License
Internal Draft — Proprietary.

