# Testing Tavi

| When | Run | Evidence |
| --- | --- | --- |
| Push to `main`, `feat/**` or `codex/**`, or a PR targeting `main` or `feat/tavi-next-phase` | [Android build and unit tests](../.github/workflows/android-tests.yml) | GitHub Actions uploads the JVM report and, on success, the ARM64 debug APK. |
| Before merging a UI change | `bash scripts/test-device.sh emulator-5562` | Android instrumentation results in `build/reports/device-tests.txt`. Replace the serial with one from `adb devices`. |
| After changing prompts, models or the agent loop | `bash scripts/test-models-mac.sh` | Real Qwen 3.5 4B and Whisper checks on the Mac CPU. |

## What runs where

**GitHub** runs deterministic tests with fixture model replies and Robolectric. They cover conversation persistence, follow-up context, tool choices, invalid plan rejection, progress events, draft restoration and plan controls. CI verifies the native libraries and detector against pinned checksums. It compiles the instrumentation APK. Running those tests requires an ARM64 device. The debug APK alone lacks the two language and speech model files.

**Device** tests need an unlocked ARM64 emulator or dedicated test phone and the [Android build tools](BUILD.md). The script installs the debug app and test APK over existing copies. Use a test profile because the suite writes sample records and screenshots, and adds a calculator conversation. It checks calculator activity, reopening a thread, a seeded plan, draft previews, local workflows and image scanning. No messaging accounts are required. Inspect a capture with this command.

```sh
adb -s emulator-5562 exec-out run-as dev.relay cat files/lab-paused.png > paused.png
```

**Model** tests require a full JDK with JNI headers, CMake, and the model downloads. They check plan generation, a follow-up question, arithmetic, email, Hinglish rewriting and speech recognition. Run the JVM and model suites sequentially because both write to the same Gradle results directory. Review generated drafts for meaning even when the checks pass.

## Quick local check

```sh
bash scripts/deps.sh --build-only
./gradlew testDebugUnitTest assembleDebug assembleDebugAndroidTest
```

Open `app/build/reports/tests/testDebugUnitTest/index.html`. Live model tests skip when `RELAY_JNI` is unset. The model test script sets it for you.

See the [assistant comparison](ASSISTANT_COMPARISON.md) for the five-prompt local replay and its coverage limits.
