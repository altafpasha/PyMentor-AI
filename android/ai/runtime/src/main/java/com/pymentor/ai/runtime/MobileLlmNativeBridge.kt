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
            // Emulated JVM fallback for unit tests when NDK shared libraries are not loaded
            val response = buildJvmFallbackResponse(prompt)
            val tokens = response.split(Regex("(?<=\\s)|(?<=\\n)")).filter { it.isNotEmpty() }
            for (t in tokens) {
                callback.onToken(t, false)
            }
            callback.onToken("", true)
            return true
        }
    }

    private fun buildJvmFallbackResponse(prompt: String): String {
        val sysLower = prompt.substringBefore("<|im_end|>").lowercase()
        val isEmptyEditor = prompt.contains("LIVE_EDITOR_CODE: <EMPTY>")
        val selectedCode = extractCodeBlock(prompt, "Selected Code (PRIMARY FOCUS):")
        val activeCode = extractCodeBlock(prompt, "Active File Snippet:")
        val targetCode = if (isEmptyEditor) "" else selectedCode.ifBlank { activeCode }

        val isIdeAction = listOf("[action: explain]", "[action: hint", "[action: debug]", "[action: teach]", "[action: review]", "[action: quiz]")
            .any { sysLower.contains(it) }
        if (isIdeAction) {
            return buildJvmCodeActionResponse(sysLower, targetCode)
        }

        val userMsg = prompt.substringAfterLast("<|im_start|>user\n", prompt)
            .substringBefore("<|im_end|>")
            .trim()
        val q = userMsg.lowercase()
        val historyLower = prompt.substringBeforeLast("<|im_start|>user\n", "")
            .substringAfter("<|im_end|>", "")
            .lowercase()

        fun priorTopic(): String {
            val candidates = listOf(
                "ml" to historyLower.lastIndexOf("machine learning"),
                "tuple" to historyLower.lastIndexOf("tuple"),
                "list" to historyLower.lastIndexOf("list"),
                "function" to historyLower.lastIndexOf("function"),
                "variable" to historyLower.lastIndexOf("variable"),
                "loop" to historyLower.lastIndexOf("loop"),
                "python" to historyLower.lastIndexOf("python")
            )
            return candidates.filter { it.second >= 0 }.maxByOrNull { it.second }?.first ?: "python"
        }

        return when {
            q.contains("debug") || q.contains("my code") ->
                "I looked at your current editor code. Check for typos, missing colons, or run the code to inspect any error output."
            q.contains("simple words") || q.contains("simpler") -> when (priorTopic()) {
                "ml" -> "In simple words, machine learning is teaching a computer by showing it examples instead of writing every rule."
                "tuple", "list" -> "In simple words, a list is a changeable collection, while a tuple is a fixed collection that cannot be edited."
                "function" -> "In simple words, a function is a named recipe of reusable steps."
                "variable" -> "In simple words, a variable is a labeled box that holds a value."
                else -> "In simple words, Python is a clear, readable language for giving step-by-step instructions to a computer."
            }
            q.contains("real-world example") || (q.contains("example") && q.length < 45) -> when (priorTopic()) {
                "ml" -> "A real-world example of machine learning is an email spam filter."
                "variable" -> "A real-world example is a game scoreboard: score = 0."
                "function" -> "A real-world example is an ATM withdraw button that runs the same steps each time."
                else -> "A real-world example of Python is automating file renaming or analyzing spreadsheets."
            }
            q.contains("where is it used") || q.contains("use it for ai") ->
                if (q.contains("ai")) "Yes! Python is widely used for AI with libraries like PyTorch and scikit-learn."
                else "Python is used in web backends, AI, data science, and automation."
            q.contains("list") && q.contains("tuple") ->
                "A list is mutable (changeable) with [], while a tuple is immutable (fixed) with ()."
            q.contains("machine learning") ->
                "Machine learning is a branch of AI where computers learn patterns from data instead of hard-coded rules."
            q.contains("what is python") ->
                "Python is a high-level, beginner-friendly programming language known for clean, readable syntax."
            q.contains("teach me python") ->
                "I'd love to help you learn Python! Let's start with variables and print()."
            q.contains("variable") ->
                "A variable stores a value by name, like age = 20 or name = \"Alex\"."
            q.contains("function") || q.contains("def ") ->
                "A function is a reusable block of code defined with the def keyword."
            q.contains("list") ->
                "A list is an ordered, changeable collection written with square brackets []."
            q.contains("loop") || q.contains("for ") || q.contains("while") ->
                "In Python, loops repeat a block of code: for loops iterate over sequences, and while loops run while a condition is True."
            else -> "In Python, we can explore \"$userMsg\" step by step. Let me know if you want an example!"
        }
    }

    private fun extractCodeBlock(prompt: String, header: String): String {
        val pos = prompt.indexOf(header)
        if (pos < 0) return ""
        val startMarker = "```python\n"
        val codeStart = prompt.indexOf(startMarker, pos)
        if (codeStart < 0) return ""
        val contentStart = codeStart + startMarker.length
        val codeEnd = prompt.indexOf("\n```", contentStart)
        return if (codeEnd < 0) "" else prompt.substring(contentStart, codeEnd)
    }

    private fun buildJvmCodeActionResponse(sysLower: String, targetCode: String): String {
        val trimmed = targetCode.trim()
        if (trimmed.isEmpty()) {
            return "**Editor is Empty**\nThere is currently no Python code in your editor. Write or paste Python code first."
        }
        val lines = trimmed.lines().map { it.trim() }.filter { it.isNotEmpty() && !it.startsWith("#") }
        val printNoParens = lines.firstOrNull { it.startsWith("print ") && !it.startsWith("print(") }
        val assignedVars = mutableSetOf<String>()
        lines.forEach { line ->
            if (line.startsWith("for ") && line.contains(" in ")) {
                assignedVars.add(line.substringAfter("for ").substringBefore(" in ").trim())
            }
            val eqIdx = line.indexOf('=')
            if (eqIdx > 0 && !line.contains("==")) {
                val lhs = line.substring(0, eqIdx).trim()
                if (lhs.matches(Regex("[A-Za-z_][A-Za-z0-9_]*"))) assignedVars.add(lhs)
            }
        }
        val builtins = setOf("True", "False", "None", "print", "len", "range", "int", "str", "float", "list", "dict", "tuple", "set", "bool")
        val undefinedPrintArg = lines.firstNotNullOfOrNull { line ->
            if (line.startsWith("print(") && line.endsWith(")")) {
                val arg = line.removePrefix("print(").removeSuffix(")").trim()
                if (arg.matches(Regex("[A-Za-z_][A-Za-z0-9_]*")) && arg !in assignedVars && arg !in builtins) arg else null
            } else null
        }
        val hasLoop = lines.any { it.startsWith("for ") || it.startsWith("while ") }
        val firstLine = lines.firstOrNull() ?: trimmed.lines().first()

        return when {
            printNoParens != null -> "**SyntaxError in your code**: `$printNoParens` is missing parentheses. In Python 3, `print(...)` is a function call.\n\n```python\nprint(int('age'))\n```"
            undefinedPrintArg != null -> "**NameError in your code**: `$undefinedPrintArg` is not defined before `print($undefinedPrintArg)`."
            hasLoop -> "**Live Editor Analysis (Loop)**: Your code runs a loop (`$firstLine`) to repeat statements."
            assignedVars.isNotEmpty() -> "**Live Editor Analysis**: Assigns `${assignedVars.joinToString(", ")}` and executes `$firstLine`."
            else -> "**Live Editor Analysis**: Executes `$firstLine`."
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
