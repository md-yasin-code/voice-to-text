# VoiceFlow Offline — Whisper Turbo Q5 Android Preview

VoiceFlow is an Android on-device speech-to-text prototype targeting arm64 Android devices, including Samsung Galaxy M21.

## Current implementation in this branch
- Native ASR engine: [whisper.cpp](https://github.com/ggml-org/whisper.cpp), pinned to v1.7.5 and built with Android NDK.
- Model: OpenAI Whisper Large V3 Turbo, converted to whisper.cpp GGML and quantized as Q5_0.
- Model file: `ggml-large-v3-turbo-q5_0.bin` (574 MB).
- First-run model download is user-initiated and saved to private app-internal storage.
- SHA-256 is checked before the model is accepted:
  `394221709cd5ad1f40c46e6031ca61bce88931e6e088c188294c6d5a55ffa7e2`.
- Model weights are not packaged inside the APK.
- Audio is captured as 16 kHz mono PCM and held in memory; no audio file is written by the new recorder.
- Transcription is run locally through JNI; audio is not uploaded.
- Dark navy / charcoal rounded-panel UI with blue accents.
- arm64-v8a release target.

## First run
1. Install the APK.
2. Keep an internet connection only for the first model download. Tap **Download & load model**.
3. Wait for download and SHA-256 verification to finish, then for the model to load into memory.
4. Grant microphone permission.
5. Select Auto, Bengali or English, tap Start recording, speak, then tap Stop & transcribe.
6. After the model is installed, transcription works without an internet connection.

The model is stored in the app's private files directory. Clearing app data or uninstalling the app removes the downloaded model.

## Performance and device constraints
The 574 MB model size is the on-disk quantized weight size, not the total RAM required during inference. Loading and decoding require additional memory for model state, working buffers and audio. The app checks available memory before loading, but Android may still terminate a large inference on devices with limited free RAM. The UI uses four CPU threads as a conservative initial setting. This is not a measured performance claim: speed, peak memory, thermal throttling, Bengali accuracy and mixed Bangla-English accuracy must be benchmarked on the target phone.

## Privacy
The Android manifest includes INTERNET permission solely for the user-triggered model download. There is no speech upload endpoint in the native transcription path. Audio is held in RAM and is not intentionally persisted to disk. Once the model is installed, network access is not required for transcription.

The repository still contains the older benchmark accessibility service and optional backend source. The new Whisper UI path does not call the backend. Do not enable or configure online text-cleanup features if strict offline use is required.

## Build
GitHub Actions workflow: `.github/workflows/android-ci.yml`.
The build fetches the pinned whisper.cpp source and compiles native libraries for arm64-v8a. The signed release job requires the four VoiceFlow signing secrets configured in repository Actions secrets.
