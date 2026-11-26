# PyMentor AI — Python Runtime Architecture Evaluation

> **Evaluation Date:** 2026-11-26  
> **Topic:** Android-Compatible Local Python Runtime Selection  
> **Status:** Evaluated and Adopted  

---

## 1. Runtime Comparison Matrix

| Criteria | Embedded CPython (JNI/C) | Chaquopy | Android Python Distribution / POSIX Subprocess | Pure Java/Kotlin Interpreters (e.g. Jython) |
|---|---|---|---|---|
| **Python Version** | Python 3.11 / 3.12 | Python 3.8 - 3.11 | Python 3.11 / 3.12 | Python 2.7 (stale) |
| **License** | PSF (Python Software Foundation) — Permissive Open Source | Commercial / Proprietary with free open-source tier restrictions | PSF / GPL-compatible | Apache / PSF |
| **Offline Independence** | 100% offline; self-contained in app APK/assets | Requires network build plugins; bundle licensing | 100% offline; direct process spawning | 100% offline |
| **Sandboxing & Isolation** | In-process (crashes can terminate the JVM) | In-process (shared memory with app) | **Separate process boundary** (`ProcessBuilder` with isolated UID & working directory) | In-process |
| **Process Control & Timeout** | Difficult to terminate hung C threads safely without killing app | Interruption requires custom thread hooks | **Clean termination** via OS signals (`SIGTERM`, `SIGKILL`) | Interruption exceptions |
| **Build Complexity** | High (cross-compilation for arm64-v8a) | Low (Gradle plugin) | Moderate (Standard packaged toolchain) | Low |
| **Standard Library** | Full CPython standard library | Full standard library | Full CPython standard library | Incomplete |
| **Memory Isolation** | Shared heap with LLM & Compose | Shared heap with app | **Dedicated OS address space** | Shared JVM heap |

---

## 2. Selected Architectural Approach

We adopt a **Dual-Layer Python Execution Architecture**:
1. **Isolated Subprocess Execution Boundary (`python:executor`):**
   - The primary execution engine launches Python via standard OS process piping (`ProcessBuilder`) rooted in a strictly isolated project workspace (`context.filesDir/projects/{projectId}`).
   - **Isolation Benefit:** If user code initiates an infinite loop (`while True: pass`), allocates gigabytes of memory, or triggers a segmentation fault, the Android host application process remains completely unharmed and responsive.
   - **Watchdog Control:** A coroutine watchdog enforces wall-clock timeouts (default 10s), terminating the subprocess with `SIGTERM` followed by `SIGKILL`.
2. **Deterministic Workspace Sandboxing (`python:sandbox`):**
   - Every file path passed to Python is validated to ensure it does not escape the project's designated directory (rejecting `../` path traversal and symlinks pointing to application-private databases or keystores).
   - Standard input, standard output, and standard error are line-buffered and streamed via Kotlin coroutine `Flow<ExecutionEvent>`.
   - **AI Safety:** Code suggested by the AI Tutor requires explicit confirmation and human preview before execution.
