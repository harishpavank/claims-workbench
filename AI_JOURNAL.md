# AI Working Journal — Claims Workbench

**Author:** Harish Pavan Kumar Tummalagunta

**AI tools used:** Claude (design and technical discussions), Claude Code (implementation and terminal assistance), and another AI assistant (early discussion and journal wording).

I built this project with assistance from Claude and Claude Code. I set the direction, made the final decisions and tested the results. This journal records what I asked for, what changed, and what I checked.

## Time log

- **Total time:** about 4.5 hours, including design, setup, building and testing

## Key decisions I made

- **Settled claims can be reopened.** I overrode the AI draft, which made them final, because hidden damage can appear during a repair.
- **Rejected claims need new evidence to be reopened.** A reason alone is not enough for an appeal.
- **H2 for this submission.** I weighed it against PostgreSQL and chose easy local setup, accepting the differences.
- **React for the frontend.** It suits an interactive dashboard, and I could deliver it within the time limit.
- **One backend service.** Separate services would add complexity without a clear benefit at this size.

## Entry 1: Initial assessment review (2026-12-16)

- **What I did:** Read the take-home brief and identified the main features needed for the Claims Workbench.
- **AI input:** Claude helped discuss the initial scope and possible technology choices, including Spring Boot, React and H2.
- **My decision:** I plan to use one backend application with separate modules rather than microservices. The assessment is time-boxed, and separate services would add deployment and communication complexity without a clear benefit for this small application. I chose React for the frontend.
- **Checked later:** The app builds and runs on my machine with Spring Boot 4.1.3, Java 27 and Node 24.

## Entry 2: Data model and API design (2026-12-16)

- **What I considered:** The main entities needed for the workflow: Policy, Claimant, Claim, ClaimEvent, Document and RepairerMessage.
- **AI input:** AI-assisted design discussion helped shape the data model, status rules, API endpoints and failure-handling approach.
- **Decision on exposure:** I will use `estimatedTotalCost` and `paidAmount` as separate fields. Outstanding exposure is calculated as `estimatedTotalCost - paidAmount`, with a lower bound of zero. I prefer this over a field named `reserve`, because reserve can mean an amount that is already net of payments.
- **Example:** If the estimated repair cost is ₹1,00,000 and ₹40,000 has been paid, the outstanding exposure is ₹60,000.
- **Checked later:** Money fields use `BigDecimal`, and the summary shows each currency separately.

## Entry 3: Claim reopening rules (2026-12-16)

- **My decision:** A rejected claim can return to review through an appeal, with a reason and supporting evidence. A settled claim is normally closed, but I do not want to make it permanently impossible to reopen.
- **Why:** Additional damage may be found during a repair after the original estimate has been settled. The insurer may then need to assess and pay the additional amount.
- **Controls:** Reopening a settled claim should require authorisation, a reason, a revised estimate and an audit event. The amount already paid must remain recorded.
- **AI input:** I used AI discussion to challenge and refine the rules and identify additional cases to consider.
- **Checked later:** I called the backend directly with curl. It refused an illegal status change and a reopening with an estimate below the amount already paid.

## Entry 4: Database choice — H2 vs. PostgreSQL (2026-12-16)

- **What I considered:** H2 is quick to set up and makes local execution easier. PostgreSQL is closer to a typical production database environment.
- **AI input:** Discussions with Claude and another AI assistant covered the trade-offs between local simplicity and production realism.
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
- **Decision:** I blocked estimate changes on closed claims, because they would bypass the reopening rule. Claude Code had flagged the gap, and I agreed with Claude's recommendation.
- **Weak point found:** While reading the code, I worked through the sorting and overdue logic with Claude, which pointed out that the overdue rule exists in both Claim and a summary query. I had a test added that compares them.
- **How I checked it:** 96 tests pass. With curl I confirmed the 409 for an old version, the 422 for an illegal move, and reopening a settled claim with its paid amount kept.

## Entry 8: Documents, messages and evidence (2026-12-17)

- **What I asked:** Claude Code to build uploads, background messages with retries, and the evidence rule for reopening.
- **Decision:** I approved adding uploads and messages to the timeline, so the history shows when evidence arrived. Claude recommended this after Claude Code left them out.
- **How I checked it:** On the running app, reopening without evidence was refused, a text file named fake.pdf was refused, a repeated message was stored once, and a failing message stopped after 3 attempts.
- **What I verified:** Claude Code's summary listed the timeline in the wrong order, which Claude noticed. I checked the API output and confirmed that the app was right.

## Entry 9: Caseload screen (2026-12-17)

- **What I asked:** Claude Code to build the caseload screen with summary, filters and table.
- **How I checked it:** Opened it in the browser. All automated tests had passed, but the screen still had misaligned amounts, broken row lines and due dates on closed claims.
- **Decision:** I approved changing the market filter from a text box to a dropdown, because an adjuster should not need to remember codes. This and the layout fixes came from reviewing my screenshots with Claude.
- **What AI got wrong:** Asked to right-align the exposure amounts, Claude Code changed the summary box and not the table. Reviewing the screen with Claude caught it, and I confirmed the fix in the browser.
- **Lesson:** Passing tests do not show that a screen looks right.

## Entry 10: Claim detail screen (2026-12-17)

- **What I asked:** Claude Code to build the detail screen with actions, documents, messages and timeline.
- **How I checked it:** Opened one claim in two tabs. I approved it in one and then tried to reject it in the other. The second was refused and told me the claim had changed. I also tested reopening with and without evidence, and a failing message.
- **What I changed:** The timeline showed raw codes such as IN_REVIEW and the approval question was vague. Claude pointed these out from my screenshots, and I had both reworded for an adjuster.
- **Limit:** There is no login, so both tabs act as the same adjuster.

## Final reflection

- **Where AI saved me time:** Project setup, tests and repetitive screen code.
- **Where AI suggestions needed correction:** Spring Boot version, the exposure definition, the settled-claim rule and the table alignment.
- **A problem found while testing:** All tests passed, but the caseload screen still had misaligned amounts and due dates on closed claims.
- **With more time:** Login with verified approvers, then tests against PostgreSQL.
- **What I would not delegate to AI:** The final say on business rules, money and security. I had AI assistance throughout, but I decided which suggestions to accept, tested the results, and take responsibility for them.
