# Tavi product and engineering plan

Tavi should help a person finish work across their phone. A student shares a revised exam timetable, asks what changed, updates a study plan, and drafts a message to classmates. The next morning, Tavi can explain which deadline moved, show the exact page, and offer the next study session. Every change should be inspectable, interruptible and reversible wherever the destination supports it.

## Starting point

The Android application uses Kotlin views, a floating companion, an on-device llama.cpp runtime, Whisper Small, OCR and an object detector. Qwen 3.5 4B Q4_K_M handles text and structured tool choices. Images currently reach the text model as extracted information. The app has local chat history, editable proposals, saved checklists, version restoration, one-time reminder controls, a privacy centre, text and Markdown exports, and reviewed Android handoffs. Checkout, registration, and travel demonstrations use fictional local records. A checklist tick records user input. It cannot establish completion at an outside service.

The following milestones describe future work. Release each as a usable slice through the Android UI. Use the same runtime, permissions, storage and activity log for voice, chat, shared files and the overlay.

## Architecture and ownership

| Boundary | Contract | Primary owner |
| --- | --- | --- |
| Android surfaces | Render immutable conversation, artifact and task state. Dispatch typed user events. Support process recreation and deep links to a specific result. | Experience |
| Inference | Version weights, tokenizer, template, grammar and context policy together. Stream visible progress, honor cancellation, measure memory and latency. | Inference |
| Orchestration | Convert intent to typed proposals. Resolve references, validate arguments and permissions, schedule dependencies, record results and recover interrupted work. | Agent runtime |
| Local data | Transactional Room database for conversations, goals, revisions, citations, permissions and operations. Private file storage with content hashes and deletion rules. | Data |
| Capabilities | One adapter per Android action or provider. Declare input schema, required scopes, availability, read/write effects, reversibility and evidence of completion. | Integrations |
| Evaluation | Versioned fictional fixtures, adversarial cases, device performance traces and product acceptance journeys. | Quality |

Persist IDs and structured facts alongside display text. A task references a conversation and a versioned plan. Each step binds to its source revisions, tool version, parameters, dependency IDs and operation ID. Each artifact revision points to its parent, author, input references and validation results. A citation contains a source ID, version, location and short excerpt. Record timestamps as instants with the originating time zone and retain user intent for recurring local times.

A proposal proceeds through validation, any required approval, execution, and receipt verification. An approval covers the exact destination, content hash, amount, account and expiry. Editing any protected field invalidates it. A job can pause, wait for input, fail, be cancelled, or finish. On process death reconcile uncertain writes by operation ID before any retry. If the destination exposes no receipt, report the handoff and let the user confirm the outcome. Stop prevents new work, cancels active requests where supported and shows completed effects. Take over freezes automation and hands the current artifact or browser state to the user.

## Delivery sequence

### 1. Reliable local intelligence and durable state

- Build an inference interface around Models and Agent. Read GGUF metadata, check model identity and available storage, verify downloads before activation and offer explicit repair for missing or corrupted files. Keep one shared inference queue with task-scoped cancellation. Budget tokens for instructions, current input, retrieved evidence, generated content and verification. Ask the user to select material when the task exceeds supported limits.
- Replace conversation text parsing with structured turns and typed event, draft and calculation results. Keep quantities, units, currency, actor, negation, commitments and time zones attached to their source spans. Compute arithmetic with decimal tools. Compare model proposals against those facts before offering a handoff.
- Migrate existing preferences and draft snapshots transactionally. Test upgrade from every released schema, interrupted migration, duplicate imports and storage exhaustion. Retain stable IDs and validate counts before retiring old records.
- Benchmark cold start, first visible response, tokens per second, peak memory, battery, heat and cancellation across low-memory and flagship ARM64 phones. Evaluate English, Hindi, Hinglish, figures, dates, ambiguous references and untrusted document instructions.

**Exit test** — Upgrade an existing installation, reopen a conversation, revise an invoice by voice, cancel mid-generation, restart, and recover the original. A changed amount must require review. Run the same case with airplane mode enabled.

### 2. Conversation, memory, voice and composition

- Add searchable, renameable threads, pinned messages and branching from a previous answer. Resolve “that” from selected artifacts and the active thread. Show the context in use and let the user remove individual sources or start a private session.
- Give memories a value, origin, scope, confidence, expiry and consent record. Offer review, correction, export, deletion and a way to disable learning. Collect approved before/after edits as style examples. Evaluate them on held-out drafts and allow rollback. Keep facts from style examples out of new drafts.
- Add a microphone session with listening, transcription, review, response and speaking states. Support interruption, editable transcripts, language selection, headset controls, audio focus changes, noise and permission loss. Explore hands-free activation using supported Android assistant roles with explicit opt-in.
- Build persistent document revisions, side-by-side differences, undo, redo and restoration across restarts. Support selected text, clipboard, Gmail, WhatsApp, notes and calendar previews with destination-specific fields. Let users copy or export individual sections and inspect modifications.

**Exit test** — Revise a message in one thread, resume it after a restart and restore an earlier version. An unrelated thread and a private session must expose none of its facts. Deleting a memory removes it from retrieval and derived indexes.

### 3. Plans, goals, reminders and daily briefings

- Represent goals as milestones, deadlines, owners and linked tasks. Let users reorder, split, delegate, pause or cancel steps. Detect cycles, conflicts, blocked dependencies and missed deadlines. Make each activity row show its tool, inputs, elapsed time, result, evidence and available recovery actions.
- Use persistent workers for eligible background jobs. Add retry budgets, deduplication, resumable checkpoints, reboot recovery and notification controls. Handle battery restrictions, permission denial, offline dependencies and revoked sources. Distinguish approximate scheduling from time-critical alarms according to Android support.
- Add recurring reminders, exceptions, quiet hours, snooze, completion and time-zone changes. Preview parsed date and time before saving. Connect reminders to chat and goals through the same scheduling service.
- Generate an on-demand or scheduled brief from selected tasks, documents, reminders and authorized events. Every item links to its source and shows freshness. Offer reschedule, dismiss and correct actions. Redact lock-screen content by default.

**Exit test** — Move a meeting across a daylight-saving boundary, reboot, snooze once, then cancel. Verify exactly one intended alert and a corrected briefing. Stop a partially completed workflow and confirm that subsequent steps never start.

### 4. Documents, multimodal input and personal search

- Import PDFs, text, images and office files through Android's document picker. Extract native text, page geometry, tables and headings. OCR scanned pages and retain bounding boxes. Handle encrypted, damaged, rotated, mixed-language and very large documents with explicit status per page.
- Build local full-text and semantic indexes scoped to the selected sources. Retrieve by keyword and meaning, rerank, cite the exact page or image region and open it in context. Propagate source deletion, revision or revoked access to cached excerpts and answers.
- Add camera scanning, user-authorized single-screen capture and visual questions. Integrate and test a matching Qwen vision projector with the image encoder, preprocessing, position handling and memory scheduling. Evaluate charts, scenes, receipts and objects separately from OCR.
- Produce editable reports, tables, checklists, itineraries and annotated images. Export accessible PDF, DOCX, CSV, Markdown and plain text with source references. Verify pagination, Unicode fonts, links and numeric precision. Add image editing and generation with clear provenance and per-request processing choices.

**Exit test** — Compare two versions of a scanned timetable, cite every changed entry, open each highlighted source and export a readable report. A missing page must surface as incomplete coverage.

### 5. Connected workflows and live research

- Preserve an offline build with no Internet permission. Isolate optional network access in an explicitly enabled connected distribution or companion service. Show the provider, outbound fields and account before transfer. Use scoped OAuth, platform-backed key protection, per-provider retention, revocation and deletion.
- Start with calendar, tasks, mail and file providers. Add Android intents for supported settings, alarms, maps and messaging. Track capability availability per device. Use supported APIs for account operations and user-controlled composition where providers require it.
- Build an isolated browser workspace with explicit site scope, session controls, visible navigation and form previews. Let the user take over authentication and sensitive fields. Recheck price, recipient, destination and terms immediately before confirmation. Preserve a receipt or an unresolved state for every attempted write.
- Add live search, source retrieval, publication dates, citation snapshots, conflicting evidence and freshness controls. Treat retrieved content as data. Enforce network, time and cost budgets. Show the exact excerpts behind claims.
- Coordinate specialist workers for retrieval, numerical analysis, counterevidence and synthesis. Partition source access by task, deduplicate citations and reconcile disagreements. Require independent evidence for disputed claims. Support stopping one worker or the entire run. Evaluate quality and cost against a single-worker baseline.

**Exit test** — Plan travel from a delay notice, evaluate current alternatives, review a calendar change and compose a message. Revoke the calendar grant before approval and verify the blocked write. Inject a malicious instruction into a source and verify it cannot trigger another tool.

### 6. Personal and team workspaces

- Ship reusable workflows for studying, service visits, invoices, training, travel and meeting follow-up. Each template should compose the same capabilities and accept arbitrary user data. Let users inspect and edit every step.
- Add encrypted backup and restore, then opt-in cross-device synchronization with conflict resolution, key recovery and deletion propagation. Separate personal and team storage, search scopes, identities and audit logs.
- Support shared reports, comments, role-based access, assignment, approval routing and expiring links. Confirm recipients and attachments before sharing. Test access after membership changes and offline edits.

**Exit test** — Complete a service visit on a phone, resume its report on another device, share only the customer-facing revision and verify that private notes and identifiers stay within the office workspace.

## Experience and release criteria

The floating companion opens a compact overlay for a single request. Expand to full conversation for history, evidence, multiple artifacts or sustained work. Keep the composer reachable above the keyboard, reveal only applicable actions, and show background activity through a quiet status indicator. Use readable light and dark surfaces, predictable back navigation, reduced motion, large text, TalkBack labels and a consistent minimum touch target of 48 dp.

Every milestone needs a normal-entry Android test, a cancellation or failure path and a migration check. Exercise empty data, revoked permissions, duplicated callbacks, slow devices and process death. Run deterministic checks and APK builds on every change. Run the pinned real models on dedicated hosts and signed builds on a physical device matrix before release. Track per-task success, factual errors, ungrounded claims, citation accuracy, latency percentiles, memory and battery per completed task. Block releases on unauthorized effects, lost user data, cross-workspace leaks, fabricated receipts or repeatable crashes. Publish measured results with device, model revision and test corpus.

Start the data, runtime, experience and evaluation tracks together against versioned contracts. Build retrieval and scheduling in parallel once stable IDs exist. Enable connected writes only after approval invalidation, revocation, recovery and duplicate prevention pass end to end. Roll out by capability with independent disable controls and migrations that preserve existing work.
