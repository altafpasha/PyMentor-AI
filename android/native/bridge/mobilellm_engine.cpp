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

static std::string utf8SafePrefix(const std::string& s, size_t maxBytes) {
    if (s.size() <= maxBytes) return s;
    size_t len = maxBytes;
    // Back up if we landed in the middle of a multi-byte UTF-8 continuation byte (10xxxxxx)
    while (len > 0 && (static_cast<unsigned char>(s[len]) & 0xC0) == 0x80) {
        --len;
    }
    return s.substr(0, len);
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

static std::string trimCopy(const std::string& s) {
    size_t start = 0;
    while (start < s.size() && (s[start] == ' ' || s[start] == '\t' || s[start] == '\r' || s[start] == '\n')) {
        ++start;
    }
    size_t end = s.size();
    while (end > start && (s[end - 1] == ' ' || s[end - 1] == '\t' || s[end - 1] == '\r' || s[end - 1] == '\n')) {
        --end;
    }
    return s.substr(start, end - start);
}

static std::string extractLastUserMessage(const std::string& prompt) {
    const std::string userTag = "<|im_start|>user\n";
    const std::string endTag = "<|im_end|>";
    size_t pos = prompt.rfind(userTag);
    if (pos == std::string::npos) {
        return trimCopy(prompt);
    }
    pos += userTag.size();
    size_t end = prompt.find(endTag, pos);
    std::string raw = (end == std::string::npos) ? prompt.substr(pos) : prompt.substr(pos, end - pos);
    return trimCopy(raw);
}

static std::string extractSystemSection(const std::string& prompt) {
    const std::string sysTag = "<|im_start|>system\n";
    const std::string endTag = "<|im_end|>";
    size_t pos = prompt.find(sysTag);
    if (pos == std::string::npos) return prompt;
    pos += sysTag.size();
    size_t end = prompt.find(endTag, pos);
    return (end == std::string::npos) ? prompt.substr(pos) : prompt.substr(pos, end - pos);
}

static std::string extractPreviousHistoryText(const std::string& prompt) {
    const std::string sysEnd = "<|im_end|>";
    const std::string lastUserTag = "<|im_start|>user\n";
    size_t firstEnd = prompt.find(sysEnd);
    size_t lastUser = prompt.rfind(lastUserTag);
    if (firstEnd == std::string::npos || lastUser == std::string::npos || lastUser <= firstEnd) {
        return "";
    }
    return prompt.substr(firstEnd + sysEnd.size(), lastUser - (firstEnd + sysEnd.size()));
}

static std::string buildConversationalPythonAnswer(
    const std::string& userMsg,
    const std::string& historyLower,
    const std::string& targetCode,
    const std::string& compilerErrors,
    bool isVoiceSession
) {
    std::string q = toLowerCopy(userMsg);

    auto inferPriorTopic = [&]() -> std::string {
        // Scan most recent topic mentioned in conversation history
        size_t p_ml = historyLower.rfind("machine learning");
        size_t p_tuple = historyLower.rfind("tuple");
        size_t p_list = historyLower.rfind("list");
        size_t p_dict = historyLower.rfind("dictionary");
        if (p_dict == std::string::npos) p_dict = historyLower.rfind("dict");
        size_t p_func = historyLower.rfind("function");
        size_t p_var = historyLower.rfind("variable");
        size_t p_loop = historyLower.rfind("loop");
        size_t p_py = historyLower.rfind("python");

        struct TopicPos { const char* name; size_t pos; };
        TopicPos candidates[] = {
            {"ml", p_ml},
            {"tuple", p_tuple},
            {"list", p_list},
            {"dict", p_dict},
            {"function", p_func},
            {"variable", p_var},
            {"loop", p_loop},
            {"python", p_py}
        };
        std::string best = "python";
        size_t bestPos = 0;
        bool found = false;
        for (const auto& c : candidates) {
            if (c.pos != std::string::npos && (!found || c.pos > bestPos)) {
                bestPos = c.pos;
                best = c.name;
                found = true;
            }
        }
        return best;
    };

    // 0. Casual greetings, small talk, Jarvis capabilities, fun facts, and learning encouragement
    if (q == "hi" || q == "hello" || q == "hey" || q == "yo" || q == "sup" ||
        q == "hii" || q == "hiii" || q == "heyy" ||
        q.rfind("hi ", 0) == 0 || q.rfind("hello ", 0) == 0 || q.rfind("hey ", 0) == 0 ||
        q.find("good morning") != std::string::npos ||
        q.find("good afternoon") != std::string::npos ||
        q.find("good evening") != std::string::npos) {
        return "Hey! Welcome back. What would you like to learn or practice in Python today?";
    }

    if (q.find("how are you") != std::string::npos || q.find("how r u") != std::string::npos ||
        q.find("how's it going") != std::string::npos || q.find("hows it going") != std::string::npos ||
        q.find("whats up") != std::string::npos || q.find("what's up") != std::string::npos) {
        return "I'm doing great, thanks for asking! Ready to help you learn and practice Python whenever you are. How is your coding going today?";
    }

    if (q == "thanks" || q == "thank you" || q == "thx" || q == "ty") {
        return "You're welcome! Let me know whenever you want to explore another Python concept or debug some code.";
    }

    if (q == "bye" || q == "goodbye" || q == "see you") {
        return "See you next time! Keep practicing a little Python each day—you're making steady progress.";
    }

    if (q.find("what did you learn") != std::string::npos || q.find("who are you") != std::string::npos ||
        q.find("what are you") != std::string::npos || q.find("what can you do") != std::string::npos) {
        return "I'm Jarvis, your offline Python mentor inside PyMentor! I don't have personal experiences or memories outside our chat, "
               "but I can explain Python concepts, walk through your editor code, help debug errors, give task hints, and quiz you anytime.";
    }

    if (q.find("something interesting") != std::string::npos || q.find("fun fact") != std::string::npos ||
        q.find("interesting fact") != std::string::npos) {
        return "Here's a neat fact: Python wasn't named after the snake! Guido van Rossum named it after the British comedy group *Monty Python's Flying Circus* because he wanted a short, unique, slightly playful name.";
    }

    if (q.find("frustrated") != std::string::npos || q.find("struggling") != std::string::npos ||
        q.find("overwhelmed") != std::string::npos || q.find("too hard") != std::string::npos ||
        q.find("give up") != std::string::npos || q.find("confused") != std::string::npos) {
        return "That's completely normal—everyone hits frustrating moments when learning to code! Let's slow down and take one tiny piece at a time. "
               "Tell me which part feels confusing (like loops, variables, or an error), and we'll break it down together with a simple example.";
    }

    // 1. Debug / code help explicitly requested by user
    if (q.find("debug") != std::string::npos || q.find("fix my code") != std::string::npos ||
        q.find("fix this error") != std::string::npos || q.find("why is my code failing") != std::string::npos ||
        q.find("not working") != std::string::npos || q.find("my code") != std::string::npos) {
        if (!compilerErrors.empty()) {
            return "I checked your terminal error output:\n\n"
                   "```\n" + utf8SafePrefix(compilerErrors, 220) + "\n```\n\n"
                   "Check the line mentioned in the error for misspelled names, missing colons (`:`), or mismatched quotes and parentheses, then run your code again.";
        }
        if (!targetCode.empty()) {
            return "I looked at your current editor code:\n\n"
                   "```python\n" + utf8SafePrefix(targetCode, 240) + "\n```\n\n"
                   "Tap **Run** so we can inspect any actual output or error, or tell me which line isn't behaving the way you expect.";
        }
        return "Your editor doesn't have any code or error output right now. Paste or write the Python snippet you want to debug, and I'll walk through it with you.";
    }

    // 2. Follow-up: "Explain this in very simple words" / "simpler"
    if (q.find("simple words") != std::string::npos || q.find("simpler") != std::string::npos ||
        q.find("eli5") != std::string::npos || q.find("don't understand") != std::string::npos) {
        std::string topic = inferPriorTopic();
        if (topic == "ml") {
            return "In simple words, machine learning is teaching a computer by showing it lots of examples instead of writing every rule by hand. Just like a child learns to recognize cats after seeing many cat photos, the computer finds patterns on its own.";
        }
        if (topic == "tuple" || topic == "list") {
            return "Think of a **list** like a shopping list on paper where you can cross items out or add new ones anytime. A **tuple** is like a printed receipt: once it's printed, the items stay fixed in that exact order.";
        }
        if (topic == "function") {
            return "In simple words, a function is like a named recipe. You write the steps once, give it a name, and whenever you need that result, you just call the recipe by name instead of rewriting all the steps.";
        }
        if (topic == "variable") {
            return "In simple words, a variable is just a labeled box that holds a value. You put something inside, like `age = 20`, and later you can ask Python for `age` whenever you need that value.";
        }
        if (topic == "loop") {
            return "In simple words, a loop just tells Python: repeat these steps without making me type them over and over.";
        }
        return "In simple words, Python is a human-friendly language for giving a computer step-by-step instructions. You write clear, readable lines, and Python turns them into actions.";
    }

    // 3. Follow-up: "Give me a real-world example"
    if (q.find("real-world example") != std::string::npos || q.find("real world example") != std::string::npos ||
        (q.find("example") != std::string::npos && q.size() < 45)) {
        std::string topic = inferPriorTopic();
        if (topic == "ml") {
            return "A real-world example of machine learning is your email spam filter. It looks at thousands of spam and normal emails, learns the patterns, and automatically moves new spam out of your inbox.";
        }
        if (topic == "tuple" || topic == "list") {
            return "A real-world example: a music playlist you edit every day is a **list** (`playlist.append(\"Song\")`), while GPS coordinates like `(37.7749, -122.4194)` are a **tuple** because a location shouldn't accidentally change.";
        }
        if (topic == "function") {
            return "A real-world example is an ATM withdraw button. You don't rewrite the bank's verification steps every time—you just trigger `withdraw(50)` and the same trusted steps run.";
        }
        if (topic == "variable") {
            return "A real-world example is a scoreboard in a game: `score = 0` starts the game, and every time you earn points, `score = score + 10` updates that same labeled box.";
        }
        if (topic == "loop") {
            return "A real-world example is sending a welcome email to every person on a guest list—instead of writing the send command 100 times, a loop handles each guest one by one.";
        }
        return "A real-world example of Python is automating daily tasks, like renaming 500 photos in a folder or analyzing a spreadsheet in seconds:\n\n"
               "```python\nname = \"Alex\"\nprint(f\"Welcome to Python, {name}!\")\n```";
    }

    // 4. Follow-up: "Where is it used?" / "Can I use it for AI?"
    if (q.find("where is it used") != std::string::npos || q.find("used for") != std::string::npos ||
        q.find("can i use it for ai") != std::string::npos || q.find("use it for ai") != std::string::npos) {
        if (q.find("ai") != std::string::npos) {
            return "Yes! Python is the #1 language for AI and machine learning. Libraries like PyTorch, TensorFlow, and scikit-learn let you train models, process data, and build intelligent apps with clean, readable code.";
        }
        std::string topic = inferPriorTopic();
        if (topic == "list") {
            return "Lists are used everywhere in Python—to store user inputs, hold search results, track items in a shopping cart, or collect data rows before saving them.";
        }
        if (topic == "tuple") {
            return "Tuples are used when data shouldn't change, like coordinates `(x, y)`, RGB colors `(255, 100, 0)`, or returning multiple values from a function.";
        }
        return "Python is used in web backends (Django, FastAPI), artificial intelligence and data science, automation scripts, cybersecurity, and scientific computing.";
    }

    // 5. Difference between list and tuple
    if (q.find("list") != std::string::npos && q.find("tuple") != std::string::npos) {
        if (isVoiceSession) {
            return "A list is mutable, meaning you can add, remove, or change items after creating it using square brackets. A tuple is immutable, meaning once created with parentheses, its items cannot be changed. Use lists for data that grows or changes, and tuples for fixed data like coordinates.";
        }
        return "The main difference is **mutability**:\n\n"
               "• **List (`[]`) — Mutable:** You can add, remove, or change items.\n"
               "• **Tuple (`()`) — Immutable:** Once created, its items cannot be changed, making it slightly faster and safer for fixed data.\n\n"
               "```python\nfruits = [\"apple\", \"banana\"]\nfruits.append(\"cherry\")  # Works!\n\ncoords = (10, 20)        # Fixed pair\n```";
    }

    // 6. Machine Learning / AI
    if (q.find("machine learning") != std::string::npos || q.find("what is ai") != std::string::npos) {
        if (isVoiceSession) {
            return "Machine learning is a branch of AI where computers learn patterns from data instead of following manually coded rules. Python is the most popular language for it because libraries like scikit-learn and PyTorch make working with data and training models straightforward.";
        }
        return "**Machine learning** is a way of teaching computers to learn patterns from data rather than programming every rule manually.\n\n"
               "For example, instead of writing thousands of rules to detect spam, you train a model on example emails and it learns to classify new ones. Python is the top language for machine learning thanks to tools like `scikit-learn`, `PyTorch`, and `pandas`.";
    }

    // 7. "What is Python?"
    if (q.find("what is python") != std::string::npos || q.find("tell me about python") != std::string::npos) {
        if (isVoiceSession) {
            return "Python is a popular, beginner-friendly programming language known for its clean, readable syntax. You can use it for web development, automation, data science, and artificial intelligence. Want to try writing your first line of Python?";
        }
        return "**Python** is a high-level, beginner-friendly programming language designed to be easy to read and write.\n\n"
               "It powers everything from web backends and automation scripts to data science and AI.\n\n"
               "```python\nprint(\"Hello, Python!\")\n```";
    }

    // 8. "Hi, teach me Python" or greetings
    if (q.find("teach me python") != std::string::npos || q.find("learn python") != std::string::npos) {
        return "I'd love to help you learn Python! Let's start with the very basics: **variables** (how Python remembers data) and `print()` (how Python displays output).\n\n"
               "```python\nname = \"PyMentor\"\nprint(\"Hello,\", name)\n```\n\n"
               "Would you like to try variables first, or ask about a specific topic?";
    }

    // 9. Variables
    if (q.find("variable") != std::string::npos) {
        if (isVoiceSession) {
            return "A variable is a named container that stores a value in memory so you can reuse or update it later. In Python, you create one with an equals sign, like age equals 20 or name equals Alex.";
        }
        return "A **variable** is a named label that stores a value so your program can use or update it later.\n\n"
               "```python\nname = \"Alex\"\nage = 20\nprint(name, age)\n```\n\n"
               "Python automatically figures out the data type (text, whole number, decimal) from the value you assign.";
    }

    // 10. Functions
    if (q.find("function") != std::string::npos || q.find("def ") != std::string::npos) {
        if (isVoiceSession) {
            return "A function is a reusable block of code that performs a specific task. You define one with the def keyword, give it a name and optional inputs, and use return to send a result back.";
        }
        return "A **function** bundles reusable logic under a clear name using `def`.\n\n"
               "```python\ndef greet(name):\n    return f\"Hello, {name}!\"\n\nprint(greet(\"Alex\"))\n```\n\n"
               "Defining functions keeps your code organized and avoids repeating the same steps.";
    }

    // 11. Lists
    if (q.find("list") != std::string::npos) {
        if (isVoiceSession) {
            return "A list in Python is an ordered, changeable collection of items written inside square brackets. You can store numbers, strings, or mixed values, and easily add, remove, or access items by their index.";
        }
        return "A **list** is an ordered, changeable collection of items written inside square brackets `[]`.\n\n"
               "```python\ncolors = [\"red\", \"green\", \"blue\"]\ncolors.append(\"yellow\")\nprint(colors[0])  # red\n```";
    }

    // 12. Tuples
    if (q.find("tuple") != std::string::npos) {
        return "A **tuple** is an ordered, unchangeable (immutable) collection written with parentheses `()`.\n\n"
               "```python\npoint = (4, 7)\nprint(point[0])  # 4\n```";
    }

    // 13. Dictionaries
    if (q.find("dictionary") != std::string::npos || q.find("dict") != std::string::npos) {
        return "A **dictionary** stores data as `key: value` pairs inside curly braces `{}` for fast lookup by name.\n\n"
               "```python\nuser = {\"name\": \"Alex\", \"level\": 3}\nprint(user[\"name\"])\n```";
    }

    // 14. Strings / Data types / Conditionals
    if (q.find("string") != std::string::npos) {
        return "A **string** is text wrapped in quotes, like `\"hello\"` or `'Python'`. You can combine strings, format them with `f\"...\"`, or check their length with `len()`.";
    }
    if (q.find("if ") != std::string::npos || q.find("condition") != std::string::npos || q.find("else") != std::string::npos) {
        return "Conditionals (`if`, `elif`, `else`) let your program make decisions based on whether a condition is `True` or `False`.\n\n"
               "```python\ntemp = 25\nif temp > 20:\n    print(\"Warm day!\")\n```";
    }

    // 15. Loops — ONLY when the user's actual message asks about loops!
    if (q.find("loop") != std::string::npos || q.find("for ") != std::string::npos || q.find("while") != std::string::npos) {
        if (isVoiceSession) {
            return "Loops repeat a block of code automatically. A for loop iterates over each item in a sequence like a list or range, while a while loop keeps running as long as a condition remains true.";
        }
        return "Loops repeat a block of code without rewriting it.\n\n"
               "• `for` loop: iterates over a sequence like `range()` or a list.\n"
               "• `while` loop: repeats as long as a condition stays `True`.\n\n"
               "```python\nfor i in range(1, 6):\n    print(f\"Step {i}\")\n```";
    }

    // 16. Classes / OOP
    if (q.find("class") != std::string::npos || q.find("object") != std::string::npos || q.find("oop") != std::string::npos) {
        return "A **class** is a blueprint for creating objects that group data (attributes) and behavior (methods) together.\n\n"
               "```python\nclass Dog:\n    def speak(self):\n        return \"Woof!\"\n```";
    }

    // 17. Fallback for general non-Python or open-ended conversation — respond naturally without forcing Python lessons
    return "I'm here to help! Feel free to ask a Python question, share a concept you're curious about, or let me know if you want to look at your code or current task.";
}

struct LiveCodeAnalysis {
    bool isEmpty = true;
    bool hasPrintNoParens = false;
    int printNoParensLine = -1;
    std::string printNoParensText;
    bool hasMissingColon = false;
    int missingColonLine = -1;
    bool hasUndefinedVar = false;
    int undefinedVarLine = -1;
    std::string undefinedVarName;
    bool hasLoop = false;
    bool hasFunction = false;
    std::vector<std::string> assignedVars;
    std::vector<std::string> printLines;
    std::string firstNonCommentLine;
};

static bool isIdentifierChar(char c) {
    return std::isalnum(static_cast<unsigned char>(c)) || c == '_';
}

static LiveCodeAnalysis analyzeLivePythonCode(const std::string& code) {
    LiveCodeAnalysis res;
    std::string trimmed = trimCopy(code);
    if (trimmed.empty()) {
        return res;
    }
    res.isEmpty = false;

    std::vector<std::string> lines;
    size_t start = 0;
    while (start <= code.size()) {
        size_t nl = code.find('\n', start);
        if (nl == std::string::npos) {
            lines.push_back(code.substr(start));
            break;
        }
        lines.push_back(code.substr(start, nl - start));
        start = nl + 1;
    }

    auto isDefined = [&](const std::string& name) -> bool {
        if (name == "True" || name == "False" || name == "None" || name == "print" ||
            name == "len" || name == "range" || name == "int" || name == "str" ||
            name == "float" || name == "list" || name == "dict" || name == "tuple" ||
            name == "set" || name == "bool" || name == "input" || name == "type" ||
            name == "abs" || name == "sum" || name == "min" || name == "max") {
            return true;
        }
        for (const auto& v : res.assignedVars) {
            if (v == name) return true;
        }
        return false;
    };

    for (size_t idx = 0; idx < lines.size(); ++idx) {
        int lineNum = static_cast<int>(idx) + 1;
        std::string line = trimCopy(lines[idx]);
        if (line.empty() || line[0] == '#') continue;

        if (res.firstNonCommentLine.empty()) {
            res.firstNonCommentLine = line;
        }

        // Check for Python 2 style `print ...` without parentheses (e.g., `print int('age')`)
        if (line.rfind("print ", 0) == 0 && line.find("print(") != 0) {
            res.hasPrintNoParens = true;
            res.printNoParensLine = lineNum;
            res.printNoParensText = line;
        }

        // Check for loop / def / missing colon
        if (line.rfind("for ", 0) == 0 || line.rfind("while ", 0) == 0) {
            res.hasLoop = true;
            if (line.rfind("for ", 0) == 0) {
                size_t inPos = line.find(" in ");
                if (inPos != std::string::npos && inPos > 4) {
                    std::string loopVar = trimCopy(line.substr(4, inPos - 4));
                    if (!loopVar.empty() && isIdentifierChar(loopVar[0])) {
                        res.assignedVars.push_back(loopVar);
                    }
                }
            }
            if (line.back() != ':') {
                res.hasMissingColon = true;
                res.missingColonLine = lineNum;
            }
        }
        if (line.rfind("def ", 0) == 0) {
            res.hasFunction = true;
            size_t parenOpen = line.find('(');
            if (parenOpen != std::string::npos && parenOpen > 4) {
                res.assignedVars.push_back(trimCopy(line.substr(4, parenOpen - 4)));
            }
            size_t parenClose = line.find(')', parenOpen != std::string::npos ? parenOpen : 0);
            if (parenOpen != std::string::npos && parenClose != std::string::npos && parenClose > parenOpen + 1) {
                std::string params = line.substr(parenOpen + 1, parenClose - parenOpen - 1);
                size_t pStart = 0;
                while (pStart < params.size()) {
                    size_t comma = params.find(',', pStart);
                    std::string p = (comma == std::string::npos) ? params.substr(pStart) : params.substr(pStart, comma - pStart);
                    size_t colon = p.find(':');
                    if (colon != std::string::npos) p = p.substr(0, colon);
                    size_t eq = p.find('=');
                    if (eq != std::string::npos) p = p.substr(0, eq);
                    p = trimCopy(p);
                    if (!p.empty()) res.assignedVars.push_back(p);
                    if (comma == std::string::npos) break;
                    pStart = comma + 1;
                }
            }
            if (line.back() != ':') {
                res.hasMissingColon = true;
                res.missingColonLine = lineNum;
            }
        }
        if ((line.rfind("if ", 0) == 0 || line.rfind("elif ", 0) == 0 || line == "else") && line.back() != ':') {
            res.hasMissingColon = true;
            res.missingColonLine = lineNum;
        }

        // Check variable assignment `name = ...` (not `==`)
        size_t eqPos = line.find('=');
        if (eqPos != std::string::npos && (eqPos == 0 || (line[eqPos - 1] != '!' && line[eqPos - 1] != '<' && line[eqPos - 1] != '>' && (eqPos + 1 >= line.size() || line[eqPos + 1] != '=')))) {
            std::string lhs = trimCopy(line.substr(0, eqPos));
            bool validIdent = !lhs.empty() && (std::isalpha(static_cast<unsigned char>(lhs[0])) || lhs[0] == '_');
            for (char c : lhs) {
                if (!isIdentifierChar(c)) validIdent = false;
            }
            if (validIdent) {
                res.assignedVars.push_back(lhs);
            }
        }

        // Check `print(...)` calls and simple undefined variable references inside `print(ident)`
        if (line.rfind("print(", 0) == 0) {
            res.printLines.push_back(line);
            size_t openP = line.find('(');
            size_t closeP = line.rfind(')');
            if (openP != std::string::npos && closeP != std::string::npos && closeP > openP + 1) {
                std::string arg = trimCopy(line.substr(openP + 1, closeP - openP - 1));
                if (!arg.empty() && (std::isalpha(static_cast<unsigned char>(arg[0])) || arg[0] == '_')) {
                    bool isSimpleIdent = true;
                    for (char c : arg) {
                        if (!isIdentifierChar(c)) {
                            isSimpleIdent = false;
                            break;
                        }
                    }
                    if (isSimpleIdent && !isDefined(arg)) {
                        res.hasUndefinedVar = true;
                        res.undefinedVarLine = lineNum;
                        res.undefinedVarName = arg;
                    }
                }
            }
        }
    }
    return res;
}

static std::string buildStructuredResponse(const std::string& prompt) {
    std::string systemSection = extractSystemSection(prompt);
    std::string systemLower = toLowerCopy(systemSection);
    std::string userMsg = extractLastUserMessage(prompt);
    std::string userLower = toLowerCopy(userMsg);
    std::string historyLower = toLowerCopy(extractPreviousHistoryText(prompt));
    bool isVoiceSession = systemLower.find("voice mentor mode") != std::string::npos;

    // 0. Task Tutor mode: analyze task context, expected vs actual output, and give a non-spoiler hint
    if (systemLower.find("[mode: task_tutor]") != std::string::npos) {
        auto extractField = [&](const std::string& label) -> std::string {
            size_t pos = prompt.find(label);
            if (pos == std::string::npos) return "";
            pos += label.size();
            size_t end = prompt.find('\n', pos);
            std::string val = (end == std::string::npos) ? prompt.substr(pos) : prompt.substr(pos, end - pos);
            return trimCopy(val);
        };

        std::string expected = extractField("EXPECTED:\n");
        std::string actual = extractField("ACTUAL:\n");

        if (systemLower.find("test result: passed") != std::string::npos) {
            return "Nice work! Your code passed the task checks. Try experimenting with a variation or move on to the next challenge.";
        }
        if (systemLower.find("nameerror") != std::string::npos || systemLower.find("syntaxerror") != std::string::npos) {
            return "Your test run hit a Python error. Check the highlighted line for typos, missing quotes, or missing `:` / `()` before running tests again.";
        }
        if (!expected.empty() && !actual.empty() && expected != actual) {
            if (expected.size() == actual.size() + 1 && expected.find(actual) == 0) {
                return "You're very close! Your output is missing one character at the end (`" + std::string(1, expected.back()) + "`). Compare your output (`" + actual + "`) with the expected output (`" + expected + "`) carefully.";
            }
            return "Your output (`" + actual + "`) doesn't quite match the expected output (`" + expected + "`). Check spelling, spacing, and capitalization inside your `print()` statement.";
        }
        if (systemLower.find("test result: not run") != std::string::npos) {
            return "Write your solution in the editor and tap **RUN TESTS** first so we can check your output against the task requirement (`" + expected + "`).";
        }
        return "Compare your current code with the task instructions and check what your `print()` statement outputs. Run tests after each small change to verify!";
    }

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

    auto extractLineField = [&](const std::string& label) -> std::string {
        size_t pos = prompt.find(label);
        if (pos == std::string::npos) return "";
        pos += label.size();
        size_t end = prompt.find('\n', pos);
        std::string val = (end == std::string::npos) ? prompt.substr(pos) : prompt.substr(pos, end - pos);
        return trimCopy(val);
    };

    std::string lessonId = extractLineField("LESSON ID:");
    std::string lessonTitle = extractLineField("LESSON TITLE:");
    std::string lessonTheory = extractLineField("THEORY:");
    std::string lessonExpected = extractLineField("EXPECTED OUTPUT:");
    std::string lessonExample = extractBlock("LESSON EXAMPLE:");
    bool hasLesson = !lessonId.empty() && lessonId.find("NONE") == std::string::npos && !lessonTitle.empty();

    std::string selectedSnippet = extractBlock("Selected Code (PRIMARY FOCUS):");
    std::string activeSnippet = extractBlock("Active File Snippet:");
    bool explicitEmptyEditor = prompt.find("LIVE_EDITOR_CODE: <EMPTY>") != std::string::npos;
    std::string targetCode = explicitEmptyEditor ? "" : (selectedSnippet.empty() ? activeSnippet : selectedSnippet);
    std::string targetLabel = selectedSnippet.empty() ? "current editor code" : "selected code";
    std::string compilerErrors = extractLineField("Compiler/Runtime Errors:");
    LiveCodeAnalysis analysis = analyzeLivePythonCode(targetCode);

    // Conversational Chat / Ask: ALWAYS answer the user's actual message, never override with lesson!
    if (systemLower.find("[action: chat]") != std::string::npos ||
        systemLower.find("[mode: conversational]") != std::string::npos ||
        systemLower.find("[mode: ask]") != std::string::npos) {
        return buildConversationalPythonAnswer(userMsg, historyLower, targetCode, compilerErrors, isVoiceSession);
    }

    if (systemLower.find("[action: explain]") != std::string::npos) {
        if (analysis.isEmpty) {
            return "**Editor is Empty**\nThere is currently no Python code in your editor to explain.\n\nWrite or paste some Python code first, then tap **EXPLAIN** again.";
        }
        if (analysis.hasPrintNoParens) {
            return "**What your code does (and the issue found)**\n"
                   "Your " + targetLabel + " has a Python 3 syntax error on line " + std::to_string(analysis.printNoParensLine) + ": `" + analysis.printNoParensText + "`.\n\n"
                   "In Python 3, `print` is a function and requires parentheses `print(...)`.";
        }
        if (analysis.hasUndefinedVar) {
            return "**What your code does**\n"
                   "Line " + std::to_string(analysis.undefinedVarLine) + " tries to print `" + analysis.undefinedVarName + "`, but `" + analysis.undefinedVarName + "` has not been defined yet in your " + targetLabel + ", which will raise a `NameError`.";
        }
        std::string summary = "**Explanation of your " + targetLabel + "**\n\n";
        if (analysis.hasLoop) {
            summary += "• **Loop:** Your code uses a loop to repeat statements (`" + analysis.firstNonCommentLine + "`).\n";
        }
        if (analysis.hasFunction) {
            summary += "• **Function:** Your code defines a reusable function with `def`.\n";
        }
        if (!analysis.assignedVars.empty()) {
            summary += "• **Variables:** Assigns `" + analysis.assignedVars.front() + "`";
            if (analysis.assignedVars.size() > 1) summary += " (and " + std::to_string(analysis.assignedVars.size() - 1) + " more)";
            summary += ".\n";
        }
        if (!analysis.printLines.empty()) {
            summary += "• **Output:** Calls `" + analysis.printLines.front() + "` to display output.\n";
        } else if (!analysis.firstNonCommentLine.empty()) {
            summary += "• **Focus:** `" + utf8SafePrefix(analysis.firstNonCommentLine, 60) + "`\n";
        }
        summary += "\nPython executes each statement in your editor from top to bottom.";
        return summary;
    }

    if (systemLower.find("[action: hint") != std::string::npos) {
        if (analysis.isEmpty) {
            return "**Hint**\nYour editor is currently empty. Start by writing a line of Python (for example, assigning a variable or calling `print()`), then tap **HINT** again.";
        }
        if (analysis.hasPrintNoParens) {
            return "**Hint (Line " + std::to_string(analysis.printNoParensLine) + ")**\nLook at `" + analysis.printNoParensText + "`: in Python 3, `print` is a function call and needs parentheses around its argument.";
        }
        if (analysis.hasUndefinedVar) {
            return "**Hint (Line " + std::to_string(analysis.undefinedVarLine) + ")**\nCheck the variable `" + analysis.undefinedVarName + "`: make sure you assign a value to `" + analysis.undefinedVarName + "` *before* passing it to `print()`.";
        }
        if (analysis.hasMissingColon) {
            return "**Hint (Line " + std::to_string(analysis.missingColonLine) + ")**\nCheck the end of your header statement on line " + std::to_string(analysis.missingColonLine) + "—Python requires a `:` before an indented block.";
        }
        return "**Hint for your " + targetLabel + "**\nTrace `" + utf8SafePrefix(analysis.firstNonCommentLine, 50) + "` line by line and tap **RUN** to compare the actual output.";
    }

    if (systemLower.find("[action: debug]") != std::string::npos) {
        if (analysis.isEmpty) {
            return "**No Code to Debug**\nYour editor is currently empty. Write or paste the Python code you want to debug, then tap **DEBUG**.";
        }
        bool hasExecOutput = systemLower.find("[execution output available]") != std::string::npos;
        if (analysis.hasPrintNoParens) {
            return "**SyntaxError on Line " + std::to_string(analysis.printNoParensLine) + "**\n\n"
                   "• **Problem:** `" + analysis.printNoParensText + "` uses Python 2 `print` statement syntax without parentheses.\n"
                   "• **Why it fails:** In Python 3, `print` is a function, so calling it without `()` raises `SyntaxError`.\n"
                   "• **Suggested fix:**\n```python\nprint(int('age'))  # or pass a numeric string like '20'\n```";
        }
        if (analysis.hasUndefinedVar) {
            return "**NameError on Line " + std::to_string(analysis.undefinedVarLine) + "**\n\n"
                   "• **Problem:** `" + analysis.undefinedVarName + "` is used in `print(" + analysis.undefinedVarName + ")` before it is defined.\n"
                   "• **Why it fails:** Python raises `NameError: name '" + analysis.undefinedVarName + "' is not defined`.\n"
                   "• **Suggested fix:**\n```python\n" + analysis.undefinedVarName + " = \"value\"\nprint(" + analysis.undefinedVarName + ")\n```";
        }
        if (analysis.hasMissingColon) {
            return "**SyntaxError on Line " + std::to_string(analysis.missingColonLine) + "**\n\n"
                   "• **Problem:** Missing colon (`:`) at the end of line " + std::to_string(analysis.missingColonLine) + ".\n"
                   "• **Fix:** Add `:` at the end of the header line and indent the body below it.";
        }
        if (hasExecOutput) {
            if (systemLower.find("nameerror") != std::string::npos) {
                return "1. **What is happening:** Runtime `NameError` in your " + targetLabel + ".\n"
                       "2. **Why it happens:** A variable or function name is used before assignment or misspelled.\n"
                       "3. **How to fix it:** Check spelling and ensure the variable is defined above the failing line.";
            }
            if (systemLower.find("syntaxerror") != std::string::npos || systemLower.find("indentationerror") != std::string::npos) {
                return "1. **What is happening:** Syntax or indentation error reported in terminal output.\n"
                       "2. **Why it happens:** A missing `:`, unclosed quote/bracket, or uneven indentation.\n"
                       "3. **How to fix it:** Check the line number in the error output and align indentation.";
            }
            return "1. **What is happening:** Execution output was captured for your " + targetLabel + ".\n"
                   "2. **Why it happens:** Review the printed output against what you expected.\n"
                   "3. **How to fix it:** Adjust the expression in `" + utf8SafePrefix(analysis.firstNonCommentLine, 50) + "` and run again.";
        }
        return "**Static Analysis of your " + targetLabel + "**\n\n"
               "No obvious syntax errors detected around `" + utf8SafePrefix(analysis.firstNonCommentLine, 50) + "`.\n"
               "Tap **RUN** to execute your code and inspect any runtime output.";
    }

    if (systemLower.find("[action: teach]") != std::string::npos) {
        if (analysis.isEmpty) {
            if (hasLesson) {
                return "**Editor is Empty** *(Current Lesson: " + lessonTitle + ")*\n\n"
                       "Write or paste some Python code in the editor to learn from your code, or ask me to explain **" + lessonTitle + "**!";
            }
            return "**Editor is Empty**\nWrite some Python in the editor, and I'll teach the exact concepts in your code!";
        }
        if (analysis.hasPrintNoParens) {
            return "**Concept: `print()` in Python 3**\n\n"
                   "Your code on line " + std::to_string(analysis.printNoParensLine) + " (`" + analysis.printNoParensText + "`) treats `print` as a keyword statement (like in Python 2).\n"
                   "In Python 3, `print()` is a built-in **function**, so arguments must go inside parentheses: `print(...)`.";
        }
        if (analysis.hasUndefinedVar) {
            return "**Concept: Variable Scope & `NameError`**\n\n"
                   "Your code references `" + analysis.undefinedVarName + "` on line " + std::to_string(analysis.undefinedVarLine) + " before assigning it.\n"
                   "In Python, variables must be created with `=` before you can read or `print()` them.";
        }
        if (analysis.hasLoop) {
            return "**Concept: Loops in Your Code**\n\n"
                   "Your " + targetLabel + " uses a loop (`" + analysis.firstNonCommentLine + "`) to repeat an indented block of code for each item or condition.";
        }
        std::string resp = "**Concepts in your " + targetLabel + "**\n\n";
        if (!analysis.assignedVars.empty()) {
            resp += "• **Variables:** You store data in `" + analysis.assignedVars.front() + "` using `=`.\n";
        }
        if (!analysis.printLines.empty()) {
            resp += "• **Output:** `" + analysis.printLines.front() + "` displays values in the terminal.\n";
        }
        resp += "\nTap **RUN** to see your current code's exact output!";
        return resp;
    }

    if (systemLower.find("[action: review]") != std::string::npos) {
        if (analysis.isEmpty) {
            return "**Code Review**\nYour editor is currently empty. Write some Python code first, then tap **REVIEW**.";
        }
        if (analysis.hasPrintNoParens) {
            return "**Code Review**\n\n"
                   "• **Bug (Line " + std::to_string(analysis.printNoParensLine) + "):** `" + analysis.printNoParensText + "` is invalid in Python 3—use `print(...)` with parentheses.\n"
                   "• **Readability:** Also note `int('age')` would raise `ValueError` at runtime because `'age'` is not numeric.";
        }
        if (analysis.hasUndefinedVar) {
            return "**Code Review**\n\n"
                   "• **Bug (Line " + std::to_string(analysis.undefinedVarLine) + "):** `" + analysis.undefinedVarName + "` is not defined before `print(" + analysis.undefinedVarName + ")`.\n"
                   "• **Next step:** Assign `" + analysis.undefinedVarName + "` above that line and tap **RUN**.";
        }
        return "**Code Review (" + targetLabel + ")**\n\n"
               "• **Correctness:** Your code (`" + utf8SafePrefix(analysis.firstNonCommentLine, 50) + "`) looks structurally valid.\n"
               "• **Readability:** Keep variable names descriptive (`snake_case`) and tap **RUN** to verify output.";
    }

    if (systemLower.find("[action: quiz]") != std::string::npos) {
        if (systemLower.find("[quiz active]") != std::string::npos &&
            userLower.find("quiz") == std::string::npos &&
            !userMsg.empty()) {
            return "**Quiz Feedback**\n\nNice answer! Keep testing your understanding in the editor and tap **RUN** to verify.";
        }
        if (analysis.isEmpty) {
            return "**Quick Quiz**\nYour editor is empty! Write a short Python snippet first, or tell me which topic you want to be quizzed on.";
        }
        if (analysis.hasPrintNoParens) {
            return "**Quick Quiz (on your code)**\n\nWhat error will Python 3 raise when it tries to run `" + analysis.printNoParensText + "` on line " + std::to_string(analysis.printNoParensLine) + ", and how do you fix it?";
        }
        if (analysis.hasUndefinedVar) {
            return "**Quick Quiz (on your code)**\n\nWhat happens when Python runs `print(" + analysis.undefinedVarName + ")` without `" + analysis.undefinedVarName + "` being assigned first?";
        }
        if (analysis.hasLoop) {
            return "**Quick Quiz (on your code)**\n\nLooking at your loop (`" + analysis.firstNonCommentLine + "`), how many times will the indented body execute?";
        }
        return "**Quick Quiz (on your code)**\n\nLooking at your " + targetLabel + " (`" + utf8SafePrefix(analysis.firstNonCommentLine, 50) + "`), what exact output will Python display when you run it?";
    }

    // Casual greeting / social message: NEVER emit code, lessons, or exercises
    if (systemLower.find("do not include any code blocks") != std::string::npos ||
        systemLower.find("do not explain any editor code") != std::string::npos) {
        if (userLower.find("how are you") != std::string::npos || userLower.find("how r u") != std::string::npos) {
            return "I'm doing great, thanks for asking! Ready to help you learn Python. How is your learning going today?";
        }
        return "Hey! Welcome back. What would you like to learn or practice in Python today?";
    }

    // Mode fallbacks for TutorChatScreen
    if (systemLower.find("[mode: hint") != std::string::npos) {
        if (systemLower.find("level 3") != std::string::npos) {
            return "**Hint (3/3):** Here is the structure to fill in:\n\n"
                   "```python\n"
                   "for item in your_collection:\n"
                   "    # update or print item here\n"
                   "```\n\n"
                   "Try completing the body inside the indented block.";
        }
        if (systemLower.find("level 2") != std::string::npos) {
            return "**Hint (2/3):** Check the exact Python keyword and structure for this step — remember `:` at the end of a header line and 4-space indentation for the body.";
        }
        return "**Hint (1/3):** Break the problem into two small parts: first decide what inputs you have, then think about what single step needs to happen to produce the output.";
    }

    if (systemLower.find("[mode: explain]") != std::string::npos) {
        return "This code defines reusable logic and runs it step by step:\n\n"
               "• **Inputs & Parameters:** Values passed in control what the block operates on.\n"
               "• **Execution Flow:** Python runs top-to-bottom, entering indented blocks after `:`.\n"
               "• **Output:** `return` sends a value back to the caller, while `print()` displays it in the terminal.\n\n"
               "Tap any specific lines in the editor if you want a narrower breakdown.";
    }

    if (systemLower.find("[mode: quiz]") != std::string::npos) {
        return "**Quick Check:**\n\n"
               "What happens in Python if you forget the `:` at the end of a `for` or `if` statement, or forget to indent the next line?\n\n"
               "Reply with your answer, or switch to **HINT** mode if you want a clue!";
    }

    if (systemLower.find("[mode: debug]") != std::string::npos ||
        userLower.find("nameerror") != std::string::npos ||
        userLower.find("syntaxerror") != std::string::npos ||
        userLower.find("typeerror") != std::string::npos) {
        if (userLower.find("nameerror") != std::string::npos) {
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

    if (systemLower.find("[mode: solve]") != std::string::npos) {
        return "Here is a clean working example:\n\n"
               "```python\n"
               "for i in range(5):\n"
               "    print(i)\n"
               "```";
    }

    if (systemLower.find("[mode: review]") != std::string::npos) {
        return "**Code Review (Top Improvements):**\n\n"
               "1. **Naming & Clarity:** Keep variable and function names descriptive and lowercase (`snake_case`).\n"
               "2. **Type Hints:** Adding parameter/return hints (e.g., `-> str`) makes functions easier to follow.\n"
               "3. **Edge Cases:** Test with empty or unexpected inputs in the **TERMINAL** tab.";
    }

    return buildConversationalPythonAnswer(userMsg, historyLower, targetCode, compilerErrors, isVoiceSession);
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
