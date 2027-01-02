# Keep Android SpeechRecognizer callbacks and accessibility entry points discoverable.
# Android framework instantiates these components from the manifest.
-keep class com.voiceflow.ai.session.DictationService { *; }
-keep class com.voiceflow.ai.accessibility.TextInsertionService { *; }
