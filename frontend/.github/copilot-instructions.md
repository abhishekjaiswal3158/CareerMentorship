# Copilot instructions for this Angular app

## Architecture
- This is an Angular 17 standalone app. Components are created as standalone `@Component` classes and imported directly in their parent templates; there is no feature module pattern in use.
- `src/app/app.routes.ts` is the app shell: `/` renders `HomeComponent`, `/programs/:id` renders `ProgramDetailPageComponent`, and `/assessments/:id` renders `ResumeReportComponent`.
- `src/app/core/services` holds API access: `ProgramService` and `ResumeAssessmentService` call backend endpoints using `HttpClient` and normalize `{ success, message, data }` responses.
- Data flow is simple and screen-oriented: `HomeComponent` fetches programs, filters by category, and passes `Program` objects into `ProgramCardComponent` / `ProgramDetailDialogComponent`; detail pages load by route param and render enriched metadata.
- `src/app/features/home/home.component.ts` includes the main landing page and also the resume upload flow. It falls back to embedded sample `Program` objects when the backend is unavailable, so UI work must tolerate missing API data.

## Project conventions
- Keep route-driven feature logic in the relevant feature component, but API calls stay in the core services (`ProgramService`, `ResumeAssessmentService`). Do not create ad hoc HTTP logic in templates or feature components.
- Domain objects live in `src/app/core/models`. Example: `Program` uses string fields like `deliverables` and `faqs` that may contain JSON arrays, so getters often parse them before display (`ProgramDetailPageComponent`, `ProgramDetailDialogComponent`).
- Currency and formatting are Indian-market specific: use `Intl.NumberFormat('en-IN', { style: 'currency', currency: 'INR' })` for pricing and keep `currency` as a string on the model.
- Use `Observable` patterns from RxJS with `.subscribe({ next, error })` and service-level mapping to `res.data` when the API wraps payloads.
- Components are typically standalone, with local template/style files and minimal controller logic. Reuse existing shared UI pieces such as `NavbarComponent` and `FooterComponent` instead of rewriting header/footer structures.

## Runtime and integration details
- Backend base URL is configured in `src/environments/environment.ts` (`http://localhost:8080`) and in production environment files. Most API URLs are built as `${environment.apiUrl}/api/v1/...`.
- Resume assessment upload uses `FormData` in `ResumeAssessmentService.submitAssessment(file, targetRole, jobDescription?)`; do not change field names unless the backend contract changes.
- `HomeComponent.analyzeResume()` navigates to `/assessments/:id` after a successful upload.

## Workflow
- Install deps: `npm install`
- Start app locally: `npm start` (Angular CLI dev server; `ng serve` equivalent)
- Build: `npm run build`
- Test: `npm test` (Karma/Jasmine)
- Watch build: `npm run watch`
- The app expects the backend to be running on the configured `apiUrl`; if it is unavailable, the homepage already has a fallback dataset for demos.

## Editing guidance
- Prefer matching existing naming and structure: `feature-name.component.ts/html/scss`, `core/services/*.service.ts`, `core/models/*.model.ts`.
- When adding a new route, update `src/app/app.routes.ts` and keep route titles consistent with existing pages.
- When changing a model contract, inspect both the service and the consumer pages before editing. `Program` and `ResumeAssessment` are used across multiple screens.
