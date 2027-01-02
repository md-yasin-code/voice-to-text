# Android framework-instantiated components.
-keep class com.voiceflow.ai.session.DictationService { *; }
-keep class com.voiceflow.ai.accessibility.TextInsertionService { *; }

# JNI method names are resolved by their fully-qualified Kotlin object class.
-keep class com.voiceflow.ai.speech.WhisperNative { *; }
