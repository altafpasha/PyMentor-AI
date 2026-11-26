# PyMentor AI — Component Specifications

This document defines the responsibilities, public interfaces, and component boundaries for PyMentor AI.

---

## 1. Module Inventory

```text
android/
├── app/                      # Application entry point, DI, global navigation
├── core/
│   ├── common/               # Result types, dispatchers, extensions, logger
│   ├── device/               # Hardware detection, device profiling, tiering
│   ├── database/             # Room DB, DAOs, entities, migrations
│   ├── storage/              # Filesystem workspace, project directories, model pathing
│   ├── model/                # Domain models (DeviceProfile, ModelInfo, Task, Lesson)
│   └── security/             # Path validation, permission boundaries, execution guards
├── feature/
│   ├── home/                 # Dashboard, quick actions, status widgets
│   ├── tutor/                # AI conversation UI, mode selector (Learn/Debug/Explain)
│   ├── learn/                # Curriculum navigation, lesson viewer
│   ├── tasks/                # Interactive coding challenges, test runner UI
│   ├── ide/                  # Mobile code editor, syntax highlighting, symbol bar
│   ├── terminal/             # Console output, REPL, process control
│   ├── projects/             # Project creation, file manager, workspace explorer
│   ├── models/               # Model catalog, download manager, benchmark UI
│   └── settings/             # Offline preferences, theme, font size, memory limits
├── ai/
│   ├── runtime/              # Lifecycle management, inference dispatcher, cancellation
│   ├── modelmanager/         # Model downloader, checksum validator, disk cleaner
│   ├── prompts/              # Prompt templates, few-shot contexts, tutor formatting
│   └── benchmark/            # TPS (tokens/sec), TTFT, memory benchmark harness
├── python/
│   ├── runtime/              # Python environment manager, binary locator
│   ├── executor/             # Process launcher, stream collector, timeout watchdog
│   └── sandbox/              # Workspace boundary enforcer, argument sanitizer
└── native/
    ├── mobilellm/            # C++ inference engine source, NEON & Vulkan kernels
    └── bridge/               # JNI exports and NativeBridge wrapper
```

---

## 2. Component Interfaces

### 2.1 Device Profiling (`core:device`)
```kotlin
interface DeviceProfileService {
    suspend fun getDeviceProfile(): DeviceProfile
    fun observeThermalStatus(): StateFlow<ThermalState>
    fun observeMemoryPressure(): StateFlow<MemoryState>
}

data class DeviceProfile(
    val deviceName: String,
    val architecture: String,
    val androidVersion: Int,
    val apiLevel: Int,
    val cpuCores: Int,
    val totalRamBytes: Long,
    val availableRamBytes: Long,
    val availableStorageBytes: Long,
    val gpuName: String,
    val vulkanSupported: Boolean,
    val neonSupported: Boolean,
    val performanceTier: PerformanceTier
)
```

### 2.2 Model Manager & Recommender (`ai:modelmanager`)
```kotlin
interface ModelCatalogService {
    suspend fun getCatalog(): List<ModelInfo>
    suspend fun getRecommendations(profile: DeviceProfile): List<ModelRecommendation>
}

interface ModelDownloadManager {
    fun downloadModel(modelId: String): Flow<DownloadProgress>
    suspend fun pauseDownload(modelId: String)
    suspend fun cancelDownload(modelId: String)
    suspend fun deleteModel(modelId: String): Boolean
    suspend fun verifyModelChecksum(modelId: String): Boolean
}
```

### 2.3 AI Runtime Engine (`ai:runtime`)
```kotlin
interface AiInferenceEngine {
    val state: StateFlow<EngineState>
    suspend fun loadModel(modelPath: String, config: EngineConfig): Result<Unit>
    suspend fun unloadModel()
    fun generateStream(prompt: String, params: InferenceParams): Flow<TokenChunk>
    suspend fun cancelGeneration()
    fun getMetrics(): InferenceMetrics?
}

sealed interface EngineState {
    object Unloaded : EngineState
    object Loading : EngineState
    object Ready : EngineState
    object Generating : EngineState
    data class Error(val message: String, val throwable: Throwable?) : EngineState
}
```

### 2.4 Python Execution & Sandbox (`python:executor` & `python:sandbox`)
```kotlin
interface PythonExecutor {
    fun executeScript(
        scriptContent: String,
        workspacePath: File,
        timeoutSeconds: Long = 10
    ): Flow<ExecutionEvent>

    suspend fun terminateExecution()
}

sealed interface ExecutionEvent {
    data class StdOut(val text: String) : ExecutionEvent
    data class StdErr(val text: String) : ExecutionEvent
    data class Completed(val exitCode: Int, val durationMs: Long) : ExecutionEvent
    data class Timeout(val timeoutSeconds: Long) : ExecutionEvent
    data class Error(val message: String) : ExecutionEvent
}
```

### 2.5 Task & Test Runner (`feature:tasks`)
```kotlin
interface TaskRunner {
    suspend fun runTaskEvaluation(
        taskId: String,
        userCode: String
    ): TaskEvaluationResult
}

data class TaskEvaluationResult(
    val allPassed: Boolean,
    val testResults: List<TestCaseResult>,
    val executionOutput: String,
    val earnedXp: Int
)
```
