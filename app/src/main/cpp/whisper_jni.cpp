#include <jni.h>
#include <string>
#include <vector>
#include <mutex>
#include "whisper.h"

namespace {
std::mutex g_mutex;
whisper_context* g_context = nullptr;

std::string fromJString(JNIEnv* env, jstring value) {
    if (!value) return {};
    const char* chars = env->GetStringUTFChars(value, nullptr);
    std::string result = chars ? chars : "";
    if (chars) env->ReleaseStringUTFChars(value, chars);
    return result;
}
}

extern "C" JNIEXPORT jboolean JNICALL
Java_com_voiceflow_ai_speech_WhisperNative_loadModel(JNIEnv* env, jobject, jstring path) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (g_context) return JNI_TRUE;
    const std::string modelPath = fromJString(env, path);
    if (modelPath.empty()) return JNI_FALSE;

    whisper_context_params contextParams = whisper_context_default_params();
    contextParams.use_gpu = false;
    contextParams.flash_attn = false;
    g_context = whisper_init_from_file_with_params(modelPath.c_str(), contextParams);
    return g_context ? JNI_TRUE : JNI_FALSE;
}

extern "C" JNIEXPORT jstring JNICALL
Java_com_voiceflow_ai_speech_WhisperNative_transcribe(JNIEnv* env, jobject, jfloatArray audio, jstring language, jint threads) {
    std::lock_guard<std::mutex> lock(g_mutex);
    if (!g_context || !audio) return env->NewStringUTF("");
    const jsize count = env->GetArrayLength(audio);
    if (count <= 0) return env->NewStringUTF("");

    std::vector<float> samples(static_cast<size_t>(count));
    env->GetFloatArrayRegion(audio, 0, count, samples.data());
    if (env->ExceptionCheck()) return env->NewStringUTF("");

    whisper_full_params params = whisper_full_default_params(WHISPER_SAMPLING_GREEDY);
    const std::string lang = fromJString(env, language);
    params.language = lang.empty() ? "auto" : lang.c_str();
    params.n_threads = threads < 1 ? 2 : (threads > 4 ? 4 : threads);
    params.greedy.best_of = 1;
    params.no_context = true;
    params.no_timestamps = true;
    params.single_segment = false;
    params.print_realtime = false;
    params.print_progress = false;
    params.print_timestamps = false;
    params.print_special = false;
    params.translate = false;

    if (whisper_full(g_context, params, samples.data(), static_cast<int>(samples.size())) != 0) {
        return env->NewStringUTF("");
    }

    std::string output;
    const int segments = whisper_full_n_segments(g_context);
    for (int i = 0; i < segments; ++i) {
        const char* segment = whisper_full_get_segment_text(g_context, i);
        if (segment) output += segment;
    }
    return env->NewStringUTF(output.c_str());
}
