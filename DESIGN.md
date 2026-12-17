# Claims Workbench: Design

Status: ACCEPTED. Change each decision to ACCEPTED or CHANGED once you have reviewed it.

## 1. Who this is for

A claims adjuster who opens the workbench in the morning and needs to answer three questions:

1. What needs my attention first?
2. What is the full picture on this claim?
3. What can I do next, and did it work?

Everything in scope serves one of those questions.

## 2. Scope

| In scope | Why |
|---|---|
| Caseload list, most urgent first, with filters | Question 1 |
| Claim detail with timeline | Question 2 |
| Status changes with enforced rules | Question 3 |
| Estimate update and outstanding exposure | The business needs to see its liability |
| Document upload and list (local disk) | Named in the brief; kept simple |
| Repairer messages (simulated sending) | Named in the brief; shows async handling |

| Left out | Why |
|---|---|
| Login and roles | A fixed demo adjuster is enough to show the workflow. The approver on a reopened claim is recorded but not verified. First item before real use. |
| Creating claims | Claims arrive from an intake system. Seed data stands in for it. |
| Real email, cloud storage, virus scanning | Integration work that does not change the design |
| Currency conversion | Needs a rate source and a business rule on rate dates |

## 3. Assumptions

- The brief says a separate team builds the backend, and also asks for both halves. Assumption: I build both, and the API contract is the boundary another team could take over.
- The six markets are not named. Market is a code on the policy, and the seed data uses six example markets.
- One policy has one currency, and a claim uses its policy's currency.
- One adjuster owns a claim at a time.

## 4. Data model

| Entity | Main fields |
|---|---|
| Policy | id, policyNumber, lineOfBusiness (MOTOR, PROPERTY), market, currency, coverLimit, startDate, endDate |
| Claimant | id, fullName, email, phone |
| Claim | id, claimNumber, policyId, claimantId, adjusterName, status, incidentDate, reportedAt, description, estimatedTotalCost, paidAmount, dueAt, updatedAt, rejectedAt, version |
| ClaimEvent | id, claimId, type, actor, detail, occurredAt |
| Document | id, claimId, fileName, contentType, sizeBytes, storageKey, uploadedBy, uploadedAt |
| RepairerMessage | id, claimId, clientRequestId (unique), repairerName, body, status (PENDING, SENT, FAILED), attempts, nextAttemptAt, createdAt, sentAt |

ClaimEvent is append-only. Money is stored as `BigDecimal`, never `double`.

ClaimEvent types:

| Type | Recorded when | Detail |
|---|---|---|
| CLAIM_RECEIVED | The claim arrives from intake | |
| STATUS_CHANGED | Any status change that is not a reopening | From and to status, reason, paid to date when settling |
| CLAIM_REOPENED | A REJECTED or SETTLED claim returns to IN_REVIEW | Previous status, reason, approver, new estimate |
| ESTIMATE_UPDATED | The estimate changes | Old and new amounts |
| DOCUMENT_ADDED | A document is uploaded | File name |
| MESSAGE_QUEUED | A repairer message is queued | Repairer name. A repeated `clientRequestId` adds no second event. |

Each event is saved in the same transaction as the change it records.

`rejectedAt` is the time of the claim's latest rejection. It is set on every move to REJECTED and kept after reopening. The evidence rule compares document upload times with it, rather than reading event text.

### Outstanding exposure

`outstandingExposure = estimatedTotalCost - paidAmount`, never below zero. It is zero once a claim is REJECTED or SETTLED.

The field is called `estimatedTotalCost`, not `reserve`, because many insurers use "reserve" for the amount still to be paid. Subtracting payments from that would count them twice.

Totals are shown per currency and never added across currencies.

### Status rules

| From | Allowed next | Extra rule |
|---|---|---|
| NEW | IN_REVIEW | |
| IN_REVIEW | AWAITING_INFO, APPROVED, REJECTED | Reason required for AWAITING_INFO and REJECTED |
| AWAITING_INFO | IN_REVIEW, REJECTED | Reason required for REJECTED |
| APPROVED | SETTLED, IN_REVIEW | paidAmount required for SETTLED: the total paid to date, no lower than before and no higher than the cover limit. Reason required to go back to IN_REVIEW. |
| REJECTED | IN_REVIEW | Reopened on appeal. Reason required, plus at least one document uploaded after `rejectedAt`. |
| SETTLED | IN_REVIEW | Exceptional reopening. Reason, authorisedBy and a new estimatedTotalCost are required. |

Reopening is a transition, not a separate status. The claim goes back to IN_REVIEW, and the timeline records a CLAIM_REOPENED event with the previous status, reason, approver and time.

When a claim is reopened:

- `paidAmount` is kept, because that money has already been paid.
- A settled claim needs a new estimate, no lower than `paidAmount`. Otherwise the old estimate could bring back exposure that no longer exists.
- `dueAt` is set to five days ahead, so the claim does not appear overdue at once. Five days is an assumption to confirm with the business.

### Estimate changes

- A REJECTED or SETTLED claim's estimate cannot be changed. The claim must be reopened first, so that every change to a closed claim goes through the reopening rules and their approver.
- The estimate cannot be lower than `paidAmount`, for the same reason as on reopening: that money has already been paid.
- Each change records an ESTIMATE_UPDATED event with the old and new amounts.

The backend owns and enforces these rules. It returns `allowedTransitions` with each claim, and the frontend shows only those moves. The frontend does hold two small pieces of knowledge: which statuses are closed (REJECTED and SETTLED), to hide the estimate change and the due date, and which fields each action's form shows. The backend still checks every rule.

## 5. API contract

Base path: `/api/v1`

| Method and path | Purpose | Success |
|---|---|---|
| GET /claims?status=&market=&lineOfBusiness=&q=&page=&size= | Caseload, earliest dueAt first, closed claims last | 200 |
| GET /claims/summary | Counts by status, overdue count, exposure per currency, and the sorted list of distinct markets that have a policy (for the market filter) | 200 |
| GET /claims/{id} | Full detail with version and allowedTransitions | 200 |
| POST /claims/{id}/status-transitions | Change status | 200 |
| PATCH /claims/{id}/estimate | Change the estimated total cost | 200 |
| GET /claims/{id}/events | Timeline, newest first | 200 |
| GET /claims/{id}/documents | List documents | 200 |
| POST /claims/{id}/documents | Upload one file (PDF, JPG or PNG, 10 MB limit) | 201 |
| GET /documents/{id}/content | Download a file | 200 |
| GET /claims/{id}/messages | List messages with delivery status | 200 |
| POST /claims/{id}/messages | Queue a message to a repairer | 202 |
| POST /messages/{id}/retry | Queue a FAILED message again | 202 |

Status change request:

```json
{ "toStatus": "REJECTED", "reason": "Damage predates the policy", "version": 4 }
```

Reopening a settled claim:

```json
{
  "toStatus": "IN_REVIEW",
  "reason": "Hidden chassis damage found by the repairer",
  "authorisedBy": "Claims Manager",
  "estimatedTotalCost": 5200.00,
  "version": 9
}
```

Errors use Spring's `ProblemDetail` with an added `code`:

```json
{
  "title": "Claim was changed by someone else",
  "status": 409,
  "detail": "Refresh to see the latest version, then try again.",
  "code": "STALE_VERSION"
}
```

| HTTP | code | When |
|---|---|---|
| 400 | VALIDATION_FAILED | Missing or invalid field, including a field the status rules require, an estimate below `paidAmount`, or a `clientRequestId` already used on another claim |
| 404 | NOT_FOUND | Unknown claim, document or message |
| 405 | METHOD_NOT_ALLOWED | The path does not accept this HTTP method |
| 409 | STALE_VERSION | Someone else saved first |
| 413 | FILE_TOO_LARGE | File over 10 MB |
| 415 | UNSUPPORTED_FILE_TYPE | Not a PDF, JPG or PNG |
| 415 | UNSUPPORTED_MEDIA_TYPE | The request body has a `Content-Type` the endpoint does not accept |
| 422 | ILLEGAL_TRANSITION | The status rules do not allow this move |
| 422 | EVIDENCE_REQUIRED | A rejected claim is being reopened with no new document |
| 422 | CLAIM_CLOSED | The estimate of a REJECTED or SETTLED claim is being changed. Reopen it first. |
| 500 | INTERNAL_ERROR | An unexpected error. The server logs the exception; the response gives only a generic message. |

Every error has a `code`. Any other error Spring raises uses the name of its HTTP status, for example `NOT_ACCEPTABLE` for 406.

## 6. Sync, async and failure

| Operation | Style | Why |
|---|---|---|
| Status and estimate changes | Synchronous | The adjuster must know at once whether it was saved |
| Document upload | Synchronous | The adjuster needs confirmation before moving on |
| Repairer message | Saved synchronously, sent in the background | A slow mail system must not block the adjuster |

| Failure | Handling |
|---|---|
| Partial write, claim | The claim change and its ClaimEvent are saved in one transaction. So are a document or message row and its ClaimEvent. |
| Partial write, document | The file is written first, then the row and its event. If that transaction fails, the file is deleted. The worst case is an unused file, never a row pointing at nothing. |
| Stale data | Version check returns 409. The screen offers a refresh and keeps the text the adjuster typed. |
| Slow response | Loading state, 10-second timeout, then a retry button. Reads retry automatically, changes never do. |
| Message sending fails | Three attempts, waiting 10 seconds and then 20 seconds between them, then FAILED with a retry button. A retry queues the message again with three new attempts. Retrying a message that is already PENDING changes nothing, so a double click is harmless. A SENT message cannot be retried (422 ILLEGAL_TRANSITION). |
| Double click on send | `clientRequestId` is unique, so a second request on the same claim returns the first message and adds no event. The same `clientRequestId` on another claim returns 400. |

Known limit: if the app stops after sending a message but before marking it SENT, the message may be sent twice.

## 7. Decision records

### ADR-1: One backend service, split into packages
- Status: ACCEPTED
- Choice: one Spring Boot app with `claim`, `document`, `message` and `common` packages.
- Alternative: separate services for claims, documents and messaging.
- Reason: a status change and its timeline entry need one transaction. Separate services would add network failures without a scaling need.
- Cost: `claim` and `document` depend on each other. Reopening a rejected claim checks when its latest document was uploaded, and documents look up their claim. This would need untangling before splitting them into separate services.
- Revisit when: messaging or documents need to scale or be released separately.

### ADR-2: H2 in file mode locally, PostgreSQL for production
- Status: ACCEPTED
- Choice: H2 file mode to run the app, H2 in memory for tests. JPA and Flyway manage the schema.
- Alternatives: PostgreSQL in Docker; MongoDB.
- Reason: reviewers can start the app without installing a database. File mode keeps data and queued messages after a restart. The data is relational and needs transactions, so a document database is a weaker fit.
- Cost: H2 is not PostgreSQL. SQL differences could hide bugs, so the next step is running the tests against PostgreSQL.

### ADR-3: React, TypeScript, Vite and TanStack Query
- Status: ACCEPTED
- Choice: TanStack Query holds server data, the URL holds filters, and component state holds forms. No Redux.
- Alternative: Angular, which brings more structure and suits large teams.
- Reason: adjusters keep this screen open all day, so fresh data, background refresh and clear loading and error states matter most. TanStack Query covers these directly. Filters in the URL can be bookmarked and shared.
- Also: React is the framework I know best, which matters with a five-hour cap.
- Revisit when: the workbench joins a wider set of Angular applications. One shared framework would then matter more.

### ADR-4: Version check for concurrent edits
- Status: ACCEPTED
- Choice: the client sends the version it last saw, and the backend rejects older ones.
- Alternatives: last save wins; locking a claim while it is open.
- Reason: last save wins can silently undo a colleague's decision. Locks get left behind when someone closes a laptop.

### ADR-5: Closed claims can be reopened under control
- Status: ACCEPTED
- Choice: REJECTED and SETTLED claims can both return to IN_REVIEW, with stricter rules for SETTLED.
- Alternatives: make SETTLED final; create a new linked claim instead.
- Reason: appeals and late-found damage are real. Reopening keeps the whole history on one claim.
- Cost: without login, the approver's name is recorded but not checked.

### ADR-6: Spring Boot 4.1, compiled for Java 17
- Status: ACCEPTED
- Choice: Spring Boot 4.1.3 with the Java 17 language level.
- Alternative: Spring Boot 3.5, which is more familiar but left open-source support in June 2026.
- Reason: it is supported, and it runs on Java 17 up to 27, so reviewers are unlikely to need a new Java version.

## 8. Next steps with more time

1. Login and roles, including approval limits by claim value and verified approval for reopening
2. Run the tests against PostgreSQL
3. Real message delivery with a duplicate check on the receiving side
4. Document scanning and cloud storage
5. Audit reporting from ClaimEvent
