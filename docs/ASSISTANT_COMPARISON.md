# Assistant comparison

The integrated build starts at `d525362`. It includes the code in `main`, `feat/tavi-next-phase` and `feat/assistant-capability-roadmap` at the time of testing. This checks their combined behavior. Individual branch builds can differ.

## Method

Use [five fictional prompts](../app/src/test/resources/assistant-prompts.txt) in three conversations. Keep context within each pair and reset before the report. The original comparison used Nanbeige on the Mac CPU. The replay now uses Qwen 3.5 4B. Android interaction checks run separately. The two external chats received the five messages in order in their existing threads. This leaves different prior context, so use the comparisons to identify specific errors. A read receipt gives no evidence about answer quality.

For the local replay, first build the native library with the [model test setup](TESTING.md). Then run this from the repository root.

```sh
RELAY_JNI="$PWD/build/host/librelay.dylib" ./gradlew --offline testDebugUnitTest --tests '*AssistantComparisonTest' --rerun-tasks
```

The replay has no messaging client. Review the test output for factual meaning, tone, brevity, correct separation of drafts, changes to time and room, source attribution and unsupported conclusions. Automated assertions cover only a subset. Keep personal conversations and screenshots out of test fixtures.

## Observed behavior

Dots displayed a centered companion, a growing composer, blue outgoing messages and read receipts. No answer appeared for any of the five messages during observation. Instinct replied to all five via Messages. It split the calendar entry and the email into distinct replies. A text checklist in a chat establishes formatting only. No real tasks, reminders, calendar events, purchases or account connections were requested.

| Scenario | Instinct | Tavi baseline |
| --- | --- | --- |
| Hinglish invoice rewrite | Kept amount, speaker and send date | Duplicated currency symbol and lost the first-person promise |
| Warmer WhatsApp follow-up | Correct total, missed separate line | Omitted total and implied prints were included in the quoted amount |
| Three study steps | Checked only step one | Correct status, verbose |
| Move session and draft two items | Kept room and date at 7 pm | Proposed a plan instead of drafting |
| Compare two small data sources | Combined 30 orders, 10% returns and limitations | Individual rates only, excessive detail |

## Changes under test

- Inline edits now use the same protected facts and meaning checks as attached text. The local rewrite kept the first-person promise to send the invoice on 23 March. A quantity and unit price in the follow-up produced a separate line reading “37 prints × ₹83 = ₹3,071”.
- The composer grows to four lines. No-save wording suppresses automatic draft versions and saved plans for recognized preview requests. Explicit save and handoff controls remain available. This text heuristic is not a general private mode.
- A time change can produce two editable sections with separate copy controls. The local formatter requires a single dated room heading and confirmation of the same facts in the preceding request. Other phrasing can still trigger clarification. Neither draft writes to a calendar or sends mail.
- The short report included the correct pooled rate and both sources. It still exceeded the requested length and exposed Markdown. The checklist also included unnecessary commentary.

## Feature coverage at the original comparison commit

| Capability | Evidence and scope |
| --- | --- |
| Conversation history and memory | Storage tests for append, reload, delete and clear. Device test reopens a calculator thread. Long-term semantic retrieval remains unverified. |
| Context-aware conversation | Paired invoice and study prompts. Ambiguous time changes bypass automatic replacement. |
| Multi-step planning and goals | Model plan generation, malformed output rejection, saved checklist, pause, resume, complete and cancel. Step completion is manual. |
| Activity and progress | Agent step events, cancellation and Android calculator activity. Background job monitoring remains absent. |
| Draft versioning and undo | Restore saved drafts within a review session and preserve unsaved edits. No general redo or cross-session timeline. |
| Privacy and memory controls | Chat deletion, explicit clipboard access, no-save previews, review before handoff. Saved style examples and routines need broader end-to-end checks. |
| Local reminders and notifications | No scheduled reminder workflow. The orb service notification is separate. |
| Daily briefings | Sample Insights opens a traceable record. No scheduled personalized briefing. |
| PDF and documents | Text and image inputs. No PDF parser or page citations. |
| Voice | Whisper sample transcription on the host. Live microphone, interruptions and continuous conversation remain unverified. |
| Reports | Short text synthesis and manual sharing. No dedicated report file export. |
| Live web and multi-agent research | Neither runs in this build. The report uses supplied notes. |
| Optional integrations | Connector search and Gmail/WhatsApp draft intents tested with Android fixtures. Calendar date parsing tested. No real account access or delivery. |
| Images and screen context | Synthetic OCR label and detector availability check. Object accuracy, physical camera and overlay permissions need dedicated device trials. |
| Local workflows | Android tests cover visit previews, inbox search, checkout decisions, training and form control, calendar update and cancellation. All use fictional records. |
| Editing and arithmetic | Typed and attached edits, guarded numbers, dates and speaker checks, clipboard, exact arithmetic and selected-text replacement. Free-form language can still change meaning. |

External comparisons apply only to the five text prompts. Android-specific interactions and unimplemented features have no cross-product verdict.

## Verification on 14 December 2026

The final debug build passed 12 Android workflow tests with motion enabled and a separate native generation smoke test on the ARM64 emulator. The deterministic suite passed 43 tests. Six model-dependent tests were skipped in that command and exercised separately on the host. The three existing model tests passed. Of the three new paired and standalone replay tests, the study session initially failed because the model requested clarification. All three passed after the event formatter change. The final replay showed Room 317 on 24 February at 7 pm in both sections. Separate copying was checked in Robolectric with edited text and an invalid time change.

The first emulator run stalled on the paused plan. Reduced motion let it finish. Replacing global idle waits with control-specific waits and main thread dispatch allowed two subsequent full runs with motion enabled. No automated test contacted a bot.
