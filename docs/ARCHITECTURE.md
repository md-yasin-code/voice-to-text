# VoiceFlow AI architecture

## Android
- Jetpack Compose owns the main interface.
- Android SpeechRecognizer streams partial and final recognition results.
- A foreground service owns the optional floating overlay and persistent notification.
- AccessibilityService is explicitly user-enabled in Android Settings. It is designed to insert only user-approved dictated text into the focused, enabled, editable node.
- Overlay and accessibility permissions are separate opt-ins.

## AI routing
The Node.js backend exposes POST /v1/cleanup. It tries configured providers in order: Anthropic, Gemini, OpenAI. Missing keys are skipped; provider errors are caught and the next configured provider is attempted. Provider keys are environment variables and must never ship in the APK.

## Production hardening
Before public deployment, add authentication, per-user quotas, rate limiting, request timeouts, redacted logs, abuse protection, and HTTPS. Do not collect or transmit accessibility tree contents. Speech recognition availability and language support depend on the device/provider. Transcription remains local unless the user explicitly requests AI cleanup.