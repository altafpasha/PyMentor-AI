# PyMentor AI — Data Flow & Sequence Architecture

This document describes the reactive data flows and execution sequences across key user journeys in PyMentor AI.

---

## 1. Device Hardware Profiling & Recommendation Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant App as Application Startup
    participant Profiler as DeviceProfileService
    participant Engine as ModelRecommendationEngine
    participant Catalog as ModelCatalogService
    participant UI as ModelRecommendationScreen

    User->>App: Launch App
    App->>Profiler: scanHardware()
    Profiler->>Profiler: Read /proc/cpuinfo, ActivityManager, Vulkan info
    Profiler-->>App: DeviceProfile(RAM, Cores, Tier)
    App->>Catalog: loadLocalCatalog()
    Catalog-->>App: List<ModelInfo>
    App->>Engine: computeRecommendations(profile, catalog)
    Engine->>Engine: Calculate RAM headroom (RAM - 2.5GB OS/App reserve)
    Engine-->>UI: List<ModelRecommendation> (Recommended, Compatible, Unsupported)
    UI-->>User: Display hardware summary & recommended local models
```

---

## 2. On-Device Model Download & Verification Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as ModelsScreen
    participant VM as ModelsViewModel
    participant Downloader as ModelDownloadManager
    participant Disk as LocalStorage
    participant DB as RoomDatabase

    User->>UI: Click "Download Model"
    UI->>VM: startDownload(modelId)
    VM->>Downloader: enqueue(model)
    Downloader->>Disk: Check free storage >= model.size * 1.2
    alt Insufficient Storage
        Downloader-->>VM: Error(InsufficientStorage)
        VM-->>UI: Display Storage Warning
    else Storage OK
        Downloader->>Downloader: Stream HTTP chunks to temp file (.part)
        loop Progress Updates
            Downloader-->>VM: Flow<DownloadProgress> (bytes, speed, %)
            VM-->>UI: Update Progress Bar
        end
        Downloader->>Downloader: Verify SHA-256 Checksum
        alt Checksum Matches
            Downloader->>Disk: Rename .part -> model.gguf
            Downloader->>DB: Update ModelStatus = DOWNLOADED
            Downloader-->>VM: Complete
            VM-->>UI: Display "Model Ready"
        else Checksum Mismatch
            Downloader->>Disk: Delete corrupted .part file
            Downloader-->>VM: Error(ChecksumVerificationFailed)
            VM-->>UI: Display Error & Retry option
        end
    end
```

---

## 3. Offline AI Tutor Inference Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as TutorChatScreen
    participant VM as TutorViewModel
    participant Orchestrator as PromptOrchestrator
    participant Runtime as AiInferenceEngine
    participant JNI as NativeBridge
    participant Cpp as MobileLLM Core

    User->>UI: Types question & clicks Send
    UI->>VM: sendMessage("Explain for loops")
    VM->>Orchestrator: buildPrompt(mode, history, query)
    Orchestrator-->>VM: Formatted Prompt with System Context
    VM->>Runtime: generateStream(prompt, params)
    Runtime->>JNI: nativeGenerate(prompt)
    Cpp->>Cpp: Tokenize -> Evaluate KV Cache -> Sample Next Token
    loop For Each Token
        Cpp-->>JNI: onToken(tokenString)
        JNI-->>Runtime: emit(tokenChunk)
        Runtime-->>VM: Flow<TokenChunk>
        VM-->>UI: Append token to UI message bubble (Streaming)
    end
    Cpp-->>JNI: onGenerationComplete(metrics)
    JNI-->>Runtime: emit(InferenceComplete(tps, duration))
    Runtime-->>VM: Update local conversation in Room DB
    VM-->>UI: Finalize message state
```

---

## 4. Python Execution & Sandboxed Task Evaluation Flow

```mermaid
sequenceDiagram
    autonumber
    actor User
    participant UI as TaskWorkspaceScreen
    participant VM as TaskViewModel
    participant Engine as TaskRunner
    participant Executor as PythonExecutor
    participant Sandbox as SandboxGuard
    participant Subprocess as Isolated Python Process

    User->>UI: Clicks "Run Tests"
    UI->>VM: submitSolution(code)
    VM->>Engine: evaluate(taskId, code)
    Engine->>Sandbox: prepareWorkspace(taskId, code, testHarness)
    Sandbox->>Sandbox: Validate paths, disallow traversal, check timeouts
    Sandbox->>Executor: launchProcess(workspaceDir, timeout=10s)
    Executor->>Subprocess: Fork/exec python3 test_harness.py
    
    par Stream StdOut/StdErr
        Subprocess-->>Executor: stdout lines
        Executor-->>VM: ExecutionEvent.StdOut
        VM-->>UI: Stream output to Console
    and Watchdog Timeout
        Executor->>Executor: Monitor wall-clock time
        opt If time > 10s
            Executor->>Subprocess: Send SIGTERM -> SIGKILL
            Executor-->>VM: ExecutionEvent.Timeout
            VM-->>UI: Display "Execution Timed Out"
        end
    end

    Subprocess-->>Executor: Exit code 0
    Executor-->>Engine: ExecutionSummary(exitCode=0, output)
    Engine->>Engine: Parse deterministic test assertions
    Engine->>VM: TaskEvaluationResult(allPassed=true, xp=20)
    VM-->>UI: Display Success Animation & XP reward
```
