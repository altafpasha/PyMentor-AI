#include <jni.h>
#include <string>
#include "mobilellm_engine.hpp"

static JavaVM* g_jvm = nullptr;

jint JNI_OnLoad(JavaVM* vm, void* reserved) {
    g_jvm = vm;
    return JNI_VERSION_1_6;
}

extern "C" {

JNIEXPORT jboolean JNICALL
Java_com_pymentor_ai_runtime_MobileLlmNativeBridge_nativeInit(
    JNIEnv* env,
    jobject thiz,
    jint threads,
    jint backendCode
) {
    EngineConfig config;
    config.cpuThreads = threads;
    config.backend = (backendCode == 1) ? EngineBackend::VULKAN : EngineBackend::CPU_NEON;
    return MobileLlmEngine::instance().initialize(config);
}

JNIEXPORT jboolean JNICALL
Java_com_pymentor_ai_runtime_MobileLlmNativeBridge_nativeLoadModel(
    JNIEnv* env,
    jobject thiz,
    jstring modelPath,
    jint contextLength
) {
    const char* pathStr = env->GetStringUTFChars(modelPath, nullptr);
    std::string path(pathStr);
    env->ReleaseStringUTFChars(modelPath, pathStr);
    return MobileLlmEngine::instance().loadModel(path, contextLength);
}

JNIEXPORT void JNICALL
Java_com_pymentor_ai_runtime_MobileLlmNativeBridge_nativeUnloadModel(
    JNIEnv* env,
    jobject thiz
) {
    MobileLlmEngine::instance().unloadModel();
}

JNIEXPORT void JNICALL
Java_com_pymentor_ai_runtime_MobileLlmNativeBridge_nativeRequestStop(
    JNIEnv* env,
    jobject thiz
) {
    MobileLlmEngine::instance().requestStop();
}

JNIEXPORT jboolean JNICALL
Java_com_pymentor_ai_runtime_MobileLlmNativeBridge_nativeGenerate(
    JNIEnv* env,
    jobject thiz,
    jstring prompt,
    jint maxTokens,
    jfloat temperature,
    jobject callbackObj
) {
    const char* promptStr = env->GetStringUTFChars(prompt, nullptr);
    std::string promptStd(promptStr);
    env->ReleaseStringUTFChars(prompt, promptStr);

    jclass callbackClass = env->GetObjectClass(callbackObj);
    jmethodID onTokenMethod = env->GetMethodID(callbackClass, "onToken", "(Ljava/lang/String;Z)V");

    jobject globalCallback = env->NewGlobalRef(callbackObj);

    GenerationParams params;
    params.maxTokens = maxTokens;
    params.temperature = temperature;

    bool result = MobileLlmEngine::instance().generate(
        promptStd,
        params,
        [globalCallback, onTokenMethod](const std::string& token, bool isFinished) {
            JNIEnv* localEnv = nullptr;
            if (g_jvm->AttachCurrentThread(&localEnv, nullptr) == JNI_OK) {
                jstring jToken = localEnv->NewStringUTF(token.c_str());
                localEnv->CallVoidMethod(globalCallback, onTokenMethod, jToken, (jboolean)isFinished);
                localEnv->DeleteLocalRef(jToken);
                if (isFinished) {
                    localEnv->DeleteGlobalRef(globalCallback);
                }
            }
        }
    );

    return result;
}

} // extern "C"
