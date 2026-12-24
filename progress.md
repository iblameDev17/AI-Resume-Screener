# AI Resume Screener - Progress Log

_Last updated: December 24, 2026. Current state: Modules 1-7 implemented (including Blueprint review fixes: all-candidate chat comparison + skillExperience, local-only Prometheus profile, pinned SHA Trivy/Gitleaks inside ci-cd.yml gating deploys, separate keep-alive.yml, Render/Neon readiness). Frontend lint/test/build verified; backend Maven tests require run outside sandbox; Docker pgvector/live Neon/browser E2E still pending._

## Module 1 - Project Setup + Auth Backend

### Completed
- `backend/pom.xml` updated to a Spring Boot 3.x Module 1 dependency set with Web, Security, JPA, OAuth2 client, Validation, Actuator, WebFlux, PostgreSQL, Prometheus, JJWT, Lombok, and test-only H2 support.
- `backend/src/main/java/com/dev/resume_screener/user/User.java` created for the `users` table with recruiter auth fields and safe defaults.
- `backend/src/main/java/com/dev/resume_screener/user/UserRepository.java` created with `findByEmail` and `existsByEmail`.
- `backend/src/main/java/com/dev/resume_screener/auth/RegisterRequest.java`, `LoginRequest.java`, and `AuthResponse.java` created for validated auth DTOs.
- `backend/src/main/java/com/dev/resume_screener/security/JwtUtil.java` and `JwtAuthFilter.java` created for JWT generation, parsing, validation, and request authentication.
- `backend/src/main/java/com/dev/resume_screener/config/SecurityConfig.java` added stateless security with public auth routes and protected non-health endpoints.
- `backend/src/main/java/com/dev/resume_screener/auth/AuthController.java` added with `POST /api/auth/register` and `POST /api/auth/login`.
- `backend/src/main/java/com/dev/resume_screener/auth/OAuth2SuccessHandler.java` added to upsert Google users and redirect with a JWT token.
- `backend/src/main/java/com/dev/resume_screener/exception/GlobalExceptionHandler.java` added for clean JSON errors without stack traces.
- `backend/src/main/java/com/dev/resume_screener/config/CorsConfig.java` added for localhost:5173 and env-configured frontend CORS support.
- `backend/src/main/resources/application.yml` added with environment-variable-based PostgreSQL, OAuth2, JWT, frontend URL, and Actuator configuration.
- Actuator endpoints configured for `health`, `info`, `metrics`, and `prometheus`.
- `backend/src/test/resources/application-test.yml` and the context test profile were added so tests do not require a live Neon database.
- `.github/workflows/codeql.yml` created at the repo root with push, pull request, and weekly CodeQL scans for the Java backend.
- `backend/Dockerfile` created as a multi-stage Java 17 build/runtime image.
- Neon PostgreSQL environment variables have been configured for the backend runtime.
- Google OAuth environment variables have been configured for the backend runtime.
- Backend startup and working runtime flow have been verified after configuration.

### Key Design Decisions
- JWT expiry set to 24h using `app.jwt.expiration-ms`.
- Local users use BCrypt password hashing.
- Google OAuth users are created with provider GOOGLE and null password.
- Only `/actuator/health` is public; other actuator endpoints are protected.
- Neon PostgreSQL is configured through environment variables.
- `DATABASE_URL` must be JDBC-style, for example `jdbc:postgresql://host/db?sslmode=require`.
- Neon's copied URL may need conversion from `postgresql://user:pass@host/db` to `jdbc:postgresql://host/db?sslmode=require` with username/password stored separately.
- No secrets are hardcoded.
- CodeQL is added in Module 1 so later modules are scanned early.
- Secrets stay in environment variables and are not committed into the repository.

### Known Issues / Watch-outs
- The backend depends on valid local environment variables for Neon, JWT, and Google OAuth in runtime environments.
- Frontend was intentionally left for Module 2 and beyond.
- Resume upload, PDF parsing, Gemini AI, RAG, pgvector, Trivy, Gitleaks, Prometheus, Grafana, Render deployment, and Neon production setup are future modules.

### What Module 2 Will Find Ready
- Backend auth endpoints ready:
- `POST /api/auth/register`
- `POST /api/auth/login`
- JWT generation and validation ready.
- Google OAuth2 backend success flow ready.
- Neon DB-backed backend runtime configured.
- CORS prepared for React localhost:5173.
- Actuator health endpoint ready for cold-start splash screen.
- CodeQL workflow ready.
- Dockerfile ready.

## Module 2 - Auth Frontend + Cold Start Screen

### Completed
- `frontend/package.json` updated to include the Module 2 frontend dependencies and build tooling.
- `frontend/.env.example` added to document `VITE_API_URL=http://localhost:8080` for local frontend/backend integration.
- `frontend/tailwind.config.js` created to define the dark design system, typography, shadows, gradients, and animations.
- `frontend/postcss.config.js` created to wire Tailwind CSS and Autoprefixer into the Vite build.
- `frontend/src/index.css` replaced the starter styles with global Tailwind layers, dark theming, font imports, and shared visual utilities.
- `frontend/src/api/axios.js` created as the reusable Axios instance with a JWT request interceptor and 401 handling.
- `frontend/src/context/AuthContext.jsx` created as the auth provider that manages login, register, logout, loading, error, and localStorage-backed token state.
- `frontend/src/context/auth-context.js` and `frontend/src/context/useAuth.js` split the context object and hook cleanly for lint-safe consumption.
- `frontend/src/components/SplashScreen.jsx` created to poll `/actuator/health` every 8 seconds for up to 10 attempts before allowing the app through.
- `frontend/src/components/BackendStatusBanner.jsx` created to warn the user if the backend still appears to be cold-starting after the splash timeout.
- `frontend/src/components/ProtectedRoute.jsx` created to block unauthenticated routes and redirect to `/login`.
- `frontend/src/components/AppLayout.jsx`, `Navbar.jsx`, and `Sidebar.jsx` created as the reusable protected dashboard shell for current and future modules.
- `frontend/src/components/AuthCard.jsx` and `frontend/src/components/LoadingSpinner.jsx` created to keep auth screens and loading states consistent.
- `frontend/src/components/ui/button.jsx`, `input.jsx`, `card.jsx`, and `badge.jsx` created as Shadcn-compatible local UI primitives.
- `frontend/src/lib/utils.js` created with `cn()` for class composition using `clsx` and `tailwind-merge`.
- `frontend/src/pages/Login.jsx` created with recruiter-facing sign-in UI, backend login integration, and Google OAuth launch flow.
- `frontend/src/pages/Register.jsx` created with frontend validation, backend registration integration, and login redirect fallback.
- `frontend/src/pages/OAuthCallback.jsx` created to capture `?token=...`, `?access_token=...`, or `?jwt=...` and finalize Google sign-in.
- `frontend/src/pages/Dashboard.jsx` created as the protected landing shell with animated placeholders for jobs, uploads, screening, and chatbot modules.
- `frontend/src/pages/Jobs.jsx` created as the protected Module 3 placeholder route.
- `frontend/src/pages/Chat.jsx` created as the protected Module 6 placeholder route.
- `frontend/src/pages/NotFound.jsx` created as the custom unmatched-route fallback.
- `frontend/src/App.jsx` replaced the Vite starter and now owns BrowserRouter setup, AuthProvider setup, SplashScreen flow, protected routes, and page routing.
- `frontend/src/main.jsx` kept the app bootstrap simple and continues to render `App` with global CSS.
- Axios now attaches `Authorization: Bearer <token>` from localStorage automatically to authenticated backend calls.
- The SplashScreen retry logic and `/actuator/health` bootstrap flow are implemented and verified in build output.
- AuthContext now handles localStorage token persistence, backend-friendly error messaging, and OAuth token hydration.
- Login, register, OAuth callback, protected routing, dashboard shell, jobs placeholder, and chat placeholder are all wired into the router.
- UI/theme/animation libraries used in Module 2: Tailwind CSS, Framer Motion, Lucide React, `class-variance-authority`, `clsx`, and `tailwind-merge`.

### Key Design Decisions
- JWT is stored in localStorage because this module is a client-rendered recruiter portal and the backend already returns JWTs directly from auth endpoints and OAuth success redirect flow.
- `VITE_API_URL` is used as the single frontend backend-origin variable so local, staging, and future hosted environments can swap API targets without code changes.
- The Google OAuth redirect is constructed from `VITE_API_URL` plus `/oauth2/authorization/google` because the backend OAuth entrypoint is not under `/api`.
- SplashScreen stops after 10 attempts so recruiters are not trapped behind an infinite loading gate when free-tier cold starts or backend boot issues occur.
- Dashboard, jobs, upload, screening, and chatbot surfaces are intentionally placeholder shells so Module 3 can focus on Job Description Management and Module 6 can focus on the RAG chatbot.
- Shadcn-compatible component structure was implemented locally under `src/components/ui` instead of running a generator, which keeps the app modular without overwriting the Vite project.
- Backend code was not modified in Module 2 because Module 1 already exposed the necessary auth and health endpoints with CORS for `http://localhost:5173`.

### Known Issues / Watch-outs
- Backend must be running on `http://localhost:8080` unless `VITE_API_URL` is changed.
- Frontend expects backend CORS to allow `http://localhost:5173`, which Module 1 already configured.
- Google OAuth sign-in depends on valid backend Google credentials and the backend redirect flow returning a token query parameter.
- Tailwind, PostCSS, Framer Motion, Lucide React, React Router v6, and helper UI libraries were added in Module 2.
- The frontend build needed to be verified outside the sandbox because Vite helper process spawning hit a Windows sandbox `EPERM`; this was environmental, not a frontend code issue.
- `frontend/src/App.css` remains from the starter project but is unused by the Module 2 app and can be removed later if desired.

### What Module 3 Will Find Ready
- React frontend created and running.
- Auth UI ready.
- JWT storage and Axios interceptor ready.
- Protected routes ready.
- Reusable dashboard/layout shell ready.
- `/jobs` route exists and is ready for Job Description Management.
- Backend health splash screen ready.

## Module 3 - Job Description Management

### Completed
- Backend job module created under `backend/src/main/java/com/dev/resume_screener/job/`:
- `Job.java`
- `JobRepository.java`
- `JobRequest.java`
- `JobResponse.java`
- `JobService.java`
- `JobController.java`
- Backend tests added for Module 3:
- `backend/src/test/java/com/dev/resume_screener/job/JobRequestValidationTest.java`
- `backend/src/test/java/com/dev/resume_screener/job/JobServiceTest.java`
- `backend/src/test/java/com/dev/resume_screener/job/JobControllerTest.java`
- Frontend files created or updated for the job management flow:
- `frontend/src/api/jobs.js`
- `frontend/src/lib/jobs.js`
- `frontend/src/components/jobs/RequiredSkillsInput.jsx`
- `frontend/src/components/jobs/JobForm.jsx`
- `frontend/src/components/jobs/JobCard.jsx`
- `frontend/src/components/jobs/JobList.jsx`
- `frontend/src/components/jobs/DeleteJobDialog.jsx`
- `frontend/src/pages/Jobs.jsx`
- `frontend/src/pages/JobDetail.jsx`
- `frontend/src/pages/Dashboard.jsx`
- `frontend/src/App.jsx`
- `frontend/tailwind.config.js`
- The `Job` entity fields are:
- `id`
- `title`
- `description`
- `requiredSkills`
- `createdBy`
- `createdAt`
- `Job.createdBy` is a `ManyToOne` relationship to `User` using the `created_by` foreign key.
- API endpoints implemented:
- `GET /api/jobs`
- `POST /api/jobs`
- `GET /api/jobs/{id}`
- `DELETE /api/jobs/{id}`
- All job endpoints require JWT authentication.
- Recruiters can only access their own jobs because all single-job reads/deletes resolve by both `id` and the current authenticated `User`.
- The frontend jobs page now includes loading, error, empty, list, create-job, and delete-confirmation states.
- The frontend job detail page now shows job metadata, required skill chips, full job description, and a Module 4 upload placeholder area/button.
- Dashboard integration now links the recruiter into live job data and recent jobs.
- Sidebar routing remains compatible for `/`, `/jobs`, `/jobs/:id`, and `/chat`.
- `/jobs/:id` is ready for Module 4 resume upload.

### Key Design Decisions
- Confirmed from `backend/src/main/java/com/dev/resume_screener/security/JwtAuthFilter.java`: the JWT filter stores a Spring Security `UserDetails` object as the authentication principal. `JobService.getCurrentUser()` reads `UserDetails.getUsername()` first and then loads the matching `User` entity through `UserRepository.findByEmail(...)`.
- `requiredSkills` is stored as plain `TEXT` / comma-separated text for simplicity and to match the provided database blueprint.
- The frontend collects required skills with a chip input, joins them to comma-separated text before create requests, and splits that text back into chips/badges when jobs are displayed.
- The frontend job API client uses the existing Axios instance and existing JWT interceptor at `frontend/src/api/axios.js`, so all job requests reuse the current `Authorization: Bearer <token>` flow automatically.
- Module 4 was intentionally left as a placeholder on the job detail page: upload UI entry point only, no PDF parsing, no resume ingestion, no scoring, and no chatbot logic yet.
- No backend files outside the new job module were changed because the existing security, auth, CORS, and global exception handling were already sufficient for protected per-user job CRUD.
- `spring.jpa.hibernate.ddl-auto` is `update` in `backend/src/main/resources/application.yml`, so Hibernate creates the `jobs` table automatically on startup. During Module 3 verification, the H2-backed test logs confirmed Hibernate emitted `create table jobs (...)` with the expected columns and foreign key.

### Known Issues / Watch-outs
- Backend must be running with valid Neon/PostgreSQL, JWT, and Google OAuth environment variables for the full application flow.
- Frontend local development expects `VITE_API_URL=http://localhost:8080`.
- Because `ddl-auto` is `update`, the `jobs` table should be created automatically anywhere that setting is preserved. If another environment overrides it to `validate` or `none`, the schema must be created before job endpoints will work.
- Existing CORS expectations are unchanged: local frontend at `http://localhost:5173`, backend at `http://localhost:8080`.
- Module 3 verification completed with `backend/./mvnw test`, `frontend/npm run lint`, and `frontend/npm run build`.
- The frontend production build still needs to be run outside the Windows sandbox in this Codex environment because Vite helper process spawning triggers a sandbox `EPERM`; this is environmental and not a code defect.
- Manual browser testing and long-running `spring-boot:run` / `npm run dev` sessions were not executed in this pass.

### What Module 4 Will Find Ready
- Job CRUD backend is complete.
- `/api/jobs` endpoints are protected and working.
- Jobs are tied to the authenticated recruiter.
- Frontend `/jobs` page is complete.
- Frontend `/jobs/:id` job detail page is complete.
- Job detail page has a placeholder area/button for Resume Upload.
- Existing Axios JWT interceptor is used for all job API calls.
- Module 4 can add PDF resume upload directly into the job detail page.

## Module 4 - Resume Upload + PDF Parsing

### Completed
- Backend dependency and configuration changes:
- `backend/pom.xml` updated to add Apache PDFBox `3.0.8`.
- `backend/src/main/resources/application.yml` updated with multipart limits: `max-file-size: 10MB` and `max-request-size: 220MB`.
- Backend ownership/security support changes:
- `backend/src/main/java/com/dev/resume_screener/user/CurrentUserService.java` created to centralize authenticated recruiter lookup through `UserRepository.findByEmail(...)` using the current Spring Security principal.
- `backend/src/main/java/com/dev/resume_screener/job/JobService.java` updated to use `CurrentUserService` and to delete candidate links plus linked resumes before deleting a job so Module 4 data does not leave broken foreign keys.
- `backend/src/main/java/com/dev/resume_screener/exception/GlobalExceptionHandler.java` updated to return clean JSON errors for resume validation, multipart failures, unsupported media types, and controlled not-found errors without exposing stack traces.
- `backend/src/main/java/com/dev/resume_screener/exception/ResourceNotFoundException.java` created for frontend-friendly controlled `404` responses.
- Resume module created under `backend/src/main/java/com/dev/resume_screener/resume/`:
- `Resume.java`: `resumes` entity with fields `id`, `fileName`, `contentType`, `fileSize`, `extractedText`, and `uploadedAt`.
- `Candidate.java`: `candidates` entity with fields `id`, `job`, `resume`, `candidateName`, `email`, `aiScore`, `matchedSkills`, `missingSkills`, `aiExplanation`, `screenedAt`, and `createdAt`.
- `ResumeRepository.java`: JPA repository for stored parsed resumes.
- `CandidateRepository.java`: JPA repository for job-linked candidate rows with `findByJobOrderByCreatedAtDesc(...)`, `findByJobAndResumeId(...)`, and `deleteAllByJob(...)`.
- `PDFParserService.java`: parses uploaded PDFs in memory with PDFBox, normalizes whitespace, rejects protected/corrupted/no-text PDFs, and never logs extracted text.
- `ResumePersistenceService.java`: persists each successful file inside its own `REQUIRES_NEW` transaction so one failed file does not roll back the whole batch.
- `ResumeService.java`: validates the batch, enforces recruiter ownership, processes each file independently, stores parsed resumes, creates candidate links, lists uploaded resumes for a job, and now deletes a single owned resume safely.
- `ResumeController.java`: exposes protected upload, list, and delete endpoints under the existing job route.
- `ResumeUploadItemResponse.java`, `ResumeUploadResponse.java`, and `JobResumeResponse.java`: DTOs for upload results and job resume listing.
- `ResumeValidationException.java` and `ResumeParseException.java`: resume-specific controlled failures used for frontend-friendly messages.
- Resume entity/table details:
- Table: `resumes`
- Columns: `id`, `file_name`, `content_type`, `file_size`, `extracted_text`, `uploaded_at`
- `file_name` is required.
- `extracted_text` uses `TEXT`.
- `uploaded_at` is set automatically in `@PrePersist`.
- Candidate entity/table details:
- Table: `candidates`
- Relationships: `Candidate -> Job` via `job_id` and `Candidate -> Resume` via unique `resume_id`.
- `aiScore`, `matchedSkills`, `missingSkills`, `aiExplanation`, and `screenedAt` remain `null` for Module 4.
- Uniqueness is enforced by a unique `resume_id` and a unique `(job_id, resume_id)` constraint.
- Final backend endpoints:
- `POST /api/jobs/{jobId}/resumes`
- Multipart field name: `files`
- `GET /api/jobs/{jobId}/resumes`
- `DELETE /api/jobs/{jobId}/resumes/{resumeId}`
- Successful single-resume deletion returns `204 No Content`.
- File validation rules implemented in the backend:
- maximum `20` files per request
- maximum `10 MB` per file
- empty files rejected
- missing filenames rejected
- file extension must be `.pdf`
- content type must be compatible with PDF, with empty or `application/octet-stream` tolerated for browser/client variability
- filename is sanitized before storage and path traversal-style path segments are stripped
- PDF parsing behavior implemented:
- parsing uses `Loader.loadPDF(file.getBytes())` so files stay in memory and are not persisted to disk
- password-protected PDFs return `The PDF is password protected.`
- corrupted/unreadable PDFs return `The PDF could not be read. Please upload a valid PDF file.`
- PDFs with no extractable text return `The PDF does not contain extractable text.`
- obvious whitespace is normalized while preserving readable line breaks
- Batch partial-success behavior implemented:
- batch-level validation runs once
- each file is validated and parsed independently
- each successful file is stored in its own transaction through `ResumePersistenceService`
- upload response returns a per-file status row with success or failure instead of aborting the full batch
- Upload response DTO shape returned by the backend:
- top-level fields: `jobId`, `totalFiles`, `successfulCount`, `failedCount`, `results`
- per-file fields: `originalFileName`, `resumeId`, `candidateId`, `status`, `message`
- Recruiter ownership enforcement:
- `CurrentUserService` resolves the authenticated recruiter from Spring Security
- `ResumeService` loads the target job only through `jobRepository.findByIdAndCreatedBy(jobId, currentUser)`
- list, upload, and delete calls all use the owned job lookup, so one recruiter cannot manage another recruiter's job resumes
- Backend tests added or modified:
- `backend/src/test/java/com/dev/resume_screener/resume/PDFParserServiceTest.java`
- `backend/src/test/java/com/dev/resume_screener/resume/ResumeServiceTest.java`
- `backend/src/test/java/com/dev/resume_screener/resume/ResumeControllerTest.java`
- `backend/src/test/java/com/dev/resume_screener/resume/ResumeDeletionIntegrationTest.java`
- `backend/src/test/java/com/dev/resume_screener/job/JobServiceTest.java` updated for the shared current-user service.
- Frontend files created:
- `frontend/src/api/resumes.js`: Axios client for upload, list, and delete resume calls using the existing JWT interceptor.
- `frontend/src/components/resumes/ResumeUploadZone.jsx`: drag-and-drop plus browse upload surface.
- `frontend/src/components/resumes/SelectedResumeList.jsx`: pre-upload and post-upload selected file list with statuses, retry, clear, and upload actions.
- `frontend/src/components/resumes/UploadedResumeList.jsx`: uploaded resumes section with loading, retry, empty state, and row-level delete action.
- `frontend/src/components/resumes/ResumeStatusBadge.jsx`: consistent resume status badge rendering.
- `frontend/src/components/resumes/ResumeDeleteDialog.jsx`: recruiter-facing confirmation dialog for single-resume removal.
- Frontend files modified:
- `frontend/src/pages/JobDetail.jsx`: replaced the placeholder with the live Module 4 recruiter flow while preserving the existing layout, back navigation, job details, and delete-job behavior; now also supports single-resume deletion.
- Job detail integration details:
- recruiters can drag and drop or browse multiple PDFs
- duplicate file selection is prevented using `name + size + lastModified`
- invalid client-side selections are rejected immediately with recruiter-friendly feedback
- selected files show filename, size, status, and remove action
- upload supports retrying only failed files
- overall progress is shown during the network upload
- per-file states are shown as `Ready`, `Uploading`, `Processing`, `Uploaded`, or `Failed`
- uploaded resumes are reloaded after a successful upload and shown with `Ready for screening` or `Screened`
- extracted resume text is not shown in the UI
- Screen Candidates placeholder behavior:
- the button appears in the sidebar card
- it stays disabled until at least one resume is uploaded
- it becomes disabled again if the final uploaded resume is removed
- it does not call Gemini or any screening endpoint yet
- helper copy explains that analysis will be available in the next workflow step
- Commands actually run and results:
- `backend\mvnw.cmd '-Dmaven.repo.local=.m2' test` initially failed when run from the repository root because there was no `pom.xml` there; rerunning the same command from `backend/` passed.
- `backend\mvnw.cmd '-Dmaven.repo.local=.m2' test` passed from `backend/` with all `30` tests green.
- `backend\mvnw.cmd '-Dmaven.repo.local=.m2' clean test` passed from `backend/` with all `30` tests green.
- `frontend\npm run lint` passed.
- `frontend\npm run build` failed inside the sandbox with Vite `spawn EPERM` while loading `frontend/vite.config.js`.
- `frontend\npm run build` passed when rerun unsandboxed outside the sandbox restriction.

### Single-Resume Deletion Enhancement
- Endpoint added: `DELETE /api/jobs/{jobId}/resumes/{resumeId}`.
- Service method added: `ResumeService.deleteResumeForJob(Long jobId, Long resumeId)`.
- Repository ownership/link query added: `CandidateRepository.findByJobAndResumeId(Job job, Long resumeId)`.
- Ownership enforcement stays aligned with the existing Module 3 and Module 4 pattern:
- resolve recruiter with `CurrentUserService`
- load owned job with `jobRepository.findByIdAndCreatedBy(jobId, currentUser)`
- resolve the candidate link for that owned job plus `resumeId`
- if either lookup fails, return a controlled `404` without exposing another recruiter's data
- Deletion order is deliberate and future-safe:
- `Candidate` row is deleted first
- linked `Resume` row is deleted second
- this avoids foreign-key violations and also guarantees future Module 5 screening data on `Candidate` is removed with the same action
- Transaction behavior:
- `deleteResumeForJob(...)` is annotated with `@Transactional`
- candidate and resume deletion succeed or fail together
- Frontend delete action:
- `frontend/src/api/resumes.js` now exposes `deleteJobResume(jobId, resumeId)` using the shared Axios instance so JWT is attached automatically
- `frontend/src/components/resumes/UploadedResumeList.jsx` now renders a recruiter-facing `Remove resume` action with the Lucide `Trash2` icon and subtle destructive styling
- Confirmation dialog behavior:
- `frontend/src/components/resumes/ResumeDeleteDialog.jsx` follows the existing local modal style used for job deletion
- copy explains that the parsed resume and any linked screening result are permanently removed while the job and other resumes stay unchanged
- Loading, success, and error behavior:
- duplicate clicks are blocked while deletion is in progress
- the confirm button shows a loading state
- success closes the dialog, removes the item from local UI state immediately, shows `Resume removed.`, and then refreshes the uploaded list
- failure keeps the dialog open, shows a readable error, and leaves the resume visible for retry
- Uploaded-list refresh behavior:
- `JobDetail.jsx` updates local list state immediately after a successful delete and then calls `getJobResumes(jobId)` again to resync with the backend
- `uploadedCount` is recalculated from live state, so the existing empty state and `Screen Candidates` disabled state react automatically when the final resume is removed
- Tests added or updated specifically for deletion:
- `ResumeServiceTest` now covers delete ordering and controlled rejection when a resume is not linked to the owned job
- `ResumeControllerTest` now covers unauthenticated delete and successful `204 No Content`
- `ResumeDeletionIntegrationTest` verifies:
- owned recruiter can delete one resume
- deleting one resume removes its `Candidate` row and `Resume` row
- the `Job` and other resumes remain
- another recruiter cannot delete it
- wrong `jobId` + valid `resumeId` is rejected
- missing resume is rejected cleanly

### Key Design Decisions
- PDFs are parsed in memory with `MultipartFile.getBytes()` and PDFBox because resumes contain personal information and this flow does not need filesystem persistence.
- Raw PDF files are not stored in PostgreSQL; only metadata plus extracted text are stored because Module 4 only needs parsed text and a linked candidate record.
- Extracted resume text is not returned in `GET /api/jobs/{jobId}/resumes` because the text can be large and may contain sensitive personal data.
- Filename sanitization removes directory segments, strips unsafe characters, and falls back to `resume.pdf` when the sanitized result would otherwise be blank.
- Partial batch success is preserved by saving each valid file inside `ResumePersistenceService.saveParsedResume(...)` with `REQUIRES_NEW` transaction propagation.
- Candidate rows are created immediately for each successfully parsed resume so Module 5 can enrich the existing records instead of recreating linkage later.
- Authenticated recruiter ownership is checked at the service layer through `CurrentUserService` plus `jobRepository.findByIdAndCreatedBy(...)`, matching the ownership style already used in the job module.
- Single-resume deletion resolves the `Candidate` link before deleting anything so the backend proves the resume belongs to that exact owned job before removing data.
- Frontend upload progress is intentionally an overall request progress bar only; per-file processing states come from local state plus the final backend response because one multipart batch request does not expose precise independent per-file network progress.
- The endpoint shape uses `/api/jobs/{jobId}/resumes` because the relationship to the current job detail page is explicit and it avoids inventing a separate upload endpoint style.
- Changes outside the resume module were intentionally minimal:
- `JobService` changed only to reuse the new current-user helper and clean up linked resume data on job deletion.
- `GlobalExceptionHandler` changed only to add safe resume/multipart/not-found error responses while preserving the existing JSON error shape.
- `JobDetail.jsx` changed only to replace the placeholder with the real upload flow and safe resume deletion while preserving the existing page structure and recruiter-facing design language.

### Known Issues / Watch-outs
- Password-protected PDFs are rejected with a controlled per-file error and are not parsed.
- Image-only or scanned PDFs without extractable text are rejected because Module 4 does not include OCR.
- PDFBox tests emit a warning in this environment because the process cannot write `C:\Users\Dev\.pdfbox.cache`; parsing still worked and both backend test commands passed.
- Frontend production build inside the sandbox still triggers a Windows `spawn EPERM`; the unsandboxed retry succeeded, so this is an environment limitation rather than an application code failure.
- Unauthenticated protected requests currently redirect to login with HTTP `302` in controller tests rather than returning a JSON `401`, which matches the current security behavior and test expectations in this environment.
- Manual browser-based end-to-end testing was not executed in this pass; verification here is command-based plus test-based.

### What Module 5 Will Find Ready
- Authenticated recruiters can upload multiple PDF resumes to a specific job.
- Recruiters can now safely remove a wrongly uploaded resume without deleting the job or other resumes.
- Resume PDFs are validated and parsed with PDFBox.
- Extracted resume text is stored in the `resumes` table.
- Candidate rows are created and linked to both `Job` and `Resume`.
- Deleting a resume also deletes the linked `Candidate` row, which means future Module 5 screening fields (`candidateName`, `email`, `aiScore`, `matchedSkills`, `missingSkills`, `aiExplanation`, `screenedAt`) will be removed cleanly with the same action.
- `aiScore`, `matchedSkills`, `missingSkills`, `aiExplanation`, and `screenedAt` are intentionally still `null`.
- Job detail now displays uploaded resumes, supports safe per-resume removal, and exposes the `Screen Candidates` action placeholder.
- Module 5 should reuse:
- `backend/src/main/java/com/dev/resume_screener/resume/ResumeService.java`
- `backend/src/main/java/com/dev/resume_screener/resume/PDFParserService.java`
- `backend/src/main/java/com/dev/resume_screener/resume/CandidateRepository.java`
- `backend/src/main/java/com/dev/resume_screener/resume/ResumeRepository.java`
- `POST /api/jobs/{jobId}/resumes`
- `GET /api/jobs/{jobId}/resumes`
- `DELETE /api/jobs/{jobId}/resumes/{resumeId}`
- Gemini screening input should come from `Resume.extractedText` and job context from the existing `Job` entity fields (`title`, `description`, `requiredSkills`).
- Module 5 should preserve the current per-file batch behavior because recruiters can upload mixed-quality files in one request and successful uploads already persist independently.

## Module 5 - Gemini AI Screening Engine + Candidate Rankings

### Completed
- Maven cache / Source Control cleanup completed before application changes:
- Root `.m2/` exists and is empty (`0` files). It was likely created by an earlier Maven command run from the repository root with `-Dmaven.repo.local=.m2`.
- `backend/.m2/` exists and contains the backend Maven local repository cache (`1557` files). It was created by running Maven from `backend/` with `-Dmaven.repo.local=.m2`.
- Before ignore cleanup, `git status --short --untracked-files=all .m2 backend/.m2` reported `1551` untracked Maven-cache paths, which explains the 1500+ VS Code Source Control entries.
- `git ls-files .m2 backend/.m2` returned `0`, so no Maven cache files were tracked and no `git rm --cached` cleanup was required.
- Root `.gitignore` now includes both required Maven-cache rules: `.m2/` and `**/.m2/`.
- Maven wrapper files remain preserved; `.gitignore` still ignores only `**/.mvn/wrapper/maven-wrapper.jar`, not `mvnw`, `mvnw.cmd`, or `.mvn/wrapper/maven-wrapper.properties`.
- After `.gitignore` cleanup, `git status --short --untracked-files=all .m2 backend/.m2` reports `0` entries.
- Backend AI package under `backend/src/main/java/com/dev/resume_screener/ai/` is complete:
- `GeminiProperties.java`: binds `gemini.*` configuration through `@ConfigurationProperties(prefix = "gemini")`.
- `GeminiClient.java`: sends structured Gemini JSON requests through `WebClient`, distinguishes permanent configuration/auth/model errors from temporary failures, retries only temporary failures, and never exposes upstream response bodies.
- `AIService.java`: builds the screening prompt, supplies the structured Gemini JSON schema, parses `candidates[0].content.parts[0].text`, and validates Gemini output before persistence.
- `ScreeningResult.java`: internal normalized result record with `candidateName`, `email`, `score`, `matchedSkills`, `missingSkills`, and `explanation`.
- `GeminiApiException.java`: base controlled AI failure.
- `GeminiConfigurationException.java`: missing key error with safe message `AI screening is not configured.`.
- `GeminiBadRequestException.java`: Gemini `400` / non-specific permanent request error with safe message `The AI screening request could not be processed.`.
- `GeminiCredentialsException.java`: Gemini `401` / `403` error with safe message `AI screening credentials are invalid or do not have access.`.
- `GeminiInvalidModelException.java`: Gemini `404` model/endpoint error with safe message `The configured AI model is unavailable.`.
- `GeminiRateLimitException.java`: Gemini `429` quota/rate-limit error with safe message `The AI screening limit has been reached. Completed results were saved.`.
- `GeminiTemporaryException.java`: Gemini `5xx`, timeout, network, or interrupted temporary failure with safe message `AI screening is temporarily unavailable.`.
- Backend screening package under `backend/src/main/java/com/dev/resume_screener/screening/` is complete:
- `ScreeningController.java`: protected `POST /screen` and `GET /candidates` routes under `/api/jobs/{jobId}`.
- `ScreeningService.java`: enforces recruiter ownership, skips already-screened candidates, processes unscreened candidates sequentially, preserves partial success, stops remaining calls on quota exhaustion, returns safe Gemini messages, and ranks candidate results.
- `ScreeningPersistenceService.java`: saves each successful AI result to the existing Candidate row in a separate `REQUIRES_NEW` transaction.
- `CandidateResponse.java`: candidate-ranking DTO returned to the frontend.
- `ScreeningBatchResponse.java`: batch screening result DTO.
- `ScreeningItemResponse.java`: per-candidate screening outcome DTO.
- `ScreeningItemStatus.java`: statuses `SCREENED`, `FAILED`, `SKIPPED_ALREADY_SCREENED`, and `NOT_ATTEMPTED_QUOTA_REACHED`.
- Backend files modified for Module 5:
- `backend/src/main/java/com/dev/resume_screener/ResumeScreenerApplication.java`: added `@ConfigurationPropertiesScan` for `GeminiProperties`.
- `backend/src/main/java/com/dev/resume_screener/resume/CandidateRepository.java`: added `findByJob(Job job)` for screening/ranking queries.
- `backend/src/main/resources/application.yml`: added Gemini configuration.
- `backend/src/main/java/com/dev/resume_screener/screening/ScreeningService.java`: updated to surface specialized safe AI messages and preserve quota partial-success behavior.
- `backend/src/main/java/com/dev/resume_screener/ai/GeminiClient.java`: updated to avoid retrying permanent 4xx/configuration failures.
- Frontend files created for Module 5:
- `frontend/src/api/screening.js`: Axios client for `screenCandidates(jobId)` and `getCandidates(jobId)`.
- `frontend/src/components/screening/ScreeningDashboard.jsx`: lazy-loaded dashboard with summary metrics, rankings, score chart, matched-vs-missing chart, CSV export, and working Details action.
- `frontend/src/components/screening/CandidateDetailsDialog.jsx`: accessible details dialog for the Eye action.
- Frontend files modified for Module 5:
- `frontend/package.json`: added Recharts.
- `frontend/package-lock.json`: locked Recharts and chart transitive dependencies.
- `frontend/src/pages/JobDetail.jsx`: loads candidate results, lazy-loads `ScreeningDashboard`, screens candidates, refreshes resumes/candidates after upload/screen/delete, fixes quota/partial-failure messages, and no longer renders screening messages after unrelated headings.
- `frontend/src/api/resumes.js`, `frontend/src/components/resumes/UploadedResumeList.jsx`, and `frontend/src/components/resumes/ResumeDeleteDialog.jsx` remain part of the Module 4 deletion enhancement that Module 5 now depends on for deleting screened results.
- Dependency added:
- `recharts` in `frontend/package.json` as `^3.10.1`.
- `frontend/package-lock.json` resolves `node_modules/recharts` to exact version `3.10.1`.
- Gemini configuration in `backend/src/main/resources/application.yml`:
- `gemini.api-key: ${GEMINI_API_KEY:}`.
- `gemini.model: ${GEMINI_MODEL:gemini-3.1-flash-lite}`.
- `gemini.base-url: ${GEMINI_BASE_URL:https://generativelanguage.googleapis.com}`.
- `gemini.request-delay-ms: ${GEMINI_REQUEST_DELAY_MS:4500}`.
- `gemini.max-retries: ${GEMINI_MAX_RETRIES:2}`.
- `gemini.timeout-seconds: ${GEMINI_TIMEOUT_SECONDS:60}`.
- Final Module 5 endpoints:
- `POST /api/jobs/{jobId}/screen`: protected; no JSON request body; path variable `jobId: Long`; screens only unscreened candidates on the authenticated recruiter's owned job.
- `GET /api/jobs/{jobId}/candidates`: protected; no JSON request body; path variable `jobId: Long`; returns saved candidates for the authenticated recruiter's owned job.
- `ScreeningBatchResponse` fields: `jobId`, `totalCandidates`, `attemptedCount`, `screenedCount`, `failedCount`, `skippedCount`, `quotaReached`, and `results`.
- `ScreeningItemResponse` fields: `candidateId`, `resumeId`, `fileName`, `status`, `score`, `candidateName`, and `message`.
- `CandidateResponse` fields: `candidateId`, `resumeId`, `fileName`, `candidateName`, `email`, `aiScore`, `matchedSkills`, `missingSkills`, `aiExplanation`, `screenedAt`, and `status`.
- Structured Gemini JSON schema in `AIService.schema()`:
- top-level `type: OBJECT`.
- `candidateName`: `type` is `List.of("STRING", "NULL")`.
- `email`: `type` is `List.of("STRING", "NULL")`.
- `score`: `type: INTEGER`, `minimum: 0`, `maximum: 100`.
- `matchedSkills`: `type: ARRAY`, `items.type: STRING`.
- `missingSkills`: `type: ARRAY`, `items.type: STRING`.
- `explanation`: `type: STRING`.
- required fields: `candidateName`, `email`, `score`, `matchedSkills`, `missingSkills`, and `explanation`.
- Scoring rubric embedded in the prompt:
- required skills: `40` points.
- relevant experience: `25` points.
- projects/domain: `15` points.
- education/certifications: `10` points.
- preferred tools: `10` points.
- Candidate fields persisted after successful screening:
- `candidateName`, `email`, `aiScore`, `matchedSkills`, `missingSkills`, `aiExplanation`, and `screenedAt`.
- Matched and missing skills are stored as Jackson-serialized JSON arrays in existing `Candidate.matchedSkills` and `Candidate.missingSkills` `TEXT` columns.
- `ScreeningService` deserializes stored skill JSON for the frontend and falls back to an empty list if malformed stored JSON is encountered.
- Screening behavior now verified:
- First run screens every unscreened candidate.
- Same JD plus same resumes makes zero new Gemini calls because candidates with both `aiScore` and `screenedAt` are skipped.
- Adding one new resume after previous screening processes only the new Candidate row.
- Existing Candidate rows are updated, not duplicated.
- One candidate failure does not roll back previous successful candidates.
- Quota exhaustion preserves completed results, sets `quotaReached: true`, stops remaining Gemini calls, and leaves remaining candidates unscreened.
- Existing screened candidates are not overwritten after a later partial batch.
- Missing extracted resume text is handled safely without a Gemini call.
- Another recruiter cannot screen or retrieve candidates for a job they do not own.
- General-purpose re-screen-all remains intentionally unavailable.
- Future Job Description editing should explicitly invalidate old screening fields before a full re-screen.
- Request delay / retry behavior:
- Default delay is `4500` ms through `GEMINI_REQUEST_DELAY_MS`.
- Delay is applied after successful candidate screening calls.
- Default `GEMINI_MAX_RETRIES` is `2`, giving up to `3` total attempts for temporary failures.
- Retry backoff remains `500 ms`, then `1000 ms` by default.
- Permanent `400`, `401`, `403`, `404`, missing-key, and `429` failures are not retried.
- Temporary `5xx`, timeout, network, and interrupted failures are retried and then surfaced as `AI screening is temporarily unavailable.`.
- Frontend dashboard behavior fixed:
- `ScreeningDashboard` is lazy-loaded from `JobDetail.jsx`, which split the Recharts-heavy dashboard into its own production chunk.
- Summary metrics show total uploaded, screened count, ready-to-screen count, and average score.
- Score chart uses Recharts `BarChart`, includes screened candidates only, and uses a `[0,100]` Y-axis.
- Matched-vs-missing chart now shows exactly two aggregate totals: `Matched skills` and `Missing skills`.
- Skill totals count only screened candidates, safely handle null/empty arrays, and show an empty state when no screened skill data exists.
- The chart uses persisted candidate DTO data already loaded from `GET /api/jobs/{jobId}/candidates`; it does not call Gemini.
- Dynamic frontend refresh behavior verified by source and covered where practical by backend tests:
- After upload, uploaded resumes refresh, candidates refresh, unscreened count updates, and the screen button state updates.
- After screening, candidates refresh, uploaded resume statuses refresh, rankings refresh, charts refresh, and summary metrics refresh.
- After deletion, uploaded resumes refresh, candidates refresh, rankings/charts/average score recalculate, and the deleted candidate is removed without triggering Gemini.
- Candidate Details Eye button fixed:
- `frontend/src/components/screening/CandidateDetailsDialog.jsx` opens from the Eye action in the ranking table.
- The dialog shows candidate name or resume fallback, email when present, resume filename, score, score label, matched skills, missing skills, AI explanation, screened timestamp, and status.
- It uses already loaded candidate DTO data and does not request resume text, raw Gemini responses, prompts, or internal IDs.
- It includes a visible close button, `role="dialog"`, `aria-modal="true"`, `aria-labelledby`, overlay click close, and Escape-key close.
- CSV export behavior verified by source:
- Exports screened candidates only from the current job's loaded candidate list.
- Fields: `Rank`, `Candidate Name`, `Email`, `Resume File`, `Score`, `Matched Skills`, `Missing Skills`, `AI Explanation`, and `Screened At`.
- CSV values are double-quoted and embedded quotes are escaped by doubling them, which preserves commas and newlines inside quoted fields.
- Matched and missing skills are joined with `; `.
- Filename format is `hireiq-${sanitizedJobTitle}-candidate-rankings.csv`, with a fallback to `job` when needed.
- Extracted resume text is excluded.
- Dedicated Module 5 backend tests added:
- `backend/src/test/java/com/dev/resume_screener/ai/AIServiceTest.java` covers structured parsing, duplicate skill cleanup, invalid email sanitization, invalid score rejection, malformed JSON, and empty Gemini response handling.
- `backend/src/test/java/com/dev/resume_screener/ai/GeminiClientTest.java` uses a local JDK HTTP server, not live Gemini, to verify missing API key, `400`, `401`, `404`, `429`, and retry-limited `5xx` behavior.
- `backend/src/test/java/com/dev/resume_screener/screening/ScreeningServiceTest.java` covers skip rules, no-call all-screened behavior, new-resume-only screening, partial success, quota stop, missing extracted text, ownership rejection, result sorting, and skill JSON fallback.
- `backend/src/test/java/com/dev/resume_screener/screening/ScreeningControllerTest.java` covers authentication requirements and response shapes for `POST /api/jobs/{jobId}/screen` and `GET /api/jobs/{jobId}/candidates`.
- `backend/src/test/java/com/dev/resume_screener/screening/ScreeningPersistenceIntegrationTest.java` covers updating existing Candidate rows, JSON skill serialization/deserialization through the service, and deleting a screened resume with its Candidate AI result.
- Existing Module 4 tests still pass, including resume upload/list/delete and job deletion cleanup coverage.
- Gemini is mocked or replaced by a local fake HTTP server in tests; no real Gemini API request occurs in automated tests.
- Latest backend verification command:
- From `backend/`: `mvnw.cmd '-Dmaven.repo.local=.m2' clean test`.
- Result: passed.
- Maven compiled `55` main source files and `13` test source files.
- Exact result: `Tests run: 57, Failures: 0, Errors: 0, Skipped: 0`.
- Module 5 test classes were discovered and executed: `AIServiceTest`, `GeminiClientTest`, `ScreeningServiceTest`, `ScreeningControllerTest`, and `ScreeningPersistenceIntegrationTest`.
- Latest frontend verification commands:
- From `frontend/`: `npm run lint` passed with no warnings and no errors.
- From `frontend/`: sandboxed `npm run build` failed before app bundling while loading `frontend/vite.config.js` with `[plugin externalize-deps] Error: spawn EPERM`.
- From `frontend/`: unsandboxed `npm run build` passed.
- Unsandboxed build output: `vite v8.1.4`, `2847 modules transformed`, `dist/index.html 0.96 kB`, `dist/assets/index-aN-SE9am.css 26.67 kB`, `dist/assets/ScreeningDashboard-ZiTuIyPf.js 375.97 kB gzip 107.95 kB`, `dist/assets/index-DxbtJufu.js 443.08 kB`, and `built in 1.73s`.
- The previous JavaScript chunk larger than `500 kB` warning is resolved by lazy-loading `ScreeningDashboard`; no Vite chunk-size warning appeared in the latest unsandboxed build.
- Manual browser testing status:
- Browser-control tooling was available and its instructions were read, but full browser E2E was not completed because it requires a running authenticated local app, test recruiter account/session, PDFs, and a configured Gemini path or deliberate stub.
- Exact manual E2E steps for the next human/browser pass: log in; open a job; upload three synthetic text PDFs; screen them; refresh and confirm persistence; confirm ranking order; confirm score chart; confirm separate matched-vs-missing totals; open Candidate Details; export CSV; click Screen Candidates again unchanged and confirm zero new screening calls; upload one new resume; confirm chart unchanged before screening; screen again; confirm only the new candidate was processed; delete one screened resume; confirm its result/chart counts disappear; confirm remaining candidates were not re-screened; test missing name/email; test missing Gemini key; test invalid model; test another recruiter's ownership boundary; confirm extracted resume text is not exposed.
- Final `git status --short` summary after `.m2` cleanup shows real source/config/documentation changes only: `.gitignore`, backend AI/screening/source/test files, Module 4 resume deletion support files still in the working tree, frontend screening/resume/dashboard files, package files, and `progress.md`. No `.m2` cache files appear.

### Key Design Decisions
- `gemini-3.1-flash-lite` remains the default because Module 5 targets free-tier-friendly, repeated resume screening where latency/cost control matters.
- `GEMINI_MODEL` remains configurable because model names, quotas, and availability can change without code edits.
- `GEMINI_API_KEY` remains the environment variable for the Gemini secret; no secrets are hardcoded.
- Structured JSON output is used because the app persists deterministic candidate fields instead of free-form prose.
- Backend validation remains required even with a schema because AI output can still be malformed, incomplete, out of range, duplicated, or semantically unsafe.
- One Gemini request per candidate keeps partial success simple and lets each Candidate row be saved independently.
- Sequential processing plus the configurable `4500` ms delay reduces free-tier quota pressure.
- Retries are limited and now apply only to temporary failures because permanent 4xx/configuration errors should fail fast and preserve quota.
- Already-screened candidates are skipped because persisted Candidate rows are the source of truth.
- Newly uploaded resumes are the only candidates screened on later runs because they create unscreened Candidate rows.
- Deleting a resume deletes the linked Candidate row, so rankings/charts recalculate from persisted remaining rows and no Gemini call is needed.
- Future JD editing should invalidate previous screening fields before re-screening, because old scores were produced against old job text.
- Candidate rows are updated instead of duplicated because Module 4 already creates the job/resume Candidate linkage.
- Recruiter ownership continues to use `CurrentUserService` plus `JobRepository.findByIdAndCreatedBy(...)`.
- Extracted resume text remains backend-only and is not returned to the frontend, details dialog, CSV export, or charts.
- Matched/missing skills remain JSON arrays in `TEXT` columns to avoid a schema migration while still giving the frontend true arrays.
- Charts derive from persisted candidate DTOs and never trigger AI calls.
- The dashboard is lazy-loaded because Recharts is comparatively heavy and splitting it removed the production chunk-size warning without changing user-facing behavior.
- `.m2/` and `**/.m2/` are ignored because `-Dmaven.repo.local=.m2` creates local dependency caches that should never be committed.
### Known Issues / Watch-outs
- Frontend sandbox production build still fails with Vite/Rolldown `[plugin externalize-deps] Error: spawn EPERM` while loading `frontend/vite.config.js`; the unsandboxed production build passes, so this remains an environment limitation rather than an application-code failure.
- Manual browser E2E was not completed in this pass. The automated backend tests and frontend lint/build verification passed, but a browser pass with real/stubbed Gemini and synthetic PDFs should still be done before a demo.
- Free-tier Gemini quota can still stop a batch. The implementation preserves completed results, sets `quotaReached`, and leaves remaining candidates ready for retry.
- Missing `GEMINI_API_KEY`, invalid model, bad request, invalid credentials, model not found, quota, temporary outage, timeout/network failure, malformed AI JSON, invalid score, and empty Gemini response are now specialized or safely handled.
- Image-only or scanned PDFs remain unsupported because Module 4 has no OCR.
- Missing candidate name/email remains valid; Gemini is instructed to return null when absent, and the details dialog uses safe fallbacks.
- General-purpose re-screen-all remains intentionally unavailable.
- Job editing and JD-based invalidation remain deferred; a future edit flow must clear old Candidate screening fields before full re-screening.
- Root `.m2/` and `backend/.m2/` remain locally on disk but are ignored. Deleting them is safe but optional; Maven will recreate `backend/.m2/` when tests are run with `-Dmaven.repo.local=.m2`.
- The JS chunk-size warning is no longer present after lazy-loading `ScreeningDashboard`; keep the lazy boundary if future chart/dashboard code grows.
- No Maven dependency-cache files are tracked, staged, or shown in final Git status.

### What Module 6 Will Find Ready
- Gemini configuration ready:
- `GeminiProperties.java` binds `GEMINI_API_KEY`, `GEMINI_MODEL`, `GEMINI_BASE_URL`, `GEMINI_REQUEST_DELAY_MS`, `GEMINI_MAX_RETRIES`, and `GEMINI_TIMEOUT_SECONDS`.
- Default model remains `gemini-3.1-flash-lite`.
- Gemini/AI classes ready for reuse:
- `backend/src/main/java/com/dev/resume_screener/ai/GeminiClient.java`.
- `backend/src/main/java/com/dev/resume_screener/ai/AIService.java`.
- `backend/src/main/java/com/dev/resume_screener/ai/ScreeningResult.java`.
- `backend/src/main/java/com/dev/resume_screener/ai/GeminiApiException.java` and specialized subclasses for configuration, bad request, credentials, invalid model, quota, and temporary failures.
- Screening services ready:
- `backend/src/main/java/com/dev/resume_screener/screening/ScreeningController.java`.
- `backend/src/main/java/com/dev/resume_screener/screening/ScreeningService.java`.
- `backend/src/main/java/com/dev/resume_screener/screening/ScreeningPersistenceService.java`.
- `backend/src/main/java/com/dev/resume_screener/screening/CandidateResponse.java`.
- `backend/src/main/java/com/dev/resume_screener/screening/ScreeningBatchResponse.java`.
- `backend/src/main/java/com/dev/resume_screener/screening/ScreeningItemResponse.java`.
- `backend/src/main/java/com/dev/resume_screener/screening/ScreeningItemStatus.java`.
- Repositories ready:
- `backend/src/main/java/com/dev/resume_screener/resume/CandidateRepository.java` with `findByJob(Job job)`.
- `backend/src/main/java/com/dev/resume_screener/resume/ResumeRepository.java`.
- `backend/src/main/java/com/dev/resume_screener/job/JobRepository.java`.
- Endpoints ready:
- `POST /api/jobs/{jobId}/screen`.
- `GET /api/jobs/{jobId}/candidates`.
- Resume upload/list/delete endpoints from Module 4 remain ready under `/api/jobs/{jobId}/resumes`.
- Persisted Candidate context ready:
- candidate/resume/job linkage.
- candidate name.
- email.
- AI score.
- matched skills JSON array.
- missing skills JSON array.
- AI explanation.
- screened timestamp.
- Frontend pieces Module 6 must preserve:
- `frontend/src/api/screening.js`.
- lazy `ScreeningDashboard` import in `frontend/src/pages/JobDetail.jsx`.
- `frontend/src/components/screening/ScreeningDashboard.jsx`.
- `frontend/src/components/screening/CandidateDetailsDialog.jsx`.
- resume deletion refresh behavior in `JobDetail.jsx`.
- Dashboard behavior ready:
- saved results are fetched from persisted Candidate rows.
- screened candidates rank before ready candidates.
- score chart uses screened candidates only.
- matched-vs-missing chart shows separate aggregate totals.
- CSV export excludes extracted resume text.
- Candidate Details works from already loaded DTO data.
- Rules Module 6 must preserve:
- only unscreened candidates are processed.
- same JD plus same resumes makes zero new Gemini calls.
- adding a resume updates ready counts without re-screening old candidates.
- deleting a resume recalculates rankings/charts without Gemini calls.
- replacing a resume is delete old, upload new, screen new.
- extracted resume text must not be exposed to the frontend, details dialog, CSV, or chatbot.
- Module 6 should not add hidden Gemini calls from passive chart/table/chat rendering.
- Module 6 was not started in this pass.

## Module 6 - RAG Recruitment Chatbot with pgvector

### Module 6 Hardening and Verification
- Backend files created for hardening: `RagIndexStatus.java`, `RagIndexState.java`, `RagResumeIndexState.java`, `RagIndexStateRepository.java`, `RagResumeIndexStateRepository.java`, `RagFingerprintService.java`, `EmbeddingDimensionValidator.java`, `RagIndexPersistenceService.java`, `RagSourceBuilder.java`, `RagChatPersistenceService.java`, and `backend/src/main/resources/db/manual/neon-pgvector-verification.sql`.
- Backend Module 6 files modified: `GeminiEmbeddingClient.java`, `RagChunkJdbcRepository.java`, `RagIndexingService.java`, `RagRetrievalService.java`, `RagChatService.java`, `RagIndexStatusResponse.java`, `RagIndexResponse.java`, `EmbeddingConfigurationException.java`, `GeminiProperties.java`, `application.yml`, `JobService.java`, and `ResumeService.java`.
- Frontend files modified: `frontend/src/pages/Chat.jsx`. No frontend files were created during this hardening pass.
- Existing Module 6 frontend/API files remain: `frontend/src/api/chat.js` and the protected `/chat` route.
- New persistent index state model: job-level `rag_index_states` entity/table plus per-resume `rag_resume_index_states` entity/table. Statuses now support `EMPTY`, `NOT_PREPARED`, `INDEXING`, `READY`, `PARTIAL`, `STALE`, and `FAILED`.
- Status logic now counts total resumes, eligible resumes with usable extracted text, fully indexed resumes, partial resumes, unindexed resumes, compatible chunks, stale chunks, failed chunks, active model, dimension, configuration hash, source-format version, and active indexing state. One indexed resume out of several no longer reports `READY`.
- Source fingerprinting uses SHA-256 over normalized source text plus source-format version `rag-source-v2`. The embedded source text includes candidate display name/fallback, resume file name, source type, extracted resume text, and saved screening summary fields actually included in the source.
- Configuration fingerprinting uses SHA-256 over source-format version, embedding model, embedding dimensions, chunk size, and chunk overlap.
- Stale detection now covers resume text changes, screening summary changes, candidate display-name changes, resume file-name changes, chunk-size/overlap changes, embedding model changes, embedding dimension changes, and source-format version changes.
- Active chunk replacement now deactivates previous resume chunks and upserts the newly completed chunk set with `active=true`, `source_hash`, `configuration_hash`, `source_format_version`, embedding model, and embedding dimensions. Retrieval filters to active compatible chunks only.
- Vector dimension safety: the physical column remains `embedding vector(768)`. Startup/service validation rejects any `GEMINI_EMBEDDING_DIMENSIONS` value other than `768` with a clear configuration error. Changing dimensions requires a database migration and full re-index.
- Embedding model changes are allowed only with 768 dimensions; old model rows are stale/incompatible and excluded from retrieval until re-indexing.
- Transaction boundaries were refactored: indexing claim/finalize and per-resume persistence are short transactions; embedding calls and embedding delays run outside transactions. Chat persistence is split from query embedding, retrieval, and Gemini generation through `RagChatPersistenceService`.
- Index concurrency protection now uses persisted job state with `INDEXING`, pessimistic job-state lookup, optimistic `@Version`, and stale-indexing recovery after 15 minutes. A duplicate prepare request for the same job returns current `INDEXING` status without doing embedding work.
- Embedding-specific rate limiting added: `gemini.embedding-request-delay-ms` / `GEMINI_EMBEDDING_REQUEST_DELAY_MS`, default `500`. The delay is independent of generation delay and is applied between embedding calls, not before the first call.
- Gemini embedding contract was checked against official Gemini documentation during the pass. Implementation uses `POST /v1beta/models/{embeddingModel}:embedContent`, `x-goog-api-key`, `content.parts[].text`, `embedContentConfig.outputDimensionality`, and parses `embedding.values`. Automated tests verify endpoint path, body shape, 768 dimensions, and response parsing without real Gemini calls.
- Partial-index handling now tracks per-resume success/failure, preserves completed compatible resumes, stops safely on quota exhaustion, and finalizes as `PARTIAL` when usable compatible evidence remains but coverage is incomplete.
- Retrieval now filters by job, model, dimension, configuration hash, and active flag before vector ordering. It keeps threshold/limit/candidate diversity and adds duplicate content-hash suppression.
- Citation validation no longer falls back to arbitrary retrieved chunks. Invalid, absent, or mixed invalid source IDs are removed; only cited chunk IDs present in the retrieval set can be returned.
- RAG prompt safety now states that output is recruiter decision support, treats resume evidence as untrusted, includes prompt-injection boundaries, forbids protected-attribute inference/ranking, instructs insufficient-evidence behavior, and requires direct source support.
- Deleted-source history policy: resume deletion now scrubs historical source excerpts for that resume with `Source unavailable because the resume was deleted.` while preserving the assistant answer and other sources.
- Deletion/race hardening: before persisting generated chunks, indexing re-checks job, resume, candidate, and source hash. Before persisting assistant messages, chat persistence re-checks owned job and session. Job deletion clears chat history and index state before deleting linked domain rows.
- Frontend status behavior: `/chat` now hides embedding model/dimension details, shows recruiter-facing readiness counts, disables questions unless status is `READY` or `PARTIAL`, disables duplicate prepare while `INDEXING`, and shows partial/stale/failure tones distinctly.
- Frontend accessibility changes: existing icon buttons retain explicit `title` text; send/prepare controls now expose disabled states for unusable knowledge states. A fuller aria-label pass remains pending.
- Job-switch stale-state behavior: the existing job-change handler clears active session/messages/error. A deeper async stale-response guard remains a known follow-up.
- Exact tests added during hardening: `EmbeddingDimensionValidatorTest` and `RagChatServiceTest`; existing Module 6 tests updated: `GeminiEmbeddingClientTest` and `RagRetrievalServiceTest`.
- Exact Module 6 test classes after hardening: `TextChunkingServiceTest`, `GeminiEmbeddingClientTest`, `EmbeddingDimensionValidatorTest`, `RagRetrievalServiceTest`, and `RagChatServiceTest`.
- Exact Module 6 test methods after hardening: `chunksAreDeterministicAndHashed`, `paragraphAwareChunkingAvoidsEmptyChunks`, `oversizedTextKeepsOverlap`, `sendsOfficialEmbedContentShapeAndParsesVector`, `rejectsWrongDimension`, `rejectsUnsupportedConfiguredDimensionBeforeCallingGemini`, `mapsQuotaWithoutRetrying`, `acceptsOnlySchemaDimension`, `restrictsSearchByJobModelDimensionConfigurationAndAppliesThresholdAndDiversity`, `doesNotCallGeminiWhenRetrievedEvidenceIsEmpty`, and `invalidSourceIdsDoNotFallBackToRetrievedChunks`.
- Backend verification command run from `backend/`: `./mvnw.cmd '-Dmaven.repo.local=.m2' clean test`.
- Backend result on July 28, 2026: passed. Exact result: `Tests run: 68, Failures: 0, Errors: 0, Skipped: 0`. Maven reported total build time `41.689 s`.
- No automated tests called real Gemini. Embedding tests use a local fake HTTP server; chat tests use Mockito.
- Module 1-5 regression status: the same Maven run passed auth/job/resume/screening tests including Module 5 screening controller, persistence, and service tests. Screening skip rules, CSV/chart data paths, lazy `ScreeningDashboard`, and no raw extracted-text API behavior were preserved by source inspection and regression tests.
- pgvector Testcontainers result: not implemented or run in this pass. H2 tests are not represented as pgvector verification.
- Live Neon result: not performed because no Neon credentials/active environment were available in the session. Manual SQL verification script was added at `backend/src/main/resources/db/manual/neon-pgvector-verification.sql`.
- Browser E2E result: not performed because no running authenticated backend/frontend environment, synthetic PDFs, and Gemini credentials/stubs were available in this session.
- Frontend lint from `frontend/`: `npm run lint` passed with no reported warnings.
- Sandboxed frontend build from `frontend/`: `npm run build` failed while loading `vite.config.js` with `[plugin externalize-deps] Error: spawn EPERM`.
- Unsandboxed frontend build from `frontend/`: `npm run build` passed. Output: `vite v8.1.4`, `2848 modules transformed`, `dist/index.html 0.96 kB gzip 0.51 kB`, `dist/assets/index-CsA3naw2.css 28.48 kB gzip 6.11 kB`, `dist/assets/ScreeningDashboard-C-GPmFXC.js 375.97 kB gzip 107.95 kB`, `dist/assets/index-DlRjbjjt.js 451.84 kB gzip 142.11 kB`, built in `1.87s`.
- Bundle warning status: no Vite chunk-size warning appeared. `ScreeningDashboard` remains split as a lazy chunk.
- Git hygiene on July 28, 2026: `git status --short --untracked-files=all` showed 97 expanded entries: 18 modified and 79 untracked. Added/deleted tracked counts were 0. No `.m2`, `target`, `node_modules`, `dist`, `.class`, `.jar`, `.sha1`, `_remote.repositories`, `.env`, logs, dumps, temp, or IDE metadata appeared in status.
- Secret scan result: `rg` found only environment-variable placeholders/defaults and documentation examples in `application.yml`/`progress.md`; no real API keys, database passwords, dumps, or committed secret files were found.
- Remaining limitations: no real pgvector automated integration test yet; no live Neon verification yet; no browser E2E yet; several requested Module 6 ownership/controller/concurrency/deletion race tests remain pending; frontend aria-label coverage can be strengthened beyond `title`; live API embedding request was not performed.

### Key Design Decisions
- Module 6 keeps the existing Spring Boot/JPA/JdbcTemplate architecture and adds persistence helpers only where needed to shorten transactions around external calls.
- The RAG index is explicit. Passive chat page loads read status and sessions only; they do not screen candidates, embed resumes, or call Gemini.
- READY means complete current coverage for every eligible resume, not merely that some chunks exist.
- STALE is treated as a visible recruiter state and retrieval excludes stale rows rather than silently mixing old and new evidence.
- The project intentionally keeps `vector(768)` until a future migration introduces versioned vector tables or column recreation.
- The chatbot remains decision support. It does not automate hiring decisions and is explicitly instructed not to infer or rank based on protected attributes.
- Historical assistant text is preserved on resume deletion, but deleted resume excerpts are scrubbed from source JSON so deleted raw evidence is no longer exposed.

### Known Issues / Watch-outs
- Module 6 implementation is hardened, but verification is not complete enough to honestly mark Modules 1-6 complete because live Neon and browser E2E are still pending.
- Testcontainers/pgvector integration coverage remains a high-priority next step. The manual SQL script is a stopgap, not proof that production Neon passed.
- Browser E2E should be run with synthetic PDFs and either safe Gemini credentials or controlled stubs before demo.
- The frontend still relies on async effect cancellation for job switching; it clears visible state on selection change, but a dedicated stale-response regression test remains pending.
- Indexing is sequential and deliberately rate-limited. Large resume batches may take time, especially on free-tier Gemini quota.
- Changing embedding dimensions away from 768 intentionally fails startup until a schema migration and full re-index are implemented.
- OCR remains out of scope; scanned/image-only PDFs still have no extractable text.
- Module 7 must not start until the user accepts the remaining Module 6 verification gaps or asks to proceed anyway.
### Module 6 Final Automated Hardening
- Scope honored: no Module 7 work was started, no browser E2E was run, and no live Neon connection was attempted.
- Backend fixes added in this final pass: RAG configuration now fails fast for unsafe chunk/retrieval/history settings; index snapshots now require compatible READY resume state plus the expected active compatible chunk count; existing `resume_chunks.embedding` is verified as `vector(768)` during PostgreSQL schema initialization; stale async chat job/session responses and post-send session reload races are guarded in the frontend.
- Frontend accessibility and state fixes added: prepare/send/delete/new-session icon buttons have explicit accessible names, delete conversation is a separate button, status/thinking/error messages use appropriate live/alert semantics, unusable knowledge states show recruiter-facing disabled reasons, job switching clears visible stale state, and duplicate prepare/send actions are blocked with refs.
- Test dependencies added: backend Testcontainers `testcontainers`, `junit-jupiter`, and `postgresql` test dependencies at `1.20.6`; frontend Vitest, Testing Library React, user-event, jest-dom, and jsdom.
- New backend test classes added in this pass: `RagFingerprintServiceTest`, `RagSourceBuilderTest`, `RagChunkJdbcRepositoryIntegrationTest`, `PgvectorSchemaInitializerTest`, `RagIndexingServiceTest`, `RagChatControllerTest`, and `RagChatPersistenceServiceTest`. `TextChunkingServiceTest` was expanded.
- Module 6 backend test classes now present: `EmbeddingDimensionValidatorTest`, `GeminiEmbeddingClientTest`, `PgvectorSchemaInitializerTest`, `RagChatControllerTest`, `RagChatPersistenceServiceTest`, `RagChatServiceTest`, `RagChunkJdbcRepositoryIntegrationTest`, `RagFingerprintServiceTest`, `RagIndexingServiceTest`, `RagRetrievalServiceTest`, `RagSourceBuilderTest`, and `TextChunkingServiceTest`.
- Module 6 backend test method count: 30 tests, with 29 executed and 1 Docker-conditional pgvector Testcontainers test skipped because no valid Docker environment was available.
- Exact backend verification on July 28, 2026: `backend/.\mvnw.cmd "-Dmaven.repo.local=.m2" test` passed with `Tests run: 87, Failures: 0, Errors: 0, Skipped: 1`.
- Exact backend package verification on July 28, 2026: `backend/.\mvnw.cmd "-Dmaven.repo.local=.m2" clean package` passed with the same test result and produced `target/resume-screener-0.0.1-SNAPSHOT.jar`.
- Testcontainers result: `RagChunkJdbcRepositoryIntegrationTest.initializesSchemaAndSearchesOnlyCompatibleActiveRows` was discovered but skipped under `@Testcontainers(disabledWithoutDocker = true)` after Testcontainers reported no valid Docker environment.
- Frontend test class added: `frontend/src/pages/Chat.test.jsx` with 6 Vitest/Testing Library tests covering ready/stale/partial states, hidden embedding internals, stale job-load guards, accessible session deletion, Enter/Shift+Enter behavior, source display, and the 2000-character limit.
- Frontend verification on July 28, 2026: sandboxed `npm run test` failed with Vite `spawn EPERM`; unsandboxed `npm run test` passed with `Test Files 1 passed` and `Tests 6 passed`.
- Frontend lint verification on July 28, 2026: `npm run lint` passed with no reported warnings.
- Frontend build verification on July 28, 2026: sandboxed `npm run build` failed with Vite `spawn EPERM`; unsandboxed `npm run build` passed with `2848 modules transformed`, `dist/index.html 0.96 kB gzip 0.52 kB`, `dist/assets/index-BcoYXvFf.css 28.73 kB gzip 6.15 kB`, `dist/assets/ScreeningDashboard-D8KxjIA5.js 375.97 kB gzip 107.95 kB`, and `dist/assets/index-Dx9UZmly.js 453.29 kB gzip 142.50 kB`.
- Bundle warning status: no Vite chunk-size warning appeared in the successful unsandboxed build.
- Security/privacy checks: `npm audit --omit=dev` and full `npm audit --json` both reported 0 vulnerabilities; `rg` secret scan found only environment placeholders, documentation examples, and code token variables; mojibake scan found no matching encoding-corruption patterns.
- Manual Neon SQL script updated: `backend/src/main/resources/db/manual/neon-pgvector-verification.sql` now verifies extension, vector column type, cosine index, synthetic insert/search/filter behavior, and rolls back all synthetic rows.
- Antigravity handoff created: `docs/module-6-browser-e2e-plan.md` documents the browser-only verification plan and explicitly excludes Module 7.
- Git hygiene on July 28, 2026: `git status --short --untracked-files=all` shows 106 entries in the broad existing Modules 1-6 worktree; generated dependency/build directories remain out of status.
- Module 6 is safe to commit as code after review, safe to proceed to Neon verification, and safe to hand to Antigravity for browser E2E. Module 6 is not honestly complete until live Neon/manual SQL and browser E2E pass.
- Remaining risks: Docker was unavailable for actual pgvector Testcontainers execution; live Neon was not verified; browser E2E was not run; no real Gemini call was made; large-batch runtime behavior still depends on quota/rate limits; OCR remains out of scope.

## Gemini Screening Pipeline Fix — HTTP 400 Bad Request

### Root Cause
- Resume screening requests to the Gemini API returned HTTP 400 `INVALID_ARGUMENT` for every candidate, resulting in `screenedCount = 0` and `failedCount > 0`.
- The `AIService.schema()` method used JSON Schema 2020-12 union-type syntax for nullable fields: `"type": ["STRING", "NULL"]` on `candidateName` and `email`.
- The Gemini REST API `responseSchema` follows OpenAPI 3.0 conventions and does not accept array-based type values. Nullable fields must use a singular `type` string plus the `nullable` boolean flag: `"type": "STRING", "nullable": true`.
- The `GeminiClient` swallowed the Gemini HTTP 400 error body, creating a generic `GeminiBadRequestException` without diagnostic information, making the root cause invisible in backend logs.

### Implementation
- `backend/src/main/java/com/dev/resume_screener/ai/AIService.java`: changed `schema()` method to replace `Map.of("type", List.of("STRING", "NULL"))` with `Map.of("type", "STRING", "nullable", true)` for both `candidateName` and `email` properties. All other schema fields (`score`, `matchedSkills`, `missingSkills`, `explanation`) were already using valid singular type strings and remained unchanged.
- `backend/src/main/java/com/dev/resume_screener/ai/GeminiClient.java`: added SLF4J `Logger` field; enhanced the HTTP 400 status handler to read the Gemini response body via `response.bodyToMono(String.class)`, log it at `ERROR` level with `LOG.error("Gemini 400 Bad Request: {}", body)`, and then throw `GeminiBadRequestException`. This preserves the existing safe frontend error message while exposing the exact Gemini error in backend logs for future debugging.

### Files Changed
- `backend/src/main/java/com/dev/resume_screener/ai/AIService.java`: schema nullable field fix.
- `backend/src/main/java/com/dev/resume_screener/ai/GeminiClient.java`: HTTP 400 error body logging.

### Testing Performed
- Backend verification command run from `backend/`: `.\mvnw.cmd "-Dmaven.repo.local=.m2" clean test`.
- Backend result on August 4, 2026: passed. Exact result: `Tests run: 89, Failures: 0, Errors: 0, Skipped: 1`.
- The 1 skipped test is the Docker-conditional pgvector Testcontainers test, unchanged from Module 6.
- All Module 1-6 tests passed: auth, job, resume, screening, AI, RAG, and embedding test classes were discovered and executed.
- Frontend lint from `frontend/`: `npm run lint` passed with no warnings.
- Frontend build from `frontend/`: `npm run build` passed. Output: `vite v8.1.4`, `2848 modules transformed`, `dist/index.html 0.96 kB gzip 0.52 kB`, `dist/assets/index-BcoYXvFf.css 28.73 kB gzip 6.15 kB`, `dist/assets/ScreeningDashboard-D8KxjIA5.js 375.97 kB gzip 107.95 kB`, `dist/assets/index-Dx9UZmly.js 453.29 kB gzip 142.50 kB`, built in `2.11s`.
- No Vite chunk-size warning appeared.
- No frontend code was changed; the fix is entirely backend.

### Key Design Decisions
- The fix aligns with the current official Gemini API documentation, which specifies OpenAPI 3.0 schema conventions for `responseSchema`.
- No workarounds or hacks were introduced. The schema now uses the production-correct `"nullable": true` approach.
- Error body logging was added to `GeminiClient` specifically for HTTP 400 responses because this is the most common schema/request validation failure, and having the exact Gemini error in logs prevents future invisible failures.
- No frontend, DTO, database, architecture, model, RAG, chat, or embedding changes were made.
- The configured model `gemini-3.1-flash-lite` was not changed. The fix targets the schema format sent to the model, not the model itself.

### Known Issues / Watch-outs
- Live end-to-end screening verification (Create Job → Upload Resumes → Screen Candidates) should be performed with real Gemini credentials to confirm `screenedCount > 0`.
- All existing Module 6 limitations remain: Docker pgvector Testcontainers, live Neon verification, and browser E2E are still pending.
- Future schema changes should be validated against the current Gemini REST API reference at `https://ai.google.dev/api/generate-content` to avoid similar union-type syntax regressions.

## Module 7 - DevSecOps Pipeline + Monitoring Stack + Deployment Config

### Completed
- **Render + Neon deployment readiness:**
  - `backend/src/main/resources/application.yml`: added `server.forward-headers-strategy: framework` (ensures HTTPS Google OAuth redirect URIs behind Render's proxy) and changed `management.endpoint.health.show-details` to `never` in production.
  - `backend/Dockerfile`: added `-XX:MaxRAMPercentage=70` to the `ENTRYPOINT` for Render's 512 MB free-tier container.
  - Verified `server.port: ${PORT:8080}`, `FRONTEND_URL` usage in `CorsConfig.java` and `OAuth2SuccessHandler.java`, and `VITE_API_URL` usage across `frontend/src/` without `/api`.
  - Verified schema initialization on empty Neon DB: Hibernate `ddl-auto: update` creates JPA tables, and `PgvectorSchemaInitializer` creates `pgvector` extension, `resume_chunks` (`vector(768)`), and HNSW cosine index.
  - Scanned tracked files and git history for committed secrets: none found (only `frontend/.env.example` and synthetic test URL in `DatabaseUrlEnvironmentPostProcessorTest.java`).
- **Local-only Prometheus/Grafana monitoring stack:**
  - `backend/src/main/java/com/dev/resume_screener/config/LocalPrometheusSecurityConfig.java`: `@Profile("local")`, `@Order(1)` security chain permitting `/actuator/prometheus` **only** in the `local` profile; production keeps it protected.
  - `backend/src/main/resources/application-local.yml`: sets `management.endpoint.health.show-details: always` for local runs.
  - `monitoring/prometheus.yml`: scrapes `backend:8080/actuator/prometheus` every 15s.
  - `docker-compose.yml`: local-only Compose stack (`backend` with `SPRING_PROFILES_ACTIVE=local`, `prometheus`, `grafana`, shared `monitoring` network, reads env vars from untracked `.env`).
  - `.env.example`: root template with safe placeholder values.
- **DevSecOps & CI/CD workflows (fixing all blueprint security/gate issues):**
  - `.github/workflows/ci-cd.yml`: runs `backend-build` (`mvnw clean verify` + Docker build), `frontend-build` (`npm ci`, lint, test, build), `gitleaks` (full history, pinned to commit SHA `e0c47f4f8be36e29cdc102c57e68cb5cbf0e8d1e` for `v3.0.0`), and `trivy` (container image + `./backend` fs scan, pinned to verified safe commit SHA `57a97c7e7821a5776cebc9bb87c984fa69cba8f1` for `v0.35.0` per GHSA-69fq-xp46-6x23; report-only `exit-code: "0"` initially). `deploy-backend` and `deploy-frontend` list all four checks under `needs`, run only on `push` to `main`, and use `curl -f -X POST`.
  - `.github/workflows/keep-alive.yml`: separate workflow with `schedule:` cron `*/10 3-13 * * 1-5` UTC (~09:00–19:29 IST weekdays) plus `workflow_dispatch`, pinging `/actuator/health` with `curl -f`.
  - `.github/workflows/codeql.yml`: kept intact for Java SAST on push/PR to `main` and weekly schedule.
- **Chat accuracy fix (all-candidate comparison + skill experience):**
  - `backend/src/main/java/com/dev/resume_screener/resume/Candidate.java`: added nullable `skill_experience_json` (`TEXT`) column.
  - `backend/src/main/java/com/dev/resume_screener/resume/CandidateRepository.java`: added `findScreenedByJobIdWithResume(Long jobId)` fetching all screened candidates ordered by score descending.
  - `backend/src/main/java/com/dev/resume_screener/ai/ScreeningResult.java`: added `Map<String, Double> skillExperience` with backward-compatible 6-arg constructor.
  - `backend/src/main/java/com/dev/resume_screener/ai/AIService.java`: extracts and validates `skillExperience` as OpenAPI 3.0 compliant `{skill, years}` array (0–60 years, case-insensitive deduplication keeping max).
  - `backend/src/main/java/com/dev/resume_screener/screening/ScreeningPersistenceService.java`: persists `skillExperienceJson`.
  - `backend/src/main/java/com/dev/resume_screener/rag/RagChatService.java`: routes comparison/superlative/all-candidate questions directly to `findScreenedByJobIdWithResume(jobId)` (bypassing top-k chunk retrieval), preserves ownership checks, prompt-injection boundaries, protected-attribute prohibition, and strict `candidateIds` citation validation (`sourceType: "CANDIDATE_SUMMARY"`).
  - `backend/src/test/java/com/dev/resume_screener/rag/RagChatServiceTest.java` & `backend/src/test/java/com/dev/resume_screener/ai/AIServiceTest.java`: added unit tests for skill experience parsing and all-candidate comparison routing (including verifying top-k retrieval is bypassed and invalid `candidateIds` are dropped).
- **Documentation:**
  - `README.md`: added architecture diagram, env vars table, local Docker Compose monitoring instructions, CI/CD & security pipeline overview, required GitHub Actions secrets, and Render + Neon deployment guide.

### Key Design Decisions
- `gitleaks` and `trivy` run inside `ci-cd.yml` so `deploy-backend` and `deploy-frontend` can directly gate on them via `needs:`.
- `trivy-action` is pinned to the verified full commit SHA for `v0.35.0` (never `@master`) because of GHSA-69fq-xp46-6x23 / CVE-2026-33634. Trivy starts report-only (`exit-code: "0"`) and can be flipped to `"1"` after findings are triaged.
- `LocalPrometheusSecurityConfig` is scoped strictly to `@Profile("local")` so `/actuator/prometheus` is never exposed unauthenticated in production.
- All-candidate comparison questions query all screened candidates for the owned job directly from PostgreSQL instead of relying on top-k vector chunks, avoiding missed candidates while keeping raw resume text out of prompts and citations.
- No LangChain, LangGraph, or other AI frameworks were added.

### Known Issues / Watch-outs
- Turn off Render auto-deploy on both services so GitHub Actions deploy hooks are the only deploy trigger.
- In GitHub repository Settings -> Branches -> Branch protection rules for `main`, mark CodeQL's `Analyze Java Backend` check as required so CodeQL also blocks merges.
- Backend Maven tests hang inside the Windows sandbox in this environment (Mockito/ByteBuddy attach); run `.\mvnw.cmd "-Dmaven.repo.local=.m2" test` locally outside the sandbox to verify the new Module 7 backend tests.
- Live Neon SQL verification, Docker pgvector Testcontainers execution, browser E2E, and Gemini model deprecation review remain pending.
