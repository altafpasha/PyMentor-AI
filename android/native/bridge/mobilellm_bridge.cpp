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

    jclass stringClass = env->FindClass("java/lang/String");
    jmethodID stringCtor = env->GetMethodID(stringClass, "<init>", "([BLjava/lang/String;)V");
    jstring utf8Charset = env->NewStringUTF("UTF-8");

    jclass globalStringClass = (jclass)env->NewGlobalRef(stringClass);
    jstring globalCharset = (jstring)env->NewGlobalRef(utf8Charset);
    env->DeleteLocalRef(stringClass);
    env->DeleteLocalRef(utf8Charset);

    jobject globalCallback = env->NewGlobalRef(callbackObj);

    GenerationParams params;
    params.maxTokens = maxTokens;
    params.temperature = temperature;

    bool result = MobileLlmEngine::instance().generate(
        promptStd,
        params,
        [globalCallback, onTokenMethod, globalStringClass, stringCtor, globalCharset](const std::string& token, bool isFinished) {
            JNIEnv* localEnv = nullptr;
            bool didAttach = false;
            jint getEnvRes = g_jvm->GetEnv((void**)&localEnv, JNI_VERSION_1_6);
            if (getEnvRes == JNI_EDETACHED) {
                if (g_jvm->AttachCurrentThread(&localEnv, nullptr) == JNI_OK) {
                    didAttach = true;
                }
            }
            if (localEnv != nullptr) {
                jbyteArray bytes = localEnv->NewByteArray((jsize)token.size());
                if (!token.empty()) {
                    localEnv->SetByteArrayRegion(bytes, 0, (jsize)token.size(), reinterpret_cast<const jbyte*>(token.data()));
                }
                jstring jToken = (jstring)localEnv->NewObject(globalStringClass, stringCtor, bytes, globalCharset);
                localEnv->CallVoidMethod(globalCallback, onTokenMethod, jToken, (jboolean)isFinished);
                localEnv->DeleteLocalRef(jToken);
                localEnv->DeleteLocalRef(bytes);
                if (isFinished) {
                    localEnv->DeleteGlobalRef(globalCallback);
                    localEnv->DeleteGlobalRef(globalStringClass);
                    localEnv->DeleteGlobalRef(globalCharset);
                }
                if (didAttach) {
                    g_jvm->DetachCurrentThread();
                }
            }
        }
    );

    if (!result) {
        env->DeleteGlobalRef(globalCallback);
        env->DeleteGlobalRef(globalStringClass);
        env->DeleteGlobalRef(globalCharset);
    }

    return result;
}

} // extern "C"
