# Setup guide

## Android APK
1. Open the repository Actions tab.
2. Run Manual APK Build and choose Debug to generate an installable test APK.
3. Download the voiceflow-debug-apk artifact from the completed workflow run.
4. For automatic debug builds, push commits to main.
5. For a GitHub Release, create and push a version tag such as v1.0.0. The release workflow currently publishes an unsigned release APK; configure a persistent Android signing keystore before distributing production upgrades.

## Backend deployment
1. Deploy the backend/ Node.js service to a trusted HTTPS Node host.
2. Set provider API keys as server-side environment variables: ANTHROPIC_API_KEY, GEMINI_API_KEY, and OPENAI_API_KEY. Configure at least one provider.
3. Set PORT if required by the hosting provider.
4. Check https://YOUR_HOST/health.
5. Replace the AI_BACKEND_URL placeholder in app/build.gradle.kts with the backend HTTPS origin, then push to main to build a new APK.

The backend tries Anthropic, then Gemini, then OpenAI. Provider keys are never stored in the Android app. For production, add authentication, request quotas, rate limiting, monitoring and per-provider timeouts before exposing the endpoint publicly.

## Android permissions
- Microphone: needed for speech recognition.
- Display over other apps: needed for the floating control.
- Accessibility: enable VoiceFlow text insertion in Android Accessibility settings to use the Insert action in editable fields.

The overlay is an early MVP control surface. On this scaffold, tapping the bubble opens the main app; continuous in-overlay dictation and drag-to-position behavior are follow-up implementation work. Android speech recognition quality, language selection and availability depend on the installed recognition service/device.