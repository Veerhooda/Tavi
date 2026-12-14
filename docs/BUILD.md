# Running Tavi

## Install
Use an ARM64 Android 10+ phone or emulator. Build with Android SDK 36, NDK 28.2.13676358, CMake 3.22.1 and the Android Studio bundled JDK.

On a fresh checkout, run `bash scripts/deps.sh` before Gradle sync. This downloads pinned native sources, an EfficientDet asset and two model files, then verifies SHA-256 hashes. Network access is needed for this setup and Gradle dependencies. The app manifest removes INTERNET.

With the target running, run `scripts/install.sh` or `scripts/install.sh emulator-5560` if multiple devices are attached. Check the actual serial with adb devices. The script builds the debug APK, installs it and copies ~3.01 GiB of Qwen 3.5 4B and Whisper models into private files through run-as. They survive normal app updates. After uninstalling or clearing data, rerun the installer. Android Studio Run alone does not install these two files. The debug APK includes OCR and object detection.

For emulation, use an ARM64 system image with enough free storage for the models. Enable microphone input for dictation. Measure interactive speed on physical hardware.

Run the installer again when upgrading from Nanbeige. Tavi reads only `qwen3.5-4b.gguf` for text inference. Allow an additional 2.56 GiB on devices with the previous weights installed. The installer verifies the new model before activating it. The previous file may still occupy storage.

## Try it
1. Launch once to configure the floating orb. Tap **Pin floating orb**, allow display over other apps for Tavi, then return. Drag the orb to either edge. Tap to summon the assistant. Stop it from the launcher or the notification. It does not read the underlying app. Use Paste or Share to supply content.
2. Select text in an editor or share content. Use Rewrite, Draft email or type an instruction and tap Run. Without attached material use the instruction field for your question. Only editable selections can offer Replace. Use Menu → Practice conversation and Keep in chat to review a fictional message without an account. Change the source freely. It follows the same model path as external selections.
3. Try asking for an arithmetic calculation. Tap **View activity** for the tool trace. For an edit, inspect the draft, try changing a number, then Copy. The app rechecks protected values before handoff. Refine uses the previous turn in the same session. No template fallback is used for rewrites. Review original text is a manual shortcut under More.
4. Select **WhatsApp** for Android sharing to WhatsApp or WhatsApp Business. **Gmail** asks for optional recipient and subject before opening the compose intent. The receiving app and any account setup are external. No unattended delivery, account access, chat reading or inbox sync. Calendar opens an editable event after preview. Local start times can be proposed from a single supported English day or ISO date with a 12-hour time. Check the date and time in Calendar. The emulator has no installed WhatsApp or Gmail. Use the practice editor, Copy and Share for account-free tests.
5. Tap the sheet orb to record up to 20 seconds. Tap again to finish. Whisper Small transcribes locally. Verify the transcript, then run it through the same agent as typed instructions. No background wake word. No global screen capture.
6. Use Image, Scan or share an image. Camera capture delegates to the installed camera. The image is decoded locally for OCR and object boxes. A generic detector may not recognize a particular appliance. Check OCR manually. In Visit update, enter a different serial to test the block, then scan or enter the actual matching serial. Fill completed and pending fields or propose them from a note. Review the two audience drafts. No automatic send.
7. Save a tone per audience from More on a reviewed draft, pending-first order or a reusable local instruction via My routines. Instructions run on new supplied text and require preview. Preferences are plain app-private settings, excluded from Android backups. Do not include personal data in instructions. From the menu, Reset preferences clears saved styles, correction examples and routines. Saved drafts have a separate delete control. No weight training, background schedules or arbitrary app control.

## What stays on the device

Saving a correction is optional. The latest accepted pair for each explicit rewrite or email action is stored in app-private preferences, up to 320 characters per side. Later prompts may carry details from the example. Use fictional data for demos. **Reset preferences** clears corrections, styles and routines. Delete saved drafts separately. No weights are updated.

## Agent boundary
Agent.kt builds a per-request JSON grammar. Model calls are restricted to available tools and validated a second time in Kotlin. Read tools can inspect protected facts, get time or evaluate one decimal operation. Observations and rejected drafts go back into the next prompt. Each successful read is available once per request. A maximum of five decisions and two verification generations prevents runaway retries. Each generation is capped at 480 tokens with a 3,584-token prompt limit. Voice, typed instructions and stored routines enter the same loop. The native runtime unloads one model before opening the other to reduce peak memory.

The agent proposes an answer, clarification, draft or calendar preview. Only the Android UI can actually hand content off. No send tool exists. The visit form still compares two labels and assembles confirmed status fields in Kotlin. Only its note extraction uses inference. OCR and the camera require a user gesture. The app never reads a background chat.

Only transformations with a separate attached source have an exact source comparison. The guard checks number tokens, month names, English weekdays, AM/PM and serials. It flags some lost first-person commitments, dropped negations and total loss of shared longer words in Latin-script rewrites. These checks can block legitimate translations and miss changed meaning. A second model call checks meaning on source-backed message and email edits. This is fallible and uses the same model. Manually edited drafts get syntax checks, not another model audit. All outputs need human review. Exact two-operand arithmetic queries use the decimal calculator directly. For a model-directed calculation the answer must contain the computed value. The model can still misinterpret operands or add incorrect statements.

## Verification
- `./gradlew testDebugUnitTest` runs rule and Robolectric UI tests including mocked compose intents.
- After installing models, `./gradlew connectedDebugAndroidTest` on one target runs synthetic label OCR, detector invocation and a tiny local generation smoke test. This does not establish recognition accuracy or real-world latency.
- Keep real accounts off competition devices. Use fictional inputs and distinguish local templates from generated output in demos.

## Dependencies and attribution
- [llama.cpp v1.1.1](https://github.com/ggml-org/llama.cpp/tree/v1.1.1) and [whisper.cpp v1.9.6](https://github.com/ggml-org/whisper.cpp/tree/v1.9.6). See their MIT notices in [notices](../notices).
- [Qwen3.5-4B Q4_K_M](https://huggingface.co/unsloth/Qwen3.5-4B-GGUF) and [multilingual Whisper Small](https://huggingface.co/ggerganov/whisper.cpp/blob/main/ggml-small.bin).
- [ML Kit Text Recognition](https://developers.google.com/ml-kit/vision/text-recognition/v2/android), [TensorFlow Lite](https://github.com/tensorflow/tensorflow), [EfficientDet Lite0 with embedded label map](https://storage.googleapis.com/download.tensorflow.org/models/tflite/task_library/object_detection/android/lite-model_efficientdet_lite0_detection_metadata_1.tflite). Exact source URLs and hashes are in scripts/. Review all third-party terms and include required notices before redistribution.
- Earlier [Beacon](https://github.com/Veerhooda/Qualcomm-Incident-Report) served as an architectural reference. Tavi's app code was written in this workspace.

## Real-model integration tests on macOS
Run `scripts/test-models-mac.sh` with a full JDK providing JNI headers and the Android SDK CMake tools. It builds a local CPU library from the same C++ and runs a calculator round trip, Gmail drafting, a Hinglish rewrite and offline transcription of whisper.cpp’s bundled speech recording. These tests use real models, not the scripted model test doubles in AgentTest. The live tests are skipped by default unless RELAY_JNI points to the built library. Use fictional inputs. The host tests do not establish Android speed or live microphone accuracy.
