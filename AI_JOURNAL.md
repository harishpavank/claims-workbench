# AI Working Journal — Claims Workbench

**Author:** Harish Pavan Kumar Tummalagunta

**AI tools used:** Claude (design and technical discussions), Claude Code (implementation and terminal assistance).

I am keeping this journal as I work. It records the decisions I make, the AI suggestions I consider, and what I actually check. I will update it as the implementation progresses.

## Time log

| Date | Work | Time spent |
|---|---|---:|
| 2026-12-16 | Started work: reviewed the design and made decisions | 10 minutes |
| 2026-12-16 | Environment setup and journal (from 5:48 PM) | 20 minutes |
| 2026-12-16 | Backend implementation | Not started |

## Entry 1: Initial assessment review (2026-12-16)

- **What I did:** Read the take-home brief and identified the main features needed for the Claims Workbench.
- **AI input:** Claude helped discuss the initial scope and possible technology choices, including Spring Boot, React and H2.
- **My decision:** I plan to use one backend application with separate modules rather than microservices. The assessment is time-boxed, and separate services would add deployment and communication complexity without a clear benefit for this small application. I chose React for the frontend.
- **What I still need to validate:** The final project structure and technology versions must be checked against the actual implementation and local build.

## Entry 2: Data model and API design (2026-12-16)

- **What I considered:** The main entities needed for the workflow: Policy, Claimant, Claim, ClaimEvent, Document and RepairerMessage.
- **AI input:** AI-assisted design discussion helped shape the data model, status rules, API endpoints and failure-handling approach.
- **Decision on exposure:** I will use `estimatedTotalCost` and `paidAmount` as separate fields. Outstanding exposure is calculated as `estimatedTotalCost - paidAmount`, with a lower bound of zero. I prefer this over a field named `reserve`, because reserve can mean an amount that is already net of payments.
- **Example:** If the estimated repair cost is ₹1,00,000 and ₹40,000 has been paid, the outstanding exposure is ₹60,000.
- **What I need to verify:** The implementation should use `BigDecimal` for money and should calculate totals separately for each currency.

## Entry 3: Claim reopening rules (2026-12-16)

- **My decision:** A rejected claim can return to review through an appeal, with a reason and supporting evidence. A settled claim is normally closed, but I do not want to make it permanently impossible to reopen.
- **Why:** Additional damage may be found during a repair after the original estimate has been settled. The insurer may then need to assess and pay the additional amount.
- **Controls:** Reopening a settled claim should require authorisation, a reason, a revised estimate and an audit event. The amount already paid must remain recorded.
- **AI input:** I used AI discussion to challenge and refine the rules and identify additional cases to consider.
- **What I need to verify:** The backend must enforce these rules. The frontend should not be the only place where invalid status changes are prevented.

## Entry 4: Database choice — H2 vs. PostgreSQL (2026-12-16)

- **What I considered:** H2 is quick to set up and makes local execution easier. PostgreSQL is closer to a typical production database environment.
- **AI input:** Claude and ChatGPT discussions covered the trade-offs between local simplicity and production realism.
- **My decision:** I am keeping H2 for this assessment because the application must be easy to run locally and the assessment has a strict time limit. I will use JPA so the persistence layer is not tightly coupled to H2.
- **Trade-off:** H2 and PostgreSQL are not identical. Database-specific behaviour may differ, so running the tests against PostgreSQL would be a useful follow-up before production use.
- **Commit:** N/A — design decision before implementation.

## Entry 5: Where AI was wrong or I overrode it (2026-12-16)

- **I overrode Claude on settled claims:** Its draft made SETTLED final. I changed this to controlled reopening (see Entry 3). Claude then added rules to keep the paid amount, require a new estimate and reset the due date.
- **Claude was wrong on exposure:** Its first plan used "reserve minus amount paid", which could deduct payments twice. Claude corrected this itself, and I agreed after checking the example in Entry 2.
- **Claude was wrong on the Spring Boot version:** Its first build prompt used Spring Boot 3. After I shared my Java version (27), Claude found that Spring Boot 3.5 supports Java only up to 25. I am using Spring Boot 4.1.3.

## Entry 6: Backend base (2026-12-16)

- **What I asked:** Claude Code to build the project, entities, seed data and three read endpoints from DESIGN.md.
- **How I checked it:** Ran the app and called the endpoints with curl. Confirmed 20 claims, 5 overdue shown first, four separate currencies and a 404 for an unknown claim.
- **What was weak:** The first claims I looked at had no payments, so they did not prove the exposure calculation. Claude pointed this out. I checked claims with payments: CLM-100013 has estimate 8,900, paid 2,500 and exposure 6,400. CLM-100020 is settled with 800 of its estimate unpaid, and its exposure is correctly 0.
- **Known limit:** Seed dates are set on the first run, so overdue counts drift over time.
## Entry 7: Status rules and conflicts (2026-12-17)

- **What I asked:** Claude Code to build status changes, estimate changes and the timeline from DESIGN.md.
- **Gap found:** DESIGN.md did not say whether a closed claim's estimate could change. Claude Code flagged it. I decided to block it, because it would bypass the reopening rule.
- **Weak point found:** While reading the code, I worked through the sorting and overdue logic with Claude, which pointed out that the overdue rule exists in both Claim and a summary query. I had a test added that compares them.
- **How I checked it:** 96 tests pass. With curl I confirmed the 409 for an old version, the 422 for an illegal move, and reopening a settled claim with its paid amount kept.
## Entry 8: Documents, messages and evidence (2026-12-17)

- **What I asked:** Claude Code to build uploads, background messages with retries, and the evidence rule for reopening.
- **What I decided:** Claude Code left uploads and messages out of the timeline because DESIGN.md did not mention them. I had them added, so the history shows when evidence arrived.
- **How I checked it:** On the running app, reopening without evidence was refused, a text file named fake.pdf was refused, a repeated message was stored once, and a failing message stopped after 3 attempts.
- **What was unclear:** Claude Code's summary said "newest first" but listed the oldest event first. I checked the API output directly. The app was right and the summary was wrong.

## Entry 9: Caseload screen (2026-12-17)

- **What I asked:** Claude Code to build the caseload screen with summary, filters and table.
- **How I checked it:** Opened it in the browser. All automated tests had passed, but the screen still had misaligned amounts, broken row lines and due dates on closed claims.
- **What I changed:** The market filter was a text box for codes. I had it made a dropdown, because an adjuster should not need to remember codes and a typo would show an empty table.
- **What AI got wrong:** Asked to right-align the exposure amounts, it changed the summary box and not the table. The prompt was unclear, so I named the exact place and checked the screen again.
- **Lesson:** Passing tests do not show that a screen looks right.
## Entry 10: Claim detail screen (2026-12-17)

- **What I asked:** Claude Code to build the detail screen with actions, documents, messages and timeline.
- **How I checked it:** Opened one claim in two tabs. I approved it in one and then tried to reject it in the other. The second was refused and told me the claim had changed. I also tested reopening with and without evidence, and a failing message.
- **What I changed:** The timeline showed raw codes such as IN_REVIEW and the approval question was vague. Claude pointed these out from my screenshots, and I had both reworded for an adjuster.
- **Limit:** There is no login, so both tabs act as the same adjuster.

## Entry template

### Entry N: [topic] ([date and time])

- **What I was trying to do:**
- **AI suggestion or output:**
- **What I decided:**
- **What I changed or disagreed with, and why:**
- **How I checked it:** Record only tests, commands and behaviour that I actually ran or observed.
- **Commit:** [hash, or N/A if not committed]

## Final reflection — complete after implementation

- **Where AI saved me time:**
- **Where AI suggestions needed correction:**
- **A problem I found while testing:**
- **What I would do differently with more time:**
- **What I would not delegate to AI next time:**
