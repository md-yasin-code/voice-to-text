# VoiceFlow Offline — M21 Benchmark (Phase 1)

Native Kotlin Android benchmark for Samsung Galaxy M21 / Android 12. This phase validates device interaction before selecting and shipping a large ASR model.

## What this APK currently tests
- Android on-device SpeechRecognizer only (no network recognizer fallback).
- Dictation launched from AccessibilityService Volume Up double press (best-effort).
- Foreground microphone session with notification Stop action and a 30-second hard cap.
- Transcript, elapsed recognition time and process PSS shown in the app.
- One insertion attempt into the focused editable field, preserving selection and restoring cursor; password fields are rejected.
- Clipboard fallback when insertion is not possible.
- Start/stop vibration patterns.

## Important: not the final offline model benchmark
This APK does NOT contain Whisper, Bengali Whisper Small, or IndicConformer weights or runtimes. It uses the Android-provided on-device recognizer as a baseline. It cannot produce comparative model speed/accuracy results. Model engines will be added after the M21 interaction test and runtime integration.

The Android recognizer may not have Bengali offline language data installed. If it reports unavailable or returns a language error, that is a device/provider limitation, not evidence that an imported model failed.

## Install and test on the M21
1. Download the voiceflow-m21-benchmark-debug-apk artifact from the latest successful Android CI run.
2. Install the APK. Open it and grant microphone permission.
3. Open Android Settings → Accessibility → Installed apps/services → VoiceFlow Benchmark → enable it.
4. Open a text field in another app (a draft message is fine; do not use a password field).
5. Press Volume Up twice within 400 ms. Confirm the microphone session starts while the other app remains foreground.
6. Speak one short Bengali sentence, one English sentence and one mixed Bangla-English sentence. Allow recognition to finish, or stop with the notification.
7. Confirm text appears in the previously focused field exactly once. Test both cursor insertion and selected-text replacement.
8. Repeat with a single short Volume Up press and with Volume Up held down. Check whether normal volume still changes. OEM firmware may block or alter this behavior.
9. Record transcript, elapsed time, PSS and any errors for each sentence.

## Samsung / Android limitations
- Accessibility key filtering is best-effort. Samsung firmware, system UI, key remapping, other accessibility services and foreground restrictions may prevent interception.
- A consumed first press cannot be replayed as a true physical key event. This build approximates a single press by calling AudioManager after 400 ms; volume stream/step may differ from Samsung's native behavior.
- Android may reject background microphone service starts depending on OS/OEM state.
- Some apps expose no editable accessibility node, hide selection offsets, or reject ACTION_SET_TEXT. Clipboard fallback is attempted only when the focused field is not a password field.
- This benchmark does not yet include session pill, Quick Settings tile, optional bubble, local model import or model inference. Those belong to later phases.

## Privacy
The manifest has no INTERNET permission. Audio is not written to disk by this benchmark app. The Android on-device recognition provider is selected explicitly; no cloud recognizer fallback is requested. Android/OEM components are outside this app's control.

## Build
GitHub Actions workflow: .github/workflows/android-ci.yml.
