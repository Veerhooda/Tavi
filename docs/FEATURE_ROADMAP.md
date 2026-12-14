# Tavi — Feature Roadmap

> Working plan for the next Tavi iterations. This is a product roadmap, not a claim that every proposed feature already exists. Build one feature per focused branch/PR and merge only after review and tests.

## Product direction

Tavi is an **offline-first Android assistant** that turns user-supplied text, photos and voice into reviewable drafts and actions. Keep its strongest differentiator: private, on-device processing with explicit user control. Borrow useful interaction patterns from Muse, Grok and Instinct; do not copy their branding, UI, proprietary behavior or assume their cloud capabilities can run locally.

## What Tavi already has

| Area | Current implementation |
|---|---|
| On-device AI | Local Qwen 3.5 4B model through llama.cpp; local Whisper transcription |
| Inputs | Typed instructions, selected/shared text, photos, camera and voice |
| Image understanding | On-device OCR and object detection |
| Drafting | Rewrite, email, WhatsApp message and calendar previews |
| Agent tools | Facts/serial extraction, device clock, decimal calculator, verification and clarification |
| Safety | Preview-first workflow; protected-value/semantic checks; explicit user gesture for handoff; no send tool |
| Personalization | Saved writing styles, correction examples and reusable local routines |
| Productivity | Visit workflow, sample tasks, saved drafts, insights and floating orb |
| Integrations | User-mediated Gmail/WhatsApp/Calendar handoffs; no inbox sync or background chat reading |

Source of truth: `README.md`, `docs/BUILD.md`, `docs/UI.md`, and `app/src/main/java/dev/relay/`.

## Inspiration scan

### Muse (Meta) — personal agent patterns
- Natural ongoing conversation and side chats.
- Multi-step task plans, progress tracking and goal-oriented follow-through.
- Connectors to services such as email and calendar.
- Background reminders/monitoring and proactive suggestions.
- Approval controls for consequential actions and an activity view.

**Tavi adaptation:** local conversation continuity, user-created task plans, local reminders, visible activity/progress, and explicit confirmation before any external handoff. Cloud browser, purchases and always-on monitoring are not part of the current offline architecture.

Reference: https://ai.meta.com/muse/

### Grok — research and multimodal assistant patterns
- Search-grounded answers with citations and follow-up research.
- Reasoning mode and auditable multi-agent research.
- Voice conversations, image/file understanding and code help.
- Image/video creation and persistent conversation context.

**Tavi adaptation:** clearer reasoning summaries/tool traces, source-aware answers for user-provided files, stronger follow-up context, and better voice/file workflows. Live web search, remote multi-agent execution and media generation require a separately approved online service; they must not silently compromise offline mode.

Reference: https://x.ai/grok

### Instinct — proactive personal assistant patterns
- Message/voice-first interaction with photos and files.
- Persistent memory and task continuity across channels.
- Proactive follow-ups, scheduled briefings and reminders.
- Research reports and generated work files.
- Connectors and delegated tasks, with approval for important actions.
- Trusted-person coordination.

**Tavi adaptation:** local searchable conversation history, opt-in memory controls, scheduled on-device reminders, exportable reports/drafts, and shareable task summaries. Do not add payment, account automation, phone calls or agent-to-agent access without a separate security and permissions design.

Reference: https://instinct.com/

## Proposed feature backlog

Status key: **Done** = implemented in the first feature batch (runtime validation on a device is still pending); **P0** = next foundation work; **P1** = high value; **P2** = optional later.

### P0 — Make the existing assistant feel complete

- [ ] **Conversation history and search** — persist chats locally, rename/delete conversations, search messages, resume a thread. Provide clear delete controls.
- [ ] **Context-aware follow-ups** — carry the selected conversation context into follow-up requests; show when context is being used and allow starting a clean chat.
- [ ] **Task plan + progress view** — break a multi-step request into small steps, show pending/running/done/blocked, allow pause/cancel/retry. Keep tool execution allow-listed.
- [ ] **Activity and source details** — show concise steps, input sources and checks performed; never expose hidden chain-of-thought. Explain results with short summaries and tool evidence.
- [ ] **Draft versioning** — keep original and edited versions, compare changes, undo/redo, and restore a prior draft.
- [ ] **Permission and privacy centre** — explain on-device data storage, list saved memories/preferences/routines, export and delete local data, and show any future network permission clearly.
- [ ] **UI consistency pass** — align spacing, typography, button styles, icon sizes, empty/loading/error states and accessibility labels with the existing restrained Tavi visual language.

### P1 — Useful personal-agent capabilities

- [ ] **Local reminders** — create one-time reminders from natural language; schedule with Android WorkManager/AlarmManager as appropriate; request notification permission; provide edit, snooze and delete.
- [ ] **Daily briefing (user-triggered first)** — summarize selected local reminders, saved goals and user-provided notes. Do not invent live news while offline.
- [ ] **Goals and task lists** — create goals, milestones and checklists; track progress locally; suggest next steps only when asked or explicitly enabled.
- [ ] **File understanding** — import PDF/text documents, extract key points and answer questions with page/source references; all processing stays on-device where feasible.
- [ ] **Exportable deliverables** — generate a clean text/Markdown report or checklist and share it through Android Sharesheet; add PDF only after testing storage and rendering.
- [ ] **Voice conversation improvements** — push-to-talk, clear recording/transcription states, interruption/cancel behavior and transcript editing before execution.
- [ ] **More local routines** — templates for meeting follow-up, study plan, expense note, travel checklist and customer update; routines remain editable and user-owned.

### P2 — Optional extensions (design separately)

- [ ] **Opt-in live research** — online search with citations behind an explicit network toggle; clearly label online sources and retain a reliable offline fallback.
- [ ] **Optional connectors** — calendar/email/task integrations with least-privilege scopes, visible permissions and confirmation before writes. Prefer Android intents first.
- [ ] **Cross-device backup/sync** — encrypted, opt-in export/import before any account-based sync.
- [ ] **Multi-agent research** — parallel independent research tasks only if a safe remote backend is approved; show sources and merge summaries, not hidden reasoning.
- [ ] **Image generation** — optional remote capability only; clearly distinguish generated media from local OCR/vision.
- [ ] **Trusted sharing** — share a task or report with a person only after preview and confirmation; no agent-to-agent communication in the first version.

## UI / UX rules (apply to every PR)

1. Keep the current calm, minimal visual style. Use the existing palette; no rainbow gradients, excessive accent colors or decorative animations.
2. Remove redundant helper paragraphs, repeated headings, filler copy and unnecessary labels. Prefer concise action labels.
3. One primary action per screen; secondary actions should be visually quieter.
4. Reuse existing components/helpers and spacing conventions before adding new design patterns.
5. Include loading, empty, error, disabled and success states. Never leave a dead button.
6. Support large text, keyboard navigation/focus, screen readers and small screens.
7. Preserve the user's source material and make edits reviewable. Never send, purchase, book or share automatically.

## Architecture and safety guardrails

- Preserve offline-first behavior and the manifest's removal of INTERNET permission unless an online feature is explicitly approved and documented.
- Keep model tools allow-listed and validate arguments/results in Kotlin. Never let model output invoke arbitrary intents, shell commands, URLs or app actions.
- Treat model output as an untrusted proposal. External writes require a clear preview and a fresh user confirmation.
- Do not read other apps' screens, chats, inboxes or credentials in the background.
- Keep personal data local by default. Make retention, export and deletion behavior explicit.
- Add unit/UI tests for each feature, including cancellation, malformed model output, missing permissions and large text.
- Update `README.md`, `docs/UI.md` or `docs/BUILD.md` only when the user-visible behavior or setup changes.

## Suggested three-person workflow

1. Keep `main` stable. Each person creates a focused branch from the latest `main`: `feat/<short-name>`.
2. Assign separate, low-conflict areas. Example:
   - Contributor A: conversation history/search (storage + history UI).
   - Contributor B: task plan/progress (agent planning + progress UI).
   - Contributor C: reminders (notification permission + scheduling + reminder UI).
3. Before coding, claim one unchecked item here and add a short issue/PR with scope and acceptance criteria. Avoid two people editing the same Kotlin screen/file simultaneously.
4. Keep PRs small: one feature, tests, screenshots for UI changes, and a note about offline/privacy impact.
5. Rebase/update from `main`, run `./gradlew testDebugUnitTest`; run connected Android tests when the change touches device behavior.
6. Review the diff and UI, merge one PR at a time, then update this checklist on `main`. Delete merged branches.

## Definition of done

A feature is done only when it works on the target ARM64 Android device/emulator, has tests for its core behavior and failure paths, matches the existing UI, preserves offline/privacy guarantees, and has concise documentation. A checkbox is not complete merely because the screen has been added.


## Next implementation sequence — Phase 2

The first five P0 items above have been implemented on `feat/assistant-capability-roadmap`. They compiled into a debug APK; device-level runtime validation remains outstanding. Continue from `feat/tavi-next-phase`.

Build one feature per short-lived branch and PR, in this order:

1. **Permission and privacy centre** — inspect existing storage first; show what stays on-device and provide clear export/delete controls. Do not expose secrets or add network access.
2. **UI consistency and accessibility pass** — audit existing screens, standardize components and states, and add content descriptions/large-text support without redesigning Tavi.
3. **Local reminders** — natural-language reminder creation, notification permission, schedule/edit/snooze/delete, and tests for denied permission/reboot.
4. **Goals and task lists** — local goals, milestones, checklists and progress.
5. **File understanding** — import PDF/text, answer with page/source references, handle malformed/large files safely.
6. **Exportable deliverables** — share Markdown/text via Android Sharesheet; PDF only after storage/rendering tests.
7. **Voice conversation improvements** — push-to-talk states, cancel/interruption, transcript editing before execution.
8. **More local routines** — editable templates for study, meeting follow-up, expense note, travel checklist and customer update.
9. **Daily briefing** — user-triggered summary of local reminders, goals and notes; no fabricated live news in offline mode.

### Team split

- **Vinit:** PPT, feature flow/screenshots, demo narrative and documentation review.
- **Developer 1:** take one feature branch at a time, primarily Kotlin implementation and tests.
- **Developer 2:** take a separate feature with low file overlap, review/test the first developer's PR, and handle integration fixes.
- Both developers must claim a feature before coding and avoid simultaneous edits to `Assistant.kt` or other shared files.
- Each feature branch starts from the latest `feat/tavi-next-phase`; open a PR back to that integration branch. Merge only after review, unit tests, and a build. Keep `main` untouched until the phase is validated and explicitly approved.
- After each merge, update this roadmap and move to the next feature. Do not start two features that edit the same core screen at once.

## Research references

- Meta Muse: https://ai.meta.com/muse/
- Grok: https://x.ai/grok
- Instinct: https://instinct.com/
