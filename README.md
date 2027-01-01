# VoiceFlow AI

An Android floating voice-to-text assistant built with Kotlin, Jetpack Compose, Android SpeechRecognizer, a user-authorized Accessibility Service for text insertion, and a secure multi-provider AI backend.

## Features
- Floating microphone overlay (user-enabled overlay permission)
- Real-time speech recognition using Android SpeechRecognizer
- Optional text cleanup through a backend AI router
- Accessibility-assisted insertion into the currently focused editable field
- Provider fallback: Anthropic → Gemini → OpenAI
- Three GitHub Actions pipelines: CI, tagged release APK, and manual APK build

## Architecture
- `app/`: Android application (Kotlin, Compose, AndroidX)
- `backend/`: Node.js API router; provider credentials stay server-side
- `docs/`: architecture and setup notes
- `.github/workflows/`: automated build and release workflows

## Security and privacy
Provider API keys must only be configured as backend environment secrets. Never place Anthropic, Gemini, or OpenAI keys in the Android app. Accessibility and overlay permissions are opt-in and must be enabled by the user. Speech recognition is handled by the Android speech service; text is sent to the AI backend only when the user chooses AI cleanup.

## Build
GitHub Actions builds the Android APK. See `.github/workflows/`.