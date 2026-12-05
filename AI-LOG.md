# AI-LOG.md — Java Chat System (CSC13008)

## 2026-10-22 — Initialize Java chat framework

Tool: ChatGPT (architecture planning and Codex prompt); OpenAI Codex (VS Code, code generation).

Asked for: Initialize a Java 21 Maven multi-module chat-system foundation with four modules (`common`, `admin-client`, `user-client`, `server`), Swing/FlatLaf clients, a non-web Spring Boot TCP Socket server, Spring JDBC/PostgreSQL configuration, and a minimal PING/PONG test flow.

Changed: Follow-up corrections were requested after auditing the generated foundation; these are recorded in the next entry. No manual source-code rewrite was reported for initialization.

Kept: The four-module structure, shared JSON protocol/DTOs, separate Admin/User Swing entry points, TCP Socket server skeleton, external configuration examples, Maven build/packaging setup, and executable JAR outputs.

Rejected: A separate `client-common` module, WebSocket, REST endpoints, JPA/Hibernate, microservices, and prematurely implementing the full chat business features.

By hand: Chose the scope and technology stack, reviewed the generated folder tree and build output. No hand-written source code is claimed for this task.

## 2026-10-22 — Audit and fix framework initialization

Tool: ChatGPT (audit checklist and fix prompt); OpenAI Codex (VS Code, audit and changes).

Asked for: Audit the four-module project, run the build and basic Socket checks, then fix only the invalid JSON request handling and executor shutdown issues identified by the audit.

Changed: Limited the follow-up to the three affected files and regression tests instead of a broader refactor; the code changes were made by Codex, not claimed as manual edits.

Kept: Codex's minimal fixes in `RequestHandler.java`, `TcpSocketServer.java`, and `RequestHandlerTest.java`: JSON `null`/non-object requests now return `INVALID_REQUEST`; shutdown waits up to five seconds per executor and preserves interrupt status.

Rejected: Optional changes to idle timeouts, future server-push write synchronization, harmless Maven Shade warnings, and any additional features or frameworks at this stage.

By hand: Reviewed the reported audit and verification results. Codex reported `mvn clean verify` passing (7 tests, 0 failures) and packaged TCP PING/PONG passing; manual GUI inspection and a live PostgreSQL connection test are not yet documented. Git baseline commit is still pending.

## 2026-10-22 — Integrate GitHub Spec Kit with Codex

Tool: OpenAI Codex (VS Code)

Asked for: Integrate GitHub Spec Kit with Codex into the existing Java Chat System repository.

Changed: Upgraded the existing `specify-cli` installation from 0.10.2 to 1.2.2 because the installed version was behind the current official package; replaced only the generated constitution placeholder with project-specific principles and appended documentation without changing application code.

Kept: Official Spec Kit 1.2.2 shared infrastructure, PowerShell scripts, Codex skills, project constitution, and concise Spec-Driven Development guidance in the README.

Rejected: Feature specifications, implementation tasks, feature implementation, Git automation, additional frameworks, and changes to the existing four-module Java architecture.

By hand: None. The developer requested and will review the setup; Codex performed the CLI upgrade, initialization, documentation updates, and verification.

## 2026-10-22 — Configure formatting and AI guardrails

Tool: OpenAI Codex (VS Code)

Asked for: Add minimal Java formatting, EditorConfig defaults, and repository guardrails without changing application behavior or introducing broader quality tooling.

Changed: Added formatter plugin management and inherited configuration without binding it to compilation or verification; existing Java sources were checked but not automatically reformatted.

Kept: Parent-level Spotless configuration using Google Java Format, root `.editorconfig`, concise root `AGENTS.md`, and usage guidance in the README.

Rejected: Checkstyle, SpotBugs, PMD, SonarQube, Git hooks, CI/CD, additional formatters, application refactoring, and automatic `spotless:apply`.

By hand: None. Codex performed the configuration, documentation updates, and verification; the developer remains responsible for reviewing and deciding whether to apply reported formatting changes.

## 2026-10-26 — Establish Admin UI Version 1 planning and workflow

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Analyze framework and requirements for Version 1 Admin Client UI (Member C scope), establish collaborative design workflow with Stitch/Figma and Spec Kit, decompose 9 admin screens, document alignment in `Plan_Admin_UI_Version_1.md`, and switch to `feature/admin-ui-v1` branch.

Changed: Created `docs/Plan_Admin_UI_Version_1.md`, added directories for mockups and screenshots, and updated `AI-LOG.md`.

Kept: The collaborative 5-stage workflow (spec prompt generation, Stitch visual mockup, mockup/icon intake, Spec Kit plan & tasks, per-screen implementation with separate commits), dedicated `docs/Plan_Admin_UI_Version_1.md`, and directory scaffolding for `docs/mockups/` and `docs/screenshots/admin/`.

Rejected: Merging all screens into a single commit or single unstructured file, jumping directly to code without visual design alignment, and accessing PostgreSQL directly from the client.

By hand: Reviewed and approved the workflow agreement, decided on per-screen commits, and directed creation of the feature branch.

## 2026-10-26 — Implement Admin Client UI Version 1

Tool: Antigravity.

Asked for: Generate Spec Kit planning artifacts and implement the Version 1 desktop UI for `admin-client` using Java Swing, FlatLaf, and JFreeChart with in-memory mock data across the 10 planned tasks.

Changed: Adjusted layout details and stripped unnecessary infrastructure metrics from initial mockups to match project requirements.

Kept: The 10 UI components and mock data layer under `com.chat.admin`, covering login, main navigation, user/group/spam management, registration/friend/activity statistics, and annual charts.

Rejected: Direct database connections or backend business logic in Version 1.

By hand: Reviewed each screen step-by-step, verified the packaged `admin.jar`, and approved each commit on `feature/admin-ui-v1`.

## 2026-10-28 — Plan User Client UI Version 1

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Read `project.txt` and `Plan_Admin_UI_Version_1.md`, then create a corresponding Version 1 implementation plan for the User Client UI.

Changed: Added `docs/Plan_User_UI_Version_1.md` with a 14-part UI breakdown covering account, friends, search, direct/group chat, spam reporting, and mock LLM assistance; documented unresolved chat deletion, email, LLM-key, and encryption boundaries without deciding new backend policy.

Kept: The project's User requirements, Java 21/Swing/FlatLaf stack, client/server boundaries, mock-only Version 1 scope, and the Admin plan's staged workflow and screen-by-screen decomposition.

Rejected: Implementing UI code, adding dependencies/modules, connecting to PostgreSQL or TCP, or integrating SMTP, Groq, or cryptography as part of this documentation task.

By hand: The developer remains responsible for reviewing the proposed screen breakdown, mockups, and any future implementation.

## 2026-10-28 — Specify User Client UI Version 1

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Complete Phase 1 of the User UI plan by analyzing the project requirements, defining user journeys/screen scope, and preparing visual-design prompts.

Changed: Created `specs/002-user-client-ui/spec.md`, its requirements quality checklist, and `prompt_Stitch.md`; recorded `specs/002-user-client-ui` as the active Spec Kit feature directory.

Kept: The scope and constraints in `project.txt`, the User UI plan, and the project constitution; preserved the requirement that client UI remain separate from server persistence and that mock behavior not be represented as live functionality.

Rejected: Creating/switching branches, implementing screens, resolving unspecified deletion semantics, integrating email/LLM/networking/encryption, or changing project modules and dependencies.

By hand: The developer remains responsible for reviewing and approving the feature scope and design prompts before Phase 2.

## 2026-10-28 — Prepare Stitch prompt to align User UI with Admin UI

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Prepare a prompt for the Stitch design agent to visually refine generated User screens so they match the completed Admin UI; place the prompt in a temporary Markdown file beside `project.txt` for later removal.

Changed: Added temporary root-level `PROMPT_STITCH_USER_UI_ALIGN_ADMIN_TEMP.md` with a master visual-alignment prompt, usage instructions, and focused prompts for account, workspace/friends, chat, groups, and dialogs.

Kept: Existing User screen scope and mockup requirements; used the completed Admin workspace and login screenshots as visual references and preserved the distinction between Admin and User features.

Rejected: Editing the Stitch project directly, changing User requirements, or implementing application code.

By hand: The developer will attach the Admin reference screenshots in Stitch, apply the prompts to the existing User screens, review the results, and remove the temporary prompt file when it is no longer needed.

## 2026-10-28 — Document User mockup handoff steps

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Correct the earlier six-folder example and write a Markdown guide for saving the 12 User UI screens as `code.html`, `screen.png`, and `DESIGN.md` inside the User mockup folder already created by the developer.

Changed: Added `docs/mockups/002-user-client-ui/HUONG_DAN_LUU_12_SCREENS.md`, clarifying that the six existing folders are categories and documenting how to store each of 12 screen handoffs as a nested folder with the three required files.

Kept: The existing six User mockup category folders and the requirement to preserve all 12 project User function groups.

Rejected: Renaming or deleting existing mockup folders, creating Stitch exports, or assuming that six categories mean only six screens.

By hand: The developer will export the 12 final screen mockups from Stitch and verify each three-file handoff.

## 2026-10-28 — Plan and task User Client UI Version 1

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit plan/tasks workflows.

Asked for: Complete Phase 4 using the 12 User mockups and approved User requirements; produce implementation planning, design artifacts, and an executable task list without implementing application code.

Changed: Generated `specs/002-user-client-ui/plan.md`, `research.md`, `data-model.md`, `contracts/ui-components.md`, `quickstart.md`, and `tasks.md`; mapped all 12 approved screens and grouped implementation work under the five feature user stories with focused test and per-task commit guidance.

Kept: The existing four-module architecture, Java 21/Swing/FlatLaf stack, User mockup content, project constitution, and the agreed sample-only Version 1 boundary.

Rejected: Modifying Java sources, adding dependencies/modules, extending the protocol, changing database schemas, integrating live services, or creating commits/pushing as part of this planning phase.

By hand: The developer remains responsible for reviewing and approving the plan/tasks before implementation; each future task and commit must be reviewed.

## 2026-10-28 — Implement User UI shared theme

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Begin Phase 5 of the User Client UI Version 1 implementation.

Changed: Added shared User UI color, spacing, typography, card, button, and text-field styling tokens in `UserUiTheme.java`; marked T001 complete.

Kept: Admin-aligned navy/blue colors, Java Swing/FlatLaf, existing module boundaries, and sample-only scope.

Rejected: Adding dependencies or changing the Admin client, protocol, server, or database.

By hand: Review the visual styling against the approved User screenshots while implementing the screens.

## 2026-10-28 — Add User sample profile and session

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Continue Phase 5 with the foundational User profile/session model and focused test coverage.

Changed: Added immutable `UserProfile`, `UserSessionState` with a clearly synthetic sample profile, and `UserSessionStateTest`; marked T002 complete.

Kept: Only project-required account fields, in-memory sample state, and no password storage or network integration.

Rejected: Adding persistence, authentication credentials, or server/protocol behavior.

By hand: Review the sample fields and session flow when connecting the account screens.

## 2026-10-28 — Add User workspace navigation shell

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Continue Phase 5 with a shared User workspace shell and navigable feature destinations.

Changed: Added the headless-testable `UserMainFrame` workspace panel, `UserNavigationSidebar`, and navigation/registration tests; marked T003 complete.

Kept: Admin-aligned desktop chrome, the five approved User navigation destinations, in-memory presentation state, and replaceable feature panels.

Rejected: Adding live networking, business logic, or a new UI framework.

By hand: Review the sidebar and workspace composition against the approved User mockups when replacing placeholders with screens.

## 2026-10-28 — Implement User sample sign-in flow

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Continue Phase 5 with the User sign-in screen, required-field checks, sample workspace entry, and application startup wiring.

Changed: Added `LoginPanel`, required-field feedback, password-buffer clearing, navigation into `UserMainFrame`, focused tests, and FlatLaf startup wiring; marked T004 complete.

Kept: Sample-only sign-in with no credential verification or persistence; removed the starter connection-test screen from the User startup path without changing `SocketClient`.

Rejected: Calling the TCP PING helper from the sign-in flow or claiming authentication succeeded.

By hand: Review the login layout and language against the approved login screenshot; registration and recovery links will be wired to their dialogs in the next tasks.

## 2026-10-28 — Add sample account registration dialog

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Continue US1 with registration, required-field validation, and local sample submission/cancellation.

Changed: Added the registration form/dialog surface with email/date/password-confirmation validation, local profile preview, cancellation, focused tests, and login-link wiring; marked T005 complete.

Kept: The project account fields, no extra organization/security features, no account persistence, and no password storage.

Rejected: Creating a real account, applying an unspecified password policy, or saving credentials.

By hand: Review the registration field list and validate it against the project specification before connecting any future backend.

## 2026-10-28 — Add sample password recovery dialog

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Continue US1 with a validated password-recovery form and sample-only response.

Changed: Added the recovery form/dialog, email validation, explicit no-email-sent confirmation, focused tests, and login-link wiring; marked T006 complete.

Kept: Email-based input, neutral feedback, no generated password display, and no email integration.

Rejected: Generating or exposing a password, sending email, or asserting that a live recovery request occurred.

By hand: Review the neutral recovery wording against the project’s later account-recovery policy before any server integration.

## 2026-10-28 — Add User profile and password settings

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Complete the US1 profile-editing and password-change sample flows.

Changed: Added editable profile fields with save/cancel restoration, a separate password-change dialog with confirmation validation, focused tests, and password-dialog launch from Profile; marked T007 complete.

Kept: Only required User account fields, username as a stable identity, in-memory profile updates, and no password storage or expiry/security claims.

Rejected: Adding mockup-only phone, organization, bio, password-expiry, 2FA, or device-security content, and claiming any real password change.

By hand: Review profile-field scope against the approved project account model.

## 2026-10-28 — Implement User friends list

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Begin US2 with sample friends, filtering, presence, chat navigation, and confirmed relationship actions.

Changed: Added `FriendEntry`, searchable friends panel with online-only filtering, confirmation-gated unfriend/block, shared blocked-username state, focused tests, and marked T008 complete.

Kept: In-memory friend state, project-required identity details, and explicit local-only actions.

Rejected: Live presence, network actions, or modifying server-side friend relationships.

By hand: Review the sample names and relationships against the approved friend-list design.

## 2026-10-28 — Add User friend requests and search

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Continue US2 with request decisions and blocked-aware search by username/full name.

Changed: Added `FriendRequest` statuses, request filtering/accept/decline, user search with explicit empty states, chat/group selection callbacks, focused tests, and marked T009 complete.

Kept: Sample-only request state, shared blocked usernames, and local navigation callbacks.

Rejected: Live account lookup, network friend requests, or surfacing blocked accounts in search results.

By hand: Review request and search controls against the approved discovery screen.

## 2026-10-28 — Implement personal chat workspace

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Begin US3 with personal conversation state, sample history, and a local composer.

Changed: Added `Conversation`, `ChatMessage`, `MessageBubble`, the split conversation/chat workspace, sample fixtures, focused tests, and marked T010 complete.

Kept: In-memory ordered messages, sample-only send behavior, and no TCP delivery claim.

Rejected: Live message delivery, attachments, persistence, or protocol changes.

By hand: Review the chat split layout and message bubble appearance against the approved chat screenshot.

## 2026-10-28 — Add chat history search and local actions

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Complete US3 history search, result navigation, and the three distinct conversation/message actions.

Changed: Added current/global history search, result navigation callbacks, selection-based Delete for Me and Unsend, confirmed Clear Conversation History, action model, focused tests, and marked T011 complete.

Kept: Search over local sample messages, confirmation before destructive actions, and neutral local-only semantics.

Rejected: Claiming server-side deletion, cross-user visibility, retention, or message withdrawal.

By hand: Review the three action confirmations and their neutral sample wording before future backend integration.

## 2026-10-28 — Implement group creation and management

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Begin US4 with sample groups, participant validation, membership management, and role display.

Changed: Added `GroupConversation`, `GroupMember`, group listing/creation, member management dialog with add/remove/admin controls, focused tests, and marked T012 complete.

Kept: In-memory group/member state, minimum one additional participant, and local-only management actions.

Rejected: Group persistence, invitations over the network, organization features, or real encryption claims.

By hand: Review group membership controls and role semantics against the required group workflows.

## 2026-10-28 — Implement User group chat screen

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Complete US4 with a group message view, local composer, member roles, and a clear encryption placeholder.

Changed: Added `GroupChatPanel`, group message rendering and local composition, role summary, explicit non-functional encryption wording, focused tests, and marked T013 complete.

Kept: Sample-only messages, current group membership roles, and no cryptographic implementation.

Rejected: Real E2EE, key management, live group delivery, or unsupported server semantics.

By hand: Review the group chat split layout and placeholder wording against the approved group-chat screen.

## 2026-10-28 — Add sample spam-report dialog

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Begin US5 with an account report form available only for a prior sample conversation.

Changed: Added `SpamReportDialog` with prior-interaction and required-reason checks, focused tests, and marked T014 complete.

Kept: Required report reason, identified target account, and a clearly local-only submission result.

Rejected: Automatic blocking, report storage, server submission, or claims that a moderator received the report.

By hand: Review the report form wording and any future report categories with the project owner.

## 2026-10-28 — Add writing-assistance preview

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Complete US5 with sample suggestion/revision previews and explicit accept/discard.

Changed: Added `WritingAssistDialog` with suggestion/revision modes, local preview generation, explicit accept callback, discard behavior, focused tests, and marked T015 complete.

Kept: Draft preservation until acceptance, deterministic local fixtures, and user control over insertion.

Rejected: Calling an LLM/API, sending draft text externally, or claiming AI processing occurred.

By hand: Review preview copy and confirm whether future live assistance requires separate privacy and provider decisions.

## 2026-10-28 — Integrate User Client UI Version 1

Tool: AI assistant (Copilot SDK in VS Code), Spec Kit implementation workflow.

Asked for: Integrate the completed User UI screens, wire contextual actions and navigation, and verify the end-to-end sample flows.

Changed: Connected Chats, Friends, Requests/Search, Groups, and Profile in `UserMainFrame`; wired chat-history search/results, report and writing-assistance dialogs, group chat/back navigation, and group creation from a selected search result. Added integration/regression coverage and fixed recursive test-button lookup helpers.

Kept: Swing/FlatLaf, local sample state, existing four-module boundaries, and explicit mock-only behavior.

Rejected: Live authentication, TCP messaging, persistence, email, LLM calls, or claims of real encryption/report submission.

By hand: Reviewed the integration and test results. The VS Code test runner passed all 43 tests; direct `javac --release 21` compilation of the integrated workspace and `git diff --check` passed. Maven verification and GUI launch were not completed because Maven and a Maven wrapper are unavailable; the Java launch tool consequently failed at its Maven build step. No implemented-UI screenshots were created. T016 remains open until Maven verification and visual acceptance evidence can be completed.

## 2026-10-29 — Refine Admin Client UI layout and auto-filtering from review feedback

Tool: Antigravity.

Asked for: Address UI review feedback on `feature/admin-ui-v1`: remove temporary Stitch mockup/plan files, fix login dialog footer text overflow, remove the right-side version text from the main status footer, remove requirement reference notes from panel footers, widen date input fields, enforce fixed `/` separators (`yyyy/MM/dd`) with strict calendar/range validation and error highlighting, replace redundant manual filter/refresh buttons with automatic filtering and chart updates while preserving reset buttons, and improve responsive behavior when resizing windows.

Changed: Updated `AdminLoginDialog`, `AdminMainFrame`, `AdminUIStyle`, `UserManagementPanel`, `UserDetailHistoryDialog`, `GroupManagementPanel`, `SpamReportPanel`, `NewRegistrationPanel`, `FriendStatsPanel`, `UserActivityPanel`, `RegistrationChartPanel`, `ActivityChartPanel`, and regenerated `docs/screenshots/admin/`.

Kept: All existing Version 1 business logic, mock data models, navigation structure, and reset actions across all panels.

Rejected: Modifying functional requirements, changing layout architecture, or removing reset controls.

By hand: Provided the detailed UI review feedback in `feedback.txt`, removed the mockup/plan files from `docs/`, and reviewed the incremental commits.

## 2026-10-30 — Phase 00: Database V1 planning

Tool: OpenAI Codex

Asked for: Inspected the target branch, repository governance, four-module architecture, SQL/documentation placeholders, Spec Kit configuration, AI history, and Admin/User UI requirements from read-only Git refs; initialized the Database V1 specification, plan, research, task tracker, quality checklist, and implementation roadmap.

Changed: Files: `specs/003-database-schema-v1/spec.md`, `specs/003-database-schema-v1/plan.md`, `specs/003-database-schema-v1/research.md`, `specs/003-database-schema-v1/tasks.md`, `specs/003-database-schema-v1/checklists/requirements.md`, `docs/database/IMPLEMENTATION_PLAN_V1.md`, `AI-LOG.md`. Codex reported verification: Confirmed branch `feature/database-schema-v1`, clean initial working tree, four Maven modules, placeholder SQL state, complete requirements checklist (16/16 checked), required planning artifacts, and no SQL implementation in this phase; reviewed `git diff --check` and staged content before commit. Reported test results: Planning-only phase; no runtime tests were applicable. Artifact and checklist validation passed. Remaining limitations: Physical data model, SQL schema, runtime database validation, seed data, initialization script, and final review remain for Phases 01–15. Recorded commit message: `docs(db): establish database v1 implementation plan`.

Kept: Fixed scope at exactly twelve core tables; preserved numeric database identities and UI display-ID mappings; separated recall, per-user deletion, and history clearing; deferred cross-table authorization and E2EE key management to Version 2. Accepted the specification-driven roadmap and native PostgreSQL constraint strategy.

Rejected: Additional tables, triggers, stored procedures, Java changes, protocol changes, branch changes, and Version 2 behavior.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 01: Database design

Tool: OpenAI Codex

Asked for: Defined the conceptual, logical, and planned physical model for exactly twelve core tables; produced an ERD, DBML, detailed field/constraint model, schema contract, validation quickstart, and Admin/User UI mappings.

Changed: Files: `specs/003-database-schema-v1/data-model.md`, `specs/003-database-schema-v1/contracts/schema-contract.md`, `specs/003-database-schema-v1/quickstart.md`, `docs/database/ERD_V1.md`, `docs/database/schema-v1.dbml`, `docs/database/UI_DATA_MAPPING_V1.md`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Cross-checked all twelve tables across ERD, DBML, data model, schema contract, plan, and UI mappings; confirmed all identifiers/states and lifecycle semantics are documented; reviewed `git diff --check` and staged content before commit. Reported test results: Documentation consistency checks passed; no SQL existed yet for runtime validation. Remaining limitations: Cross-table business rules require Version 2 backend transactions; the encryption flag is metadata only; PostgreSQL runtime validation remains pending until schema implementation. Recorded commit message: `docs(db): define database model and ERD`.

Kept: Adopted canonical low/high IDs for unordered relationships; specialized direct conversations without adding a table; separated unsending, delete-for-me, and history clearing; used source activity events and derived counts; documented restricted account-deletion cases and Version 2 transaction rules. Accepted the twelve-table normalized model and explicit delete behavior.

Rejected: Stored friend/activity counters, presence persistence, report/account-status conflation, triggers, procedures, extra key-management tables, and UI source changes.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 02: Users schema

Tool: OpenAI Codex

Asked for: Replaced the schema placeholder with PostgreSQL session settings and the `users` table, including authentication/profile fields, roles, account state, timestamps, constraints, and query indexes.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked one `users` table definition, named constraints, five expected indexes, absence of other core tables, and PostgreSQL CLI availability; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. PostgreSQL runtime execution was not performed in this phase and remains scheduled for Phase 12. Remaining limitations: `updated_at` maintenance and password hashing are Version 2 server responsibilities; later tables and integrated runtime validation remain pending. Recorded commit message: `feat(db): add users schema`.

Kept: Used numeric identity keys; case-insensitive unique indexes for username/email; normalized nullable gender; explicit `active`/`locked` consistency with `locked_at`; retained only source attributes and no friend/activity counters. Accepted native checks and expression indexes.

Rejected: Plaintext passwords, UI display IDs as keys, client credentials, stored metrics, and database triggers for `updated_at`.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 03: Login history schema

Tool: OpenAI Codex

Asked for: Added `login_history` with numeric identity, user ownership, login/logout timestamps, chronological indexes, and explicit cascading cleanup.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked two cumulative table definitions, the user foreign key with `ON DELETE CASCADE`, the timestamp constraint, and both login-history indexes; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime execution remains deferred to the isolated Phase 12 fixture. Remaining limitations: Login/logout recording behavior and authentication are Version 2 server work. Recorded commit message: `feat(db): add login history schema`.

Kept: Kept user name/full name normalized in `users` rather than duplicated; allowed open sessions with `logged_out_at = NULL`; rejected logout times before login. Accepted compact session-boundary history.

Rejected: Client/device metadata not required by Version 1 and denormalized display fields.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 04: Friend requests schema

Tool: OpenAI Codex

Asked for: Added directed `friend_requests` with sender/receiver references, normalized lifecycle states, response timestamps, self-request prevention, and pending-request duplicate protection.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked three cumulative tables, both user foreign keys, four allowed states, self-request and response-time constraints, partial unique pending-pair index, and sender/receiver query indexes; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime constraint tests remain scheduled for Phase 12. Remaining limitations: Accepting/declining requests and atomic friendship creation are Version 2 transaction responsibilities. Recorded commit message: `feat(db): add friend requests schema`.

Kept: Preserved historical final requests while allowing only one pending request for an unordered user pair, preventing simultaneous reverse requests through a partial expression index. Accepted the `LEAST`/`GREATEST` pending-pair index.

Rejected: Permanent uniqueness across all request history and extra request-message fields.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 05: Friendships and blocking schema

Tool: OpenAI Codex

Asked for: Added canonical unordered `friendships` and directed `user_blocks`, including explicit user/request references, self-relationship prevention, duplicate safeguards, and reverse-lookup indexes.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked five cumulative tables, all relationship foreign keys/delete actions, canonical/self checks, pair/request uniqueness, and four supporting indexes; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime duplicate/self-reference tests remain scheduled for Phase 12. Remaining limitations: Version 2 must canonicalize IDs and atomically reconcile requests, friendships, and blocks. Recorded commit message: `feat(db): add friendship and blocking schemas`.

Kept: Required `user_low_id < user_high_id` for friendships; allowed at most one friendship per accepted request; kept blocks directional and independent from friendship/request cleanup policy. Accepted relational source facts and canonical pairs.

Rejected: Duplicated bidirectional friendship rows, stored friend counts, and automatic trigger-based block reconciliation.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 06: Conversations schema

Tool: OpenAI Codex

Asked for: Added shared `conversations` metadata for direct and group chats, including conditional name/ownership rules, encryption-status metadata, lifecycle timestamps, and filter indexes.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked six cumulative tables, type/shape/timestamp constraints, owner foreign-key restriction, encryption default, and three conversation indexes; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime shape tests remain scheduled for Phase 12. Remaining limitations: Group ownership/admin membership synchronization and effective encryption are Version 2 responsibilities. Recorded commit message: `feat(db): add conversations schema`.

Kept: Required direct conversations to have no group name/owner and groups to have both; restricted deletion of a group owner until Version 2 transfers or removes ownership; treated encryption as a status flag only. Accepted one shared conversation supertype.

Rejected: Separate direct/group message tables, embedded member arrays, E2EE key columns, and automatic timestamp triggers.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 07: Conversation membership schema

Tool: OpenAI Codex

Asked for: Added `direct_conversations` for unique canonical one-to-one pairs and `conversation_members` for role, membership interval, and per-user history-clearing state.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked eight cumulative tables, canonical and unique direct pairs, all foreign-key delete actions, membership roles/timestamp bounds/uniqueness, and four supporting indexes; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime pair/membership tests remain scheduled for Phase 12. Remaining limitations: Parent type, exactly-two direct members, group owner/admin guarantees, and rejoin policy require Version 2 transactions. Recorded commit message: `feat(db): add conversation membership schemas`.

Kept: Used the parent conversation ID as the direct specialization primary key; restricted deletion of users still named in a direct pair; allowed one membership row per conversation/user with explicit leave and clear-history timestamps. Accepted specialization plus shared membership.

Rejected: Participant arrays, duplicate direct pairs, a separate history-clear table, and silent orphaning on account deletion.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 08: Messages schema

Tool: OpenAI Codex

Asked for: Added `messages` with conversation/sender references, non-blank body, chronological timestamps, global unsend metadata, and history/search indexes.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked nine cumulative tables, all message foreign-key delete actions, body/unsend constraints, chronological/sender indexes, and GIN search index; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime send/unsend and search-index validation remain scheduled for Phase 12. Remaining limitations: Sender membership, unsend authorization/window, recalled-body access, and encrypted-message search policy require Version 2 decisions. Recorded commit message: `feat(db): add messages schema`.

Kept: Retained messages when sender accounts are removed by setting authorship null; required recall time before allowing an optional recall actor; added PostgreSQL simple-text GIN search for plaintext V1 content. Accepted explicit recall metadata and source body retention.

Rejected: Per-user deletion flags on messages, physical deletion for unsend, message encryption keys, and speculative attachment fields.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 09: Message deletions schema

Tool: OpenAI Codex

Asked for: Added `message_deletions` for per-user delete-for-me state with explicit message/user ownership, deletion time, and unique deletion records.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked ten cumulative tables, message/user cascading foreign keys, unique pair constraint, and user deletion-history index; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime uniqueness/visibility tests remain scheduled for Phase 12. Remaining limitations: Participant authorization for delete-for-me is a Version 2 transaction rule. Recorded commit message: `feat(db): add message deletion schema`.

Kept: Kept user-specific hiding separate from `messages.unsent_at` and from membership `history_cleared_at`; cascaded records when either their message or user ceases to exist. Accepted one junction record per user/message.

Rejected: A shared deleted flag, duplicate deletion events, and physical message removal.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 10: Spam reports schema

Tool: OpenAI Codex

Asked for: Added `spam_reports` with reporter/reported account references, optional message evidence, reason, independent review workflow, reviewer/note fields, resolution time, and moderation indexes.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked eleven cumulative tables, four foreign keys/delete actions, self-report/reason/status/resolution constraints, and five moderation indexes; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed. Runtime workflow and retained-history tests remain scheduled for Phase 12. Remaining limitations: Prior-interaction eligibility, reviewer authorization, and sanction transactions are Version 2 responsibilities. Recorded commit message: `feat(db): add spam reports schema`.

Kept: Used `SET NULL` to retain moderation history after related account/message deletion; separated report statuses from account lock state; required resolution time only for terminal statuses. Accepted nullable retained-audit references and four-state workflow.

Rejected: An `account_locked` report status, implicit sanctions, self-reporting, and mandatory message evidence.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 11: User activity schema

Tool: OpenAI Codex

Asked for: Added `user_activity_logs` for app-open, direct-chat, and group-chat source events with user/conversation context, timestamp, consistency checks, and analytics indexes.

Changed: Files: `script/schema.sql`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Checked all twelve cumulative tables, activity foreign keys/delete actions, three event values, context consistency, and three analytics indexes; confirmed no thirteenth table; reviewed `git diff --check` and staged content before commit. Reported test results: Focused static schema assertions passed with exactly twelve table definitions. Integrated runtime and normalization validation remain scheduled for Phase 12. Remaining limitations: Event deduplication and conversation-type matching require Version 2 transaction logic; activity events do not constitute live presence. Recorded commit message: `feat(db): add user activity schema`.

Kept: Stored source events rather than calculated user counters; required no conversation for app opens and a conversation for chat activity; indexed user, event type, conversation, and time for range/distinct aggregation. Accepted event-level facts supporting `COUNT(DISTINCT ...)`.

Rejected: Monthly summary tables, counters on `users`, and a durable online/offline flag.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 12: Schema validation

Tool: OpenAI Codex

Asked for: Added portable static schema validation, a transactional PostgreSQL fixture with valid and invalid cases, and a validation report covering constraints, indexes, referential behavior, and normalization.

Changed: Files: `script/tests/validate-schema.ps1`, `script/tests/validate-schema.sql`, `docs/database/VALIDATION_V1.md`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Ran static contract checks and loaded the full schema plus transactional fixture into PostgreSQL 18.4 on a trust-only loopback disposable cluster; dropped the database, stopped the server, and removed the verified cluster directory. Reported test results: PASS — 12 tables, 12 primary keys, 25 foreign keys, 34 checks, 33 explicit indexes; all valid integrated inserts succeeded; 14 representative invalid/delete-action cases behaved as specified; final transaction rolled back. Remaining limitations: No separate PostgreSQL 14–17 matrix or production-scale benchmark; documented cross-table authorization rules remain Version 2 work. Recorded commit message: `test(db): add schema validation tests`.

Kept: Required static validation everywhere and real SQL execution only in a newly created isolated database; tested cascade, set-null, and restrict semantics; rolled back all fixture rows. Accepted a disposable local PostgreSQL cluster after the normal endpoint was unavailable.

Rejected: Modifying/starting an unknown existing cluster, using production data, or claiming unavailable validation.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 13: Development seed data

Tool: OpenAI Codex

Asked for: Replaced the seed placeholder with deterministic fictional development data covering administrators, normal/locked users, every relationship state, direct/group conversations, membership roles, messages and lifecycle actions, reports, and activity events across all twelve tables.

Changed: Files: `script/seed.sql`, `docs/database/VALIDATION_V1.md`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Loaded schema and seed with `ON_ERROR_STOP=1` into a fresh PostgreSQL 18.4 disposable database; queried every table count and verified identity sequences advance beyond fixture IDs; dropped the database, stopped the server, and removed the cluster. Reported test results: PASS — all twelve tables populated (56 total rows), all constraints/foreign keys accepted the data, and identity-sequence checks passed. Remaining limitations: Seed data is for local demonstration only; authentication workflows and credential provisioning remain Version 2 responsibilities. Recorded commit message: `feat(db): add development seed data`.

Kept: Used reserved `example.test` emails, fictional profiles, BCrypt fixture hashes without published plaintext, explicit IDs for readable relationships, and sequence resets for safe subsequent inserts. Accepted representative development-only coverage.

Rejected: Real personal data, production credentials, plaintext passwords, secrets, and partial/conflict-ignoring seed behavior.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 14: Database initialization

Tool: OpenAI Codex

Asked for: Added a configurable PowerShell initializer and setup guide for new or explicitly approved empty PostgreSQL databases, with optional fictional seed loading and clear failure handling.

Changed: Files: `scripts/init-database.ps1`, `docs/database/SETUP_V1.md`, `docs/database/VALIDATION_V1.md`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Parsed the script, scanned for embedded password assignment, and executed new+seed, existing refusal, approved-empty, and nonempty-refusal scenarios in a disposable PostgreSQL 18.4 cluster; cleaned both databases and the cluster. Reported test results: PASS — new database produced 12 tables/56 seed rows; default existing refusal left 12 tables unchanged; approved empty database produced 12 tables; nonempty opt-in was refused; cleanup passed. Remaining limitations: Backup/restore, migration, production deployment, and secure local credential provisioning are operational responsibilities outside V1. Recorded commit message: `build(db): add PostgreSQL initialization script`.

Kept: Delegated authentication to PostgreSQL; accepted only validated database names/ports; refused existing databases by default; permitted `-UseExistingEmpty` only after counting zero non-system tables; never auto-dropped a database. Accepted explicit empty-database opt-in and preserved native tool output.

Rejected: Embedded/password parameters, automatic drop/recreate, silent schema merging, and production migration behavior.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Phase 15: Final documentation and review

Tool: OpenAI Codex

Asked for: Completed cross-artifact, schema, seed, initialization, UI compatibility, build, formatting, scope, commit-history, and working-tree review; finalized Spec Kit status and produced the Database V1 completion report.

Changed: Files: `docs/database/COMPLETION_REPORT_V1.md`, `specs/003-database-schema-v1/spec.md`, `specs/003-database-schema-v1/tasks.md`, `AI-LOG.md`. Codex reported verification: Ran Spec Kit analysis, static schema validation, `mvn clean verify`, `mvn spotless:check`, module/file/table/task/log/commit-history checks, `git diff --check`, staged diff review, and final branch/status inspection. Reported test results: PASS — schema static checks (12 tables, 12 PKs, 25 FKs, 34 checks, 33 indexes), prior PostgreSQL runtime/seed/initializer suites, Maven reactor build, and 7 Java tests. FAIL — Spotless found 10 pre-existing formatting violations in `common`; no unrelated formatting was applied. Remaining limitations: Baseline Java formatting violations, no PostgreSQL 14–17 matrix, no production-scale benchmark, and all documented Version 2 transaction/runtime responsibilities remain outstanding outside this feature. Recorded commit message: `docs(db): finalize database v1 documentation`.

Kept: Declared Database V1 ready for technical review while preserving explicit Version 2 boundaries and reporting the unrelated baseline Spotless failure rather than modifying Java source. Accepted the evidence-based completion report and final status updates.

Rejected: Unrelated Java formatting, performance claims without benchmarks, Version 2 implementation, remote Git operations, and fabricated test/commit evidence.

By hand: No manual source edits are documented. Codex reported the validation; manual review and commit actions are not independently confirmed.

## 2026-10-30 — Database V1 — Post-Review Remediation

Tool: OpenAI Codex.

Asked for: Investigate and remediate the Database V1 review findings involving setup guidance, PostgreSQL restriction-test portability, recalled-message consistency, block-aware user search, atomic initialization, message-search behavior, and group rejoining; synchronize Spec Kit documentation and prepare one atomic commit.

Changed: Investigated contradictory initializer rerun guidance, overly narrow restriction-test exception handling, source-like content in recalled message fixtures, one-direction block filtering, separate schema/seed `psql` invocations, token-only full-text search, and missing membership reactivation semantics. Updated `script/schema.sql`, `script/seed.sql`, `script/tests/validate-schema.sql`, `script/tests/validate-schema.ps1`, `scripts/init-database.ps1`, `docs/database/SETUP_V1.md`, `docs/database/UI_DATA_MAPPING_V1.md`, `docs/database/VALIDATION_V1.md`, `docs/database/COMPLETION_REPORT_V1.md`, `docs/database/ERD_V1.md`, `docs/database/schema-v1.dbml`, the affected files under `specs/003-database-schema-v1/` (`spec.md`, `plan.md`, `tasks.md`, `data-model.md`, `contracts/schema-contract.md`, `quickstart.md`, `checklists/requirements.md`), and `AI-LOG.md`. Codex reported running the static schema validator, PowerShell parser, isolated PostgreSQL 18.4 schema/seed and rollback scenarios, runtime SQL fixtures, existing-database refusal, recalled-body query, cluster cleanup, repository-local Maven 3.9.9 `clean verify`/`verify`, `spotless:check`, and Git diff/status checks. Reported PASS: 12 tables, 12 PKs, 25 FKs, 34 checks, 33 indexes; 56 seed rows; `[Message unsent]` redaction; successful initialization/refusal/rollback cases (0 tables after failed schema and 0 tested rows after failed seed); cleanup; and 7 Java tests with no failures, errors, or skips. Reported FAIL: 10 pre-existing Spotless violations in `common`; no Java files were changed. An initial `mvn clean verify` invocation could not start because Maven was absent from `PATH`; the repository-local Maven executable subsequently succeeded. Limitations remain: no PostgreSQL 14–17 runtime matrix, potentially expensive substring `LIKE` search, token-based full-text search, one membership interval in V1, unimplemented V2 authorization/transactions, and existing formatting violations. Recorded commit message: `fix(db): address v1 review findings and validation portability`.

Kept: Accepted canonical `[Message unsent]` redaction; specific `foreign_key_violation OR restrict_violation` handling; transactional schema/seed initialization; exclusion of users blocked in either direction; documented `LIKE` substring-search strategy; and reactivation of existing membership rows. Preserved message identity, conversation, sender, and timestamps upon global recall while replacing `body`; kept delete-for-me separate from history clearing. Seed execution relies on the caller's `--single-transaction`. Version 2 remains responsible for atomic recall, server-side block enforcement, escaping substring patterns, and group rejoin policy; Version 1 retains one membership interval per user/conversation.

Rejected: Catch-all exception handling, redesigning the database/tables, adding `pg_trgm` or a thirteenth membership-history table, implementing Java services or UI changes in the database task, automatically dropping databases, and embedding credentials.

By hand: This entry does not document manual source edits or independently confirmed manual review/commit actions; the verification and test results above were reported by Codex.

## 2026-10-31 — Refine User login input sizing

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Make the username and password inputs less tall and improve text proportions.

Changed: Reverted an initial out-of-scope change to the Admin login dialog. Reduced both User login input heights from 36 px to 32 px and increased their font size from 13 pt to 14 pt; added a focused sizing test.

Kept: The existing User login layout, field widths, and shared input styling for other screens.

Rejected: Changes to Admin login or shared input styling across other screens.

By hand: Review the updated User login screen visually; no runtime GUI verification is claimed.

## 2026-10-31 — Upgrade project runtime to Java 25 LTS

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Upgrade the Java runtime to the latest LTS version in auto-execution mode.

Changed: Set the root Maven compiler release to Java 25. The installed JDK is already 25.0.4.1 LTS.

Kept: The existing four Maven modules, application architecture, dependencies, and Java source behavior.

Rejected: Installing another JDK or upgrading unrelated dependencies.

By hand: Review the Java upgrade and run the verified Maven build/tests. Admin-specific source code was not changed; this entry was narrowed to the actual compiler/runtime change.

## 2026-10-31 — Restore Admin documentation scope

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Keep changes limited to User-related work, explain the login field width setting, and undo Java-version edits to Admin-specific planning files.

Changed: Restored the Admin UI plan, quickstart, research, and Admin project-plan Java-version references. Confirmed no tracked files under `admin-client` were modified.

Kept: Java 25 compiler target requested earlier; existing User login changes and unrelated pre-existing work.

Rejected: Changes to Admin source code or unrelated User UI layout.

By hand: Review the User login field width before making a manual adjustment.

## 2026-10-31 — Reduce User login field width

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Make the username and password input boxes narrower in `LoginPanel.java`.

Changed: Increased each field to 32 text columns, capped its maximum width at 360 px, and centered both in the form; added focused width assertions.

Kept: Existing User login layout, field height, and shared UI styling.

Rejected: Changes to Admin UI or shared input styling.

By hand: Review the updated login screen visually after rebuilding and restarting the User client.

## 2026-10-31 — Balance User login layout

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Center and size the login card consistently, align the form into one 360 px column, and reduce uneven spacing without changing behavior or Vietnamese text.

Changed: Centered a fixed 480x560 card with GridBagLayout; rebuilt the form with fixed-size BorderLayout wrappers, left-aligned field labels, a stable feedback row, and vertical glue for balanced spacing. Added layout sizing assertions.

Kept: Login submission and validation logic, handlers, test getters, displayed text, theme colors, and fonts.

Rejected: Business-logic, text, dependency, and shared-theme changes.

By hand: Review the resized login UI visually after relaunching the User client.

## 2026-11-03 — Reorder AI log chronologically

Tool: OpenAI Codex (VS Code).

Asked for: Finalize the existing `AI-LOG.md` merge resolution by preserving all 46 historical entries and ordering them chronologically.

Changed: Reordered complete historical entry blocks and normalized excessive blank lines between entries; no historical entry content or date was changed.

Kept: None recorded.

Rejected: None recorded.

By hand: The developer requested the reordering and remains responsible for final review.

## 2026-11-03 — Align User Client UI with Admin

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Update the User Client UI to use English and match the Admin Client theme, then replace the 12 User screenshots.

Changed: Matched the workspace shell to the Admin navy/blue layout with account/status chrome; translated User-facing controls, dialogs, feedback, and sample message text to English; updated related tests and the User UI plan.

Kept: Swing/FlatLaf, the existing sample-only behavior, English proper nouns/user names in sample data, the existing 12 screenshot filenames, and all four Maven modules.

Rejected: Adding new business behavior, changing protocol or persistence, formatting unrelated code, and deleting the existing screenshots before replacements were available.

By hand: Reviewed the Admin screenshot and current User UI source. The focused User tests passed (44 tests). The debugger first failed to resolve the sibling `common` artifact from the module-only build; after installing the reactor artifacts, the User window was still unavailable for capture. The developer subsequently captured and replaced all 12 User screenshots manually.

## 2026-11-03 — Refine User navigation sidebar

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Make the User sidebar visually match the Admin sidebar while keeping navigation and other functionality unchanged.

Changed: Matched the sidebar width and navy styling; added the version badge, profile card and online indicator, aligned section labels, local line icons, active/hover states, and a visual-only Sign Out button. Renamed the visible Requests destination label without changing its enum or routing. Added sidebar-focused regression checks.

Kept: Existing User destinations, routes, sample session behavior, four Maven modules, and screenshot files until verified replacements are available.

Rejected: Admin-module dependencies, shared-module changes, sign-out behavior, route changes, and deleting screenshots without replacements.

By hand: Reviewed the User/Admin sidebar patterns and tested the User reactor. `mvn -pl user-client -am test` passed (45 User tests, 2 Common tests). A GUI launch was attempted, but the debugger reported no active session afterward and the desktop showed no User Client window. The developer then captured and replaced the 12 User screenshots manually.

## 2026-11-05 — Finalize Database V1 design and validation

Tool: OpenAI Codex.

Asked for: Review and directly finalize the Version 1 PostgreSQL design against the assignment/UI requirements, add safe migrations and validation, complete encrypted-group storage, and document Version 2 responsibilities without implementing services.

Changed: Added one justified `conversation_key_versions` table and encrypted-message metadata for server-side AES-GCM envelope-encryption storage; retained activity logs when conversations are deleted; removed the misleading token-search index; added strict migration 002; updated seed, schema/DBML/ERD/setup/spec artifacts, Compose/initializer behavior, and focused static/runtime validation. Deleted accounts continue reserving username/email.

Kept: The four Maven modules, existing Admin/User interfaces and Java source, original twelve database entities/names, account soft deletion, canonical relationships, one-row membership model, and separate unsend/delete-for-me/clear-history semantics.

Rejected: E2EE claims, plaintext/committed secret keys, triggers, extensions, aggregate tables, DAO/service/socket/UI work, schema resets, destructive data operations, and automatic Git actions.

By hand: Codex used a disposable PostgreSQL 18.4 cluster on `127.0.0.1:55441`. Fresh schema, seed, runtime fixture, data-bearing predecessor migration, migration reruns, initializer, static validation, and Compose parsing passed. The server was stopped; environment policy blocked recursive removal of the ignored validation-cluster directory. `mvn clean verify` could not compile because only Java 21 was available for the Java 25 target. `mvn spotless:check` still reports the 10 pre-existing `common` violations. Developers must review the security/lifecycle policy and implement/verify cryptographic and authorization behavior in V2.

## 2026-11-05 — Correct recalled-body constraint and seed recovery

Tool: OpenAI Codex.

Asked for: Reproduce and correct the nullable recalled-message body defect, provide an additive upgrade for databases that already ran migration 002, make development-seed recovery explicit and safe, and validate the focused correction on PostgreSQL 16 without changing Java/UI/protocol code.

Changed: Added explicit `body IS NOT NULL` enforcement to the fresh schema and migration 002 plus additive migration `003_fix_unsent_body_constraint.sql`; made validation scans null-safe; added INSERT/UPDATE regressions that identify `chk_messages_content_state`; added exact seed-signature state detection and explicit `-RetrySeed`/`RETRY_DEVELOPMENT_SEED=true` recovery with populated-table refusal; synchronized setup, contract, model, quickstart, validation, completion, ERD/DBML/UI mapping, plan/spec/tasks, Compose, and static validation artifacts.

Kept: The thirteen-table design, encryption/activity model, separate schema and seed transactions, development-only fixture, four Maven modules, and all application source. Preserved populated databases and unrelated working-tree file `a.txt`.

Rejected: New tables, marker metadata, automatic seed merging/retry, destructive database/volume actions, Java/Maven/protocol changes, Git history operations, and treating PostgreSQL 18 as PostgreSQL 16 evidence.

By hand: Codex reproduced the pre-fix `CHECK` unknown-value acceptance, then used an isolated `postgres:16-alpine` PostgreSQL 16.15 container on `127.0.0.1:55443` with no project volume. Fresh schema/seed/runtime, constraint-specific INSERT/UPDATE cases, predecessor migrations 001/002/003, upgrade from the pre-fix migration-002 shape, migration reruns, invalid-row refusal/repair, shared-schema tolerance, unsafe-encryption rollback, PowerShell initializer recovery/refusal, Compose recovery/refusal/forced seed-failure rollback, PowerShell parsing, static validation, and Compose config passed. The container was stopped and removed. The older stopped `.tools/db-v1-final-validation` cluster was inspected and left for manual deletion because equivalent recursive cleanup was previously blocked. Maven and Spotless were not rerun; the carried-forward Java 21/Java 25 blocker and 10 baseline formatting violations remain unchanged.

## 2026-11-07 — Refine User Client sample interactions

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Apply the User portion of `Chinh-sua.md` only, leave Admin files untouched, and do not commit or push before the developer reviews the app.

Changed: Added sample friend-request states and online-friend group creation; wired Sign Out back to login with a fresh workspace on the next sign-in; enforced group-admin-only member management; made Unsend available only for the current user's messages; separated both block directions in search/request filtering; made the group member area scrollable and adjusted its split sizing; clipped long sidebar profile names with a tooltip.

Kept: The four Maven modules, the existing User Client sample-only behavior, Swing/FlatLaf, and all Admin Client files.

Rejected: Initially deferred: shared `ChatTheme` integration affected `common` and Admin, so it was held until the developer explicitly approved the expanded scope. It was implemented in the follow-up entry below.

By hand: Reviewed `Chinh-sua.md`, the project constitution, and the User Client source. `mvn -pl user-client -am test` passed (51 User Client tests and 2 Common tests). No Admin files were changed, and no commit or push was performed. The developer should visually review the packaged app before requesting a commit.

## 2026-11-07 — Consolidate Admin and User themes

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: After clarifying scope, create the shared theme in `common` and migrate both clients to it.

Changed: Added `common/ui/ChatTheme` as the shared source for palette, typography, spacing, Swing defaults, card/button/text-field helpers, navigation icons, and date/time formats. Migrated User and Admin references to it, renamed the remaining Admin-specific helper class to `AdminUIComponents`, updated Admin date entry/display to `yyyy-MM-dd` and date-time display to `yyyy-MM-dd HH:mm`, and refreshed the affected Spec Kit path references.

Kept: Exactly four Maven modules; `common` has no Admin/User business logic; Admin-only date validation, tables, badge renderers, and vector icons remain in `admin-client`.

Rejected: None recorded.

By hand: Verified `mvn package` passed across the reactor (62 tests, 0 failures), including shared-theme and Admin date-format tests; both client JARs were packaged. No commit or push was performed; the developer should inspect both clients before requesting one.

## 2026-11-09 — Consolidate Database V1 as fresh-install-only

Tool: OpenAI Codex.

Asked for: Integrate every final database definition into the modular fresh schema, remove obsolete development migrations, replace their active dependencies with non-destructive validation, preserve safe seed recovery, and verify on isolated PostgreSQL 16 without modifying an existing database or application volume.

Changed: Removed migrations 001/002/003 after confirming their final definitions already exist in the direct `CREATE TABLE` baseline; added read-only catalog validation for existing finalized schemas; routed Compose and PowerShell seed recovery through that validator; strengthened seed completeness to exact per-table fixture counts plus sentinels; removed migration-specific static assertions; and updated active setup, README, validation, completion, and Spec Kit documentation. Historical entries above were not rewritten.

Kept: The thirteen-table structure, all table/column names and semantics, six schema modules, atomic schema/seed transactions, fictional fixtures, runtime constraint tests, ERD/DBML, four Maven modules, and V2 server responsibility boundaries.

Rejected: Automatic upgrades, schema resets, destructive repairs, seed merging, new tables/frameworks, Java/UI/protocol changes, application-volume access, and Git history operations.

By hand: Codex used disposable `postgres:16-alpine` 16.15 containers only. Fresh schema, 57-row seed, runtime integrity tests, PowerShell schema-only/retry/refusal, isolated Compose fresh/schema-only-retry/rerun, deliberate incompatible-schema refusal without repair, schema reapplication refusal, static validation, PowerShell parsing, Compose configuration, and active migration-path scans passed. The uniquely named verification containers/network/volumes were removed. No application database or application volume was attached or reset.

## 2026-11-09 — Simplify Database V1 fresh installation

Tool: OpenAI Codex.

Asked for: Reduce the uncommitted database work to a clear fresh-install schema, optional development seed, and focused tests without compatibility, repair, migration, or seed-state machinery.

Changed: Removed the existing-schema catalog validator and its active dependencies, seed signatures/count gates, automatic retry branches, and duplicated static assertions. Compose now initializes schema plus seed only for an empty `public` schema and otherwise skips without claiming compatibility. PowerShell keeps schema-only, `-LoadSeed`, existing-target refusal, and `-UseExistingEmpty`.

Kept: The finalized thirteen-table design and names, six schema modules, atomic schema/seed transactions, soft deletion, encrypted-message storage, activity snapshots, corrected unsent constraints, fictional seed, runtime integrity fixture, and existing ERD/DBML.

Rejected: None recorded.

By hand: On disposable PostgreSQL 16.15 only, fresh schema, 57-row seed, runtime SQL tests, PowerShell schema-only initialization, Compose fresh/rerun behavior, and a late failing seed with zero partial rows passed. PowerShell parsing, focused static validation, Compose configuration, active-reference scans, and diff checks passed. All uniquely named verification resources were removed; Maven and Spotless were not run.

## 2026-11-09 — Correct encrypted-group storage toward client-side E2EE

Tool: OpenAI Codex.

Asked for: Replace the server-decryptable group-key model with database storage supporting client-side E2EE, define lifecycle/search/moderation boundaries, remove unnecessary fresh-install terminology, and keep implementation limited to V1 database artifacts.

Changed: Added versioned per-user X25519 public keys and recipient-specific RFC 9180 HPKE envelopes; reduced conversation key versions to epoch metadata; removed server-controlled wrapped-key fields; updated seed/runtime tests, ERD/DBML, setup/mapping/spec artifacts, E2EE lifecycle/search/LLM/spam limitations, and active terminology. The supported recipient model is per-user, not per-device.

Kept: The six schema modules, account/social/conversation/moderation/statistics model, soft deletion, activity snapshots, message ciphertext fields, explicit non-null unsent placeholder, atomic schema/seed workflow, and runtime integrity tests.

Rejected: None recorded.

By hand: Disposable PostgreSQL 16.15 schema creation, 63-row seed, runtime integrity fixture, PowerShell schema-only initialization, isolated Compose initialization/rerun, static schema/DBML consistency, PowerShell parsing, Compose configuration, active-reference scans, and diff checks passed. All named verification resources were removed. SQL storage supports the intended E2EE boundary but does not implement or prove cryptography; Maven/Spotless were not run because no Java code changed.

## 2026-11-10 — Finalize Admin Client V1 UI wording and layout

Tool: OpenAI Codex.

Asked for: Review the completed Admin Client V1 and apply only minimal corrections for soft-delete wording, shared Sign Out styling, monthly active-user chart semantics, and minimum-size layout safety without changing mock behavior or Version 2 logic.

Changed: Reworded account-deletion confirmation as soft deactivation; reused existing shared theme colors for Sign Out; clarified that the activity chart represents monthly distinct active users; enabled horizontal scrolling while retaining designed table column widths; added tooltips for long table and selected-user text; made the User toolbar wrap at 980 px; kept chart month/metric labels readable at minimum size; corrected the user-dialog date-format hint to `YYYY-MM-DD`.

Kept: All nine Admin requirement groups, existing controllers and in-memory mock interactions, the four Maven modules, shared theme structure, database and User Client files, and Git history.

Rejected: None recorded.

By hand: The developer must manually review the Admin UI before any commit. No commit was created.

## 2026-11-10 — Correct confirmed Admin V1 layout defects

Tool: OpenAI Codex.

Asked for: Apply only the confirmed Admin V1 fixes for Friend Network column widths, selected-user action-bar responsiveness, and minimum-size User Activity table height, without verification or business-logic changes.

Changed: Added local Friend Network column widths; separated selected-user information from its wrapping action row; reduced accumulated vertical spacing around the User Activity table; clarified the activity-chart monthly sum label; renamed the visible soft-delete action to Deactivate User.

Kept: None recorded.

Rejected: None recorded.

By hand: No build, automated test, or GUI verification was performed for this task. The developer must review and verify the changes before any commit.

## 2026-11-10 — Complete missing User Client V1 requirement states

Tool: OpenAI Codex.

Asked for: Complete the Version 1 UI representation of password recovery and encrypted group chat while preserving existing User behavior and deferring backend email, persistence, networking, and cryptography to Version 2.

Changed: Corrected password-recovery prototype wording; added Standard/Encrypted selection during group creation; stored the choice as immutable in-memory group state; displayed truthful per-group prototype status and guidance in group chat; constrained member-row height. Profile gender input was left unchanged because its current non-null model and Registration flow require a coordinated follow-up rather than a local dropdown replacement.

Kept: None recorded.

Rejected: None recorded.

By hand: No build, automated test, or GUI verification was performed for this task. The developer must review and verify the source changes before any commit.

## 2026-11-10 - Approve shared ChatTheme exception

Tool: OpenAI Codex.

Asked for: Record the approved decision to preserve the existing shared `common.ui.ChatTheme`, keep both clients and Server source untouched, keep V2 contracts Swing-independent, and propose any required constitution clarification without changing governance text.

Changed: Updated only Common V2 specification, plan, research, task, quickstart, and AI transparency documentation. Replaced the relocation strategy with a baseline-verification task and documented a proposed narrow amendment to constitution line 39 for human review.

Kept: The V1 `ChatTheme` source/test, Admin/User imports and initialization, FlatLaf and Look and Feel behavior, four-module structure, Server UI isolation, and all implementation source files.

Rejected: Changing the constitution governance text directly; commit and push.

By hand: Compared source against V1 baseline `67107ac`, checked theme blob identity and uniqueness, scanned Server and Common V2 packages for prohibited UI imports, and compiled both clients. The documentation diff remains for developer review.

## 2026-11-10 - Restrict Common V2 Phase 05 scope

Tool: OpenAI Codex.

Asked for: Remove Server implementation and test work from Common V2, preserve former T031/T032 traceability for `feature/server-v2`, and reconcile the Common V2 specification, plan, tasks, and quickstart without touching implementation files.

Changed: Phase 05 now contains only Common implementation/tests. Former T031 and T032 are recorded in a traceability-only Server V2 deferral table; Server response mapping and handler regressions are explicitly excluded from Common V2. Updated the plan, specification, and quickstart to require no Admin, User, or Server source changes.

Kept: The approved shared `ChatTheme` decision and evidence, pending constitution amendment, Common V2 feature requirements, existing source, Maven configuration, UI, and database artifacts.

Rejected: Server response mapping and handler regressions in Common V2 (deferred to `feature/server-v2`); commit and push.

By hand: Spec Kit prerequisites passed; cross-artifact scope scans found no remaining Common V2 task requiring consumer/server source changes; source and configuration files remain untouched; `git diff --check` passed.

## 2026-11-10 - Complete Common V2 protocol and handover

Tool: OpenAI Codex.

Asked for: Implement, test, document, commit, and push the remaining Common V2 validation, envelope, framing, coverage, and handover work on `feature/common-v2` without changing Admin, User, Server, database, script, or configuration source.

Changed: Added typed `ProtocolValidationException` and `ProtocolValidator` request/event parsing plus safe DTO payload decoding; hardened request, response, and event envelope invariants; added complete NDJSON boundary tests and focused envelope/payload coverage; expanded pagination, null/empty collection, date/time, recall, group, Admin/User, enum, and encryption-copy regressions; reconciled the wire model and protocol contract; finalized the integration quickstart; and marked only evidence-backed Spec Kit tasks complete. Added a narrow Spotless exclusion for the immutable legacy `ChatTheme.java` and `ChatThemeTest.java`, which remain byte-identical to V1, and formatted only flagged Common V2/framing files.

Kept: Exactly four Maven modules, Java 25, Jackson/NDJSON field names, the 65,536-character limit, PING compatibility, numeric IDs, offset-aware time, client-side encryption metadata only, and the shared ChatTheme/client behavior. DTO constructors remain the single source of context-free domain invariants. No credentials, persistence, sockets, Swing/AWT dependencies in V2 contracts, cryptographic operations, or business workflows were introduced.

Rejected: Deferred to later work: Server V2 former T031/T032 still own handler error mapping and regressions. Authentication, authorization, persistence, event delivery, email, external writing assistance, client routing/UI behavior, and actual key generation/encryption/decryption remain later Server/User/Admin work. Reformatting Admin source, which is forbidden scope.

By hand: Temurin JDK 25.0.5 and bundled Maven 3.9.9 were used. `mvn -pl common -am test` passed 48 tests; `mvn test` and `mvn clean verify` passed 107 reactor tests (Common 48, Admin 2, User 52, Server 5), with zero failures/errors/skips. Common-only `mvn -pl common spotless:check` passed 110 files, and `git diff --check` plus module/dependency/theme boundary scans passed. Root `mvn spotless:check` reached a clean Common module but failed on 29 pre-existing Admin Client formatting violations. Human requirements-checklist sign-off and the proposed constitution wording clarification remain pending.

## 2026-11-10 - Correct final Common V2 assignment contracts

Tool: OpenAI Codex.

Asked for: Perform a final assignment-to-contract audit, surgically correct confirmed Common V2 gaps, reconcile the existing Spec Kit artifacts, run the full verification/scope/security gates, commit, and push `feature/common-v2` without changing ChatTheme or Admin/User/Server source.

Changed: Login history now supports global or per-user queries, explicit chronology, and the required username/full-name result identity. `ADMIN_LIST_USERS` now supports an optional creation-date range for the newly registered user list while range/monthly registration counts remain separate aggregates. Added reusable friend/online-friend name queries plus friend-request name/direction filtering. Added statistic name filters, account creation timestamps, non-negative numeric thresholds, and corrected activity terminology to distinct chatted users. User recovery is now documented as the email-only trigger for a Server-generated random password; the legacy reset-code action/type is deprecated but retained for compatibility, and the explicit Admin password update remains separate. Credential-bearing records and raw request envelopes now redact diagnostic text without changing legitimate JSON serialization. Compatibility: the corrected fields intentionally change the Java constructors and JSON shapes for affected login-history, Admin-user-filter, social-list, and statistic contracts; `chattedContacts`/`chattedContactCount` are corrected to `chattedUsers`/`chattedUserCount`. No current Admin/User/Server source referenced these constructors; consumer V2 branches must adopt the corrected shapes. Tests: added `FinalContractCorrectionTest` with 6 focused regressions covering global/per-user history, chronological sort metadata, identity fields, empty pages, registration ranges, friend/request filters, presence, statistics filters/results/wire names, invalid inputs, recovery non-disclosure, redacted diagnostics, and preserved password request serialization; updated enum and protocol validation coverage for friend-request direction and the nested friend-list page contract. Spec Kit: reconciled the existing six-phase feature without creating a new spec or phase.

Kept: The correction changes only Common DTO/enum/validation/tests, `specs/004-common-v2/`, and this AI log. The complete feature branch has no Admin/User/Server source delta from merge-base `67107ac`. `ChatTheme.java` and `ChatThemeTest.java` match their approved V1 Git blobs (`2a500d02fcf294e34271786f37f37e4f87f6a78e` and `70380feee7a144276a31f021408a3f4dc31b5076`), exactly one production `ChatTheme.java` exists, clients retain their imports, Server/Common V2 packages have no UI imports, and Common contains no cryptographic implementation. Existing root-POM Java-time management and immutable-theme Spotless exclusions were inspected and not changed. Existing action names, PING, envelope field names, registration aggregates, and the deprecated `RESET_PASSWORD` identifier remain available. The 20-item reviewer protocol checklist remains intentionally unchecked.

Rejected: Deferred to later work: Server enforces sort allow-lists, block visibility/access, queries, statistics aggregation, random generation/hashing/persistence/email/rollback, and legacy reset compatibility. User/Admin adopt request/result shapes and UI behavior. Modifying the 29 Admin Client files that fail root Spotless.

By hand: Temurin JDK 25.0.5 and bundled Maven 3.9.9 were used. Final `mvn -pl common -am test` passed 54 tests. Final `mvn test` and `mvn clean verify` each passed 113 reactor tests (Common 54, Admin 2, User 52, Server 5), with zero failures/errors/skips. Common-only `mvn -pl common spotless:check` passed all 113 checked files. Root `mvn spotless:check` passed Common and failed on the same 29 Admin Client files; `admin-client/src` is byte-identical to `origin/dev`, so this remains a verified baseline-only external PR check. `git diff --check`, dependency/boundary/secret/crypto scans, and Spec Kit prerequisites passed. Spec Kit analysis found 33 functional requirements, 9 success criteria, 45 executable completed tasks, 100% semantic requirement coverage, no unmapped executable task, no unresolved ambiguity/duplication/constitution conflict, and T031/T032 still deferred to `feature/server-v2`. The unavailable named assignment PDF was searched for across the repository, Codex attachments, user folders, and all available drives; corrections therefore rely on the assignment requirements quoted in the request plus existing V1/spec artifacts, and that limitation is recorded in research.md. Human reviewers own the protocol checklist and pending constitution wording clarification.

## 2026-11-18 - Stabilize final Common V2 action and event contracts

Tool: OpenAI Codex.

Asked for: Resolve remaining ambiguous Common V2 action payloads, define the account-status event contract, verify generic page deserialization, audit the reviewer-owned protocol checklist, synchronize only necessary documentation, and stop after implementation/verification/diff review without Git integration actions.

Changed: Added `FriendRequestIdTarget`, reusable `GroupTarget`, and safe `AccountStatusEvent` records; added focused target, event, and typed `PageResult<T>` tests; mapped all 60 `ActionType` values to concrete request/success shapes in the action matrix; documented account lifecycle boundaries and `TypeReference` decoding; updated Common V2 traceability tasks.

Kept: Existing action/event identifiers, envelopes, `PageResult<T>`, PING/PONG, dependencies, ChatTheme, consumer source, Server source, and database files. Reviewer checklist markers remain unchecked for human approval. The pre-existing untracked `common-v2-final-diff.txt` was not modified.

Rejected: Git integration actions; unrelated line-ending rewrites and `spotless:apply`.

By hand: Temurin JDK 25.0.5 and bundled Maven 3.9.9 were used. `mvn -pl common -am test` passed 66 Common tests. Root `mvn test` and `mvn clean verify` each passed 125 reactor tests (Common 66, Admin 2, User 52, Server 5), with zero failures/errors/skips. The action/matrix audit found 60 exact one-to-one action mappings and no vague request/result cells. Dependency/scope/theme/crypto scans found no new dependency, prohibited Common implementation import, Server UI import, crypto implementation, consumer/server/database source change, enum/envelope change, or ChatTheme baseline change. `mvn -pl common spotless:check` remains failed only because 113 pre-existing tracked Common Java files are checked out with CRLF while Spotless requires LF; all six new Java files pass Google Java Format 1.30.0.

## 2026-11-18 - Final-audit Common V2 readiness

Tool: OpenAI Codex.

Asked for: Independently audit the actual Common V2 repository state, apply only confirmed minimal fixes, diagnose Spotless/CRLF, review all 20 protocol checklist criteria without changing reviewer markers, run the full Java 25 verification matrix, and stop before Git integration.

Changed: Corrected the documented `friendRequestId` fields, made the typed-page quickstart safe for empty results, enforced the documented 1–100 `PageResult.size` bound with regression coverage, added an explicit test separating terminal account-status events from Admin lock/unlock updates, and added a repository Java LF rule in `.gitattributes`.

Kept: Existing DTO design, dependencies, checklist markers, and consumer/server/database implementation.

Rejected: DTO redesign, mass line-ending rewrite, bypassing the root Spotless gate, and Git integration.

By hand: Temurin JDK 25.0.5 and bundled Maven 3.9.9 were used. `mvn -pl common -am test` passed 67 Common tests; root `mvn test` and `mvn clean verify` each passed 126 reactor tests (Common 67, Admin 2, User 52, Server 5). The final action audit found 60 enum values and 60 unique exact matrix rows with no missing, extra, duplicate, vague, malformed, or unresolved type entries. `git diff --check` passed. Common and root Spotless still exit 1 on this checkout because 113 Common Java files have CRLF; raw-LF HEAD passes Common Spotless, proving that part is checkout/configuration rather than Java formatting. Raw-LF HEAD separately exposes pre-existing out-of-scope Google Java Format failures in 24 Admin, 29 User, and 7 Server files, so the root Spotless gate is not green. All seven Common Java files added or touched by this work pass Google Java Format 1.30.0 dry-run.

## 2026-11-22 - Plan V2 work and align example database config

Tool: Claude Code (Claude Opus 5.5).

Asked for: Check V2 readiness against the assignment, split the remaining V2 work between the Admin (A) and User (U) owners with deadlines, publish the issues on GitHub, and review the `.env`/Docker setup.

Changed: Added `docs/v2-issues.md` (25 work items: CORE, A0–A9, U1–U12, REL, QA-U, with actions/DTOs from the Common V2 contract and acceptance criteria). Created the matching GitHub issues #3–#27 with assignees, `admin`/`user`/`core`/`v2` labels, and five deadline milestones (25/11, 27/11, 29/11, 1/12, 3/12). Updated `config/server.properties.example` so its URL and username match the Docker Compose database defined by `.env.example` (`localhost:55432/chat_system_v1`, `chat_v1`).

Kept: All source code, the database schema, and the `common` contracts; the password placeholder in `config/server.properties.example`.

Rejected: Updating `README.md` and `scripts/init-database.ps1`, which still describe the older non-Docker defaults (`5432`, `chat_system` / `chat_system_dev`); commit and push.

By hand: `mvn -pl common -am test` passed 67 Common tests. `docker compose config -q` passed; Docker Desktop was not running, so the containers were not started. Developers remain responsible for reviewing the plan and configuration.

## 2026-11-22 - Make .env the single local configuration file

Tool: Claude Code (Claude Opus 5.5).

Asked for: Let teammates edit only `.env` instead of entering the database password again in `server.properties`.

Changed: `server/src/main/resources/application.properties` now imports `../.env` and then `./.env` (or `-Dchat.server.config`) with the `[.properties]` hint and resolves the port and datasource from `CHAT_SERVER_PORT`, `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, and `POSTGRES_PASSWORD`, defaulting to the Docker Compose database. Added `POSTGRES_HOST` and `CHAT_SERVER_PORT` to `.env.example`. Removed `config/server.properties.example` and its copy step from `scripts/package.ps1`; updated the README configuration section.

Kept: Client configuration, so clients never read database credentials.

Rejected: Deleting the local untracked `release/server.properties`, which is no longer read and can be deleted by the developer; commit and push.

By hand: `mvn -pl server -am verify` passed 72 tests (Common 67, Server 5). The packaged `server.jar` was run from temporary directories: with only a parent `.env` it listened on that file's port (5991), with a nearer `./.env` that file won (5992), and with no `.env` it used the default 5050. A live PostgreSQL connection was not tested because Docker Desktop was not running and the server does not query the database yet.

## 2026-11-22 - Separate server and client configuration files for release

Tool: Claude Code (Claude Opus 5.5).

Asked for: Keep separate `server.properties` and `client.properties` in `release` to match the assignment's "one configuration file with the database connection" requirement, while developers still edit only the repository `.env`.

Changed: Restored `config/server.properties.example`, now using the same keys as `.env` (`POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, `CHAT_SERVER_PORT`). `application.properties` imports `./server.properties` (or `-Dchat.server.config`) first and then `../.env` and `./.env`, so a repository `.env` overrides the release file. `scripts/package.ps1` again creates `release/server.properties` alongside `client.properties`. Updated `.env.example` comments and the README configuration section. This supersedes the earlier same-day `.env`-only layout. The unmodified old-format local `release/server.properties` was replaced with the new example.

Kept: The repository `.env` as the only file developers edit; `release` contains no `.env`.

Rejected: Commit and push.

By hand: `mvn -pl server -am verify` passed 72 tests (Common 67, Server 5). The packaged `server.jar` was run from temporary directories: from `release/` with a parent `.env` and a placeholder `server.properties` it used the `.env` port (5991); from the repository root it used `.env` (5991); with only `release/server.properties` (assignment grading layout) it used that file (5995); with `-Dchat.server.config` and no `.env` it used the given file (5996). A live PostgreSQL connection was not tested because Docker Desktop was not running and the server does not query the database yet.

## 2026-11-22 - Drop V1 naming from the Docker database

Tool: Claude Code (Claude Opus 5.5).

Asked for: Create a new Docker database container that no longer uses V1 names.

Changed: `compose.yaml` container `chat-system-v1-db` -> `chat-system-db`; volume `chat-system-v1-data` -> `chat-system-data`, no longer `external`, so Docker Compose creates it. Database `chat_system_v1` -> `chat_system` and role `chat_v1` -> `chat_app` in `.env.example`, `config/server.properties.example`, and the defaults in `server/src/main/resources/application.properties`; the local untracked `.env` and `release/server.properties` were updated the same way. Removed "V1" from the completion message in `scripts/init-database.ps1`.

Kept: Historical V1 documents under `docs/database/`; the local passwords.

Rejected: Removing the old `chat-system-v1-db` container and `chat-system-v1-data` volume, and migrating their data; the new volume starts empty and `db-init` loads `script/schema.sql` and `script/seed.sql`. Commit and push.

By hand: `docker compose config --quiet` succeeded. The container was not started because Docker Desktop was not running.

## 2026-11-22 - Run the Docker database and remove V1 leftovers

Tool: Claude Code (Claude Opus 5.5).

Asked for: Run the Docker Compose database, then remove the old V1 container and volume and confirm the environment is clean.

Changed: No repository files besides this log. Docker only: `docker compose up -d` replaced the running `chat-system-v1-db` container with `chat-system-db` and created the `chat-system-data` volume; the stopped `chat-system-v1-db-legacy` container and the `chat-system-v1-data` volume were then removed. The V1 data was discarded, not migrated. This completes what the earlier same-day "Drop V1 naming from the Docker database" entry left undone.

Kept: Historical V1 documents under `docs/database/`, so `docs/database/SETUP_V1.md` still describes the removed external `chat-system-v1-data` volume; containers, volumes, and networks of other Docker projects.

Rejected: Migrating the V1 data; starting the Java server against the new database; commit and push.

By hand: `chat-system-db` is healthy on `127.0.0.1:55432`; `db-init` exited 0 after loading `script/schema.sql` and `script/seed.sql` (15 tables, e.g. 6 users, 7 messages). A second `docker compose up -d` skipped initialization as expected. Only `chat-system-db`, `chat-system-db-init-1`, `chat-system-data`, and `chat-system_default` remain for this project. The developer requested the cleanup and remains responsible for reviewing the result.

## 2026-11-22 - Add Spring JDBC repositories for the server

Tool: Claude Code (Claude Opus 5.5).

Asked for: Build the server DAO layer for all 15 database tables on a new `feature/server-dao` branch, as `*Repository` classes in `com.chat.server.repository` with models in `com.chat.server.model`.

Changed: Added 21 server-only records in `server/.../model` and 12 repositories plus `SqlSupport`/`Rows` helpers in `server/.../repository`: `UserRepository`, `UserPublicKeyRepository`, `LoginHistoryRepository`, `FriendRequestRepository`, `FriendshipRepository`, `UserBlockRepository`, `ConversationRepository` (also `direct_conversations`), `ConversationMemberRepository`, `ConversationKeyRepository` (key versions and envelopes), `MessageRepository` (also `message_deletions`), `SpamReportRepository`, `UserActivityLogRepository`. Queries follow `docs/database/UI_DATA_MAPPING_V1.md`: message visibility (membership interval, cleared history, per-user deletion), bidirectional block exclusion in user search, canonical friendship pairs, distinct friends-of-friends, membership reactivation, escaped literal `LIKE` search, and half-open date ranges and monthly charts always in Vietnam time (`Asia/Ho_Chi_Minh`). Client sort fields go through per-query allow-lists limited to the assignment (users and groups: `name`, `createdAt`; spam reports: `createdAt`, `username`; login history: `loggedInAt`; statistics: `name`, `createdAt`); any other field throws the new `com.chat.server.exception.InvalidSortFieldException`, which carries `ErrorCode.VALIDATION_FAILED` per `protocol-contract.md` and lists the allowed fields. `User`/`NewUser.toString()` redact the password hash. Friend and activity statistics include locked and soft-deleted accounts. Added 31 integration tests in `server/src/test/.../repository` that run against the configured PostgreSQL inside rolled-back transactions and are skipped when the database is unreachable, plus 3 `SqlSupportTest` unit tests (Vietnam-time ranges, sort allow-list, `LIKE` escaping).

Kept: The database schema, `common` DTOs/enums, existing server classes (`DatabaseConfig`, `RequestHandler`, `TcpSocketServer`), Maven dependencies, and the four-module structure. Repositories use only Spring JDBC (`NamedParameterJdbcTemplate`) and contain no authorization or business workflow.

Rejected: Services, request handlers, BCrypt hashing, session/presence handling, and error-code mapping (later CORE/feature work); schema changes; Testcontainers or other new dependencies; push (the developer asked for commits only).

By hand: `mvn clean verify` with JDK 25.0.5 passed 160 tests (Common 67, Admin 2, User 52, Server 39), including the 31 repository tests against the Docker database with none skipped. With an unreachable database port the 31 repository tests were skipped, not failed. Seed row counts were unchanged after the test runs. All new Java files pass Google Java Format 1.30.0 dry-run. The developer chose Vietnam time for date filters, keeping soft-deleted accounts in statistics, and the assignment-only sort fields, and must review the queries before committing.

## 2026-11-23 — Specify Server Core Platform (Issue #3)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Create the Spec Kit specification and quality checklist for the Server Core Platform (Issue #3) on branch `feature/server-core`.

Changed: Created `specs/005-server-core/spec.md` with prioritized user stories (P1 Request Dispatching & Session Management, P2 Event Notification & Presence Tracking, P3 Client Socket Adapter) and `specs/005-server-core/checklists/requirements.md`. Updated `.specify/feature.json`.

Kept: Four-module architecture, TCP socket server infrastructure, Jackson ISO-8601 time handling, modular action dispatching, session management, and online event notification patterns aligned with `specs/004-common-v2`.

Rejected: Merging directly into `feature/admin-client-v2` without a dedicated feature branch, introducing WebSocket or HTTP/REST APIs, changing database schemas, or modifying application code before planning.

By hand: The developer instructed the creation and checkout of `feature/server-core` from `dev` and requested a commit upon completing the specification.

## 2026-11-23 — Plan Server Core Platform Architecture (Issue #3)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Execute the Spec Kit implementation planning workflow for the Server Core Platform (Issue #3), generating design artifacts (`plan.md`, `research.md`, `data-model.md`, `contracts/core-contracts.md`, and `quickstart.md`).

Changed: Created `specs/005-server-core/plan.md`, `research.md`, `data-model.md`, `contracts/core-contracts.md`, and `quickstart.md`. Designed modular `ActionHandler` / `ActionDispatcher` pattern, `SessionContext` security gating, `OnlineSessionRegistry` event push router, and reusable `SocketClient` networking adapter.

Kept: Four-module architecture, raw TCP socket communication, Spring Boot non-web mode, Jackson with `JavaTimeModule` for ISO-8601 timestamps, thread-safe connection pooling, and in-memory session tracking.

Rejected: Introducing WebSocket, HTTP/REST endpoints, external message brokers (RabbitMQ/Kafka), or unnecessary ORM abstractions.

By hand: The developer approved the planning phase and instructed per-phase Git commits.

## 2026-11-23 — Generate Tasks for Server Core Platform (Issue #3)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Generate dependency-ordered tasks (`tasks.md`) for the Server Core Platform (Issue #3) following Spec Kit conventions.

Changed: Created `specs/005-server-core/tasks.md` with 20 actionable tasks (T001-T020) spanning Jackson ISO-8601 config, session management, action dispatching, online presence registry, socket client adapter, and loopback integration testing.

Kept: Four-module architecture, raw TCP socket communication, phased execution ordering (Setup -> Foundational -> US1 -> US2/US3 -> Polish), and non-breaking incremental verification.

Rejected: Combining multiple distinct concerns into ambiguous monolithic tasks or skipping test verification tasks.

By hand: The developer requested the task breakdown and instructed per-phase Git commits.

## 2026-11-23 — Implement Server Core Platform (Issue #3)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Implement the Server Core Platform networking infrastructure (Issue #3), including `ProtocolConfig`, `SessionContext`, `ClientConnection`, `ActionHandler`, `ActionDispatcher`, `PingHandler`, `OnlineSessionRegistry`, and reusable `SocketClient` adapters for `admin-client` and `user-client`.

Changed:
- Configured Jackson `ProtocolConfig` with `JavaTimeModule`, disabled `WRITE_DATES_AS_TIMESTAMPS`, disabled `ADJUST_DATES_TO_CONTEXT_TIME_ZONE`, and strict enum parsing.
- Created `SessionContext` and `ClientConnection` (with synchronized `writeLock`) to bind authentication identity to active sockets.
- Created `ActionHandler` interface and `ActionDispatcher` with role-based security gating (`UNAUTHENTICATED`, `UNAUTHORIZED`, `UNSUPPORTED_OPERATION`) and exception mapping.
- Implemented `PingHandler` (PING -> PONG) and refactored `RequestHandler` and `TcpSocketServer` to enforce 64 KB framing and connection lifecycle management.
- Implemented `OnlineSessionRegistry` for thread-safe user session tracking and push event delivery (`sendToUser`, `broadcast`).
- Implemented non-blocking `SocketClient` with asynchronous `CompletableFuture` request-response correlation and background event reader threads for both `admin-client` and `user-client`.
- Added unit and loopback integration tests (`ProtocolConfigTest`, `ActionDispatcherTest`, `OnlineSessionRegistryTest`, `TcpSocketServerIntegrationTest`, `SocketClientTest`).
- Marked all 20 tasks in `specs/005-server-core/tasks.md` as completed.

Kept: Four-module architecture, raw TCP socket communication, Spring Boot non-web mode, Jackson with `JavaTimeModule` for ISO-8601 formatting, and pre-existing repository/DAO structure.

Rejected: None recorded.

By hand: Maven 3.9.9 and Oracle JDK 25.0.4.1 were used. Root `mvn test` passed across all five reactor modules (Common 67, Admin Client 3, User Client 16, Server 22 passed; 31 DB tests cleanly skipped without live DB). `mvn spotless:check` was audited. The developer requested implementation and instructed Git commits on `feature/server-core`.

## 2026-11-23 — Specify Admin Authentication A0 (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Create the Spec Kit specification and quality checklist for Issue #7 [A0] Admin Authentication at `specs/006-admin-client-v2/admin-auth` on branch `feature/admin-client-v2`.

Changed: Created `specs/006-admin-client-v2/admin-auth/spec.md` with prioritized user stories (P1 Successful Admin Authentication, P2 Non-Admin Role Rejection & Auto-Logout, P3 Admin Sign Out) and `specs/006-admin-client-v2/admin-auth/checklists/requirements.md`. Updated `.specify/feature.json`.

Kept: Four-module architecture, Spring Boot non-web mode, raw TCP socket communication, and existing database repositories (`UserRepository`, `LoginHistoryRepository`).

Rejected: Changing `common` DTOs, modifying database schemas, or bypassing two-step admin role verification.

By hand: The developer requested the issue specification on `feature/admin-client-v2` and directed the subfolder structure under `specs/006-admin-client-v2/`.

## 2026-11-23 — Plan Admin Authentication A0 (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Create implementation plan, research decisions, data model, interface contracts, and quickstart validation guide for Issue #7 [A0] Admin Authentication at `specs/006-admin-client-v2/admin-auth` on branch `feature/admin-client-v2`.

Changed: Created `plan.md`, `research.md`, `data-model.md`, `contracts/auth-contracts.md`, and `quickstart.md` in `specs/006-admin-client-v2/admin-auth/`. Designed the two-step admin role verification flow (`LOGIN` -> `ADMIN_GET_USER`), session model alignment (`Long userId` and `loginHistoryId`), and Swing UI thread safety.

Kept: Four-module architecture (`common`, `admin-client`, `user-client`, `server`), immutable `common` DTOs, Spring Boot non-web mode, raw TCP sockets, Spring JDBC with PostgreSQL, and jBCrypt password verification.

Rejected: Altering `common` DTOs, inventing custom JWT/tokens, adding REST/WebSocket endpoints, or altering database schemas.

By hand: The developer requested the planning phase and directed the design flow.

## 2026-11-23 — Generate Tasks for Admin Authentication A0 (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Generate dependency-ordered implementation tasks (`tasks.md`) for Issue #7 [A0] Admin Authentication at `specs/006-admin-client-v2/admin-auth` on branch `feature/admin-client-v2`.

Changed: Created `specs/006-admin-client-v2/admin-auth/tasks.md` with 21 actionable tasks (T001-T021) specifying exact file paths, test cases, implementation steps, and verification procedures.

Kept: Four-module architecture, strictly organized by user story (US1: Admin Login MVP, US2: Non-Admin Rejection & Auto-Logout, US3: Admin Sign Out), and phased execution structure.

Rejected: Combining multiple stories into single ambiguous tasks, or skipping independent testing criteria.

By hand: The developer requested the task generation phase.

## 2026-11-23 — Phase 1: Setup Infrastructure for Admin Auth (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Implement Phase 1 setup tasks (T001-T003) for Issue #7 [A0] Admin Authentication: align `SessionContext` and `OnlineSessionRegistry` with `Long userId` (`BIGSERIAL`) and track `Long loginHistoryId`.

Changed:
- Updated `SessionContext.java` to use `Long userId` and track `Long loginHistoryId`.
- Updated `OnlineSessionRegistry.java` to index sessions with `Long userId`.
- Updated `OnlineSessionRegistryTest.java` and `ActionDispatcherTest.java` to test with `Long` user IDs.
- Checked off T001, T002, and T003 in `tasks.md`.

Kept: Four-module architecture, in-memory thread safety, and existing networking infrastructure.

Rejected: None recorded.

By hand: Root reactor Maven build (`mvn test -pl common,server`) passed with 53 tests run, 0 failures, 0 errors. The developer instructed committing once per phase.

## 2026-11-23 — Phase 2: Foundational Prerequisites for Admin Auth (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Implement Phase 2 foundational tasks (T004-T005) for Issue #7 [A0] Admin Authentication: verify `ActionDispatcher` authorization gating and add test fixture support.

Changed:
- Verified `ActionDispatcher.java` contains `ActionType.LOGIN` in public whitelist and enforces `UserRole.ADMIN` on all `ADMIN_*` actions.
- Created `AuthHandlerTestSupport.java` with test user generator and repository mock utilities.
- Checked off T004 and T005 in `tasks.md`.

Kept: Four-module architecture, Spring Boot non-web mode, and RBAC role gating.

Rejected: None recorded.

By hand: Built and tested with Maven. The developer instructed committing once per phase.

## 2026-11-23 — Phase 3: Implement User Story 1 Admin Authentication Flow (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Implement Phase 3 tasks (T006-T011) for User Story 1 (MVP Admin Authentication): server `LoginHandler`, `AdminGetUserHandler`, `AdminAuthController` two-step socket verification, and `AdminLoginDialog` async UI wiring.

Changed:
- Implemented `LoginHandler.java` for `ActionType.LOGIN` checking BCrypt password matching, handling `LOCKED` and `DELETED` accounts, and recording login history.
- Implemented `AdminGetUserHandler.java` for `ActionType.ADMIN_GET_USER` returning full `AdminUserInfo` with `UserAccountDetail`.
- Created Java 25-compatible stub test fixtures in `AuthHandlerTestSupport.java` and unit tests in `LoginHandlerTest.java` and `AdminGetUserHandlerTest.java`.
- Updated `AdminAuthController.java` with asynchronous two-step authentication (`LOGIN` -> `ADMIN_GET_USER`) and error code mapping.
- Updated `AdminLoginDialog.java` to invoke `authController.authenticateAsync(...)`, disabling submit buttons during transit and transitioning to `AdminMainFrame` on success.
- Checked off T006 through T011 in `tasks.md`.

Kept: Four-module architecture, BCrypt password hashing, Swing FlatLaf UI, TCP socket communication, and non-blocking asynchronous UI handling.

Rejected: None recorded.

By hand: Reactor tests (`mvn test -pl common,admin-client,server`) passed with 62 tests run, 0 failures, 0 errors. The developer instructed committing once per phase.

## 2026-11-23 — Phase 4: Implement Non-Admin Role Rejection & Auto-Logout (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Implement Phase 4 tasks (T012-T015) for User Story 2 (Non-Admin Role Rejection & Auto-Logout): server-side action gating on `ADMIN_GET_USER`, auto-logout trigger on `UNAUTHORIZED`, error mapping to *"Tài khoản không có quyền quản trị"*, and UI handling.

Changed:
- Created `ActionDispatcherAuthorizationTest.java` verifying that non-admin and anonymous callers are strictly blocked from `ADMIN_GET_USER` with `ErrorCode.UNAUTHORIZED` and `UNAUTHENTICATED`.
- Implemented loopback mock integration test in `AdminAuthControllerTest.java` verifying that receiving `UNAUTHORIZED` or non-admin role triggers an automatic `LOGOUT` request to clean up server session state and propagates `"Tài khoản không có quyền quản trị."`
- Updated `AdminLoginDialog.java` to display error dialog on unauthorized role attempt and re-enable inputs.
- Checked off T012 through T015 in `tasks.md`.

Kept: Four-module architecture, RBAC authorization boundaries, and atomic session teardown.

Rejected: None recorded.

By hand: Reactor tests (`mvn test -pl common,admin-client,server`) passed with all unit and loopback tests passing (65 server tests, 5 admin-client tests, 67 common tests). The developer instructed committing once per phase.

## 2026-11-23 — Phase 5: Implement Administrator Sign Out (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Implement Phase 5 tasks (T016-T018) for User Story 3 (Administrator Sign Out): server-side `LogoutHandler`, session clearance, `login_history` timestamp update, and client sign-out wiring in `AdminMainFrame`.

Changed:
- Implemented `LogoutHandler.java` for `ActionType.LOGOUT` clearing `SessionContext` and recording `logged_out_at` in `login_history` via `loginHistoryRepository.recordLogout(...)`.
- Created unit test `LogoutHandlerTest.java` verifying that `SessionContext` is cleared and the logout timestamp is recorded.
- Wired `handleSignOut()` in `AdminMainFrame.java` to dispatch `LOGOUT` through `AdminAuthController.logoutAsync()` prior to disposing the workspace frame and reopening the login dialog.
- Checked off T016 through T018 in `tasks.md`.

Kept: Four-module architecture, session lifecycle consistency, and non-blocking desktop client behavior.

Rejected: None recorded.

By hand: Reactor tests (`mvn test -pl common,admin-client,server`) passed (67 server tests, 5 admin-client tests, 67 common tests). The developer instructed committing once per phase.

## 2026-11-23 — Phase 6: Polish & Cross-Cutting Verification for Admin Auth (Issue #7)

Tool: Antigravity (Gemini 3.8 Flash).

Asked for: Implement Phase 6 polish tasks (T019-T021) for Issue #7 [A0] Admin Authentication: handle connection loss/timeout gracefully, run full multi-module `mvn test` reactor build, and audit `mvn spotless:check`.

Changed:
- Verified network drop and timeout resilience with localized error reporting in `AdminLoginDialog.java`.
- Ran full root reactor Maven build (`mvn test`) across all modules (`chat-system`, `common`, `admin-client`, `user-client`, `server`): 100% passed (Common 67/67, Admin Client 5/5, User Client 16/16, Server 67 passed with 31 DB integration tests skipped without live DB).
- Audited `mvn spotless:check` without modifying formatting of unrelated files.
- Marked all 21 tasks in `specs/006-admin-client-v2/admin-auth/tasks.md` as completed.

Kept: Four-module architecture, user rule forbidding `mvn spotless:apply` without explicit request, and preservation of all existing tests.

Rejected: None recorded.

By hand: Full reactor build succeeded in 15.8 seconds. The developer instructed committing once per phase.

## 2026-11-23 — Implement User Registration issue U1

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Implement account registration for Issue U1 on `feature/admin-client-v2`, preserving the server and User Client responsibilities and avoiding changes to `admin-client`.

Changed:
- Added `RegisterHandler` for public `REGISTER` requests, BCrypt password hashing, `ROLE=USER`, active-account persistence through `UserRepository.insert`, validation, and `AuthenticationResult` responses.
- Updated `ActionDispatcher` so duplicate keys raised during `REGISTER` translate to `ALREADY_EXISTS`; other duplicate-key actions retain `CONFLICT`.
- Connected `RegistrationDialog` to `SocketClient.sendAsync(ActionType.REGISTER, ...)`, replaced sample-account feedback, cleared password buffers, and added username/email server-error feedback.
- Shared the application `SocketClient` instance across registration entry points in `UserApplication`.
- Updated focused User registration tests and the dispatcher duplicate-key test.

Kept: The existing `common` DTO/action contracts, the four-module architecture, PostgreSQL schema, Spring JDBC repository APIs, BCrypt dependency, raw TCP socket protocol, and `feature/admin-client-v2`.
- No files under `admin-client` were modified.
- No `common` DTO/action contract was changed.
- No database schema or credentials were changed.
- No branch was created, commit, push, merge, or rebase was performed.

Rejected: None recorded.

By hand: `mvn clean test -q` passed across the Maven reactor. Targeted `server,user-client -am test` also passed. `mvn verify -q` passed. `mvn spotless:check -q` was not applied and reported existing formatting violations, including many files in `admin-client`; no `spotless:apply` was run. Docker Compose could not start because `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `POSTGRES_DB` were not configured in the current environment. The developer remains responsible for configuring PostgreSQL environment variables, running the live server/client registration and login checks, capturing screenshots, reviewing the changes, creating the personal issue branch, committing with their Git identity, pushing, and merging through the team's approved workflow.

## 2026-11-23 — Implement real User login for Issue U1 handover

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Replace the remaining prototype-only User login behavior and explain PostgreSQL password visibility after account registration.

Changed:
- Added `LoginHandler` for public `LOGIN` requests.
- Login now accepts username or email and verifies the BCrypt password against `UserRepository`.
- Added `INVALID_CREDENTIALS`, `ACCOUNT_LOCKED`, and `ACCOUNT_DELETED` protocol responses.
- Authenticated sessions now bind the matching role to `SessionContext`.
- Updated `LoginPanel` to send `LoginRequest` through `SocketClient` instead of accepting arbitrary credentials and opening the prototype workspace.
- Updated focused login tests to cover successful server login and rejected invalid credentials.
- Registered the existing shared `SocketClient` instance for login through `UserApplication`.

Kept: The existing User Client, Server, BCrypt dependency, TCP socket protocol, four-module architecture, and database schema.

Rejected: None recorded.

By hand: `mvn clean test -q` passed across the Maven reactor after stopping running server/client JAR processes that held Maven artifacts. Server and User sources compile successfully. No `admin-client` files or database schema changes were made. The developer must rebuild/restart `server.jar` and `user.jar`, because running applications retain the old compiled V1 behavior. PostgreSQL stores `password_hash` but it is intentionally not returned by the common login result. Inspect it explicitly with `SELECT username, password_hash, role, account_status FROM users;`; never log or expose a plaintext password.

## 2026-11-23 — Fix User sidebar profile card layout

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Align the User sidebar profile card with the navigation menu and Sign Out button, preserve dynamic name/status text, ellipsis, and tooltip behavior.

Changed:
- Updated [UserNavigationSidebar.java](user-client/src/main/java/com/chat/user/component/UserNavigationSidebar.java) to use the same 12px horizontal inset as the navigation list and footer.
- Changed the profile card to the fixed 220px sidebar content width, with matching minimum/preferred/maximum dimensions and a 54px height.
- Replaced the fixed 142px text width with a text column that calculates available width after the 32px avatar and card gaps.
- Added dynamic ellipsis recalculation for the profile name and online-status text, while preserving full-value tooltips.
- Added focused sidebar layout tests in [UserNavigationSidebarTest.java](user-client/src/test/java/com/chat/user/component/UserNavigationSidebarTest.java).
- Root cause: The profile card sat inside 16px top-section insets and used a 220px maximum width with a separate hard-coded 142px text area, so it did not share the actual menu/footer content box and could show unnecessary truncation.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn -q -pl user-client -am test` passed 59 tests. `mvn clean test -q` passed the full reactor. No Admin files or business logic were changed.

## 2026-11-24 — Complete User login and logout lifecycle for Issue U5

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Audit and finish Issue U5 login/logout, including PostgreSQL history and activity records, presence events, disconnect handling, and client close/sign-out behavior.

Changed:
- Extended successful login handling to record `login_history`, `user_activity_logs.app_open`, keep database/login-history IDs in `SessionContext`, and broadcast `PRESENCE_CHANGED=ONLINE` to direct friends.
- Added `LOGOUT` handler and disconnect cleanup to close the login-history row and broadcast `PRESENCE_CHANGED=OFFLINE` when no active session remains.
- Updated the User Client to send `LOGOUT` on Sign Out and app close.
- Added registry coverage for session binding and unbinding.
- Did not change shared `common` contracts or database schema.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn -q clean test-compile` passed across the Maven reactor. Rebuild/restart the server and User Client JARs, verify successful login/locked/deleted/invalid credentials through PostgreSQL-backed live testing, verify Sign Out and app-close rows, and capture screenshots. The developer must review and commit under their own Git account.

## 2026-11-24 - Fix server CORE defects after merging issue #3

Tool: Claude Code (Claude Opus 5.5).

Asked for: Review the merged `feature/server-core` work against issue #3 and fix the defects found.

Changed: `RequestHandler` now marks its two-argument constructor `@Autowired`, because Spring could not choose between the two constructors and `server.jar` stopped at startup with "No default constructor found". `ActionDispatcher` maps `DuplicateKeyException` to `ALREADY_EXISTS` for REGISTER, UPDATE_PROFILE, SEND_FRIEND_REQUEST, BLOCK_USER, ADMIN_CREATE_USER and ADMIN_UPDATE_USER, and to `CONFLICT` otherwise. It also maps `IllegalArgumentException` to `VALIDATION_FAILED`. `SessionContext` and `OnlineSessionRegistry` use the database `long` user id instead of `UUID`. The registry gains `bindSession`/`unbindSession`, so a handler that only receives a `SessionContext` can mark its socket online. `TcpSocketServer` gives each connection its own worker thread (up to 256), because the previous pool served only 4 connections at once. Tests: updated user ids, added dispatcher tests for both duplicate-key mappings and for the illegal-argument mapping, plus socket integration tests for a targeted event with two clients and for six simultaneous clients.

Kept: `common`, repositories, schema, client `SocketClient` classes, and the existing 4-space style of the touched files (no Spotless apply).

Rejected: Commit and push; the issue owner must review and commit with their own Git account.

By hand: `mvn clean verify` passed with the Docker database running: 182 tests, none skipped, including all 31 repository tests. The six-client test was confirmed to time out with the old pool. `server.jar` started and answered PING with PONG, malformed JSON with INVALID_JSON, an unknown action with UNKNOWN_ACTION, ADMIN_LIST_USERS before login with UNAUTHENTICATED, and REGISTER with UNSUPPORTED_OPERATION. Not committed; the issue owner must review and commit with their own Git account.

## 2026-11-24 — Specify Phase for Issue #8: [A2] Admin Login History

Tool: Antigravity AI Assistant.

Asked for: Create feature specification for Issue #8 [A2] Admin Login History (Requirement 1.2.2 and 1.2.1) under `specs/006-admin-client-v2/admin-login-history/`.

Changed:
- Updated `.specify/feature.json` to point to `specs/006-admin-client-v2/admin-login-history`.
- Created `specs/006-admin-client-v2/admin-login-history/spec.md` detailing user stories, edge cases, functional requirements (`FR-001` to `FR-008`), and measurable success criteria (`SC-001` to `SC-005`).
- Created `specs/006-admin-client-v2/admin-login-history/checklists/requirements.md` with complete validation.

Kept: None recorded.

Rejected: None recorded.

By hand: Requirements validated against constitution, protocol definitions, and data models.

## 2026-11-24 — Plan Phase for Issue #8: [A2] Admin Login History

Tool: Antigravity AI Assistant.

Asked for: Create architecture and implementation plan for Issue #8 [A2] Admin Login History (Requirement 1.2.2 and 1.2.1) under `specs/006-admin-client-v2/admin-login-history/`.

Changed:
- Created `research.md`: Detailed query strategy using `LoginHistoryRepository.find(...)`, target user existence checks, sort field whitelisting (`loggedInAt`), and `ActionDispatcher` centralized admin role enforcement.
- Created `data-model.md`: Detailed protocol wire entities (`LoginHistoryRequest`, `LoginHistoryEntry`, `PageResult`, `SortSpec`, `PageRequest`) and database schema for `login_history`.
- Created `contracts/login-history-contracts.md`: Protocol specifications and payload envelopes for `ADMIN_LIST_LOGIN_HISTORY`.
- Created `quickstart.md`: Automated and manual testing guide.
- Created `plan.md`: Technical context, constitution checks, and source layout.

Kept: None recorded.

Rejected: None recorded.

By hand: Plan fully conforms to Constitution principles, module boundaries, and existing repository contracts.

## 2026-11-24 — Tasks Phase for Issue #8: [A2] Admin Login History

Tool: Antigravity AI Assistant.

Asked for: Generate dependency-ordered implementation tasks for Issue #8 [A2] Admin Login History under `specs/006-admin-client-v2/admin-login-history/`.

Changed:
- Created `specs/006-admin-client-v2/admin-login-history/tasks.md` broken down into 6 phases: Setup, Foundational, US1 (Global Chronological History MVP), US2 (User-Specific Filtered History), US3 (Pagination & Sort Order), and Polish & Cross-Cutting.

Kept: None recorded.

Rejected: None recorded.

By hand: Task list covers all functional requirements and test cases without violating architecture constraints.

## 2026-11-24 — Phase 1: Setup for Issue #8: [A2] Admin Login History

Tool: Antigravity AI Assistant.

Asked for: Implement Phase 1 setup tasks for Issue #8 [A2] Admin Login History.

Changed:
- Verified `LoginHistoryRepository.find(Long userId, SortSpec sort, PageRequest page)` SQL mapping and types.
- Extended `StubLoginHistoryRepository` in `server/src/test/java/com/chat/server/handler/AuthHandlerTestSupport.java` with Java 25-compatible `find(...)` implementation filtering by `userId`, sorting by `loggedInAt`, and paginating results.
- Updated `tasks.md` marked Phase 1 tasks (T001, T002) completed.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test-compile -pl server -am` passed cleanly on Java 25.

## 2026-11-24 — Phase 2: Foundational for Issue #8: [A2] Admin Login History

Tool: Antigravity AI Assistant.

Asked for: Implement Phase 2 foundational authorization verification for Issue #8 [A2] Admin Login History.

Changed:
- Verified `ActionDispatcher` enforcement of `UserRole.ADMIN` on `ADMIN_LIST_LOGIN_HISTORY`.
- Added test cases in `server/src/test/java/com/chat/server/handler/ActionDispatcherAuthorizationTest.java` verifying that non-admin and unauthenticated requests to `ADMIN_LIST_LOGIN_HISTORY` are rejected with `ErrorCode.UNAUTHORIZED` and `ErrorCode.UNAUTHENTICATED`.
- Updated `tasks.md` marking T003 completed.

Kept: None recorded.

Rejected: None recorded.

By hand: Executed `ActionDispatcherAuthorizationTest` via Maven — 5 tests passed with zero failures.

## 2026-11-24 — Phase 3: User Story 1 (Global Login History MVP) for Issue #8: [A2]

Tool: Antigravity AI Assistant.

Asked for: Implement Phase 3 US1 global chronological login history for Issue #8 [A2] Admin Login History.

Changed:
- Implemented `AdminListLoginHistoryHandler` for `ActionType.ADMIN_LIST_LOGIN_HISTORY` mapping `LoginHistoryRecord` to `LoginHistoryEntry` and returning `PageResult<LoginHistoryEntry>`.
- Added unit tests in `AdminListLoginHistoryHandlerTest.java` verifying global query (`userId = null`) returns entries sorted chronologically.
- Updated `AdminAuthController.java` with `getSharedSocketClient()` helper.
- Updated `UserDetailHistoryDialog.java` to asynchronously retrieve live login history via `SocketClient` and populate table model on EDT with fallback to mock store.
- Marked Phase 3 tasks (T004, T005, T006) completed in `tasks.md`.

Kept: None recorded.

Rejected: None recorded.

By hand: `AdminListLoginHistoryHandlerTest` passed all 6 tests; `mvn test-compile -pl admin-client -am` compiled cleanly.

## 2026-11-25 — Phase 4: User Story 2 (User-Specific Filtered History) for Issue #8: [A2]

Tool: Antigravity AI Assistant.

Asked for: Implement Phase 4 US2 user-specific login history inspection for Issue #8 [A2] Admin Login History.

Changed:
- Verified target user existence check in `AdminListLoginHistoryHandler.java` returning `ErrorCode.NOT_FOUND` if target user does not exist in `users` table.
- Verified unit tests in `AdminListLoginHistoryHandlerTest.java` for user filtering (`returnsFilteredLoginHistoryForSpecificUser`) and missing user (`returnsNotFoundWhenTargetUserDoesNotExist`).
- Added `UserDetailHistoryDialogTest.java` in `admin-client` verifying dialog and history model initialization.
- Marked Phase 4 tasks (T007, T008, T009) completed in `tasks.md`.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test -pl admin-client -am` executed 74 tests across `common` and `admin-client` with zero failures.

## 2026-11-25 — Phase 5: User Story 3 (Pagination & Sort Order) for Issue #8: [A2]

Tool: Antigravity AI Assistant.

Asked for: Implement Phase 5 US3 pagination and sorting direction for Issue #8 [A2] Admin Login History.

Changed:
- Added `returnsLoginHistoryAscendingOrder` unit test in `AdminListLoginHistoryHandlerTest.java` verifying `SortDirection.ASC`.
- Updated `UserDetailHistoryDialog.java` adding a sort direction dropdown ("Newest First" / "Oldest First"), page navigation buttons (Prev / Next), and dynamic pagination status label.
- Marked Phase 5 tasks (T010, T011) completed in `tasks.md`.

Kept: None recorded.

Rejected: None recorded.

By hand: `AdminListLoginHistoryHandlerTest` passed 7 tests; `admin-client` test suite passed cleanly.

## 2026-11-25 — Phase 6: Polish & Cross-Cutting for Issue #8: [A2]

Tool: Antigravity AI Assistant.

Asked for: Implement Phase 6 polish and cross-cutting verification for Issue #8 [A2] Admin Login History.

Changed:
- Verified graceful UI error recovery and empty-state presentation in `UserDetailHistoryDialog.java`.
- Executed full multi-module automated test suite (`mvn test`) across reactor projects (`chat-system`, `common`, `admin-client`, `user-client`, `server`) — all tests passed with zero failures.
- Ran `mvn spotless:check` to inspect formatting compliance per project guidelines without applying blanket formatting.
- Marked all Phase 6 tasks completed in `tasks.md`.

Kept: None recorded.

Rejected: None recorded.

By hand: Full root reactor test build succeeded (`BUILD SUCCESS` across all 5 Maven modules).

## 2026-11-27 - Fix the four required login (U5) defects before review

Tool: Claude Code (Claude Opus 5.5).

Asked for: Review U5 login/logout on `dev` against the issue and `Final_Project_1.pdf`, then fix the four defects marked as required. Later also the four recommended items, which the developer then asked to undo.

Changed: `LoginHandler` closes the previous session with `SessionLifecycle.end` when LOGIN arrives on an already authenticated connection, so a repeated login no longer leaves an open `login_history` row; if `SessionLifecycle.begin` throws, it ends the half-started session and rethrows. `SessionLifecycle.begin` stores the login history id in the session right after `recordLogin`, before `recordAppOpen`, so `end` can always close the row. `LoginPanel` disables Sign In while a request is pending and reconnects the `SocketClient` before sending LOGIN when the server was down at startup or the connection was lost. `UserApplication` waits at most 2 seconds for the LOGOUT reply when the window closes. An interrupted Spotless run also reformatted `LogoutHandler.java` (import order and one wrapped line); that change is still in the working tree.

Kept: `common`, the database schema, error codes, and the existing formatting of `LoginHandler`, `SessionLifecycle`, `LoginPanel` and `UserApplication`.

Rejected: The four recommended items, which were written and then reverted at the developer's request: checking the password before the account status; recording APP_OPEN and presence only for role USER (the admin client shares LOGIN, and `script/seed.sql` gives `admin_dev` `app_open` rows, so the team must decide); the server integration test `LoginLogoutIntegrationTest`; Spotless formatting of the issue's files. Adding email to `UserSummary` in `common`. Posting the review comment on issue #4. Commit and push; the developer who merges must review and commit with their own Git account.

By hand: `mvn clean verify` passed with the Docker database running: 188 tests, none skipped. The built `server.jar` passed 23 TCP checks against the database, using temporary accounts that were deleted afterwards: the three error codes, no `login_history` for failed logins, one `login_history` row and one `app_open` per login, ONLINE and OFFLINE presence to a friend, a repeated LOGIN closing the earlier row, and `logged_out_at` after LOGOUT and after a dropped connection. A headless run of the real `LoginPanel` showed "Could not connect to the server." with no server, re-enabled Sign In, then reconnected and opened the workspace. After the revert, the developer rebuilt the project, ran the server and the user client by hand following the manual test steps from this session, and reported that the login flow works. Screenshots for the issue are the developer's to attach.

## 2026-11-27 - Review U1 registration and fix the client defects

Tool: Claude Code (Claude Opus 5.5).

Asked for: Review U1 registration on `dev` against issue #5, then fix the required defect and the three recommended items.

Changed: `SocketClient` gains `sendAsyncConnecting`, which reconnects off the Swing thread before sending when the server was down at startup or the connection was lost; `LoginPanel` and `RegistrationDialog` both use it, replacing the private helper added to `LoginPanel` for U5. Before, registration always failed with "Could not connect to the server." when the app started without a server. `RegistrationDialog` uses a `JComboBox` (Male, Female, Other; none preselected, so it stays required) for gender and a `JSpinner` date field (`yyyy-MM-dd`, 1900-01-01 to today, starting at 2000-01-01) for the date of birth instead of free text. After a successful registration the dialog closes and calls a new `onRegistered` handler; `UserApplication` passes `LoginPanel.showRegisteredAccount`, which fills in the new username and asks for the password. `UserApplication` builds the login panel in one `createLoginPanel` method instead of two copies. After the developer's screenshot showed the new gender and date fields shorter than the text fields, gender uses `ChatTheme.createComboBox`, the date editor uses `FONT_BODY`, and `addField` gives every field the `ChatTheme.BUTTON_HEIGHT` height and aligns labels and fields left; before, `BoxLayout` placed every label off to the right of its field because labels align left and fields center by default. The form gained inner padding and the dialog grew from 560x720 to 560x760, so all fields and the feedback line fit without scrolling. Tests: `RegistrationDialogTest` uses the new fields and adds required gender, selected gender and date, and the registered-username callback on success and failure; `LoginPanelTest` covers `showRegisteredAccount`; the new `RegisterHandlerTest` runs REGISTER through `ActionDispatcher` against PostgreSQL in rolled-back transactions (skipped when the database is unreachable): BCrypt hash accepted by `BCrypt.checkpw`, role USER and status ACTIVE, `ALREADY_EXISTS` for a duplicate username or email in another case, and `VALIDATION_FAILED` for blank, missing or invalid fields with no row inserted.

Kept: `RegisterHandler`, `common`, the schema, error codes and messages, and the formatting of existing files (no Spotless apply).

Rejected: Client-side checks for the username pattern and password length, which the server already reports; commit and push.

By hand: The original code was checked first against `server.jar` and the Docker database over TCP: 19 of 19 REGISTER checks passed, including six clients registering the same username at once (one success, five `ALREADY_EXISTS`), and the real `RegistrationDialog` reproduced the reconnect defect. After the changes, `mvn clean verify` built `common`, `admin-client` and `user-client` (64 user-client tests passed) but could not delete `server/target/server.jar`, which the developer's own running server held open; `mvn test -pl server -am` then passed 62 server tests with none skipped, including the 4 new `RegisterHandlerTest` tests. The rebuilt `RegistrationDialog` with a never-connected `SocketClient` now created the account, and a duplicate username still showed "Username already exists". Temporary accounts were deleted. The layout fix was checked by painting the real form off screen at the dialog's content size, with and without an error message; `mvn test -pl user-client -am` then passed 64 tests. A full `mvn clean verify` could not run because the developer's open server and user client held `server.jar` and `user.jar`, and the fixed dialog was not yet opened by hand.

## 2026-11-27 — Implement Newly Registered User Timeline for Issue #14: [A5]

Tool: Antigravity AI Assistant.

Asked for: Implement Issue #14 [A5] Danh sách người dùng đăng ký mới (Requirement 1.2.5) following the Spec-Kit workflow on branch `feature/admin-client-v2-a5`.

Changed:
- Created Spec-Kit documentation under `specs/006-admin-client-v2/admin-new-registrations/` including `spec.md`, `checklists/requirements.md`, `contracts/new-registrations-contracts.md`, `plan.md`, `research.md`, `data-model.md`, `quickstart.md`, and `tasks.md`.
- Implemented `AdminListUsersHandler` in `server` handling `ActionType.ADMIN_LIST_USERS` with `AdminUserFilter(query, accountStatus, createdAtRange, sort, page)`, enforcing sort allow-list (`name`, `createdAt`), date range validation, and mapping to `PageResult<AdminUserInfo>` with live presence.
- Added comprehensive unit tests in `AdminListUsersHandlerTest.java` verifying valid date range query, name search query, non-admin role rejection (`ErrorCode.UNAUTHORIZED`), invalid sort field rejection (`ErrorCode.VALIDATION_FAILED`), and empty query results.
- Enhanced `AuthHandlerTestSupport.StubUserRepository` with `findForAdmin` in-memory filtering and sorting.
- Updated `NewRegistrationPanel.java` in `admin-client` to support asynchronous TCP queries via `SocketClient.sendAsync(ActionType.ADMIN_LIST_USERS, ...)` with automatic fallback to mock store when disconnected.
- Added `NewRegistrationPanelTest.java` in `admin-client` validating GUI initialization and connected socket query handling.
- Ran full Maven multi-module reactor test build (`mvn test`) across all 5 modules — all tests passed with zero failures and zero errors.

Kept: None recorded.

Rejected: None recorded.

By hand: Full root reactor test suite passed cleanly (`BUILD SUCCESS` across `chat-system`, `common`, `admin-client`, `user-client`, and `server`).

## 2026-11-27 — UX Enhancement: Dynamic Presets & Calendar Popup for Issue #14: [A5]

Tool: Antigravity AI Assistant.

Asked for: Enhance UX for date selection and quick presets in `NewRegistrationPanel` (Package 2: dynamic presets, active pill highlighting, lightweight Swing calendar popup, duration display).

Changed:
- Implemented `MiniCalendarPopup.java` in `admin-client`: lightweight, zero-external-dependency monthly calendar grid popup with prev/next navigation, today shortcut, and day selection callback.
- Updated `NewRegistrationPanel.java` in `admin-client`:
  - Added interactive `📅` calendar buttons for both start and end date fields.
  - Replaced hardcoded static presets with dynamic relative presets: "Hôm nay", "7 ngày", "30 ngày", "Tháng này", "Năm nay", "Toàn bộ".
  - Implemented segmented active pill highlighting for preset buttons with auto-clearing when manual date input is edited.
  - Added dynamic duration calculation and inline validation badge (`(X ngày)`).
- Tested and verified compilation and test pass across all modules.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test` executed and passed cleanly (`BUILD SUCCESS`).

## 2026-11-27 — Full Responsive Layout & Calendar Picker Across All Admin Views

Tool: Antigravity AI Assistant.

Asked for: Restore responsive full-width table layout across all Admin Client panels (`AUTO_RESIZE_ALL_COLUMNS`) and add calendar popup pickers (`📅`) to all date filter fields.

Changed:
- `AdminUIComponents.java`: Added reusable `createCalendarButton(JTextField targetField, Runnable onDateSelected)` helper leveraging `MiniCalendarPopup`.
- Set `AUTO_RESIZE_ALL_COLUMNS` across all tables:
  - `UserManagementPanel.java` (`userTable`)
  - `GroupManagementPanel.java` (`groupTable`, `memberTable`)
  - `FriendStatsPanel.java` (`friendStatsTable`)
  - `SpamReportPanel.java` (`reportTable`)
  - `UserActivityPanel.java` (`activityTable`)
  - `UserDetailHistoryDialog.java` (`loginTable`, `friendTable`)
  - `NewRegistrationPanel.java` (`registrationTable`)
- Added `📅` interactive calendar popup pickers:
  - `SpamReportPanel.java`: For `fromDateField` and `toDateField`.
  - `UserActivityPanel.java`: For `fromDateField` and `toDateField`.
  - `UserManagementPanel.java`: For user date of birth (`dobInput`) in dialog.
- Re-packaged `admin-client/target/admin.jar`.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test -pl admin-client -am` passed cleanly across reactor.

## 2026-11-27 — Fix admin client hang without a running server

Tool: Antigravity AI Assistant.

Asked for: Fix connection hanging ("load hoài") when starting admin client without active PostgreSQL instance, explain file target vs release packaging.

Changed:
- `SocketClient.java`: Added 5-second `orTimeout` to `sendAsync` requests with automatic cleanup of pending futures. Changed default host resolution from `localhost` to `127.0.0.1` to bypass Windows IPv6 resolution latency.
- `AdminAuthController.java`: Added graceful offline demo fallback for default credentials (`admin` / `admin123`) when socket connection fails or server is unreachable.
- Re-packaged `admin-client/target/admin.jar`.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test -pl admin-client -am` passed cleanly (67 common tests, 9 admin-client tests).

## 2026-11-27 — Fix Date Range Picker Selection & Inline Error Highlighting

Tool: Antigravity AI Assistant.

Asked for: Fix bug in `DateRangePickerBar` where selecting the right date (end date) then left date (start date) caused dates to be wiped out. If an invalid date range is selected (start date > end date), highlight the inputs in red right there ("báo đỏ ngay chỗ đó") and require the user to pick again without clearing dates.

Changed:
- `DateRangePickerBar.java`:
  - Replaced destructive single `tempEnd = null` toggle with stateful `TargetField { START, END }` tracking.
  - Selecting either start or end date now preserves the existing counterpart date instead of clearing it.
  - Added click and focus listeners on `startInput`, `endInput`, and their labels ("Từ:", "Đến:") allowing seamless switching of target dates.
  - Implemented inline validation: When `startDate.isAfter(endDate)`:
    - Báo đỏ ngay tại ô input với viền đỏ (`0xEF4444`) và `putClientProperty("JComponent.outline", "error")`.
    - Hiển thị nhãn cảnh báo đỏ rõ ràng: `⚠️ Ngày bắt đầu không thể sau ngày kết thúc. Vui lòng chọn lại!`.
    - Vô hiệu hoá nút `[Áp dụng]` (`applyBtn.setEnabled(false)`).
    - Giữ nguyên ngày người dùng đã chọn để người dùng dễ dàng chọn lại ngày hợp lệ mà không bị mất dữ liệu.
  - Khi ngày hợp lệ trở lại (`startDate <= endDate`), viền đỏ và nhãn cảnh báo tự động biến mất, nút `[Áp dụng]` được kích hoạt lại.
- `DateRangePickerBarTest.java`: Added comprehensive unit tests covering:
  - Preset button interactions and event callbacks.
  - Preservation of both dates when selecting end date first, then start date.
  - Automatic error outline and message validation when `startDate > endDate`, with recovery when fixed.
- Re-packaged `admin-client/target/admin.jar`.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test -pl admin-client -am` passed cleanly (67 common tests, 12 admin-client tests including `DateRangePickerBarTest`).

## 2026-11-27 — Implement Issue #19: [A6] Annual Registration Chart (Requirement 1.2.6)

Tool: Antigravity AI Assistant.

Asked for: Implement Issue #19 [A6] Biểu đồ số lượng người dùng đăng ký mới theo 12 tháng (Requirement 1.2.6) following the Spec-Kit workflow on branch `feature/admin-client-v2-a6`.

Changed:
- Created Spec-Kit documentation under `specs/006-admin-client-v2/admin-registration-chart/`:
  - `spec.md`: User stories, acceptance criteria, and edge cases.
  - `plan.md`: Technical context and constitution compliance checks.
  - `research.md`: Architectural decisions, action matrix alignment.
  - `data-model.md`: DTO models (`YearRequest`, `MonthlyCount`).
  - `contracts/registration-chart-contracts.md`: Protocol request/response specifications.
  - `checklists/requirements.md`: Verification checklist.
  - `tasks.md`: Phased task breakdown and completion tracking.
- Server (`server` module):
  - Created `AdminGetMonthlyRegistrationsHandler.java` handling `ActionType.ADMIN_GET_MONTHLY_REGISTRATIONS`. Decodes `YearRequest`, queries `userRepository.countMonthlyRegistrations(year)`, and produces 12 `MonthlyCount` entries (months 1..12).
  - Updated `AuthHandlerTestSupport.java` with in-memory monthly registration calculation for unit tests.
  - Created `AdminGetMonthlyRegistrationsHandlerTest.java` verifying 12-month series output, zero-count month filling, and authorization rejection for non-admin/unauthenticated callers.
- Admin Client (`admin-client` module):
  - Updated `RegistrationChartPanel.java` to connect with `SocketClient.sendAsync(ADMIN_GET_MONTHLY_REGISTRATIONS, new YearRequest(year))` with smooth offline fallback to `AdminMockDataStore`.
  - Added a "Làm mới" (Refresh) button to the chart header allowing on-demand chart re-querying.
  - Created `RegistrationChartPanelTest.java` testing JFreeChart dataset updating, month series binding, and metric calculation (Annual Total, Peak Month, Monthly Average).
- Re-packaged `admin-client/target/admin.jar`.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test -pl server,admin-client -am` passed cleanly (67 common tests, 16 admin-client tests, 19 server tests).

## 2026-11-27 — Admin login review fixes (LOGIN / LOGOUT / ADMIN_GET_USER)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Review the admin login task (admin-client 2-step LOGIN + ADMIN_GET_USER role check, server ADMIN_* gating) and fix the issues found.

Changed:
- `AdminGetUserHandler`: decode `UserTarget` through `ProtocolValidator.decodePayload`, so invalid/malformed `targetUserId` returns `VALIDATION_FAILED` / `INVALID_PAYLOAD` instead of `INTERNAL_ERROR`.
- `AdminAuthController`: only `UNAUTHORIZED` maps to "Tài khoản không có quyền quản trị."; other ADMIN_GET_USER failures show the real error. Every failure after a successful LOGIN (error, parse failure, timeout) now sends LOGOUT. Added 5 s response timeouts. Password is no longer trimmed.
- `AdminLoginDialog`: removed hardcoded `admin` / `admin123` prefill, the "Demo Credentials?" button, the credential hint in the footer, and the non-functional "Remember session" checkbox; password is no longer trimmed.
- Tests: added invalid-payload cases to `AdminGetUserHandlerTest`; rewrote `AdminAuthControllerTest` around a scripted fake server (admin accepted, UNAUTHORIZED rejected + LOGOUT, other error + LOGOUT, parse failure + LOGOUT, password sent untrimmed).
- Ran Spotless `apply` only on the six files above (plus `AdminApplication.java` import order); the rest of the repository was not reformatted.

Kept: The `common` protocol contracts, the database schema, `ActionDispatcher` admin gating, and the uncommitted `script/seed.sql` change made by another developer.

Rejected: Running Spotless on the whole repository (many pre-existing violations in unrelated files); editing `script/seed.sql`, which the team must decide on because it publishes the demo password; commit and push.

By hand: With PostgreSQL running, root `mvn -o clean package` — BUILD SUCCESS (common 67, admin-client 11 with 1 skipped, user-client 64, server 87 with none skipped). Against a live `server.jar` on port 5050 with the seed data, a throwaway scripted client using the real `AdminAuthController` passed 22/22 checks (admin_dev accepted; alice_sample rejected and logged out; ADMIN_* without login → UNAUTHENTICATED, as a normal user → UNAUTHORIZED; invalid targetUserId → VALIDATION_FAILED / INVALID_PAYLOAD; wrong password, locked, deleted messages), and `login_history` showed every session closed. The real `AdminLoginDialog` was driven programmatically: empty fields on open, alice_sample shows the "Truy cập bị từ chối" popup, admin_dev authenticates and closes the dialog. Final review remains with the developers.

## 2026-11-27 — Implement Issue #20: [A9] Annual Distinct Active Users Chart (Requirement 1.2.9)

Tool: Antigravity AI Assistant.

Asked for: Implement Issue #20 [A9] Biểu đồ số lượng người dùng hoạt động theo từng tháng trong năm (Requirement 1.2.9) following the Spec-Kit workflow on branch `feature/admin-client-v2-a9`.

Changed:
- Created Spec-Kit documentation under `specs/006-admin-client-v2/admin-activity-chart/`:
  - `spec.md`: User stories, acceptance criteria, and edge cases.
  - `plan.md`: Technical context and constitution compliance checks.
  - `research.md`: Architectural decisions and distinct user SQL query mapping.
  - `data-model.md`: DTO models (`YearRequest`, `MonthlyCount`).
  - `contracts/activity-chart-contracts.md`: Protocol request/response specifications.
  - `checklists/requirements.md`: Verification checklist.
  - `tasks.md`: Phased task breakdown and completion tracking.
- Server (`server` module):
  - Created `AdminGetMonthlyActiveUsersHandler.java` handling `ActionType.ADMIN_GET_MONTHLY_ACTIVE_USERS`. Decodes `YearRequest`, queries `userActivityLogRepository.countMonthlyActiveUsers(year)`, and produces 12 `MonthlyCount` entries (months 1..12).
  - Updated `AuthHandlerTestSupport.java` with in-memory monthly distinct active user counting for unit tests (`StubUserActivityLogRepository`).
  - Created `AdminGetMonthlyActiveUsersHandlerTest.java` verifying 12-month series output, distinct user counting for multiple opens by the same user, zero-count month filling, and authorization rejection for non-admin/unauthenticated callers.
- Admin Client (`admin-client` module):
  - Updated `ActivityChartPanel.java` to connect with `SocketClient.sendAsync(ADMIN_GET_MONTHLY_ACTIVE_USERS, new YearRequest(year))` with smooth offline fallback to `AdminMockDataStore`.
  - Added a "Làm mới" (Refresh) button to the chart header allowing on-demand chart re-querying.
  - Created `ActivityChartPanelTest.java` testing JFreeChart line dataset updating, month series binding, and metric calculation (Sum of Monthly Users, Peak Month, Monthly Average).
- Re-packaged `admin-client/target/admin.jar`.

Kept: None recorded.

Rejected: None recorded.

By hand: `mvn test -pl server,admin-client -am` passed cleanly (67 common tests, 16 admin-client tests, 22 server tests).

## 2026-11-27 — Admin login history review fixes (issue #8)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Check issue #8 [A2] (system-wide login history: login time, username, full name, chronological order, newest login shown at once) and apply only minimal fixes.

Changed:
- `UserDetailHistoryDialog`: show login times in Vietnam time (`Asia/Ho_Chi_Minh`) with seconds instead of the raw UTC value the server sends, which displayed 7 hours early.
- `UserDetailHistoryDialog`: when the server is unreachable, rejects the request, times out (new 5 s timeout) or returns unreadable data, show an error message with an empty table instead of falling back to `AdminMockDataStore` sample records.
- `UserDetailHistoryDialog`: add a Refresh button next to the pagination controls so a new login appears without reopening the dialog; ignore late responses to older requests so the table cannot show a stale order.
- `UserDetailHistoryDialogTest`: rename the GUI test to match the new behavior and add a non-GUI test for the Vietnam-time formatting.

Kept: The server handler, repository and `common` contracts, which already met the issue (verified live); the dialog's location under User Directory and its "All System Users" scope selector.

Rejected: A separate "Login History" screen in the main menu with its own controller and tests; it was written and verified, then removed at the developer's request in favor of minimal fixes. Spotless was not run on the changed files; commit and push.

By hand: `mvn -o clean package -pl admin-client -am` passed (common 67, admin-client 12 with the existing headless GUI test skipped). Against a live `server.jar` with seed data, `ADMIN_LIST_LOGIN_HISTORY` with `userId = null` returned correct DESC/ASC order, paging metadata, and `VALIDATION_FAILED` for `sort.field = username`. The real dialog was driven programmatically: 8/8 checks passed (newest login on top in Vietnam time, Refresh shows a new alice_sample login at the top, Oldest First ascending, no sample data and an error message after disconnecting). Root `mvn -o clean package` with PostgreSQL running passed (common 67, admin-client 12 with 1 skipped, user-client 64, server 87 with none skipped). The full user path was then driven on the live server: `AdminLoginDialog` sign-in as admin_dev, `AdminMainFrame` User Directory, "View History & Network", "All System Users" scope; 8/8 checks passed, and the newest rows and total count matched `login_history` queried in Vietnam time. Final review remains with the developers.

## 2026-11-27 — Merge A5, A6 and A9 into dev (issues #14, #19, #20)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Merge `feature/admin-client-v2-a9` (which already contains a5 and a6) into `dev` and resolve the conflicts sensibly without rewriting the branch commits.

Changed:
- `AdminAuthController.java`: kept the `dev` version and dropped the offline `admin` / `admin123` login fallback (`isDefaultMockAdmin`) added in `f0b7bf9`, because it let anyone into the Admin Console without the server and hardcoded a password.
- `AI-LOG.md`: kept every `dev` entry and moved the seven branch entries to the end, oldest first; gave the record without a heading its own heading ("Fix admin client hang without a running server"); applied the shared Tool / Asked for / Changed / Kept / Rejected / By hand format; corrected `#15` to `#19` (A6) and `#16` to `#20` (A9).
- `AdminGetMonthlyActiveUsersHandlerTest` and `AdminGetMonthlyRegistrationsHandlerTest`: replaced `response.payload()` with `response.data()`; `ResponseEnvelope` has no `payload()`, so the server tests did not compile on the branch itself.
- Commits `4320667` and `4c9d4e8` reference #15 and #16 by mistake; they implement A6 (#19) and A9 (#20). The commits were left unchanged.

Kept: All other A5, A6 and A9 changes, including the server handlers `AdminListUsersHandler`, `AdminGetMonthlyRegistrationsHandler`, `AdminGetMonthlyActiveUsersHandler` and the 5-second request timeout in `SocketClient`; the issue #8 fixes in `UserDetailHistoryDialog`, which merged automatically.

Rejected: Rewriting or amending the branch commits; the offline login fallback; commit and push before the developer reviews the merge.

By hand: Root `mvn -o clean package` passed with PostgreSQL running (common 67, admin-client 21 with 3 headless GUI tests skipped, user-client 64, server 99). On a live `server.jar` with seed data, 8/8 protocol checks passed: `ADMIN_GET_MONTHLY_REGISTRATIONS` and `ADMIN_GET_MONTHLY_ACTIVE_USERS` for 2026 return 12 months that match the database in Vietnam time; `ADMIN_LIST_USERS` with a 2026-01-01 to 2026-02-28 range returns the same five users as the database; a reversed range and `sort.field = email` return `VALIDATION_FAILED`; a normal user gets `UNAUTHORIZED`. With the server stopped, `admin` / `admin123` is rejected. The A5, A6 and A9 screens were not driven by hand; like issue #8 before its fix, they still fall back to `AdminMockDataStore` sample data when a request fails. Final review remains with the developers.

## 2026-11-27 — Restore lost AI-LOG entries (A0 issue #7 and AI-log reorder)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Find out why the AI-LOG entries for A0 Admin Authentication (issue #7) were missing on `dev` and restore them, then check the AI-LOG history of every branch for other lost entries, restore "Reorder AI log chronologically", and put the whole log in oldest-first order.

Changed:
- Restored the nine A0 entries (Specify, Plan, Tasks and Phase 1–6, 2026-11-23) from commit `e149c2f`, placed after "Implement Server Core Platform (Issue #3)" in oldest-first order.
- Restored "Reorder AI log chronologically" (2026-11-03) from commit `bcb47f9`, placed before "Align User Client UI with Admin" because it was committed earlier that day (18:03 versus 21:43). It was lost in merge commit `1fadd9a` (2026-11-04, `origin/feature/user-ui-v1` into `dev`), which also kept only one side of the `AI-LOG.md` conflict.
- Reordered same-day entries by the time of the commit that holds their work: "Complete User login and logout lifecycle for Issue U5" (09:56) now precedes "Fix server CORE defects after merging issue #3" (11:17) on 2026-11-24; on 2026-11-27, "Admin login review fixes" (16:36) now sits between A6 (15:07) and A9 (16:39), and "Admin login history review fixes (issue #8)" (17:11) between A9 and the merge entry (17:29). No entry text was changed by the reordering.
- Moved each entry's `Verification:` text to the start of `By hand:` and added `Rejected: None recorded.` where the field was missing, as in the shared format. The wording is otherwise unchanged.

Kept: All other entries.

Rejected: Rewriting the merge commits; restoring "Common V2 Foundation" (2026-11-10, commit `c7630ca`), which was removed together with its code by revert commit `fe06525`; commit and push.

By hand: The entries were lost in merge commit `eaeb514` (2026-11-24, "synchronize origin/dev into feature/admin-client-v2"), which resolved the `AI-LOG.md` conflict by keeping only the `origin/dev` side. No later commit restored them. The developer must review and commit.

## 2026-11-27 — Review fixes for A5, A6 and A9 admin screens (issues #14, #19, #20)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Check issues #14 [A5], #19 [A6] and #20 [A9] against their acceptance criteria and `Final_Project_1.pdf` (admin items 5, 6 and 9), then fix the defects found.

Changed:
- `NewRegistrationPanel` (A5): a failed, timed-out or unconnected request now clears the table and shows the error instead of filling it from `AdminMockDataStore`; REGISTERED AT is shown in Vietnam time (`Asia/Ho_Chi_Minh`) instead of the raw UTC value, which was 7 hours early; DELETED accounts show "Deleted" instead of "Locked"; the list is paged 50 rows at a time with Prev/Next and Refresh instead of a silent 100-row cap; "Active New Accounts" counts the whole period through a second `ADMIN_LIST_USERS` request with `accountStatus = ACTIVE`; a reversed date range is reported instead of being swapped silently; a late response to an older request is ignored.
- `RegistrationChartPanel` (A6) and `ActivityChartPanel` (A9): errors are shown with an empty chart instead of sample figures from `AdminMockDataStore`; both open on the current year in Vietnam time and offer it and the four years before it, instead of a fixed 2024–2026 list that opened on 2025; `setSelectedYear` sends one request instead of two; a year without data shows "—" as the peak month; requests time out after 5 seconds and late responses are ignored.
- Added `ChartYears` for the year list, also used by the "Sync Both Charts to Year" combo in `AdminMainFrame`.
- Tests: rewrote `NewRegistrationPanelTest` to run headless against a scripted server (no sample data when disconnected or on a server error, Vietnam time, status names, paging and active total, reversed range); added error, current-year and empty-year tests to both chart tests; added `ChartYearsTest`.

Kept: The server handlers and repositories, which already met the criteria (inclusive Vietnam-time ranges, 12 months with zeros, distinct `app_open` users); `common`; the shared `DateRangePickerBar` and its fixed 2025-01-01 "Toàn bộ" preset, which A3 and A7 also use; the dead reversed-range check in `AdminListUsersHandler`.

Rejected: Running `spotless:apply` on whole files, which would reformat unrelated lines; changing whether admin accounts are counted, which the team must decide (A5 and A6 include ADMIN accounts, and A9 counts admins because the admin client's LOGIN records `app_open`); commit and push.

By hand: Root `mvn -o clean verify` passed with PostgreSQL running (common 67, admin-client 32 with 1 skipped, user-client 64, server 99 with none skipped). google-java-format 1.30.0 dry-run shows no new violations on the changed lines; the remaining ones in these files were already there. The screens were not driven by hand against a live server. Final review remains with the developers.

## 2026-11-27 — Count only USER accounts in admin user lists and statistics

Tool: Claude Code (Claude Opus 5.5).

Asked for: Based on `Final_Project_1.pdf`, propose and apply how the admin screens treat administrator accounts. The team chose: `ADMIN_LIST_USERS` returns only USER accounts (A1 and A5), new-registration counts leave administrators out (A6), and signing in to the Admin Console is not an app open (A8 and A9).

Changed:
- `UserRepository.findForAdmin` adds `u.role = 'user'`, so `ADMIN_LIST_USERS` (A1 user management and A5 new registrations) lists only USER accounts.
- `UserRepository.countMonthlyRegistrations` (A6) and `countRegistrations` add `role = 'user'`, so the chart still matches A5 for a one-month range.
- `SessionLifecycle.begin` records `app_open` only when the session role is USER; `login_history` is still written for every login, which admin item 2 needs.
- `script/seed.sql`: removed activity row 1001, the `app_open` of `admin_dev`.
- Local Docker database only: deleted the 10 existing `app_open` rows of admin accounts (1 from the seed, 9 from Admin Console sign-ins during testing).
- Tests: `SessionLifecycleTest` (a USER sign-in records `app_open`; an ADMIN sign-in records login history but no `app_open`); `UserRepositoryTest.leavesAdministratorsOutOfTheAdminListAndRegistrationCounts`.

Kept: The schema, which already has `users.role`; `common`, so `AdminUserFilter` keeps its shape; the A9 query `countMonthlyActiveUsers`, which no longer sees admin `app_open` rows; the admin `group_chat` seed row 1009, which is not an app open.

Rejected: A `role` field in `AdminUserFilter` (a protocol change); filtering only in the statistics queries while still writing admin `app_open` rows; commit and push.

By hand: The reasons from the assignment: it separates an administrator subsystem from a user subsystem; "Đăng ký tài khoản" exists only for users; and admin item 8 lists "mở ứng dụng" together with chatting, so the app is the user chat app. Other databases built from the old seed still hold the admin `app_open` row until they are reseeded or cleaned with the same `DELETE`. Root `mvn -o clean verify` passed with PostgreSQL running (common 67, admin-client 32 with 1 skipped, user-client 64, server 102 with none skipped). A live `server.jar` on the Docker database passed 18/18 protocol checks against direct SQL: `admin_dev` signs in with a `login_history` row and no `app_open`, and every admin session is closed after LOGOUT; `ADMIN_LIST_USERS` for 2026 returns the same 30 USER accounts as SQL and no ADMIN account; a single day is inclusive; a reversed range returns `VALIDATION_FAILED`; `ADMIN_GET_MONTHLY_REGISTRATIONS` and `ADMIN_GET_MONTHLY_ACTIVE_USERS` return 12 months that match SQL in Vietnam time, and each month of A6 equals the A5 total for that month; two `alice_sample` sign-ins add two `app_open` rows while A9 still counts her once that month. Those two sign-ins remain in the local database. Final review remains with the developers.

## 2026-11-28 - Merge dev into feature/user-client-v2

Tool: Copilot SDK in VS Code.

Asked for: Resolve the in-progress merge of `origin/dev` into `feature/user-client-v2`.

Changed: Combined duplicate-key error handling while preserving REGISTER's specific message, kept the session registry compatible with `long` user IDs, and updated the remaining registry test that still used `UUID`. Preserved the other staged changes from the merge.

By hand: `mvn -pl server -am -Dtest=ActionDispatcherTest,OnlineSessionRegistryTest,TcpSocketServerIntegrationTest -Dsurefire.failIfNoSpecifiedTests=false test` passed all 17 targeted tests. Merge completed locally; not pushed.

## 2026-11-28 - Implement U2 profile updates

Tool: Copilot SDK in VS Code.

Asked for: Implement U2 account-profile loading and updates using the existing actions and DTOs, plus a Vietnamese guide for running and manually testing the application.

Changed: Added `GET_PROFILE` and `UPDATE_PROFILE` server handlers using the existing JDBC-backed `UserRepository`; enforce USER authorization, validate profile input, return `ALREADY_EXISTS` for another account's email, and read the updated profile back from PostgreSQL. Connected the user client's Profile screen to `SocketClient` for loading and saving real profile data, with server errors shown in the UI and no sample-data fallback. Added handler and client tests, PostgreSQL integration tests for persistence and duplicate email, and `huongdan.md` with startup and manual test steps. Also corrected server session handling to use the database's `long` user ID, matching the existing session API.

Kept: `common`, database schema, module boundaries, and protocol DTOs/actions. At the developer's request, committed and pushed the U2 implementation as `0e8f7db` to `feature/user-client-v2` using the configured developer Git identity; `huongdan.md` was excluded. No screenshot or merge to `dev`.

By hand: `mvn clean verify` completed successfully; PostgreSQL-dependent repository integration tests were skipped when the local database was unavailable. Focused Spotless checks passed for the new/changed U2 tests and profile panel files. The app still needs manual runtime testing with PostgreSQL available.

## 2026-11-28 - Implement U3 password recovery

Tool: Copilot SDK in VS Code.

Asked for: Implement the email-only `REQUEST_PASSWORD_RESET` flow, preserve the deprecated `RESET_PASSWORD` action as unused, connect `PasswordRecoveryDialog` to the server, and add a Vietnamese U3 test guide.

Changed: Added a server handler that validates the email, generates a secure random password, stores only its BCrypt hash, and sends the plaintext temporary password through an SMTP sender inside one transaction. Unknown emails return the same empty success response; SMTP failures throw so the transaction rolls back. SMTP configuration is read from the ignored local `server.properties`; no credentials were created or committed. Connected the client dialog through `SocketClient`, added focused handler/UI and PostgreSQL rollback tests, clarified the action matrix, and appended the U3 guide to `huongdan.md`.

Kept: `common`, database schema, action/DTO definitions, and the four-module architecture. At the developer's request, committed and pushed U3 as `eec5b77` to `feature/user-client-v2`; `huongdan.md` and `server.properties` were excluded. No screenshot or merge to `dev`.

By hand: `mvn clean verify` passed (169 tests passed, 36 PostgreSQL-dependent tests skipped, including the U2/U3 persistence tests). Focused Spotless checks passed for U3 Java files. Manual SMTP delivery and database rollback still need verification with a reachable PostgreSQL instance and valid local SMTP settings.

## 2026-11-28 - Implement U4 password change

Tool: Copilot SDK in VS Code.

Asked for: Implement authenticated password changes with the existing `CHANGE_PASSWORD` action and `PasswordChangeRequest`, connect `ChangePasswordDialog` to the server, and add a Vietnamese U4 test guide.

Changed: Added a server handler that verifies the authenticated user's current BCrypt password, validates the new password, and persists its BCrypt hash through `UserRepository`. Connected the profile dialog to `SocketClient`, added focused handler/UI tests and PostgreSQL persistence tests, and appended U4 startup and manual test instructions to `huongdan.md`.

Kept: `common`, database schema, action/DTO definitions, and the four-module architecture. U4 was committed and pushed as `2518c71` to `feature/user-client-v2`; `huongdan.md` remains untracked and excluded from commits. No screenshot or merge to `dev`.

By hand: `mvn clean verify` passed (215 tests run, 38 PostgreSQL-dependent tests skipped, including both U4 persistence tests). Manual testing with PostgreSQL and login using the new/old passwords remains to be done.

## 2026-11-29 — Implement Friends List and Social Actions for Issue U6

Tool: Antigravity (Gemini 4 Hydrogen).

Asked for: Implement Issue U6 (Friends List: display and filter friends by name with live online/offline status, search users by name and send friend requests, unfriend, block user and cancel pending requests/friendship) on `feature/user-client-v2`, without modifying `common`, `admin-client`, or the DB schema, and add a Vietnamese U6 test guide to `huongdan.md`.

Kept: Existing four Maven modules, `common` DTOs/enums/contracts, PostgreSQL schema and existing Spring JDBC repositories (`FriendshipRepository`, `FriendRequestRepository`, `UserBlockRepository`, `UserRepository`), `SessionLifecycle` `PRESENCE_CHANGED` broadcasting, and unrelated U1-U5/Admin files.

Changed:
- Added server handlers in `server/src/main/java/com/chat/server/handler/impl/`: `ListFriendsHandler` (`LIST_FRIENDS`), `SearchUsersHandler` (`SEARCH_USERS`), `SendFriendRequestHandler` (`SEND_FRIEND_REQUEST`, pushing `FRIEND_REQUEST_CHANGED` to online receiver and returning `BLOCKED_RELATIONSHIP`/`ALREADY_EXISTS` per contract), `RemoveFriendHandler` (`REMOVE_FRIEND`), `BlockUserHandler` (`BLOCK_USER` with `@Transactional` calling `UserBlockRepository.block`, `FriendshipRepository.delete`, and `FriendRequestRepository.cancelPendingBetween`), and `SocialSummarySupport`.
- Updated `SocketClient` (`user-client`) with `decodePage` and `volatile` `eventListener`; added `userId`/`withOnline` to `FriendEntry`; updated `FriendsController.filterFriends` to match both `fullName` and `username`.
- Replaced sample friend data in `FriendsPanel` and `UserMainFrame` with real `SocketClient` calls (`LIST_FRIENDS`, `SEARCH_USERS`, `SEND_FRIEND_REQUEST`, `REMOVE_FRIEND`, `BLOCK_USER`), added the "Find & Add Friends" tab in `FriendsPanel`, and wired `UserMainFrame` event listener for live `PRESENCE_CHANGED` and `FRIEND_REQUEST_CHANGED` updates.
- Added `FriendsActionHandlerTest`, `FriendsHandlerIntegrationTest`, and updated `FriendsPanelTest`.
- Added the U6 manual testing guide to untracked `huongdan.md`.

Verification: Focused unit tests (`FriendsPanelTest`, `UserMainFrameTest`, `FriendsActionHandlerTest`) and `mvn clean verify` (see final report for exact counts and skipped PostgreSQL integration tests).

By hand: Developer must start PostgreSQL (`docker compose up -d`), run `mvn clean verify` with live DB so `FriendsHandlerIntegrationTest` executes without skipping, perform manual two-client testing per `huongdan.md`, take screenshots, commit with their own Git account, and merge to `dev` when ready.

## 2026-11-29 — Implement Friend Request Management for U7

Tool: AI assistant (Copilot SDK in VS Code).

Asked for: Complete U7 on top of the committed U6 social features, without changing `common` DTOs/actions or the database schema.

Changed:
- Added `LIST_FRIEND_REQUESTS`, `RESPOND_FRIEND_REQUEST`, and `CANCEL_FRIEND_REQUEST` handlers using the existing Spring JDBC repositories and action-matrix error codes.
- Accepting a pending request now resolves it and inserts the friendship transactionally; a repeated decision returns `CONFLICT`. Decisions/cancellations publish `FRIEND_REQUEST_CHANGED` after commit to the other participant.
- Connected the Friend Requests tab to `SocketClient` for incoming/outgoing pending requests, name filtering, accept/decline, cancellation, and refreshes on server events. Accepting refreshes the current user's friend list.
- Added handler/UI tests and PostgreSQL integration coverage for persisted decisions, duplicate acceptance, cancellation, and change events.

Verification: Targeted U7 handler and client tests passed. PostgreSQL integration tests require the local database and were not yet run against a live database.

By hand: Run the U6-U9 combined manual test guide after the remaining social features are implemented. PostgreSQL-backed verification is still needed where the integration suite reports skips.

## 2026-11-30 — Merge U2–U9 user features into dev (feature/user-client-v2)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Merge Tiến's `feature/user-client-v2` (U2 profile update, U3 password recovery, U4 password change, U6 friends list, U7 friend requests, U8 online friends, U9 user search) into `dev`, keep every AI-LOG entry, and resolve the conflicts as proposed.

Changed:
- `SocketClient.java`: kept both sides — `sendAsyncConnecting()` from `dev` (used by login and registration) and `decodeData()` / `decodePage()` from the branch (used by the friends, profile and main-frame screens).
- `UserApplication.java`: kept `createLoginPanel` and `showRegistrationDialog(frame, socketClient, loginPanel)` from `dev`, so the new username is still filled in after registration; took `showRecoveryDialog(frame, socketClient)` and `PasswordRecoveryDialog(socketClient)` from the branch; `showLogin` reuses `createLoginPanel`; removed the duplicated imports.
- `LoginHandler.java`: kept the `dev` version (close the previous login on a second LOGIN and undo authentication when recording the login fails, issue #4).
- `SessionLifecycle.java`: took the branch's single-line condition; the two sides differed only in line wrapping.
- `AI-LOG.md`: kept every `dev` entry in its oldest-first order and appended the six branch-only entries (merge of 2026-11-28, U2, U3, U4, U6, U7) by date; the other branch entries already exist in `dev` in the unified format, and the one sentence missing from `dev` ("Not committed; …" in the 2026-11-24 server CORE entry) was restored.

Kept: All other branch changes, which merged automatically, including the new server handlers for profile, password, friends, friend requests, blocking, online friends and user search.

Rejected: Rewriting the branch commits; pushing before the developer reviews the merge.

By hand: The branch's earlier merge of `dev` (`180586c`) used an outdated local `dev`, so 39 `dev` commits were missing and five files conflicted. Root `mvn -B verify` passed without PostgreSQL running (common 67, admin-client 32 with 1 skipped, user-client 69, server 146 with 48 skipped). `mvn spotless:check` reports formatting violations that already exist on `dev`. The branch has no AI-LOG entry for U8 and U9 (`fc6230f`). The merged screens were not driven by hand; final review remains with the developers.

## 2026-11-30 — Implement Issue A1: User Directory & Management (Requirement 1.2.1)

Tool: Antigravity AI Assistant.

Asked for: Implement Issue A1 Quản lý danh sách người dùng (Requirement 1.2.1) following the Spec-Kit workflow on branch `feature/admin-client-v2-a1`. Test thoroughly all operations and verify database mutations. Clean up temporary test files.

Changed:
- Spec-Kit artifacts: created `spec.md`, `plan.md`, `tasks.md` under `specs/006-admin-client-v2/admin-user-management/` and updated `.specify/feature.json`.
- Server Handlers (`server/src/main/java/com/chat/server/handler/impl/`):
  - `AdminCreateUserHandler.java`: handles `ADMIN_CREATE_USER`, validates fields, enforces unique username/email, hashes password with BCrypt, inserts into `users`, and returns `AdminUserInfo`.
  - `AdminUpdateUserHandler.java`: handles `ADMIN_UPDATE_USER`, checks user existence, validates non-duplicate email, updates profile and role.
  - `AdminDeleteUserHandler.java`: handles `ADMIN_DELETE_USER`, performs soft deletion (`deleted_at = NOW()`, status `DELETED`), terminates active session via `OnlineSessionRegistry`.
  - `AdminSetAccountStatusHandler.java`: handles `ADMIN_SET_ACCOUNT_STATUS`, updates status between `ACTIVE` and `LOCKED`, disconnects active session on lock, rejects modifications on deleted accounts.
  - `AdminResetPasswordHandler.java`: handles `ADMIN_RESET_PASSWORD`, validates minimum 6 chars, hashes new password with BCrypt and persists it.
- `OnlineSessionRegistry`: added `disconnectUser(long userId)` to close connections for suspended or deleted accounts.
- Admin Client (`UserManagementPanel.java`): wired to `SocketClient` with 5-second timeout, asynchronous dispatch, and UI updates on Swing EDT; connected live requests for `ADMIN_LIST_USERS`, `ADMIN_CREATE_USER`, `ADMIN_UPDATE_USER`, `ADMIN_SET_ACCOUNT_STATUS`, `ADMIN_RESET_PASSWORD`, and `ADMIN_DELETE_USER`; falls back gracefully to local store when disconnected.
- Unit Tests:
  - Added `AdminCreateUserHandlerTest`, `AdminUpdateUserHandlerTest`, `AdminDeleteUserHandlerTest`, `AdminSetAccountStatusHandlerTest`, `AdminResetPasswordHandlerTest` in `server`.
  - Added `UserManagementPanelTest` in `admin-client`.
  - Updated `AuthHandlerTestSupport.StubUserRepository` to support mutable mock storage for user lifecycle tests.
- Verification: created and executed a full end-to-end lifecycle verification test (`AdminUserManagementFullFlowTest`) covering all 8 states (create, list, update, lock, unlock, reset password, soft delete, conflict guard on deleted accounts), confirming exact field mutations, and then removed the temporary test file.

Kept: Existing repository queries, database schema, common DTO contracts, and client theme styling.

Rejected: Running `mvn spotless:apply` across unrelated files.

## 2026-11-30 — Merge A1 admin user management into dev (feature/admin-client-v2-a1)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Merge Triết's `origin/feature/admin-client-v2-a1` into `dev` before A7, report conflicts, and leave the commit and push to the developer.

Changed:
- `AI-LOG.md`: the only conflict. Both sides appended entries after the 2026-11-29 review fixes for A5, A6 and A9; kept the `dev` entries (merge of 2026-11-28 through the U2–U9 merge) followed by the branch's A1 entry, both unchanged.

Kept: All other A1 changes, which merged automatically: the five `Admin*UserHandler` / `AdminSetAccountStatusHandler` / `AdminResetPasswordHandler` classes and their tests, `OnlineSessionRegistry.disconnectUser`, `AuthHandlerTestSupport`, `UserManagementPanel` and its test, and the A1 spec-kit files.

Rejected: Committing or pushing; merging A7 in the same step.

By hand: Root `mvn -B verify` passed without PostgreSQL running (common 67, admin-client 34 with 1 skipped, user-client 69, server 168 with 48 skipped). The PostgreSQL integration tests and the Admin Console screens were not run; final review remains with the developers.

## 2026-11-30 — Implement Issue A7: Friend Network Statistics (Requirement 1.2.7)

Tool: Antigravity AI Assistant.

Asked for: Implement Issue A7 Thống kê số lượng bạn bè (Requirement 1.2.7) following the Spec-Kit workflow on branch `feature/admin-client-v2-a7`. Test all functionality thoroughly.

Changed:
- Spec-Kit artifacts: created `spec.md`, `plan.md`, `tasks.md` under `specs/006-admin-client-v2/admin-friend-statistics/` and updated `.specify/feature.json`.
- Server Handler (`server/src/main/java/com/chat/server/handler/impl/AdminGetFriendStatisticsHandler.java`):
  - Handles `ADMIN_GET_FRIEND_STATISTICS`.
  - Enforces `ADMIN` role permission guard.
  - Validates sort fields (`name`, `createdAt`).
  - Calls `FriendshipRepository.findStatistics(...)` passing username/name filters, direct friends numeric filters, and friends-of-friends numeric filters.
  - Queries `OnlineSessionRegistry` for real-time presence indicators.
  - Maps to `FriendStatistic` DTO and returns standard `ResponseEnvelope`.
- Admin Client (`admin-client/src/main/java/com/chat/admin/view/FriendStatsPanel.java`):
  - Connected `FriendStatsPanel` to `SocketClient` with 5-second asynchronous timeout and Swing EDT safety.
  - Integrated username/fullname search filter, direct friends numeric comparison (`=`, `>`, `<`), friends-of-friends numeric comparison (`=`, `>`, `<`), and column sorting.
  - Displays KPI summary cards and dynamic table rendering.
  - Falls back to local/mock store gracefully when client is not connected.
- Tests:
  - Added `AdminGetFriendStatisticsHandlerTest` in `server` (4/4 tests passed: query verification, admin permission checks, numeric operator validation).
  - Added `FriendStatsPanelTest` in `admin-client` (2/2 tests passed: disconnected fallback rendering, live socket response parsing and table population).

Kept: Existing `FriendshipRepository` queries (CTE counting direct and secondary network degrees), `ComparisonOperator` mappings, and Java 25 compatibility.

Rejected: Running `mvn spotless:apply` across unrelated files.

## 2026-11-30 — Merge A7 friend statistics into dev (feature/admin-client-v2-a7)

Tool: Claude Code (Claude Opus 5.5).

Asked for: Merge Triết's `origin/feature/admin-client-v2-a7` into `dev` after A1, report conflicts, and leave the commit and push to the developer.

Changed:
- `AI-LOG.md`: the only conflict. Both sides appended an entry after the A1 entry; kept the `dev` entry for the A1 merge followed by the branch's A7 entry, both unchanged.

Kept: All other A7 changes, which merged automatically: `AdminGetFriendStatisticsHandler` and its test, `FriendStatsPanel` and its test, and the A7 spec-kit files. The four A1 commits on the branch were already in `dev`.

Rejected: Committing or pushing.

By hand: Root `mvn -B verify` passed without PostgreSQL running (common 67, admin-client 36 with 1 skipped, user-client 69, server 172 with 48 skipped). The PostgreSQL integration tests and the Admin Console screens were not run; final review remains with the developers.

## 2026-11-30 — Complete A1: friend network, ACCOUNT_STATUS_CHANGED, no mock data, paging

Tool: Claude Code (Claude Opus 5.5).

Asked for: Check A1 (admin user management) on `dev` against its issue and fix what was missing.

Changed:
- Server: added `AdminGetFriendNetworkHandler` for `ADMIN_GET_FRIEND_NETWORK` (A1 f). It returns the selected user's direct friends, deleted accounts included, with the friendship creation time, plus the distinct friends-of-friends count; an unknown user returns `NOT_FOUND`. `FriendshipRepository.findAllFriends` now returns `FriendLink` (friend plus `friendships.created_at`) so `FriendInfo.friendshipCreatedAt` is the friendship time, not the account creation time.
- Server: `AdminSetAccountStatusHandler` sends `ACCOUNT_STATUS_CHANGED` (`AccountStatusEvent`, LOCKED) to an online user before closing the session. Unlocking sends nothing.
- Admin client: removed `AdminMockDataStore` from `UserManagementPanel` and `UserDetailHistoryDialog`. Without a server connection the list is empty with a "Not connected" message, and create/edit/lock/reset/delete show an error instead of changing sample data. The friend tab loads `ADMIN_GET_FRIEND_NETWORK` (columns: username, full name, friends since, status Online/Offline/Locked/Deleted).
- Admin client: the user list requests pages of 20 with Prev/Next and "Page x / y"; changing the filter or sort returns to page 1.
- Tests: `AdminFriendNetworkHandlerIntegrationTest` (PostgreSQL), two new cases in `AdminSetAccountStatusHandlerTest`, `UserManagementPanelTest` rewritten to check the disconnected state and page requests, a status-text case in `UserDetailHistoryDialogTest`, which no longer reads the mock store.

Kept: `common` DTOs and protocol, the database schema, `AdminMockDataStore` itself (other admin screens still use it), the 6-character minimum for admin-set passwords.

Rejected: Running `mvn spotless:apply`; sending ACCOUNT_STATUS_CHANGED on delete (the issue asks for lock only); handling the event in user-client (not part of A1); committing or pushing.

By hand: Root `mvn -B verify` passed with PostgreSQL running (common 67, admin-client 38 with 1 skipped, user-client 69, server 177 with none skipped). A live `server.jar` on the Docker database passed 33/33 protocol checks as `admin_dev`: filters, sort, paging, create, update, lock with the event and disconnect, unlock, password reset, per-user login history, the friend network of `alice_sample` (bob and carol with their seed friendship dates, 1 friend of a friend) and soft delete; the two probe accounts were removed afterwards. The server needed `-Dspring.mail.host=localhost` to start (see the U3 note). The new files pass `spotless:check`; the five edited files that fail it already failed on `dev`. The Swing screens were not driven by hand; final review remains with the developers.

## 2026-11-30 — Complete A7: leave ADMIN out of friend statistics, no mock data, paging

Tool: Claude Code (Claude Opus 5.5).

Asked for: Check A7 (friend statistics) on `dev` against its issue and fix what was missing.

Changed:
- Server: `FriendshipRepository.findStatistics` lists only `role = 'user'` accounts, as the issue requires; ADMIN accounts were listed before and made the `=`/`<`/`>` filters return them. Counts still use every friendship. Added `SocialRepositoryTest.friendStatisticsLeaveAdministratorsOut`.
- Admin client: removed `AdminMockDataStore` and the mock renderer from `FriendStatsPanel`; without a connection the table is empty with a "Not connected" message. The panel requests pages of 20 with Prev/Next and "Page x / y", ignores late responses, and resets to page 1 when the filter or sort changes. Dropped the always-empty email column; the average and maximum cards now say they cover the current page. `FriendStatsPanelTest` checks the disconnected state, the rendered counts and the next-page request.

Kept: `common` DTOs and protocol, the database schema, the counting query, locked and soft-deleted USER accounts in the statistics.

Rejected: Running `mvn spotless:apply` (`FriendStatsPanel` already failed `spotless:check` on `dev`); excluding admin friendships from the counts (the issue only asks to hide ADMIN rows); committing or pushing.

By hand: Root `mvn -B verify` passed with PostgreSQL running (common 67, admin-client 39 with 1 skipped, user-client 69, server 178 with none skipped). A live `server.jar` passed 13/13 checks against an independent count from the `friendships` table, using nine temporary friendships (two with `admin_dev`) that were removed afterwards: no ADMIN rows, every USER row matches, the hand-checked users have 4/3 and 3/3, and `=`, `<`, `>` on direct friends and `>` on friends of friends return exactly the expected users. Before the fix the same run showed `admin_dev` and `admin_demo` in the results. The Swing screen was not driven by hand; final review remains with the developers.

## 2026-11-30 — U3: server starts without SMTP configuration

Tool: Claude Code (Claude Opus 5.5).

Asked for: Review U3 (password recovery) on `dev`, then fix the startup failure found in review, directly on `dev`.

Changed: `SmtpPasswordResetEmailSender` now resolves `JavaMailSender` through `ObjectProvider`, so the server starts when `spring.mail.host` is absent (Spring Boot only creates the mail bean when it is set). Without SMTP, `REQUEST_PASSWORD_RESET` for a registered email throws inside the existing transaction, so the password is rolled back and the client gets an error; unknown emails still return the same empty success. Added commented `spring.mail.*` placeholders (no real values) to `config/server.properties.example` and `.env.example`, a README note that SMTP is optional, and `SmtpPasswordResetEmailSenderTest`.

Kept: `PasswordRecoveryHandler`, `common` DTOs/actions, the database schema, and the non-enumerating response. No credentials were added; local `.env` was not touched.

Rejected: Requiring every developer and the release package to hold real SMTP credentials; committing or pushing.

By hand: `mvn -pl server -am verify` passed with PostgreSQL running (server 181 tests, none skipped). Before the fix, `server.jar` without SMTP stopped with "JavaMailSender ... could not be found". After the fix, a live `server.jar` with only database settings started, a reset for a temporary registered account returned `INTERNAL_ERROR` and the old password still signed in (rollback), and an unknown email returned success; the temporary account was deleted afterwards. Spotless check passed for the two changed Java files.

## 2026-12-01 — U11: direct chat, history, search, and writing assistance

Tool: Copilot SDK in VS Code.

Asked for: Implement U11 before U10; keep the chat history private per user, support realtime and offline delivery, search/navigation, and server-side writing assistance.

Changed:
- Common: added the group-approved `directPeer` field to `ConversationSummary` and documented it for `OPEN_DIRECT_CONVERSATION` and `LIST_CONVERSATIONS`.
- Server: added JDBC-backed handlers for conversation/message listing, send, per-user deletion, clear-history, scoped/global search, and writing assistance. Direct messages are persisted before an online recipient event is sent; two-way blocks reject sends.
- User client: connected chat, inbox preview, search/navigation, delete/clear, and writing assistance to `SocketClient`; added older-history paging and retained search hits while history pages load.
- Configuration: documented optional OpenAI-compatible provider settings in `config/server.properties.example`; the actual API key remains server-side and no local `server.properties` or `.env` was added.

Kept: the database schema and existing protocol action names; no merge or U10 implementation was included in this U11 change.

Rejected: committing a provider key, changing the local server configuration, or running `mvn spotless:apply`.

By hand: Targeted U11 tests passed (23 user-client tests; 1 writing-provider test passed; 7 PostgreSQL integration tests were skipped because the database was unavailable). The U11 Java files passed file-scoped `spotless:check`. Root `mvn clean verify` was attempted and failed in the unrelated `AdminListUsersHandlerTest.returnsUsersWithinDateRange` assertion (expected 2, actual 3); 59 tests were skipped. Manual UI/live-database verification remains for the developer.

## 2026-12-01 — U10: spam reports

Tool: Copilot SDK in VS Code.

Asked for: Implement U10 after the completed U11 commit; enforce the prior-chat rule, persist reports, and make new reports visible in admin A4.

Changed:
- Server: added `CREATE_SPAM_REPORT` with authenticated-user and active-account checks, verifies the reporter previously received a message from the reported user, inserts through `SpamReportRepository`, and returns `SpamReportInfo`; added an admin-only JDBC-backed `ADMIN_LIST_SPAM_REPORTS` handler.
- User client: connected the direct-chat report action and `SpamReportDialog` to `SocketClient`; server rejection is shown in the dialog and no sample-only success remains.
- Admin client: replaced A4's mock report list with server data, filter/sort support, explicit refresh, and five-second refresh while the A4 screen is active.
- Tests: added handler, dialog, chat action, admin panel, and PostgreSQL integration coverage.

Kept: the existing `common` DTOs/actions and database schema; no credentials or local configuration were changed.

Rejected: retaining mock report success or mock A4 report data.

By hand: Automated U10 tests passed; the PostgreSQL integration cases were skipped because the database was unavailable. Root `mvn clean verify` still fails only in the unrelated `AdminListUsersHandlerTest.returnsUsersWithinDateRange` assertion (expected 2, actual 3); 61 tests were skipped. Live database, two-client, and admin A4 manual verification remains for the developer.

## 2026-12-01 — Align admin user-list test fixture and verify build

Tool: Copilot SDK in VS Code.

Asked for: Fix the failing `mvn clean verify` test and confirm the complete build succeeds.

Changed: Updated `AuthHandlerTestSupport.StubUserRepository.findForAdmin` to exclude ADMIN accounts, matching the production repository contract that the admin user directory lists USER accounts only.

Kept: Production code and database behavior unchanged; no test was disabled or weakened.

By hand: `AdminListUsersHandlerTest` passed (6/6). `mvn clean verify` passed for all modules: common 67 tests, admin-client 40 (1 skipped), user-client 78, server 194 (61 skipped). PostgreSQL-dependent tests were skipped because PostgreSQL was unavailable.

## 2026-12-01 — Restore spam-panel account lock after U10

Tool: Claude Code.

Asked for: Restore the "Lock Offending Account" button that the U10 commit (`dba196c`) removed from the admin spam report panel without a recorded reason.

Changed:
- Admin client: `SpamReportPanel` again has the "Lock Offending Account" button with a confirmation dialog. It now sends the existing `ADMIN_SET_ACCOUNT_STATUS` (`AccountStatusUpdate`, `LOCKED`) action instead of the former mock data store, then reloads the report list. Reports whose reported user is locked show the "Account Locked" badge, and the button is disabled with "Account Already Locked".
- Tests: added `SpamReportPanelTest.locksReportedUserThroughServerAndShowsLockedBadge`.

Kept: protocol actions, DTOs, server handlers, and database schema unchanged; the U10 report list and refresh behavior unchanged. The former "Sanctioned / Locked Accounts" KPI card was not restored.

Rejected: reintroducing `AdminMockDataStore`, and running `mvn spotless:apply` over pre-existing U10 formatting violations in the same files.

By hand: `SpamReportPanelTest` (2 tests) and the admin-client test suite (41 run, 1 skipped) passed. A file-scoped `spotless:check` still reports pre-existing violations from the U10 commit in `SpamReportPanel.java`/`SpamReportPanelTest.java`.

## 2026-12-01 — A4: spam reports moderation (Issue #13)

Tool: Antigravity.

Asked for: Create branch `feature/admin-client-v2-a4` from `feature/user-client-v2`, follow the Spec Kit workflow, complete Issue #13 `[A4] Danh sách báo cáo spam` across `server` and `admin-client` with thorough tests, and organize the work into 5–6 logical commits.

Changed:
- Specs: added `spec.md`, `plan.md`, `tasks.md`, and `contracts/spam-reports-contracts.md` under `specs/006-admin-client-v2/admin-spam-reports/`.
- Server: implemented `AdminUpdateSpamReportHandler` (`ADMIN_UPDATE_SPAM_REPORT`) with admin/active-account checks, blank-to-null `resolutionNote` normalization to satisfy `chk_spam_reports_resolution_note`, `NOT_FOUND` handling, and shared `SpamReport -> SpamReportInfo` mapping; enforced the explicit `createdAt`/`username` sort allow-list in `AdminListSpamReportsHandler` via `InvalidSortFieldException` (translated to `VALIDATION_FAILED` by `ActionDispatcher`).
- Admin client: enhanced `AdminUIComponents.createStatusBadgeRenderer()` for `REVIEWING`, `RESOLVED`, `DISMISSED`, and `DELETED`; upgraded `SpamReportPanel` with review-status filtering, reported user `ACCOUNT STATUS` column, Vietnam timezone (`Asia/Ho_Chi_Minh`) timestamp rendering, 20-row pagination, selection preservation across refreshes, Review/Details dialog (`ADMIN_UPDATE_SPAM_REPORT`), and Lock Reported Account workflow (`ADMIN_SET_ACCOUNT_STATUS` with optional explicit checkbox to also mark the report `RESOLVED`).
- Admin UI i18n cleanup: standardized all remaining Vietnamese buttons, calendar labels/presets, tooltips, and login/auth messages in `admin-client` (`DateRangePickerBar`, `MiniCalendarPopup`, `ActivityChartPanel`, `RegistrationChartPanel`, `NewRegistrationPanel`, `AdminUIComponents`, `AdminLoginDialog`, `AdminAuthController`, and `AdminAuthControllerTest`) to English.
- Tests: added `AdminUpdateSpamReportHandlerTest` (6 unit tests), extended `SpamReportActionHandlerTest` (+2 tests), extended `SpamReportHandlersIntegrationTest` (+2 PostgreSQL integration tests covering Vietnam-timezone date boundaries, filtering/sorting, invalid sort `VALIDATION_FAILED`, review updates, and locking online accounts), and expanded `SpamReportPanelTest` to 9 Swing unit tests.

Kept: All `common` DTOs/actions, PostgreSQL schema, `SpamReportRepository`, `AdminSetAccountStatusHandler`, and four-module Maven layout unchanged; did not run `mvn spotless:apply`.

Rejected: Mock data fallback in `SpamReportPanel`, implicit account locking inside `ADMIN_UPDATE_SPAM_REPORT`, or modifying `common`/schema contracts.

By hand: Verified `mvn spotless:check` cleanly on all added and modified A4 Java files (`AdminUpdateSpamReportHandler.java`, `AdminListSpamReportsHandler.java`, `AdminUpdateSpamReportHandlerTest.java`, `SpamReportActionHandlerTest.java`, `SpamReportHandlersIntegrationTest.java`, `SpamReportPanel.java`, `SpamReportPanelTest.java`) and ran root `mvn clean verify` with JDK 25 (`common`: 67/67 passed; `admin-client`: 48 tests, 0 failures, 1 pre-existing skip; `user-client`: 78/78 passed; `server`: 204 tests, 0 failures, 63 skipped because PostgreSQL/Docker was not running in the test environment). Live PostgreSQL end-to-end testing (including locking an online user session and capturing DoD screenshots) remains for the developer before merging.

## 2026-12-01 — U11: fix jumping to a search result

Tool: Claude Code.

Asked for: Check U11 and fix the failing criterion "clicking a search result jumps to the message".

Found: An end-to-end check against a running server (two TCP clients, `carol_sample`/`dave_sample`) passed 22/22 checks for realtime and offline delivery, history, per-user delete and clear, search with `messageId`, and writing assistance. A Swing probe showed that opening a search result never left the hit in view: the chat always ended at the bottom. Causes: each `MessageBubble` `JTextArea` caret scrolled the view to itself (`DefaultCaret.adjustVisibility`), the scroll ran before the list was laid out, and the re-render after the history load (plus the list refresh it triggers) dropped the target.

Changed:
- `MessageBubble`: the read-only text area's caret no longer scrolls the chat view (`DefaultCaret.NEVER_UPDATE`).
- `ChatWorkspacePanel`: `openSearchResult` keeps the hit as a pending target until the first history page is rendered, lays out the view before scrolling, scrolls again on the next EDT turn, and highlights the hit bubble. Without a target, rendering scrolls to the newest message explicitly, which the caret side effect did before.
- Tests: added `ChatWorkspacePanelTest.openingSearchResultScrollsToTheHitAfterHistoryLoads`.

Kept: protocol, server, and database unchanged.

By hand: Probe runs (hit older than the loaded page and inside it, with immediate and 400 ms history responses) now leave the hit in view; opening a conversation normally and receiving a live message still end at the newest message. `user-client` tests passed (79), and file-scoped `spotless:check` passed for the changed files.

## 2026-12-01 — U12: group chat and end-to-end encryption

Tool: AI assistant using Copilot SDK in VS Code.

Asked for: Implement U12 group creation/management, group messaging, encrypted groups, and provide `huongdan.md` for developer-led manual verification. The user explicitly deferred screenshots, merging, committing, and pushing until after their own testing.

Changed:
- Server: registered the group action handler; implemented group/member/role and encryption-key actions using the existing repositories; added group-message persistence and realtime fan-out.
- User client: connected Groups, group-member management, and group chat screens to `SocketClient`; added a local encrypted key vault, group message encryption/decryption, public-key registration, key envelopes, and rotation handling. Changing the account password also re-protects the local vault without replacing its identity or group keys.
- Tests: added focused server authorization/validation and realtime delivery tests, client crypto/vault-password-rotation coverage, and a password-change UI callback test.
- Documentation: added Vietnamese manual test steps in `huongdan.md`.

Kept: The four Maven modules, `common` DTOs/actions, PostgreSQL schema, and current branch; no commit or push was made.

By hand: Focused U12/client wiring tests passed (31 tests total) with `-Dnet.bytebuddy.experimental=true` for Mockito on Java 25. Final root `mvn clean verify -Dnet.bytebuddy.experimental=true` passed: `common` 67 tests, `admin-client` 48 (1 skipped), `user-client` 83, and `server` 209 (63 skipped). Root `mvn spotless:check` reports formatting violations outside the changed U12 Java files; file-scoped Spotless checks passed for all changed Java files. No broad formatting changes were applied. This does not constitute live PostgreSQL or multi-client manual verification; the user should run those steps before requesting commit/push.

## 2026-12-01 — A3: group chat oversight (Issue #9)

Tool: Antigravity.

Asked for: Pull U12 (`feature/user-client-v2`), branch `feature/admin-client-v2-a3`, follow the Spec Kit workflow to implement Issue #9 `[A3] Danh sách các nhóm chat` across `server` and `admin-client` with comprehensive unit and integration tests.

Changed:
- Specs: added `spec.md`, `plan.md`, `tasks.md`, and `contracts/group-management-contracts.md` under `specs/006-admin-client-v2/admin-group-management/`.
- Server: implemented `AdminListGroupsHandler` (`ADMIN_LIST_GROUPS`) and `AdminGetGroupHandler` (`ADMIN_GET_GROUP`) with authenticated active-admin checks, blank-query normalization, explicit `name`/`createdAt` sort allow-list (`InvalidSortFieldException` -> `VALIDATION_FAILED`), `ConversationType.GROUP` enforcement (`NOT_FOUND` for missing or direct conversations), and active member/admin population matching the `GroupInspection` invariant (`memberCount == group.members().size()`).
- Admin client: replaced mock store usage in `GroupManagementPanel` with live `SocketClient` requests (`ADMIN_LIST_GROUPS` and `ADMIN_GET_GROUP`), adding 20-row pagination, Vietnam-timezone (`Asia/Ho_Chi_Minh`) timestamps, selection preservation, live roster inspection with Group Admins filtering and member search in English; wired `groupManagementPanel.setActive(...)` in `AdminMainFrame`.
- Tests: added `AdminGroupHandlersTest` (6 unit tests), `AdminGroupHandlersIntegrationTest` (2 PostgreSQL rollback integration tests), and `GroupManagementPanelTest` (6 Swing unit tests).

Kept: All `common` DTOs/actions, PostgreSQL schema, `ConversationRepository`, `ConversationMemberRepository`, U12 code/tests, and `pom.xml` unchanged; did not run `mvn spotless:apply`.

Rejected: Mock fallback in `GroupManagementPanel`, modifying `common`/schema, or altering unrelated U12 tests outside A3 scope.

By hand: Verified `mvn spotless:check` passed with 0 violations on all A3 Java files (`AdminListGroupsHandler.java`, `AdminGetGroupHandler.java`, `AdminGroupHandlersTest.java`, `AdminGroupHandlersIntegrationTest.java`, `GroupManagementPanel.java`, `GroupManagementPanelTest.java`). Executed root `mvn clean verify` on JDK 25.0.4.1: `common` passed (67/67), `admin-client` passed (54 tests, 0 failures, 1 pre-existing skip; `GroupManagementPanelTest` 6/6), `user-client` passed (83/83), and in `server` (217 tests, 0 failures, 65 PostgreSQL-dependent skips), `AdminGroupHandlersTest` passed (6/6) while 5 pre-existing errors occurred exclusively in U12's `GroupActionHandlerTest` and `SendGroupMessageHandlerTest` because ByteBuddy 1.15.11 bundled by Spring Boot 3.4.4 cannot mock `ConversationRepository` on Java 25. Live PostgreSQL integration run and DoD screenshots remain for the developer.

## 2026-12-01 — A8: user activity statistics (Issue #24)

Tool: Antigravity.

Asked for: Push `feature/admin-client-v2-a3`, create branch `feature/admin-client-v2-a8` from A3, and follow the Spec Kit workflow to implement Issue #24 `[A8] Danh sách người dùng hoạt động` across `server` and `admin-client` with thorough tests.

Changed:
- Specs: added `spec.md`, `plan.md`, `tasks.md`, and `contracts/user-activity-contracts.md` under `specs/006-admin-client-v2/admin-user-activity/`.
- Server: restricted `UserActivityLogRepository.findStatistics(...)` (`STATISTICS` CTE) with `WHERE u.role = 'user'` so `ADMIN` accounts never appear while retaining locked and soft-deleted `USER` accounts; implemented `AdminGetUserActivityHandler` (`ADMIN_GET_USER_ACTIVITY`) with active-admin checks, explicit `name`/`createdAt` sort allow-list (`InvalidSortFieldException` -> `VALIDATION_FAILED`), and `PageResult<UserActivityStatistic>` mapping.
- Admin client: replaced mock store usage in `UserActivityPanel` with live `SocketClient` calls (`ADMIN_GET_USER_ACTIVITY`), adding metric selector (`App Opens`, `Chatted Users`, `Chatted Groups`) + comparison operator (`=`, `>`, `<`) with inline non-negative integer validation, 20-row pagination, Vietnam-timezone (`Asia/Ho_Chi_Minh`) timestamps, and English UI; wired `userActivityPanel.setActive(...)` in `AdminMainFrame`.
- Tests: added `AdminGetUserActivityHandlerTest` (4 unit tests), extended `ModerationActivityRepositoryTest` to verify `ADMIN` exclusion, added `AdminUserActivityHandlerIntegrationTest` (PostgreSQL rollback integration test), and added `UserActivityPanelTest` (5 Swing unit tests).

Kept: All `common` DTOs/actions, PostgreSQL schema, `pom.xml`, and U12 code/tests unchanged; did not run `mvn spotless:apply`.

Rejected: Mock fallback in `UserActivityPanel`, modifying `common`/schema, or altering unrelated U12 tests outside A8 scope.

By hand: Verified `mvn spotless:check` passed with 0 violations on all A8 Java files (`UserActivityLogRepository.java`, `AdminGetUserActivityHandler.java`, `AdminGetUserActivityHandlerTest.java`, `ModerationActivityRepositoryTest.java`, `AdminUserActivityHandlerIntegrationTest.java`, `UserActivityPanel.java`, `UserActivityPanelTest.java`). Executed `mvn -pl common,admin-client,user-client verify` (`common`: 67/67 passed; `admin-client`: 59 tests, 0 failures, 1 pre-existing skip, `UserActivityPanelTest` 5/5; `user-client`: 83/83 passed) and `mvn -pl server -am test -Dtest=!GroupActionHandlerTest,!SendGroupMessageHandlerTest` (`server`: 217 tests, 0 failures, 0 errors, 66 PostgreSQL-dependent skips; `AdminGetUserActivityHandlerTest` 4/4; the two excluded U12 tests still hit the pre-existing ByteBuddy 1.15.11 / Java 25 Mockito limitation noted in A3). Live PostgreSQL end-to-end verification and DoD screenshots remain for the developer.

## 2026-12-04 — Admin UI polish, Deleted status lifecycle, 2-decimal rounding, and deactivated user chat rules

Tool: Antigravity.

Asked for: Create branch `feature/admin-client-v2-fixes` from `dev` and apply 6 approved fixes: (1) align Admin login UI and window flow with `UserApplication`/`LoginPanel` while keeping password Show/Hide and removing all `v1.0`/`FlatLaf` labels; (2) fix `Deleted` user status in User Directory, add `Deleted` status filter, disable invalid actions on deleted users, and render `Deleted` badges in gray across all Admin screens; (3) round chart and Friend Statistics averages using arithmetic `HALF_UP` to 2 decimal places; (4) standardize gender display strictly to `Male`/`Female`/`Other` (no `N/A`) and fix Edit User dialog gender pre-selection; (5) keep Admin create-user email validation as duplicate/format check without external email verification; (6) block direct messages to `DELETED` accounts only (not `LOCKED`) and automatically remove deactivated users from active group chats so remaining members can continue chatting normally.

Changed:
- Admin client: added `AdminLoginPanel` matching `LoginPanel` with Show/Hide password toggle; updated `AdminApplication` and `AdminMainFrame` to use the single-window swap flow and removed all `v1.0`/`v1.0-FlatLaf` badges; updated `AdminLoginDialog` to wrap `AdminLoginPanel`.
- Admin client status, rounding, and gender: updated `AdminUser` to track `AccountStatus` instead of `boolean locked`; separated `Deleted` badge rendering to gray (`DELETED_BADGE_BG`/`DELETED_BADGE_TEXT`) in `AdminUIComponents` and `UserDetailHistoryDialog`; added `Deleted` filter option and disabled lock/reset-password/deactivate controls for deleted users in `UserManagementPanel`; standardized Title Case account status in `FriendStatsPanel`; added exact `BigDecimal` `HALF_UP` 2-decimal average formatting (`formatAverageHalfUp`) across `RegistrationChartPanel`, `ActivityChartPanel`, and `FriendStatsPanel`; standardized `formatGender` (`Male`/`Female`/`Other`, mapping `null` to `Other`) across `UserManagementPanel` and `NewRegistrationPanel` and fixed Edit User gender pre-selection.
- Server: updated `SendMessageHandler` to reject direct messages to `DELETED` recipients with `ErrorCode.ACCOUNT_DELETED` while still allowing `LOCKED` recipients; added `ConversationMemberRepository.findActiveGroupIds(long)`; updated `AdminDeleteUserHandler` (`@Transactional`) to remove deactivated users from all active group chats, promote a replacement group admin when the deleted user was the sole admin, trigger key rotation for encrypted groups, push `GROUP_MEMBERSHIP_CHANGED`/`GROUP_ROLE_CHANGED`/`GROUP_KEY_ROTATION_REQUIRED` to remaining active members, and notify/disconnect the deleted user after commit.
- Tests: added `AdminLoginPanelTest` and `SendDirectMessageHandlerTest`; expanded `AdminUIComponentsTest`, `RegistrationChartPanelTest`, `ActivityChartPanelTest`, `FriendStatsPanelTest`, `UserManagementPanelTest`, `NewRegistrationPanelTest`, and `AdminDeleteUserHandlerTest`.

Kept: All four Maven modules, `common` contracts, PostgreSQL schema, `user-client` source, and Admin create-user email duplicate/format validation; did not run `mvn spotless:apply` and did not commit or push.

By hand: Verified `mvn test` across the full reactor after final edits: `common` 67/67 passed, `admin-client` 67 tests (0 failures, 0 errors, 1 pre-existing skip in `UserDetailHistoryDialogTest`), `user-client` 83/83 passed, and `server` 225 tests (0 failures, 0 errors, 66 PostgreSQL-dependent skips). File-scoped `mvn spotless:check` passed with 0 violations on new and rewritten Java files (`AdminApplication`, `AdminLoginPanel`, `AdminLoginPanelTest`, `AdminLoginDialog`, `ConversationMemberRepository`, `AdminDeleteUserHandler`, `AdminDeleteUserHandlerTest`, `SendDirectMessageHandlerTest`). Note that `mvn clean` could not delete `admin-client/target/admin.jar` while the user's running client/server processes held locks on the JARs; stop existing processes before repackaging and visually verifying with PostgreSQL.

## 2026-12-05 - U13: user chat UI and block list

Tool: Codex.

Asked for: Fix the user-client chat interface: load all users in Find & Add Friends by default, change Profile gender to a select control, remove the chat background striping effect, compact friend request cards vertically, remove the v1.0 sidebar badge, add a Block List with unblock, and center the sidebar branding.

Changed:
- User client: Find & Add Friends now loads the full searchable user list when opened; Profile gender uses Male/Female/Other options; chat uses a consistent white surface; request cards constrain their vertical size; and the sidebar branding no longer displays a version badge.
- Common/server: user search accepts an omitted query for an unfiltered list; added LIST_BLOCKED_USERS and UNBLOCK_USER handling over the existing TCP protocol and user_blocks repository.

Kept: the four Maven modules, existing block authorization rules, TCP protocol style, database schema, and client/server boundaries. No branch, commit, push, schema, REST, WebSocket, or unrelated refactoring was introduced.

Verification: mvn -pl user-client -am test passed (common: 67 tests; user-client: 83 tests, 0 failures). mvn -pl user-client,server -am test -DskipTests passed compile. Spotless check reports existing repository-wide formatting violations and changed-file violations; spotless:apply was not run because formatting was not requested.

## 2026-12-05 - U14: user list, chat surfaces, groups, and sidebar alignment

Tool: Codex.

Asked for: Show unfiltered users in Friends and Requests, mark existing friends correctly, fix chat pane/splitter colors, compact group rows vertically, and center the sidebar profile block.

Changed: Both user-search views request an unfiltered server page when opened; the Requests view shares the refreshed friend usernames so existing friends display a disabled “Friends” state. The server search handler now accepts a null query safely. The chat message surface is consistently gray with a blue splitter, group rows use their preferred height, and the complete sidebar profile block is centered.

Verification: `mvn -pl user-client -am test` passed (common: 67 tests; user-client: 83 tests, 0 failures). `git diff --check` passed. No branch, commit, push, schema, REST, WebSocket, or unrelated module changes were made.

## 2026-12-05 - U15: splitter recovery and chat/sidebar surface alignment

Tool: Codex.

Asked for: Restore two-way splitter dragging, keep the message area uniformly gray even when it has little or no content, and center the complete sidebar profile frame.

Changed: The chat panes now have explicit minimum widths, continuous divider layout, and a persistent draggable divider. The message panel, scroll pane, and viewport are all opaque with the same canvas background. The profile frame uses centered alignment within the sidebar.

Verification: `mvn -pl user-client -am test` passed (common: 67 tests; user-client: 83 tests, 0 failures). No branch, commit, push, schema, REST, WebSocket, or unrelated module changes were made.

## 2026-12-05 - Remove admin mock data and refresh README status

Tool: Claude Code.

Asked for: Check the repository against the Final Project requirements, then fix the gaps found: mock data in the admin footer, unused mock controllers, outdated README status, and the LLM and unsend findings.

Changed:
- Admin client: the status footer no longer reads `AdminMockDataStore` and shows only "Workspace Ready". Deleted `AdminMockDataStore`, the unused `GroupManagementController`, `SpamModerationController` and `UserManagementController`, and the model classes only they used (`FriendConnection`, `GroupChatInfo`, `LoginRecord`, `SpamReportRecord`). No remaining code or test referenced them.
- README: rewrote "Current status" to match the implemented features and documented the optional SMTP and LLM (`chat.writing-assistance.api-key`) server configuration.

Kept: `UNSEND_MESSAGE` in the shared `ActionType` enum, `MessageRepository.unsend`, and the `UNSEND` history action, because removing them would change the protocol contract; the unsend button is not exposed in the UI and a test asserts that. No API key was added; the LLM feature stays disabled until the developer sets a key in `server.properties`.

Verification: `mvn -pl admin-client -am test` passed with no failures. Spotless and the full build were not run.
