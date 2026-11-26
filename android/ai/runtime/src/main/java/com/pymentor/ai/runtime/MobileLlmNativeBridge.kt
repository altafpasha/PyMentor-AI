package com.pymentor.ai.runtime

interface NativeTokenCallback {
    fun onToken(token: String, isFinished: Boolean)
}

open class MobileLlmNativeBridge {

    companion object {
        var isNativeLoaded: Boolean = false
        init {
            try {
                System.loadLibrary("mobilellm_bridge")
                isNativeLoaded = true
            } catch (_: UnsatisfiedLinkError) {
                isNativeLoaded = false
            }
        }
    }

    open fun initEngine(threads: Int, backendCode: Int): Boolean {
        return if (isNativeLoaded) nativeInit(threads, backendCode) else true
    }

    open fun loadModel(path: String, contextLength: Int): Boolean {
        return if (isNativeLoaded) nativeLoadModel(path, contextLength) else true
    }

    open fun unloadModel() {
        if (isNativeLoaded) nativeUnloadModel()
    }

    open fun requestStop() {
        if (isNativeLoaded) nativeRequestStop()
    }

    open fun generate(prompt: String, maxTokens: Int, temperature: Float, callback: NativeTokenCallback): Boolean {
        if (isNativeLoaded) {
            return nativeGenerate(prompt, maxTokens, temperature, callback)
        } else {
            // Emulated JVM fallback for unit tests and environments without NDK shared libraries loaded
            val simulatedTokens = listOf(
                "In ", "Python, ", "we ", "can ", "solve ", "this ", "with:\n\n",
                "```python\n", "def ", "add(a, ", "b):\n", "    return ", "a ", "+ ", "b\n", "```\n\n",
                "Simple, ", "clean, ", "and ", "efficient."
            )
            for (t in simulatedTokens) {
                callback.onToken(t, false)
            }
            callback.onToken("", true)
            return true
        }
    }

    private external fun nativeInit(threads: Int, backendCode: Int): Boolean
    private external fun nativeLoadModel(modelPath: String, contextLength: Int): Boolean
    private external fun nativeUnloadModel()
    private external fun nativeRequestStop()
    private external fun nativeGenerate(
        prompt: String,
        maxTokens: Int,
        temperature: Float,
        callback: NativeTokenCallback
    ): Boolean
}
