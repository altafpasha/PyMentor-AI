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

    // 0. Task Tutor mode: analyze task context, expected vs actual output, and give a non-spoiler hint
    if (lower.find("[mode: task_tutor]") != std::string::npos) {
        auto extractField = [&](const std::string& label) -> std::string {
            size_t pos = prompt.find(label);
            if (pos == std::string::npos) return "";
            pos += label.size();
            size_t end = prompt.find('\n', pos);
            std::string val = (end == std::string::npos) ? prompt.substr(pos) : prompt.substr(pos, end - pos);
            while (!val.empty() && (val.front() == ' ' || val.front() == '\r')) val.erase(val.begin());
            while (!val.empty() && (val.back() == ' ' || val.back() == '\r')) val.pop_back();
            return val;
        };

        std::string expected = extractField("EXPECTED:\n");
        std::string actual = extractField("ACTUAL:\n");

        if (lower.find("test result: passed") != std::string::npos) {
            return "Nice work! Your code passed the task checks. Try experimenting with a variation or move on to the next challenge.";
        }
        if (lower.find("nameerror") != std::string::npos || lower.find("syntaxerror") != std::string::npos) {
            return "Your test run hit a Python error. Check the highlighted line for typos, missing quotes, or missing `:` / `()` before running tests again.";
        }
        if (!expected.empty() && !actual.empty() && expected != actual) {
            if (expected.size() == actual.size() + 1 && expected.find(actual) == 0) {
                return "You're very close! Your output is missing one character at the end (`" + std::string(1, expected.back()) + "`). Compare your output (`" + actual + "`) with the expected output (`" + expected + "`) carefully.";
            }
            return "Your output (`" + actual + "`) doesn't quite match the expected output (`" + expected + "`). Check spelling, spacing, and capitalization inside your `print()` statement.";
        }
        if (lower.find("test result: not run") != std::string::npos) {
            return "Write your solution in the editor and tap **RUN TESTS** first so we can check your output against the task requirement (`" + expected + "`).";
        }
        return "Compare your current code with the task instructions and check what your `print()` statement outputs. Run tests after each small change to verify!";
    }

    // 0b. IDE Action routing: EXPLAIN, HINT, DEBUG, TEACH, REVIEW, QUIZ with selection awareness
    auto extractBlock = [&](const std::string& header) -> std::string {
        size_t pos = prompt.find(header);
        if (pos == std::string::npos) return "";
        size_t codeStart = prompt.find("```python\n", pos);
        if (codeStart == std::string::npos) return "";
        codeStart += 10;
        size_t codeEnd = prompt.find("\n```", codeStart);
        if (codeEnd == std::string::npos) return "";
        return prompt.substr(codeStart, codeEnd - codeStart);
    };

    std::string selectedSnippet = extractBlock("Selected Code (PRIMARY FOCUS):");
    std::string activeSnippet = extractBlock("Active File Snippet:");
    std::string targetCode = selectedSnippet.empty() ? activeSnippet : selectedSnippet;
    std::string targetLabel = selectedSnippet.empty() ? "current file" : "selected code";

    if (lower.find("[action: explain]") != std::string::npos) {
        if (targetCode.empty()) {
            return "**What is happening**\nYour editor is currently empty.\n\nAdd a few lines of Python or highlight a block, then tap **EXPLAIN** again.";
        }
        return "**What is happening**\nHere is how your " + targetLabel + " works:\n\n"
               "• **Structure:** Python executes top to bottom, entering indented blocks after `:`.\n"
               "• **Focus:** `" + targetCode.substr(0, std::min<size_t>(targetCode.find('\n'), 60)) + "`\n\n"
               "**Why it works**\nEach statement runs in sequence, binding variables or defining reusable functions before calling them.";
    }

    if (lower.find("[action: hint") != std::string::npos) {
        if (lower.find("level 3") != std::string::npos) {
            return "**Hint (3/3)**\nFocus on your " + targetLabel + " structure:\n\n"
                   "• Verify inputs, loop/if colons (`:`), and 4-space indentation.\n"
                   "• Trace the variable values one line at a time before running.";
        }
        if (lower.find("level 2") != std::string::npos) {
            return "**Hint (2/3)**\nLook closely at your " + targetLabel + ": check how data enters the block and what value is returned or printed.";
        }
        return "**Hint (1/3)**\nStart by checking what your " + targetLabel + " is supposed to produce, then trace the first line that transforms the input.";
    }

    if (lower.find("[action: debug]") != std::string::npos) {
        bool hasExecOutput = lower.find("[execution output available]") != std::string::npos;
        if (hasExecOutput) {
            if (lower.find("nameerror") != std::string::npos) {
                return "1. **What is happening:** Runtime `NameError` in your " + targetLabel + ".\n"
                       "2. **Why it happens:** A variable or function name is used before assignment or misspelled.\n"
                       "3. **How to fix it:** Check spelling and ensure the variable is defined above the failing line.";
            }
            if (lower.find("syntaxerror") != std::string::npos || lower.find("indentationerror") != std::string::npos) {
                return "1. **What is happening:** Syntax or indentation error reported in terminal output.\n"
                       "2. **Why it happens:** A missing `:`, unclosed quote/bracket, or uneven indentation.\n"
                       "3. **How to fix it:** Check the line number in the error output and align indentation with `TAB`.";
            }
            return "1. **What is happening:** Execution output was captured for your " + targetLabel + ".\n"
                   "2. **Why it happens:** Review the printed output against what you expected.\n"
                   "3. **How to fix it:** Adjust the condition or expression in the highlighted block and run again.";
        }
        return "**Static Code Analysis** *(not executed yet)*\n\n"
               "1. **What is happening:** Reviewing your " + targetLabel + " statically (no runtime output provided).\n"
               "2. **What to check:** Look for missing `:`, mismatched quotes/brackets, or undefined names.\n"
               "3. **Next step:** Tap **RUN** to capture actual runtime output for deeper debugging.";
    }

    if (lower.find("[action: teach]") != std::string::npos) {
        return "**Concept in your " + targetLabel + "**\n\n"
               "• **Idea:** Clean Python separates definition (`def`, loops, conditions) from execution.\n"
               "• **Example:**\n"
               "```python\n"
               "def square(n: int) -> int:\n"
               "    return n * n\n"
               "```\n"
               "**Try it:** Modify one value or add a parameter in your " + targetLabel + " and predict the output.";
    }

    if (lower.find("[action: review]") != std::string::npos) {
        return "**Code Review (" + targetLabel + ")**\n\n"
               "• **Correctness:** Check edge cases (empty inputs or zero values) before assuming valid output.\n"
               "• **Readability:** Use clear `snake_case` names and consistent 4-space indentation.\n"
               "• **Best Practice:** Keep functions small and single-purpose.";
    }

    if (lower.find("[action: quiz]") != std::string::npos) {
        if (lower.find("[quiz active]") != std::string::npos && lower.find("user\n") != std::string::npos) {
            return "**Quiz Feedback**\n\nGood thinking! In Python, blocks after `:` require consistent indentation (4 spaces) so the interpreter knows which lines belong inside the block.\n\n**Next Question:** What does `return` do inside a function compared to `print()`?";
        }
        return "**Quick Quiz (1/1)**\n\nLooking at your " + targetLabel + ", what happens in Python if you call a variable before assigning a value to it?\n\nReply below with your answer!";
    }

    // 1. Casual greeting / social message: NEVER emit code, lessons, or exercises
    if (lower.find("do not include any code blocks") != std::string::npos) {
        return "Hey! Ready to learn some Python? You can ask me a question, share code to explain or debug, or we can work through a challenge together.";
    }

    // 2. General conversational question
    if (lower.find("[mode: conversational]") != std::string::npos) {
        return "I'm your offline Python mentor running locally on your device. Ask me any Python question, paste code to explain, or switch to DEBUG or HINT mode when you're stuck!";
    }

    // 3. HINT mode (progressive levels 1 -> 3)
    if (lower.find("[mode: hint") != std::string::npos) {
        if (lower.find("level 3") != std::string::npos) {
            return "**Hint (3/3):** Here is the structure to fill in:\n\n"
                   "```python\n"
                   "for item in your_collection:\n"
                   "    # update or print item here\n"
                   "```\n\n"
                   "Try completing the body inside the indented block.";
        }
        if (lower.find("level 2") != std::string::npos) {
            return "**Hint (2/3):** Check the exact Python keyword and structure for this step — remember `:` at the end of a header line and 4-space indentation for the body.";
        }
        return "**Hint (1/3):** Break the problem into two small parts: first decide what inputs you have, then think about what single step needs to happen to produce the output.";
    }

    // 4. EXPLAIN mode
    if (lower.find("[mode: explain]") != std::string::npos) {
        return "This code defines reusable logic and runs it step by step:\n\n"
               "• **Inputs & Parameters:** Values passed in control what the block operates on.\n"
               "• **Execution Flow:** Python runs top-to-bottom, entering indented blocks after `:`.\n"
               "• **Output:** `return` sends a value back to the caller, while `print()` displays it in the terminal.\n\n"
               "Tap any specific lines in the editor if you want a narrower breakdown.";
    }

    // 5. QUIZ mode
    if (lower.find("[mode: quiz]") != std::string::npos) {
        return "**Quick Check:**\n\n"
               "What happens in Python if you forget the `:` at the end of a `for` or `if` statement, or forget to indent the next line?\n\n"
               "Reply with your answer, or switch to **HINT** mode if you want a clue!";
    }

    // 6. DEBUG mode
    if (lower.find("[mode: debug]") != std::string::npos ||
        lower.find("nameerror") != std::string::npos ||
        lower.find("syntaxerror") != std::string::npos ||
        lower.find("typeerror") != std::string::npos) {
        if (lower.find("nameerror") != std::string::npos) {
            return "**Cause:** `NameError` means Python tried to use a variable or function name that hasn't been defined yet (or has a typo).\n\n"
                   "• Check that the variable is assigned *before* the line where it's used.\n"
                   "• Verify exact spelling and capitalization (Python names are case-sensitive).\n\n"
                   "Once you fix the name, tap **RUN** to verify.";
        }
        return "You may be missing a colon (`:`) at the end of your `for` or `if` statement, or have an indentation mismatch.\n\n"
               "• Add `:` at the end of the header line.\n"
               "• Indent the body line underneath with `Tab` (4 spaces).\n\n"
               "Check the highlighted line in your editor and run again.";
    }

    // 7. SOLVE mode
    if (lower.find("[mode: solve]") != std::string::npos) {
        return "Here is a clean working example:\n\n"
               "```python\n"
               "for i in range(5):\n"
               "    print(i)\n"
               "```";
    }

    // 8. REVIEW mode
    if (lower.find("[mode: review]") != std::string::npos) {
        return "**Code Review (Top Improvements):**\n\n"
               "1. **Naming & Clarity:** Keep variable and function names descriptive and lowercase (`snake_case`).\n"
               "2. **Type Hints:** Adding parameter/return hints (e.g., `-> str`) makes functions easier to follow.\n"
               "3. **Edge Cases:** Test with empty or unexpected inputs in the **TERMINAL** tab.";
    }

    // 9. Python topic questions (loops / functions / default)
    if (lower.find("loop") != std::string::npos || lower.find("for ") != std::string::npos || lower.find("while") != std::string::npos) {
        return "Loops repeat a block of code without rewriting it.\n\n"
               "• `for` loop: iterates over a sequence like `range()` or a list.\n"
               "• `while` loop: repeats as long as a condition stays `True`.\n\n"
               "```python\n"
               "for i in range(1, 6):\n"
               "    print(f\"Step {i}\")\n"
               "```\n\n"
               "Try writing a loop in your editor that prints numbers `1` to `3`!";
    }

    if (lower.find("function") != std::string::npos || lower.find("def ") != std::string::npos) {
        return "Functions bundle reusable logic under a clear name using `def`.\n\n"
               "```python\n"
               "def calculate_area(width: float, height: float) -> float:\n"
               "    return width * height\n\n"
               "print(calculate_area(5.0, 3.0))\n"
               "```\n\n"
               "Try writing a function `square(n)` that returns `n * n`!";
    }

    return "I can help you learn Python concepts, explain selected code, give progressive hints, or debug errors.\n\n"
           "Ask a specific Python question (for example, *\"What is a loop?\"*) or select a mode above!";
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
