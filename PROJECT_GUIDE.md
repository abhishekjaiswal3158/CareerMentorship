# TechCounsel: Project Guide

This guide explains what TechCounsel is, what is built, how it works and what is left to do. It is for someone who has never seen the project.

Last updated: 31 December 2026. If this guide and `README.md` disagree, trust this guide.

**Contents**

1. [What is TechCounsel?](#1-what-is-techcounsel)
2. [Current status](#2-current-status)
3. [Who uses it](#3-who-uses-it)
4. [The journey of a student](#4-the-journey-of-a-student)
5. [Features](#5-features)
6. [How the system is built](#6-how-the-system-is-built)
7. [How login works](#7-how-login-works)
8. [How the resume check works](#8-how-the-resume-check-works)
9. [How payment and enrollment work](#9-how-payment-and-enrollment-work)
10. [How the chatbot works](#10-how-the-chatbot-works)
11. [Website pages](#11-website-pages)
12. [Backend addresses (API)](#12-backend-addresses-api)
13. [Database](#13-database)
14. [Where to find things in the code](#14-where-to-find-things-in-the-code)
15. [Run it on your computer](#15-run-it-on-your-computer)
16. [Settings](#16-settings)
17. [Tests](#17-tests)
18. [Security and privacy](#18-security-and-privacy)
19. [What is left to do](#19-what-is-left-to-do)
20. [Word list](#20-word-list)

---

## 1. What is TechCounsel?

TechCounsel is a website that helps people in India build an IT career. It does three main things:

1. **Checks a resume for free.** The visitor uploads a resume and gets a score out of 100 with advice on what to fix.
2. **Sells mentorship programs.** Each program takes the student through five steps, from resume to mock interviews.
3. **Helps the team manage people.** Admins follow up with interested visitors, students, payments and mentors.

The requirements are in `IT_Career_Mentorship_Platform_SRS_v1.0.docx`.

## 2. Current status

| Part | Status |
|---|---|
| Resume check and report | Working |
| Programs, counselling requests, career guides | Working |
| Student dashboard, mentor area, admin area | Working |
| Chatbot on the website | Working, needs a Mistral API key |
| Google login | Built and tested with a pretend Google. A real Google login works only after the website address is added in Google Cloud (see [section 7](#7-how-login-works)) |
| Payments | **Test payments only.** No real payment company is connected |
| Premium service | Built, but hidden until an admin adds a price and publishes it |
| Emails and SMS | Not built. Notices appear only inside the website |
| WhatsApp chatbot | Code exists, turned off, needs a WhatsApp Business account |
| Live on the internet | Not yet. It runs on a local computer |

## 3. Who uses it

| Person | How they get this role | What they can do |
|---|---|---|
| **Visitor** | Not logged in | Check a resume, read programs and guides, ask for counselling, use the chatbot |
| **Student** | Logs in with Google | Everything above, plus join programs, follow the five steps, see saved reports |
| **Mentor** | An admin assigns them to a student | See only their own students, give feedback, set session times, complete steps |
| **Admin** | Their email is in the `AUTH_ADMIN_EMAILS` setting | Everything in the admin area |

A mentor is a normal account that has been assigned to a student. The people shown on the public Mentors page are separate profile cards that admins write.

## 4. The journey of a student

```mermaid
flowchart TD
    A[Visits the website] --> B[Uploads a resume, no login needed]
    B --> C[Gets a score, advice and a suggested program]
    C --> D{What next?}
    D -->|Wants to talk first| E[Asks for counselling]
    E --> F[The team calls and follows up in the admin area]
    F --> G
    D -->|Ready to join| G[Clicks Enroll and logs in with Google]
    G --> H[Accepts the terms and pays]
    H --> I[Dashboard opens with five steps]
    I --> J[Mentor reviews each step]
    J --> K[All five steps complete]
```

**The five steps, always in this order**

1. Resume Preparation
2. Profile Upgradation (LinkedIn and other online profiles)
3. Study Material
4. Mock Interview 1
5. Mock Interview 2

A step opens only when the step before it is complete. Each completed step adds 20% to the progress. The student sends work, but only the mentor or an admin can mark a step complete. Mock interviews need written feedback first.

## 5. Features

### For visitors
- **Instant ATS Diagnostic:** the resume upload box on the home page (PDF or DOCX, up to 10 MB).
- **Program finder:** a short question that suggests a program.
- **Three programs:**

  | Program | For | Price | Length | Join online? |
  |---|---|---|---|---|
  | First IT Job Program | People looking for a first IT job | ₹4,999 | 8 weeks | Yes |
  | Job Switch Accelerator | People changing jobs | ₹7,999 | 10 weeks | Yes |
  | Career Growth Masterclass | Experienced people | ₹12,999 | 12 weeks | No, counselling first |

  Admins can change these at any time.
- **Counselling request form:** the person must agree to be contacted.
- **Career guides:** four short articles.
- **Chatbot:** answers questions, asks about experience, wanted role and goal, and suggests the right program.
- **Privacy, Terms and Data Request pages.**

### For students
- Dashboard with programs, the five steps, progress, mentor feedback, session links and notices.
- Saved resume reports, which the student can open or delete.
- Checkout and order pages.
- Optional premium service, bought separately. It never changes the five-step progress.

### For mentors
- **My Students** page: read the student's note, write feedback, add a session time and meeting link, complete steps.

### For admins

| Tab | What it does |
|---|---|
| Leads | Search and filter interested people, change status, set follow-ups, add notes, see history, export to CSV |
| Students and orders | See enrollments and orders, assign mentors, update steps, enroll a student by hand after a bank transfer |
| Programs | Create, edit, publish or hide programs |
| Premium service | Set the price, content and access days, and publish it |
| Mentors | Manage the public mentor cards |
| Reports | Numbers for leads, enrollments and payments. Test payments are shown separately from real money |
| Data requests | Requests to copy or delete personal data |

**Lead statuses:** New, Contacted, Counselling Scheduled, Program Recommended, Payment Pending, Enrolled, Follow Up Later, Not Interested, Closed. Starting a checkout or enrolling updates the status automatically.

## 6. How the system is built

```mermaid
flowchart LR
    U[Browser] --> W[Website: Angular, port 4200]
    W -->|API calls| B[Backend: Spring Boot, port 8080]
    B --> D[(Database: PostgreSQL with pgvector)]
    B --> M[AI provider: Mistral AI]
    U -->|Google's box or button| G[Google]
    B -->|Gets Google's public keys| G
```

| Part | Technology |
|---|---|
| Website | Angular 17, TypeScript 5.4, SCSS |
| Backend | Java 21, Spring Boot 3.5.8, Spring Security, Spring Data JPA |
| Database | PostgreSQL with the pgvector extension. Flyway makes the table changes |
| Resume reading | Apache PDFBox (PDF), Apache POI (DOCX) |
| AI | Mistral AI by default. Gemini, OpenAI and Ollama are also supported |
| Chatbot search | Spring AI with pgvector |
| Tests | JUnit with an in-memory H2 database |

## 7. How login works

**Google is the only login.** There is no separate login page and we never see or store a password.

**What the visitor sees**
- Google's own small box appears at the top right (at the bottom on a phone).
- The **Login** button opens a popup with the **Sign in with Google** button.
- Private pages, such as the dashboard or checkout, open the same popup. After login, the person continues to the page they wanted.

Google decides when its box appears. It stays hidden if the person is not signed in to Google in that browser, closed the box recently, or blocks it. The Login button is always there for them.

**What happens behind it**

```mermaid
sequenceDiagram
    participant P as Person
    participant W as Website
    participant G as Google
    participant B as Backend
    P->>W: Clicks Sign in with Google
    W->>G: Opens Google's window
    P->>G: Chooses an account
    G->>W: Signed note (ID token)
    W->>B: Sends the note
    B->>B: Checks signature, website ID, time and browser value
    B->>B: Finds or creates the account and sets the role
    B->>W: Our own session token (12 hours)
```

- **Authentication** (who are you?) is done by Google.
- **Authorization** (what may you open?) is done by our backend with Spring Security. The role is read from our database on every request, so a removed right ends at once.
- **Admin:** a person becomes admin when their Google email is in `AUTH_ADMIN_EMAILS`. It must be a Gmail or Google Workspace address, because for other addresses Google cannot be sure who owns them today. Change the setting, restart the backend, then log in again.
- **Other services later:** Keycloak has a ready place in the settings. Other OpenID Connect services can be added in `application.yml` without new code.

**Set up Google login**
1. In [Google Cloud](https://console.cloud.google.com/apis/credentials), create an OAuth Client ID of the type **Web application**.
2. Under **Authorized JavaScript origins**, add `http://localhost:4200` and `http://localhost`. Add the real website address before going live.
3. Put the Client ID in `backend/.env` as `GOOGLE_CLIENT_ID`. The Client Secret is not needed.
4. Restart the backend.

If the browser console says *"The given origin is not allowed for the given client ID"*, step 2 is missing or Google has not applied it yet. It can take from a few minutes to a few hours.

## 8. How the resume check works

1. The backend checks that the file is safe: real PDF or DOCX, up to 10 MB, no virus, and no macros, scripts or attached files inside. A file that fails is not saved.
2. It reads the text. A scanned image without text is refused with a helpful message.
3. A built-in scorer gives points by fixed rules.
4. The AI then gives a deeper review: a summary, strengths, gaps, missing keywords and better versions of resume lines.
5. If the AI is off, busy or fails, the visitor still gets the built-in result, with a note saying so.
6. The report is saved with a long random link.

| What is scored | Points |
|---|---|
| Structure and readability | 20 |
| Technical skills and keywords | 25 |
| Experience and measurable impact | 20 |
| Projects and practical evidence | 15 |
| Match with the role or job description | 15 |
| Completeness | 5 |
| **Total** | **100** |

A score of 75 or more counts as ready for interviews.

**Who can open a report?** If the person was logged in, only they and admins can. If not, anyone with the private link can open or delete it.

## 9. How payment and enrollment work

1. The student accepts the terms, and the backend creates an order. The price and refund terms are copied into it, so later changes do not affect it.
2. The student pays with the payment provider.
3. The provider sends a signed message to the backend.
4. The backend checks the signature and the amount. Only then does it open the program and its five steps.

**Safety rules already built**
- The website can never unlock anything by itself.
- The same payment message sent twice changes nothing.
- A wrong amount unlocks nothing and warns the team.
- A failed or cancelled payment unlocks nothing, and the student can try again.

**Payment modes** (`PAYMENT_PROVIDER`)
- `NONE`: online enrolling is closed.
- `TEST`: pretend payments for trying the flow. **Never use this on the real website.**

To add a real company such as Razorpay, write one new class that implements `PaymentGateway`. The rest stays the same.

## 10. How the chatbot works

1. When the backend starts, it reads `product-knowledge.pdf`, cuts it into small pieces and saves them in the database for searching by meaning.
2. When someone asks a question, the backend finds the closest pieces and adds the current programs and prices.
3. The AI is told to answer only from that information, and not to invent prices or promises.
4. When someone wants advice, it asks one short question at a time about their experience, the role they want and their goal. Then it suggests one program. Simple questions, such as a price, get a direct answer.
5. If the visitor wants a call and shares a phone number or email, the chatbot saves a lead. The visitor's own messages are saved with it, so the team is prepared for the call.

The chat box says that an outside AI service answers, and links to the privacy page. Chats are kept in memory for about 30 minutes. They are not saved in the database, except the messages that go with a lead.

**Mistral's limit matters:** the key used during development allows only 2 calls a minute, shared by the chatbot and the resume check. Above that, the chatbot says it has trouble answering. Use a bigger Mistral plan before launch.

## 11. Website pages

| Address | Page | Who |
|---|---|---|
| `/` | Home with resume check, programs, how it works and success stories | Everyone |
| `/programs/:id` | One program in detail | Everyone |
| `/assessments/:token` | Resume report | See section 8 |
| `/counselling` | Request a call | Everyone |
| `/mentors` | Mentor cards (not in the menu, by choice) | Everyone |
| `/guides`, `/guides/:slug` | Career guides | Everyone |
| `/privacy`, `/terms`, `/data-request` | Legal pages and data requests | Everyone |
| `/login` | Not a page. It opens the login popup on the home page | Everyone |
| `/dashboard` | Student dashboard | Logged in |
| `/my-assessments` | Saved resume reports | Logged in |
| `/checkout/...`, `/orders/:ref` | Checkout and order status | Logged in |
| `/payment/test/:ref` | Pretend payment page | Logged in, test mode |
| `/mentor` | My Students | Logged in, shows assigned students |
| `/admin/...` | Admin area | Admin |

**Menu:** Home, Programs, How It Works, After You Join, Success Stories, Career Guides, then Login and Check My Resume.

## 12. Backend addresses (API)

All addresses start with `/api/v1`.

| Method and address | What it does | Who |
|---|---|---|
| `GET /auth/config` | Which logins are ready | Everyone |
| `POST /auth/google` | Checks Google's note and starts a session | Everyone |
| `GET /auth/oauth2/start/{service}`, `POST /auth/session` | Login with a redirect service such as Keycloak | Everyone |
| `GET /auth/me`, `GET /auth/my-assessments` | My profile, my reports | Logged in |
| `POST /resume-assessments` | Check a resume | Everyone |
| `GET`, `DELETE /resume-assessments/{token}` | Open or delete a report | See section 8 |
| `GET /resume-assessments/ai-status` | Is the AI ready? | Everyone |
| `GET /programs`, `GET /programs/{id}` | Published programs | Everyone |
| `GET /mentors`, `GET /premium-services` | Public mentor cards and services | Everyone |
| `POST /leads`, `/counselling-requests`, `/chat/lead` | Ask to be contacted | Everyone |
| `POST /chatbot/message` | Ask the chatbot | Everyone |
| `POST /privacy/requests` | Ask for a copy or deletion of data | Everyone |
| `GET`, `POST /whatsapp/webhook` | WhatsApp messages (turned off) | WhatsApp |
| `POST /orders`, `POST /premium-purchases` | Start an order | Logged in |
| `GET /orders/{ref}/status` | Status of my order | Owner |
| `POST /payments/webhook` | Message from the payment provider | Signed messages only |
| `POST /payments/test/{ref}` | Pretend payment | Test mode only |
| `GET /student/dashboard` | Programs, steps and notices | Logged in |
| `GET /enrollments/{id}/milestones` | The five steps | Owner |
| `POST /enrollments/{id}/milestones/{code}/submit` | Start a step or send work | Owner |
| `GET /enrollments/{id}/premium/{code}` | Paid premium content | Owner who paid |
| `GET /mentor/enrollments` | My students | Assigned mentor |
| `PATCH /mentor/enrollments/{id}/milestones/{code}` | Update a student's step | Assigned mentor |
| `/admin/programs`, `/admin/leads`, `/admin/enrollments`, `/admin/orders`, `/admin/mentors`, `/admin/premium-services`, `/admin/reports`, `/admin/audit`, `/admin/notifications`, `/admin/privacy-requests` | Admin area | Admin |

## 13. Database

| Table | What it keeps |
|---|---|
| `users` | Accounts: name, email, role |
| `user_identities` | Links an account to its Google (or other) login |
| `programs` | Mentorship programs and their page content |
| `resume_files`, `resume_assessments` | Resume text and the reports |
| `leads`, `lead_activities` | People who want contact, and the history of each |
| `purchase_orders`, `payments` | Orders and the payment messages received |
| `enrollments`, `milestones` | Joined programs and their five steps |
| `premium_services`, `premium_entitlements` | Optional paid services and who unlocked them |
| `mentors` | Public mentor cards |
| `notifications` | Notices inside the website |
| `audit_events` | Record of important admin actions |
| `privacy_requests` | Requests for a copy or deletion of data |

Spring AI also makes its own table for the chatbot's searchable text.

Changes are in `backend/src/main/resources/db/migration`, from `V1` to `V10`. Flyway runs new ones automatically at startup. **Never edit a migration that has already run. Add a new one instead.** `V10` removes the old password columns for good, so back up the database before running it on old data.

## 14. Where to find things in the code

```text
CareerMentorship/
├── PROJECT_GUIDE.md             This guide
├── README.md                    Setup details and the full AI settings
├── backend/
│   ├── .env.example             List of settings to copy into .env
│   ├── docker-compose.yml       PostgreSQL in Docker
│   └── src/main/
│       ├── java/com/ats/
│       │   ├── auth/            Google login, accounts, sessions
│       │   ├── config/          Security rules, request limits
│       │   ├── resumes/         Resume reading, scoring, AI review
│       │   ├── programs/        Programs
│       │   ├── leads/           Interested people and follow-ups
│       │   ├── enrollment/      Joined programs, five steps, premium
│       │   ├── payments/        Orders and payments
│       │   ├── mentors/         Public mentor cards
│       │   ├── chatbot/         Chatbot and WhatsApp
│       │   ├── notifications/   Notices inside the website
│       │   ├── privacy/         Data requests, deleting old resumes
│       │   ├── audit/ reports/  Action history and admin numbers
│       │   └── common/          Error handling
│       └── resources/
│           ├── application.yml  All settings
│           ├── db/migration/    Database changes
│           └── knowledge/       PDF that the chatbot reads
└── frontend/src/app/
    ├── core/                    Login, guards, API services, models
    ├── features/                One folder for each area of the website
    └── shared/                  Menu and footer
```

**Files to read first**

| To understand | Open |
|---|---|
| Who may open what | `config/SecurityConfig.java` |
| Google login, backend | `auth/service/GoogleSignInService.java`, `ProviderSignInService.java` |
| Google login, website | `core/auth/google-sign-in.service.ts`, `features/auth/login-popup.component.ts` |
| Resume check | `resumes/service/ResumeAssessmentService.java` |
| Payments | `payments/PaymentService.java` |
| Five steps | `enrollment/EnrollmentService.java` |
| Website addresses | `app.routes.ts` |

## 15. Run it on your computer

**You need:** Java 21, Maven 3.9 or newer, Node.js 20, and PostgreSQL with pgvector (or Docker).

1. **Settings:** copy `backend/.env.example` to `backend/.env` and fill it in. Lines you don't need should be deleted, not left with the example text.
2. **Database:** use your own PostgreSQL, or run this in the `backend` folder:
   ```bash
   docker compose up -d
   ```
3. **Backend:**
   ```bash
   cd backend
   mvn spring-boot:run
   ```
   It runs on http://localhost:8080 and creates the tables by itself.
4. **Website,** in a second terminal:
   ```bash
   cd frontend
   npm install
   npm start
   ```
   Open http://localhost:4200.

## 16. Settings

They live in `backend/.env`, which is private and must never be committed. The most important ones:

| Setting | What it is |
|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | Database connection |
| `MISTRAL_API_KEY` | Key for the AI review and the chatbot |
| `AI_PROVIDER` | `MISTRAL`, `GEMINI`, `OPENAI`, `OLLAMA` or `AUTO` |
| `AUTH_JWT_SECRET` | Random text of at least 32 characters that signs our sessions |
| `GOOGLE_CLIENT_ID` | Google login. Not a secret |
| `AUTH_ADMIN_EMAILS` | Emails of admins, separated by commas |
| `FRONTEND_URL` | Website address |
| `PAYMENT_PROVIDER`, `PAYMENT_WEBHOOK_SECRET` | `NONE` or `TEST`, and the key that signs payment messages |
| `FILE_SCAN_PROVIDER` | Virus check for uploads: `DEFENDER` on Windows, `CLAMAV` on a Linux server, `NONE` to turn it off. If the scanner is on but does not answer, uploads are refused |
| `CLAMAV_HOST`, `CLAMAV_PORT` | Only for `CLAMAV` |
| `ANONYMOUS_RESUME_DAYS` | Delete resumes uploaded without login after this many days. `0` keeps them |
| `KEYCLOAK_*` | Only if Keycloak is used later |

All AI settings are explained in `README.md`.

## 17. Tests

```bash
cd backend
mvn test
```

There are 60 backend tests and all of them pass. They cover:
- Google login, including many fake or changed login notes
- the redirect login for services such as Keycloak
- admin pages refusing normal users
- payments, enrollment, the five steps and premium access
- the virus check and dangerous files
- leads, private reports, the chatbot and the AI review

The website was also tested in Chrome: login popup, checkout, dashboard, mentor and admin pages, phone sizes and accessibility. Those test scripts are kept on the developer's computer, not in this repository.

## 18. Security and privacy

- Passwords are never seen or stored. Google handles them.
- Every private address is checked on the server, not only hidden on the page.
- Uploaded resumes are checked for viruses, macros, scripts and hidden attachments before they are read or saved.
- Resume reports use long random links, not numbers that can be guessed.
- Public forms have limits, such as 25 resume checks from one address in 10 minutes.
- Important admin actions are recorded.
- Contact is saved only if the person agrees. Permission for offers is asked separately.
- Resume text and chat messages are sent to the AI provider. The privacy page says so.
- Google's login box loads for visitors, so Google can see that the browser opened the site. The privacy page says so.

## 19. What is left to do

**Before real people can use it**
- [ ] Add the website address in Google Cloud and try a real Google login
- [ ] Connect a real payment company
- [ ] Have a legal professional check the Privacy and Terms pages, which are drafts
- [ ] Confirm that every number, success story and claim on the home page is true
- [ ] Set `ANONYMOUS_RESUME_DAYS` to a sensible number of days
- [ ] Choose a Mistral plan that allows more calls a minute
- [ ] Install ClamAV if the server runs Linux, and set `FILE_SCAN_PROVIDER=CLAMAV`
- [ ] Choose hosting with HTTPS, and create new secret keys for the live server
- [ ] Set the live website address in the settings, in Google Cloud and in the allowed addresses (CORS) in `SecurityConfig.java`

**Good to add next**
- [ ] Emails for enrollments, sessions and data requests
- [ ] Price and content for the premium service
- [ ] Real mentor profiles (the list is empty)
- [ ] WhatsApp chatbot

**Limits to know**
- Request limits and chat history are kept in memory. Running more than one backend server needs a shared store.

## 20. Word list

| Word | Meaning |
|---|---|
| **ATS** | Software companies use to filter resumes before a person reads them |
| **API** | The addresses the website uses to talk to the backend |
| **Lead** | A person who showed interest and wants to be contacted |
| **Enrollment** | A student's place in a program |
| **Milestone** | One of the five steps of a program |
| **ID token** | A signed note from Google saying who the person is |
| **Session token** | Our own pass that keeps a person logged in for 12 hours |
| **Webhook** | A message another company's server sends to our backend |
| **Migration** | A file that changes the database tables |
| **CORS** | A rule for which websites may call the backend from a browser |
| **Keycloak** | A free login server that a company can run itself |
