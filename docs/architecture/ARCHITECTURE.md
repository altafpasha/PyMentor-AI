# PyMentor AI — System Architecture

## 1. Architectural Overview

PyMentor AI is designed as a strictly offline-first, modular Android application that integrates on-device AI inference with a secure local Python development and learning environment.

```mermaid
flowchart TD
    subgraph UI_Layer["UI Layer (Jetpack Compose & Material 3)"]
        Nav[Navigation Graph]
        HomeUI[Home Screen]
        LearnUI[Learn & Lessons UI]
        TasksUI[Tasks & Challenges UI]
        IdeUI[IDE & Editor UI]
        TermUI[Terminal Console UI]
        ChatUI[AI Tutor Chat UI]
        ModelsUI[Model Catalog & Downloads UI]
        ProfileUI[Device Profiler UI]
    end

    subgraph Presentation_Layer["Presentation Layer (Jetpack ViewModels)"]
        HomeVM[HomeViewModel]
        TutorVM[TutorViewModel]
        TaskVM[TaskViewModel]
        IdeVM[IdeViewModel]
        TerminalVM[TerminalViewModel]
        ModelsVM[ModelsViewModel]
        DeviceVM[DeviceProfileViewModel]
    end

    subgraph Domain_Application_Layer["Application Services & Domain Use Cases"]
        DeviceProfileService[Device Profiling Service]
        ModelRecommendationEngine[Model Recommendation Engine]
        ModelDownloadManager[Model Download Manager]
        AiTutorOrchestrator[AI Tutor Prompt Orchestrator]
        TaskExecutionEngine[Task & Test Validation Engine]
        ProjectFileManager[Project & Workspace Manager]
        PythonExecutionService[Python Execution Service]
    end

    subgraph Runtime_Core_Layer["Core Runtimes & Infrastructure"]
        subgraph AI_Subsystem["AI Inference Subsystem"]
            AiRuntimeService[MobileLLM Runtime Manager]
            JniBridge[JNI Native Bridge]
            NativeEngine[MobileLLM C++ Core]
            Backends["Backends: CPU (NEON) / GPU (Vulkan)"]
        end

        subgraph Python_Subsystem["Python Execution Subsystem"]
            SandboxGuard[Sandbox Security Guard]
            ProcessExecutor[Isolated Python Executor]
            StreamPipes[StdIn/StdOut/StdErr Pipes]
        end

        subgraph Local_Data["Local Persistence"]
            RoomDb[(Room SQLite DB)]
            EncryptedPrefs[Local Datastore / Preferences]
            DiskStorage[Local File Storage: Projects & Models]
        end
    end

    UI_Layer --> Presentation_Layer
    Presentation_Layer --> Domain_Application_Layer
    Domain_Application_Layer --> Runtime_Core_Layer
```

---

## 2. Layering Principles & Boundaries

1. **Strict UI Separation:**
   - The UI never calls native JNI functions directly.
   - The UI never directly launches Python scripts or processes.
   - All UI interactions are mediated through ViewModels exposing reactive Kotlin `StateFlow` and handling lifecycle awareness.

2. **Independence of Core Runtimes:**
   - The **AI Inference Subsystem** and the **Python Execution Subsystem** are completely independent modules. Failure or termination of a Python script does not affect the loaded LLM model, and model loading/unloading does not interrupt code execution.
   - The **Model Manager** operates independently of the **AI Tutor UI**; models can be scanned, downloaded, verified, and deleted regardless of whether the chat UI is active.
   - The **Task Engine** is independent from AI. Task test cases run deterministically in the Python sandbox. AI is strictly an auxiliary mentor for explanations, hints, and reviews.

3. **Background Execution & Thread Safety:**
   - All inference runs on dedicated background dispatchers (`Dispatchers.Default` / custom worker threads).
   - All Python process execution and I/O run on `Dispatchers.IO`.
   - The main Android thread is reserved exclusively for Compose 60/120fps rendering and UI events.

---

## 3. High-Level Subsystems

### 3.1 Device Intelligence & Model Profiling
- Analyzes SoC capabilities (CPU cores, ARM64-v8a, NEON, RAM, Vulkan support, thermal status, battery).
- Computes an explainable device capability tier (`Entry`, `Low`, `Medium`, `High`, `Enthusiast`).
- Calculates dynamic memory headroom to safeguard against Out-Of-Memory (OOM) conditions.

### 3.2 Model Catalog & Management
- Manages pre-configured, validated local models formatted in GGUF.
- Performs recommendation scoring matching model size and KV-cache footprint against available RAM.
- Provides resumable downloads with SHA256 integrity verification and background worker support.

### 3.3 MobileLLM Engine & Native Bridge
- JNI wrapper around embedded C++ inference runtime.
- Supports streaming token callbacks, atomic cancellation, and prompt template formatting.
- Features automatic memory unloading under system memory pressure (`onTrimMemory`).

### 3.4 Python Execution Sandbox
- Runs Python code in an isolated project workspace directory (`context.filesDir/projects/{id}`).
- Captures standard streams in real time with line-buffering.
- Enforces strict execution timeouts (default 10s), process interruption (`SIGTERM` / `SIGKILL`), and path traversal sanitization.
- Prevents automatic execution of AI-generated code by requiring explicit user confirmation.

### 3.5 Mobile IDE & Terminal
- Touch-friendly code editor with line numbers, indentation helpers, and developer toolbar.
- Integrated terminal supporting interactive script execution, stdout/stderr rendering, and a Python REPL.

### 3.6 Offline Curriculum & Task Challenge Engine
- 15 comprehensive curriculum levels (Beginner to Project-based).
- Deterministic test assertion runner testing student solutions against hidden or visible inputs/outputs.
- Local XP, streak, and progress tracking saved directly into SQLite via Room.
