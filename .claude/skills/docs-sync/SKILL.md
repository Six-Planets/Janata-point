---
name: docs-sync
description: Keeps the Janata Service Point documentation in docs/ in sync with every change. Use BEFORE making any change to this project (code, database, API, features, business rules, roles, pricing, tech stack) to search the docs for what the change affects, and AFTER the change to update every affected document and the changelog. Also use when the user states a new requirement or decision, asks "what do the docs say about X", or asks to update or check the documentation.
---

# Docs Sync

The documentation in `docs/` is the single source of truth for Janata Service Point. Any change that makes the docs wrong is unfinished. Every change follows **search → change → update → log**.

## Document map

| File | Owns |
|------|------|
| `docs/README.md` | Document index, decisions summary, default assumptions |
| `docs/01-SRS.md` | Scope, roles, use cases (UC-xx), state machines, notifications, NFRs, acceptance criteria |
| `docs/02-database.md` | Conventions, ER diagram, table descriptions, key queries, data retention |
| `backend/migrations/*.sql` | Actual schema (applied automatically at API startup) |
| `backend/src/` | Rust API. Its routes must match `03-api.md`, and its rules (`domain/`) must match the SRS |
| `web/src/` | Web app for all roles (also the Android app's screens). Its screens and wording must match `05-user-guides.md` |
| `android/` | Android shell app + `build-apk.ps1`. Described in `04-architecture.md` §2c |
| `docs/03-api.md` | Endpoints, request/response shapes, error codes |
| `docs/04-architecture.md` | Stack, Rust module layout, security, tracking, deployment, testing, milestones |
| `docs/05-user-guides.md` | Customer / worker / admin how-to guides |
| `docs/CHANGELOG.md` | Dated log of every documentation change |

## Change → docs impact table

Use this table to find every document a change touches. One change usually touches several.

| Kind of change | Check and update |
|----------------|------------------|
| New or changed feature / user flow | SRS use case + state machine + notifications, API, user guide, README summary |
| New or changed table / column / enum | `02-database.md`, a **new** migration file (never edit an applied one), API objects, SRS if a rule changes |
| New or changed endpoint / field / error code | `03-api.md`, the SRS use case it serves, architecture `routes/` layout if a new module |
| Booking or listing status change | SRS §4/§5 state machines, DB enum, API error codes, user guides |
| Pricing / commission / payment rule | README assumptions, SRS UC-07/UC-16, DB `worker_balances` view, API, worker + admin guides |
| Role or permission change | SRS §2.1 + use cases, API role column, architecture security, user guides |
| Notification change | SRS §6 table, architecture notify flow |
| Tech stack / crate / hosting change | `04-architecture.md`, README decisions summary |
| New default assumption or user decision | README "Default assumptions" (remove resolved gaps) + the docs it affects |

## Workflow

### 1. Search before changing
1. Pick out the key terms of the change: entity names, enum values, endpoint paths, UC ids, column names, and Bangla/English labels.
2. Grep for them across `docs/` (and `backend/`, `android/`, `admin/` once code exists). Example: a change to booking cancellation means grepping `cancel`, `cancelled`, `CANCEL_NOT_ALLOWED`, `UC-08`.
3. Read the matching sections, then tell the user in 2–3 lines what the docs currently say and which files the change will touch.
4. If the requested change **contradicts** the docs (for example, the docs say the customer cannot cancel after `assigned`), say so and confirm before going ahead. Do not quietly break a documented rule.

### 2. Make the change
Make the code or design change the user asked for.

### 3. Update every affected doc
- Edit in place. Keep each file's existing structure, tables, and numbering (UC-xx, NFR-xx, §).
- Keep cross-references consistent: the same enum values, field names, endpoint paths, and status names must appear identically in SRS, DB, SQL, API and guides.
- Schema changes go in a **new** numbered migration (`0002_<what>.sql`), never as edits to `0001_init.sql` once it has been applied. Update `02-database.md` to describe the resulting schema.
- User guides use plain language with no technical terms. If the in-app Bangla text changes, note it.
- If a README "open gap" or default assumption is now decided, update it there.

### 4. Verify consistency
Grep the old term again. Zero stale hits should remain, except history in the CHANGELOG. Then run this checklist:
- [ ] Every new enum value appears in SRS, SQL, `02-database.md` and `03-api.md`
- [ ] Every new endpoint maps to a use case, and every new use case has endpoints
- [ ] State machine diagrams match the transition tables
- [ ] User guides describe what the app actually does now

### 5. Log it
Add an entry at the top of `docs/CHANGELOG.md`:
```
## YYYY-MM-DD: <short title>
- **Change:** what changed and why (the user's decision, in one line)
- **Docs updated:** 01-SRS.md (UC-08, §4), 03-api.md (§4, error codes), 05-user-guides.md (A)
```

### 6. Report
End with a short list of the docs updated (as clickable links) and any follow-ups the user still needs to decide.

## Rules
- Never invent requirements to fill gaps. Add the gap to the README "Default assumptions" / open gaps and ask.
- A question that changes nothing ("what does the API return for X?") only needs step 1. Answer from the docs and cite the file and section.
- If code and docs disagree and the user hasn't said which is right, ask. Don't guess.
