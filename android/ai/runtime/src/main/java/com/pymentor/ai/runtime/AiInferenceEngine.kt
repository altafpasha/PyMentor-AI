package com.pymentor.ai.runtime

import kotlinx.coroutines.*
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

interface AiInferenceEngine {
    val state: StateFlow<EngineState>
    val lastMetrics: StateFlow<InferenceMetrics?>

    suspend fun initialize(config: EngineConfig = EngineConfig()): Result<Unit>
    suspend fun loadModel(modelPath: String, contextLength: Int = 2048): Result<Unit>
    suspend fun unloadModel(): Result<Unit>
    fun generateStream(prompt: String, params: InferenceParams = InferenceParams()): Flow<TokenChunk>
    suspend fun cancelGeneration()
}

class DefaultAiInferenceEngine(
    private val bridge: MobileLlmNativeBridge = MobileLlmNativeBridge(),
    private val workerDispatcher: CoroutineDispatcher = Dispatchers.Default
) : AiInferenceEngine {

    private val mutex = Mutex()

    private val _state = MutableStateFlow<EngineState>(EngineState.Unloaded)
    override val state: StateFlow<EngineState> = _state.asStateFlow()

    private val _lastMetrics = MutableStateFlow<InferenceMetrics?>(null)
    override val lastMetrics: StateFlow<InferenceMetrics?> = _lastMetrics.asStateFlow()

    private var activeGenerationJob: Job? = null

    override suspend fun initialize(config: EngineConfig): Result<Unit> = withContext(workerDispatcher) {
        mutex.withLock {
            val backendCode = if (config.backend == InferenceBackend.VULKAN) 1 else 0
            val success = bridge.initEngine(config.cpuThreads, backendCode)
            if (success) {
                Result.success(Unit)
            } else {
                val err = "Failed to initialize native MobileLLM engine"
                _state.value = EngineState.Error(err)
                Result.failure(RuntimeException(err))
            }
        }
    }

    override suspend fun loadModel(modelPath: String, contextLength: Int): Result<Unit> = withContext(workerDispatcher) {
        mutex.withLock {
            _state.value = EngineState.Loading
            val success = bridge.loadModel(modelPath, contextLength)
            if (success) {
                _state.value = EngineState.Ready
                Result.success(Unit)
            } else {
                val msg = "Failed to load model at $modelPath"
                _state.value = EngineState.Error(msg)
                Result.failure(RuntimeException(msg))
            }
        }
    }

    override suspend fun unloadModel(): Result<Unit> = withContext(workerDispatcher) {
        mutex.withLock {
            if (_state.value == EngineState.Generating) {
                bridge.requestStop()
                activeGenerationJob?.cancelAndJoin()
            }
            bridge.unloadModel()
            _state.value = EngineState.Unloaded
            Result.success(Unit)
        }
    }

    override fun generateStream(
        prompt: String,
        params: InferenceParams
    ): Flow<TokenChunk> = callbackFlow {
        if (_state.value != EngineState.Ready) {
            close(IllegalStateException("Model is not ready for generation (current state: ${_state.value})"))
            return@callbackFlow
        }

        _state.value = EngineState.Generating
        val startTime = System.currentTimeMillis()
        var tokenCount = 0
        var firstTokenTime = 0L

        val callback = object : NativeTokenCallback {
            override fun onToken(token: String, isFinished: Boolean) {
                if (firstTokenTime == 0L && token.isNotEmpty()) {
                    firstTokenTime = System.currentTimeMillis()
                }
                if (token.isNotEmpty()) tokenCount++

                trySend(TokenChunk(token, isFinished))

                if (isFinished) {
                    val duration = (System.currentTimeMillis() - startTime).toDouble()
                    val ttft = if (firstTokenTime > 0L) (firstTokenTime - startTime).toDouble() else 0.0
                    val tps = if (duration > 0) (tokenCount / (duration / 1000.0)) else 0.0
                    _lastMetrics.value = InferenceMetrics(
                        timeToFirstTokenMs = ttft,
                        tokensPerSecond = tps,
                        totalTokens = tokenCount,
                        totalDurationMs = duration
                    )
                    _state.value = EngineState.Ready
                    close()
                }
            }
        }

        val job = launch(workerDispatcher) {
            val started = bridge.generate(prompt, params.maxTokens, params.temperature, callback)
            if (!started) {
                _state.value = EngineState.Error("Native generation failed to launch")
                close(RuntimeException("Native generation failed to launch"))
            }
        }
        activeGenerationJob = job

        awaitClose {
            bridge.requestStop()
            if (_state.value == EngineState.Generating) {
                _state.value = EngineState.Ready
            }
        }
    }.flowOn(workerDispatcher)

    override suspend fun cancelGeneration() {
        bridge.requestStop()
        activeGenerationJob?.cancelAndJoin()
        if (_state.value == EngineState.Generating) {
            _state.value = EngineState.Ready
        }
    }
}
