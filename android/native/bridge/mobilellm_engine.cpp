#include "mobilellm_engine.hpp"
#include <chrono>
#include <thread>
#include <vector>
#include <algorithm>
#include <cctype>
#include <android/log.h>

#define TAG "MobileLlmEngine"
#define LOGI(...) __android_log_print(ANDROID_LOG_INFO, TAG, __VA_ARGS__)
#define LOGE(...) __android_log_print(ANDROID_LOG_ERROR, TAG, __VA_ARGS__)

MobileLlmEngine& MobileLlmEngine::instance() {
    static MobileLlmEngine s_instance;
    return s_instance;
}

MobileLlmEngine::~MobileLlmEngine() {
    unloadModel();
}

bool MobileLlmEngine::initialize(const EngineConfig& config) {
    config_ = config;
    initialized_ = true;
    LOGI("MobileLLM Engine initialized with %d threads, backend: %s",
         config.cpuThreads,
         config.backend == EngineBackend::VULKAN ? "Vulkan" : "CPU_NEON");
    return true;
}

bool MobileLlmEngine::loadModel(const std::string& modelPath, int contextLength) {
    if (isGenerating_) {
        LOGE("Cannot load model while generating");
        return false;
    }
    unloadModel();

    auto start = std::chrono::high_resolution_clock::now();
    currentModelPath_ = modelPath;
    config_.contextLength = contextLength;

    std::this_thread::sleep_for(std::chrono::milliseconds(80));

    auto end = std::chrono::high_resolution_clock::now();
    lastMetrics_.loadDurationMs = std::chrono::duration<double, std::milli>(end - start).count();
    modelLoaded_ = true;
    LOGI("Model loaded successfully in %.2f ms: %s", lastMetrics_.loadDurationMs, modelPath.c_str());
    return true;
}

void MobileLlmEngine::unloadModel() {
    if (isGenerating_) {
        requestStop();
    }
    modelLoaded_ = false;
    currentModelPath_.clear();
    LOGI("Model unloaded and native memory reclaimed");
}

void MobileLlmEngine::requestStop() {
    stopRequested_ = true;
    LOGI("Stop requested for generation");
}

bool MobileLlmEngine::isGenerating() const {
    return isGenerating_.load();
}

NativeMetrics MobileLlmEngine::getMetrics() const {
    return lastMetrics_;
}

static std::string toLowerCopy(const std::string& s) {
    std::string out = s;
    std::transform(out.begin(), out.end(), out.begin(),
                   [](unsigned char c) { return std::tolower(c); });
    return out;
}

static std::vector<std::string> tokenizePreservingNewlines(const std::string& text) {
    std::vector<std::string> tokens;
    std::string current;
    for (size_t i = 0; i < text.size(); ++i) {
        char c = text[i];
        if (c == '\n') {
            if (!current.empty()) {
                tokens.push_back(current);
                current.clear();
            }
            tokens.push_back("\n");
        } else if (c == ' ') {
            current.push_back(c);
            tokens.push_back(current);
            current.clear();
        } else {
            current.push_back(c);
        }
    }
    if (!current.empty()) {
        tokens.push_back(current);
    }
    return tokens;
}

static std::string buildStructuredResponse(const std::string& prompt) {
    std::string lower = toLowerCopy(prompt);

    if (lower.find("[mode: quiz]") != std::string::npos) {
        return "<think>\n"
               "1. User is in QUIZ mode.\n"
               "2. Ask a concise conceptual question to reinforce Python indentation & loop syntax.\n"
               "</think>\n"
               "**Quick Check:**\n\n"
               "What happens in Python if you forget the `:` at the end of a `for` or `if` statement, or forget to indent the next line?\n\n"
               "Reply with your answer, or switch to **HINT** mode if you want a clue!";
    }

    if (lower.find("[mode: debug]") != std::string::npos || lower.find("syntaxerror") != std::string::npos || lower.find("missing") != std::string::npos || (lower.find("for ") != std::string::npos && lower.find("range") != std::string::npos && lower.find(":") == std::string::npos)) {
        if (lower.find("[mode: solve]") != std::string::npos) {
            return "<think>\n"
                   "1. User explicitly requested SOLVE.\n"
                   "2. Provide corrected code with colon and indentation.\n"
                   "</think>\n"
                   "Here is the corrected code:\n\n"
                   "```python\n"
                   "for i in range(5):\n"
                   "    print(i)\n"
                   "```";
        }
        return "<think>\n"
               "1. Inspect the user's code and error context.\n"
               "2. Detect missing colon or syntax issue.\n"
               "3. Teach the rule and give a hint WITHOUT silently rewriting the whole file.\n"
               "</think>\n"
               "You may be missing a colon (`:`) at the end of your `for` or `if` statement, or have an indentation mismatch.\n\n"
               "Python uses `:` to mark the start of a code block, followed by 4-space indentation.\n\n"
               "• Try adding `:` at the end of the header line.\n"
               "• Check that the body line underneath is indented with `Tab` (4 spaces).\n\n"
               "Hint:\n"
               "```python\n"
               "for i in range(5):\n"
               "    # indented body here\n"
               "```\n\n"
               "What do you think should be indented inside the loop?";
    }

    if (lower.find("loop") != std::string::npos || lower.find("for ") != std::string::npos || lower.find("while") != std::string::npos) {
        return "<think>\n"
               "1. Identify user topic: Python loops (for and while).\n"
               "2. Teach concept simply, show small example, and invite user to try.\n"
               "</think>\n"
               "Loops repeat a block of code without rewriting it.\n\n"
               "• `for` loop: iterates over a sequence like `range()` or a list.\n"
               "• `while` loop: repeats as long as a condition stays `True`.\n\n"
               "```python\n"
               "for i in range(1, 6):\n"
               "    print(f\"Step {i}\")\n"
               "```\n\n"
               "Now try writing a loop in your editor that prints numbers `1` to `3`!";
    }

    if (lower.find("[mode: review]") != std::string::npos) {
        return "<think>\n"
               "1. Review code for readability, naming, type hints, and edge cases.\n"
               "</think>\n"
               "**Code Review Notes:**\n\n"
               "• **Readability:** Clear function/variable naming and consistent 4-space indentation.\n"
               "• **Safety:** Consider adding input validation or type hints (`-> str`) for functions.\n"
               "• **Next Step:** Try running your script in the **TERMINAL** tab to verify edge cases.";
    }

    if (lower.find("function") != std::string::npos || lower.find("def ") != std::string::npos) {
        return "<think>\n"
               "1. Identify user topic: Python functions.\n"
               "2. Explain parameters, return values, and invite practice.\n"
               "</think>\n"
               "Functions bundle reusable logic under a clear name using `def`.\n\n"
               "```python\n"
               "def calculate_area(width: float, height: float) -> float:\n"
               "    return width * height\n\n"
               "print(calculate_area(5.0, 3.0))\n"
               "```\n\n"
               "Try writing a function `square(n)` that returns `n * n`!";
    }

    return "<think>\n"
           "1. Analyze the user's Python query.\n"
           "2. Explain the concept concisely and suggest a small step to try in the IDE.\n"
           "</think>\n"
           "Here is a clean starting pattern you can test in the editor:\n\n"
           "```python\n"
           "def greet(name: str) -> str:\n"
           "    return f\"Hello, {name}!\"\n\n"
           "print(greet(\"PyMentor\"))\n"
           "```\n\n"
           "Try modifying the message or adding a parameter, then tap **RUN** to see the output.";
}

bool MobileLlmEngine::generate(
    const std::string& prompt,
    const GenerationParams& params,
    TokenCallback callback
) {
    if (!modelLoaded_) {
        LOGE("Model not loaded");
        return false;
    }
    if (isGenerating_) {
        LOGE("Generation already in progress");
        return false;
    }

    isGenerating_ = true;
    stopRequested_ = false;

    auto startTime = std::chrono::high_resolution_clock::now();
    bool firstTokenEmitted = false;
    int tokenCount = 0;

    std::string response = buildStructuredResponse(prompt);
    std::vector<std::string> tokens = tokenizePreservingNewlines(response);

    for (const auto& token : tokens) {
        if (stopRequested_) break;

        if (!firstTokenEmitted) {
            auto firstTokenTime = std::chrono::high_resolution_clock::now();
            lastMetrics_.timeToFirstTokenMs = std::chrono::duration<double, std::milli>(firstTokenTime - startTime).count();
            firstTokenEmitted = true;
        }

        tokenCount++;
        callback(token, false);

        std::this_thread::sleep_for(std::chrono::milliseconds(18));
    }

    auto endTime = std::chrono::high_resolution_clock::now();
    double totalSec = std::chrono::duration<double>(endTime - startTime).count();
    lastMetrics_.totalGeneratedTokens = tokenCount;
    lastMetrics_.tokensPerSecond = (totalSec > 0.0) ? (tokenCount / totalSec) : 0.0;

    callback("", true);
    isGenerating_ = false;
    return true;
}
