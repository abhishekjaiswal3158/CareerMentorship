# TechCounsel — IT Career Mentorship & Hybrid LLM ATS Platform

An end-to-end full-stack platform helping freshers and experienced IT professionals evaluate and optimize their resumes for Applicant Tracking Systems (ATS), receive AI-powered feedback and bullet rewrites, explore mentorship tracks, and connect with career programs.

Built from the specifications in [`IT_Career_Mentorship_Platform_SRS_v1.0.docx`](IT_Career_Mentorship_Platform_SRS_v1.0.docx) (Sections **5.1 Homepage & Program Discovery** and **5.2 Resume Assessment**).

---

## Key Features

### 1. Hybrid LLM + ATS Resume Assessment Engine (SRS Section 5.2 & 6)
- **Multi-Format Text Extraction:** Extracts clean text from `.pdf` (**Apache PDFBox 3.0.3**) and `.docx` (**Apache POI 5.3.0**) uploads up to 10 MB (`FR-007`, `FR-008`, `FR-010`).
- **Scanned / Image-Only PDF Detection (`FR-016`):** Detects PDFs with `< 50` extractable characters and returns a `422 Unprocessable Entity` guidance message instead of producing misleading `0` scores.
- **Role & Custom Job Description Matching (`FR-009`):** Supports target IT role tracks (*Full Stack, Backend, Frontend, DevOps & Cloud, Data & AI, Engineering Manager*) plus an optional custom Job Description input.
- **6-Dimension Rubric Scoring (`0–100`):**
  1. *Structure & Readability* (`20 pts`) — section hierarchy, scannability, word count.
  2. *Technical Skills & Keywords* (`25 pts`) — role/JD keyword coverage and technical depth.
  3. *Experience & Measurable Impact* (`20 pts`) — dynamic action verbs and quantified outcomes.
  4. *Projects & Practical Evidence* (`15 pts`) — practical architecture and verifiable GitHub/demo links.
  5. *Role & JD Alignment* (`15 pts`) — semantic fit against the target role and custom JD.
  6. *Completeness & Consistency* (`5 pts`) — contact details, LinkedIn/GitHub links, education.
- **Threshold-Driven Guidance (`FR-013`):** Differentiates `< 75` (*Action Required* — top high-impact fixes) from `>= 75` (*Interview Ready* — strengths and advanced polish).
- **Next Step Recommendations & Export (`FR-014`, `FR-015`):** Maps candidates to the best-fit mentorship program (`FIRST_IT_JOB`, `JOB_SWITCH`, `CAREER_GROWTH`) and supports print/PDF report export via `/assessments/:id`.

### 2. Full Hybrid LLM Support (Local Ollama, Mistral AI, Google Gemini, OpenAI + Deterministic Fallback)
The assessment pipeline uses an **LLM-first with deterministic fallback** architecture:
- **When an LLM succeeds:** Displays the LLM's direct category scores (`0–100` sum), personalized category feedback, **Executive Assessment Summary**, **Target Role & JD Fit**, grounded strengths/gaps, prioritized recommendations, matched/missing keywords, and **Google XYZ** (`Accomplished [X] as measured by [Y], by doing [Z]`) before/after bullet point makeovers.
- **When the LLM is disabled, unconfigured, or unreachable:** Automatically falls back to the zero-latency Tier 1 deterministic rubric engine (`ResumeScoringService`) and rule-based bullet rewriter (`ResumeRewriteService`), displaying an `aiNotice` explaining why fallback mode was used.
- **Supported LLM Providers:**
  - **Local Ollama (`OLLAMA`)** — Free, private, offline execution via `http://localhost:11434`. Auto-discovers installed chat models via `/api/tags`, strips `<think>...</think>` reasoning blocks, and uses a dedicated 90-second read timeout (`OLLAMA_TIMEOUT_MS`).
  - **Mistral AI (`MISTRAL`)** — Cloud Chat Completions JSON mode (`mistral-small-latest` by default) via `https://api.mistral.ai/v1/chat/completions`, with dedicated `MISTRAL_API_KEY` / `MISTRAL_MODEL` isolation and automatic retries on `429`/`5xx`/timeout spikes.
  - **Google Gemini (`GEMINI`)** — Supports both legacy `AIza...` and newer `AQ....` authorization keys via the `x-goog-api-key` header, retries transient `503`/`429`/timeout errors with backoff, filters out `"thought": true` parts, and dynamically discovers fallback `generateContent` models via `ModelService.ListModels`.
  - **OpenAI (`OPENAI`)** — Supports Chat Completions JSON mode (`gpt-4o-mini` or custom `AI_MODEL` / `AI_BASE_URL`).
  - **Auto Detection (`AUTO`)** — Automatically routes `AIza...` / `AQ....` keys to Gemini, `MISTRAL_API_KEY` to Mistral AI when no generic key is set, and other API keys to OpenAI.
- **Grounded Prompting & Privacy:** Prompts strictly forbid fabricating skills, jobs, or metrics (missing metrics use `[X%]` / `[N]` placeholders). Prompt/response logging (`AI_LOG_PROMPTS`) defaults to `false` to avoid leaking resume PII in production logs.

### 3. Mentorship Programs & Discovery (SRS Section 5.1)
- **Homepage & Resume Checker CTA (`FR-001`, `FR-002`):** Hero section, live AI engine status pill, drag-and-drop resume checker, category filter tabs, How It Works, Testimonials, and FAQ accordion.
- **Unauthenticated Browsing (`FR-003`):** Public discovery across *First IT Job Program*, *Job Switch Accelerator*, and *Career Growth Masterclass* (seeded via Flyway).
- **Modal Popup & Dedicated Page (`FR-004`):** Program cards open a detail modal and link to dedicated shareable `/programs/:id` pages.
- **Admin Program Management (`FR-005`):** Full CRUD and publish-toggle endpoints under `/api/v1/admin/programs`.
- **Responsive Design (`FR-006`):** Custom SCSS across desktop, tablet, and mobile breakpoints.

---

## Tech Stack

- **Backend:** Java 21, Spring Boot 3.3.5, Spring Data JPA, Flyway, PostgreSQL 16 (H2 fallback for `test` and `h2` profiles)
- **Frontend:** Angular 17 (Standalone Components), TypeScript 5.4, SCSS
- **Document Parsing:** Apache PDFBox 3.0.3, Apache POI 5.3.0
- **LLM Integrations:** Local Ollama (`/api/tags`, `/api/generate`), Mistral AI (`/v1/chat/completions`), Google Gemini (`v1beta` `generateContent` + `ListModels`), OpenAI (`/v1/chat/completions`) via Spring `RestClient`

---

## Getting Started

### Prerequisites
- **Java 21** (`openjdk@21` — ensure `JAVA_HOME` points to JDK 21 for Maven/Lombok)
- **Maven 3.9+**
- **Node.js 18+** & **npm**
- **PostgreSQL 16** (optional if using the `h2` Spring profile)
- **Ollama** *(optional, for free local LLM)* — e.g. `brew install ollama`

### 1. Database Setup (PostgreSQL)
```sql
CREATE USER ats_user WITH PASSWORD 'ats_password' CREATEDB;
CREATE DATABASE ats_db OWNER ats_user;
GRANT ALL PRIVILEGES ON DATABASE ats_db TO ats_user;
```
Flyway automatically creates the `programs`, `resume_files`, and `resume_assessments` tables and seeds the 3 mentorship programs on startup (`V1`–`V3`).

### 2. Configure LLM Support (`backend/.env`)
Spring Boot imports `backend/.env` automatically (`optional:file:.env[.properties]`), and `backend/.env` is gitignored.

```bash
cd backend
cp .env.example .env
```

#### Option A: Local LLM with Ollama (Recommended for Local Dev)
```bash
# Start Ollama and pull a model (skip pull if llama3.1:latest is already installed)
brew services start ollama
ollama pull llama3.1
```
Set in `backend/.env`:
```properties
AI_PROVIDER=OLLAMA
OLLAMA_MODEL=llama3.1:latest
OLLAMA_BASE_URL=http://localhost:11434
OLLAMA_TIMEOUT_MS=90000
AI_LOG_PROMPTS=true
```

#### Option B: Cloud LLM with Mistral AI
Set in `backend/.env`:
```properties
AI_PROVIDER=MISTRAL
MISTRAL_API_KEY=your-mistral-api-key
MISTRAL_MODEL=mistral-small-latest
AI_LOG_PROMPTS=false
```

#### Option C: Cloud LLM with Google Gemini
Set in `backend/.env`:
```properties
AI_PROVIDER=GEMINI
GEMINI_API_KEY=your-google-ai-studio-api-key
GEMINI_MODEL=gemini-3.8-flash
AI_LOG_PROMPTS=false
```

#### All AI Environment Variables
| Variable | Default | Description |
|---|---|---|
| `AI_ENABLED` | `true` | Master toggle for Tier 2 LLM calls (`false` forces deterministic heuristics) |
| `AI_PROVIDER` | `GEMINI` | `OLLAMA`, `MISTRAL`, `GEMINI`, `OPENAI`, or `AUTO` |
| `OLLAMA_MODEL` | `llama3.1:latest` | Installed Ollama model tag |
| `OLLAMA_BASE_URL` | `http://localhost:11434` | Local or remote Ollama server URL |
| `OLLAMA_TIMEOUT_MS` | `90000` | Read timeout for local Ollama inference (ms) |
| `MISTRAL_API_KEY` | *(empty)* | Mistral AI API key (`console.mistral.ai`) |
| `MISTRAL_MODEL` | `mistral-small-latest` | Mistral model ID (e.g., `mistral-small-latest`, `mistral-medium-latest`, `mistral-large-latest`) |
| `MISTRAL_BASE_URL` | `https://api.mistral.ai/v1/chat/completions` | Mistral Chat Completions endpoint |
| `GEMINI_API_KEY` / `AI_API_KEY` | *(empty)* | Google AI Studio (`AIza...` / `AQ...`) or OpenAI API key |
| `GEMINI_MODEL` / `AI_MODEL` | `gemini-3.8-flash` | Model ID for Gemini or OpenAI |
| `GEMINI_FALLBACK_MODELS` | *(empty)* | Comma-separated fallback models (auto-augmented via `ListModels`) |
| `AI_BASE_URL` | *(empty)* | Custom endpoint override (e.g. OpenAI-compatible proxy) |
| `AI_TIMEOUT_MS` | `25000` | Read timeout for cloud LLM calls (ms) |
| `AI_MAX_TOKENS` | `4096` | Maximum output token budget |
| `AI_MAX_RETRIES` | `2` | Retry attempts on transient `503`/`429`/timeout errors |
| `AI_RETRY_DELAY_MS` | `800` | Base retry backoff delay (ms) |
| `AI_LOG_PROMPTS` | `false` | Log full LLM input prompts and outputs (`true` for local debugging only) |

#### MSAL / Microsoft Entra External ID (CIAM) Variables
Supports public Email/OTP & Google social sign-in on Angular (`@azure/msal-angular` + `@azure/msal-browser`) and JWT RBAC on Spring Boot (`oauth2-resource-server`):

| Variable | Default | Description |
|---|---|---|
| `AUTH_ENABLED` | `true` | Enforce Spring Security JWT protection on `/api/v1/auth/**` & `/api/v1/admin/**` |
| `ENTRA_CIAM_SUBDOMAIN` | *(empty)* | Entra External ID tenant subdomain (`https://<subdomain>.ciamlogin.com`) |
| `ENTRA_TENANT_ID` | *(empty)* | Entra External ID `Directory (tenant) ID` |
| `ENTRA_CLIENT_ID` | *(empty)* | SPA `Application (client) ID` (Angular reads this via `/api/v1/auth/config`) |
| `ENTRA_API_SCOPE` | `access_as_user` | Exposed API scope name (resolves to `api://<clientId>/<scope>`) |
| `AUTH_ADMIN_EMAILS` | *(empty)* | Comma-separated email allowlist granted `ROLE_ADMIN` alongside Entra `Admin` App Role |

### 3. Run Backend (Spring Boot)
```bash
cd backend
mvn spring-boot:run
# API runs on http://localhost:8080
```
*(To run without PostgreSQL using in-memory H2: `mvn spring-boot:run -Dspring-boot.run.profiles=h2`)*

### 4. Run Frontend (Angular)
```bash
cd frontend
npm install
npm start
# App runs on http://localhost:4200
```

### 5. Run Tests & Production Build
```bash
# Backend tests (uses in-memory H2 via test profile)
cd backend && mvn test

# Frontend production bundle
cd frontend && npm run build
```

---

## API Endpoints

### Public Program Discovery
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/programs` | List published programs (optional `?category=FIRST_IT_JOB\|JOB_SWITCH\|CAREER_GROWTH`) |
| `GET` | `/api/v1/programs/{id}` | Get full details, deliverables, and FAQs for a published program |

### Authentication & Personal History (MSAL / Entra External ID)
| Method | Endpoint | Access | Description |
|---|---|---|---|
| `GET` | `/api/v1/auth/config` | Public | Returns non-sensitive MSAL SPA config (`authority`, `clientId`, `apiScope`) |
| `GET` | `/api/v1/auth/me` | Authenticated | Syncs Entra user into `users` table and returns profile + role |
| `GET` | `/api/v1/auth/my-assessments` | Authenticated | Lists signed-in user's saved resume assessment history |

### Resume Assessment & AI Status
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/resume-assessments/ai-status` | Check active AI status (`aiEnabled`, `aiConfigured`, `provider`, `model`) |
| `POST` | `/api/v1/resume-assessments` | Multipart upload (`file`, `targetRole`, optional `jobDescription`) returning full assessment |
| `GET` | `/api/v1/resume-assessments/{id}` | Retrieve persisted assessment report by ID |

### Admin Program Management
| Method | Endpoint | Description |
|---|---|---|
| `GET` | `/api/v1/admin/programs` | List all programs (published and drafts) |
| `GET` | `/api/v1/admin/programs/{id}` | Get any program by ID |
| `POST` | `/api/v1/admin/programs` | Create a new mentorship program |
| `PUT` | `/api/v1/admin/programs/{id}` | Update program details, pricing, or availability |
| `PATCH` | `/api/v1/admin/programs/{id}/publish` | Toggle published status |
| `DELETE` | `/api/v1/admin/programs/{id}` | Delete a program |

---

## Project Structure

```text
ATS/
├── backend/
│   ├── .env.example
│   ├── pom.xml
│   └── src/
│       ├── main/java/com/ats/
│       │   ├── common/exception/     # GlobalExceptionHandler, ResourceNotFoundException, UnreadableResumeException
│       │   ├── config/               # CORS configuration (WebConfig)
│       │   ├── programs/             # Program entity, repository, service, Public & Admin controllers
│       │   └── resumes/
│       │       ├── ai/               # AiProperties, LlmClientService (Ollama/Mistral/Gemini/OpenAI), LlmResumeAssessmentService, ResumeRewriteService
│       │       ├── controller/       # ResumeAssessmentController
│       │       ├── dto/              # Assessment, CategoryScore, BulletRewrite, AiStatus DTOs
│       │       ├── entity/           # ResumeFile, ResumeAssessment
│       │       ├── repository/       # JPA repositories
│       │       └── service/          # ResumeParserService, ResumeScoringService, ResumeAssessmentService
│       └── main/resources/
│           ├── application.yml
│           └── db/migration/         # Flyway migrations V1__create_programs_table, V2__seed_programs, V3__create_resume_tables
└── frontend/
    └── src/app/
        ├── core/                     # Models & API services (ProgramService, ResumeAssessmentService)
        ├── features/
        │   ├── home/                 # Homepage, hero, resume dropzone, program cards & detail dialog
        │   ├── programs/             # Dedicated /programs/:id page
        │   └── resumes/              # Dedicated /assessments/:id diagnostic report & print view
        └── shared/                   # Responsive Navbar & Footer
```

---

## License
Internal Draft — Proprietary.
