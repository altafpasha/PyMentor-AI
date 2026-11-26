# ADR 0002: MobileLLM Native Bridge & Lifecycle Management

## Status
Accepted

## Context
Running large language models on mobile devices requires extreme care regarding memory allocation, thread binding, and thermal dissipation. An uncontrolled native crash or an unhandled out-of-memory error will terminate the Android process. Furthermore, users may navigate away from the chat screen while the model is actively streaming tokens.

## Decision
1. **JNI Abstraction Boundary:** The native MobileLLM engine is encapsulated behind a strict JNI interface (`NativeBridge`) wrapped by a Kotlin `AiInferenceEngine` repository.
2. **Asynchronous Streaming via Coroutine Flow:** Token generation runs exclusively on dedicated background threads and emits tokens via Kotlin coroutine `Flow<TokenChunk>`.
3. **Atomic Cooperative Cancellation:** Generation can be interrupted instantaneously at any token step using an atomic C++ flag (`std::atomic<bool>`) signaled via JNI without terminating native threads forcefully.
4. **Memory-Mapped Weight Loading:** Model weights are loaded using `mmap`, permitting the OS kernel to page in weights on demand and evict inactive pages under memory pressure.
5. **Lifecycle & TrimMemory Awareness:** The runtime registers with Android `ComponentCallbacks2` to automatically unload weights or shrink KV-cache buffers when `TRIM_MEMORY_RUNNING_CRITICAL` or `TRIM_MEMORY_COMPLETE` signals are received.

## Consequences
- **Positive:** Deterministic resource reclamation; responsive UI; seamless cancellation; resilience against Android OOM kills.
- **Negative:** Requires rigorous C++ memory management and JNI thread attachment handling (`AttachCurrentThread` / `DetachCurrentThread`).
