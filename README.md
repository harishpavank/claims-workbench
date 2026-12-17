# Claims Workbench

A workbench for a claims adjuster: a caseload ordered by urgency, and a claim screen to change status, update the estimate, upload documents and message repairers. It is a Spring Boot API with a React frontend, and the backend enforces every claim rule.

Design: [DESIGN.md](DESIGN.md). How I worked with AI: [AI_JOURNAL.md](AI_JOURNAL.md).

## Run it locally

**Prerequisites**

- Java 17 or later (tested with Java 27). Maven is not needed: the Maven wrapper downloads Maven 3.9.8.
- Node.js 22.12 or later, or 24 (tested with 24.22), with npm.
- Internet access the first time, to download dependencies.

**Backend** (port 8080):

```sh
cd backend
./mvnw spring-boot:run
```

The first start creates an H2 database in `backend/data/` and loads demo data. Uploaded files go to `backend/uploads/`.

**Frontend** (port 5173), in a second terminal:

```sh
cd frontend
npm ci
npm run dev
```

Open http://localhost:5173. The dev server forwards `/api` to the backend. The API is at http://localhost:8080/api/v1, for example `/api/v1/claims/summary`.

**Tests**

```sh
(cd backend && ./mvnw test)                                    # API, domain and database tests, H2 in memory
(cd frontend && npm test && npm run lint && npm run build)     # component tests, lint, type check and build
```

**Reset the demo data:** stop the backend, delete `backend/data/` and `backend/uploads/`, and start it again. Due dates are set relative to the time of the first start, so after a few days more claims become overdue. A reset restores the original dates.

## Five-minute tour

These steps assume fresh demo data.

1. **Caseload.** Overdue claims come first, marked "Overdue", and closed claims come last. The summary shows the overdue count, counts by status, and exposure per currency, which is never added together. Filter by status, line of business or market, or search by claim number, claimant or policy number. Filters stay in the URL, so refresh the page and they remain.
2. **Two-tab conflict.** Open CLM-100005 in two browser tabs. In tab 1, choose **Reject** and type a reason. In tab 2, choose **Change estimate** and save. Back in tab 1, submit. The claim was saved by someone else, so the screen says so, keeps your reason and offers **Load latest version**. Nothing is sent again until you submit again. If tab 1 refreshes first, the same warning appears before you submit.
3. **Reopening with evidence.** Open CLM-100016, which is rejected, and choose **Reopen** with a reason. It is refused, with a message that new evidence must be uploaded first (422 `EVIDENCE_REQUIRED`). Upload a PDF, JPG or PNG under Documents, then reopen again: the claim returns to In review, due in five days. The timeline shows Document added and Claim reopened. For a settled claim, try CLM-100018: reopening needs an approver and a new estimate no lower than the amount paid.
4. **Failing message.** On any claim, send a message to a repairer named `FAIL Garage`. It shows Pending, then Failed after three attempts, about 30 seconds later. Choose **Retry** to queue it again. A message to `City Motors` shows Sent within a few seconds.

## Key design decisions

- **One Spring Boot app in packages**, `claim`, `document`, `message` and `common`, so a change and its timeline event share one transaction ([ADR-1](DESIGN.md#adr-1-one-backend-service-split-into-packages)).
- **The backend owns the status rules.** Each claim comes with `allowedTransitions`, and the UI shows only those actions ([Status rules](DESIGN.md#status-rules)).
- **Version check against lost updates.** The client sends the version it saw, and a stale one gets 409. `@Version` also catches two saves made at the same moment ([ADR-4](DESIGN.md#adr-4-version-check-for-concurrent-edits)).
- **Controlled reopening.** Rejected claims need a document uploaded after `rejectedAt`. Settled claims need an approver and a new estimate ([ADR-5](DESIGN.md#adr-5-closed-claims-can-be-reopened-under-control)).
- **`estimatedTotalCost`, not "reserve".** Exposure is the estimate minus the amount paid, never below zero, and is shown per currency ([Outstanding exposure](DESIGN.md#outstanding-exposure)).
- **Messages are saved at once and sent in the background**: three attempts, then Failed. A repeated `clientRequestId` returns the first message ([section 6](DESIGN.md#6-sync-async-and-failure)).
- **Uploads**: the file type is checked from the content, files are stored under generated names, and the file is written before the row ([section 6](DESIGN.md#6-sync-async-and-failure)).
- **H2 in file mode**, so reviewers can run it with no database to install. PostgreSQL is the production choice ([ADR-2](DESIGN.md#adr-2-h2-in-file-mode-locally-postgresql-for-production)).
- **React with TanStack Query**, because adjusters need fresh data and clear loading and error states, and I could deliver it within the time limit. The alternative was Angular ([ADR-3](DESIGN.md#adr-3-react-typescript-vite-and-tanstack-query)).
- **Spring Boot 4.1, compiled for Java 17**, so it runs on Java 17 to 27 ([ADR-6](DESIGN.md#adr-6-spring-boot-41-compiled-for-java-17)).

## Known gaps

- **No login.** Every action is recorded as the demo adjuster, Jordan Lee. The approver for a settled-claim reopening is recorded but not verified.
- **H2, not PostgreSQL.** The migrations and queries have only been run on H2.
- **Demo data lives in the Flyway migrations** (`V2__seed_data.sql`), so any database built from these migrations gets it.
- **Message sending is simulated.** A repairer name containing `FAIL` always fails. If the app stops after sending but before saving the message as Sent, it is sent again after the restart.
- **No virus scanning.** Uploads are checked only for size and file signature.

## What I would do next

1. Login and roles, with approval limits by claim value and a verified approver for reopening.
2. Run the tests against PostgreSQL.
3. Real message delivery, with a duplicate check on the receiving side.
4. Document scanning and cloud storage.
5. Audit reporting from the claim timeline.
6. Move the demo data out of the migrations into a separate step that is only for local use.

Items 1 to 5 follow [DESIGN.md section 8](DESIGN.md#8-next-steps-with-more-time).
