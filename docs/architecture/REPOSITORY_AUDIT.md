# PyMentor AI — Repository Audit & Architecture Discovery

> **Audit Date:** 2026-11-26  
> **Auditor:** Senior Android & Native AI Systems Engineer (Lead Architect)  
> **Status:** Completed — Greenfield Repository Baseline  

---

## 1. Executive Summary

This repository audit was conducted in accordance with **PROMPT 01** of `PROMPTS.md` and guided by the architectural principles outlined in `CONTEXT.md`. 

The repository at `/Users/Apple/Developer/Android/PyMentor` is currently at **Phase 0 (Initial Bootstrap State)**:
- **Existing Files:** `CONTEXT.md` (detailed specification and requirements) and `PROMPTS.md` (sequenced implementation instructions).
- **Existing Codebase:** Greenfield repository (no legacy Android application code, build scripts, or native libraries were pre-committed).
- **Development Toolchain Available on Host:**
  - **Android SDK:** Installed at `/Users/Apple/Library/Android/sdk` (includes Android Platforms, Build-Tools, Platform-Tools, Emulator, NDK, and CMake).
  - **Java Development Kit:** OpenJDK 25.0.2 via Android Studio JBR (`/Applications/Android Studio.app/Contents/jbr/Contents/Home`).
  - **Build Systems:** Host Gradle (`/opt/homebrew/bin/gradle`) and CMake (`/Users/Apple/Library/Android/sdk/cmake`).
  - **Python Runtime:** Python 3 (`/opt/homebrew/bin/python3`).

This baseline provides a clean foundation to build the multi-module Android project according to the structure specified in `CONTEXT.md` §22, without technical debt or conflicting legacy dependencies.

---

## 2. Repository Structure Analysis

### Current Tree
```text
PyMentor/
├── .git/
├── CONTEXT.md
└── PROMPTS.md
```

### Host Environment Capabilities
- **Target OS:** Android (Min SDK 26 / Target SDK 35 proposed for modern NDK and Compose stability).
- **NDK Version:** Present under `/Users/Apple/Library/Android/sdk/ndk` supporting ARM64 (`arm64-v8a`) and NEON instruction sets.
- **CMake Version:** Present under `/Users/Apple/Library/Android/sdk/cmake` for C++ native bridge compilation.

---

## 3. Subsystem Audit & Capability Inventory

### 3.1 Android Application & Gradle Configuration
- **Current State:** Not yet generated.
- **Requirement:** Modern Gradle multi-project setup with Kotlin DSL (`build.gradle.kts`), version catalog (`libs.versions.toml`), and target Android 15 (API 35) / Min SDK 26 (Android 8.0 Oreo to ensure 99%+ device coverage while supporting Vulkan 1.1+ and Posix process APIs).
- **UI Framework:** Jetpack Compose with Material 3, Dark-theme first, adaptive layouts for phone (portrait/landscape), foldable, and tablet form factors.

### 3.2 Native C++ & JNI Bridge
- **Current State:** Greenfield.
- **Required Architecture:** Clean JNI abstraction layer in `android/native/bridge/` decoupling Android UI and ViewModel coroutines from native C++ execution. Native code must be managed via CMake with compiler flags enabling `-O3`, NEON SIMD optimizations (`-march=armv8-a+simd`), and OpenMP/pthread multithreading.
- **Safety Boundary:** The UI will communicate only via reactive Kotlin StateFlow / SharedFlow through Kotlin repositories and services; native pointers will never be exposed to the Compose layer.

### 3.3 MobileLLM Engine & Inference Subsystem
- **Current State:** To be implemented as the core on-device AI runtime engine.
- **Target Architecture:**
  - Embedded C++ inference runtime supporting standard GGUF quantized models (Q4_K_M, Q4_0, Q5_K_M, Q8_0).
  - Memory-mapped model loading (`mmap`) to minimize heap pressure and avoid Android Out-Of-Memory (OOM) kills.
  - Multi-threaded CPU execution with dynamic thread pool allocation scaled to device big.LITTLE core topology (e.g., binding to performance cores and avoiding efficiency-only starvation).
  - NEON SIMD vectorization for matrix multiplications.
  - Optional Vulkan Compute backend for compatible Adreno and Mali GPUs, guarded by strict runtime device capability probes and fallback mechanisms.
- **Lifecycle & Stream Control:**
  - Token streaming with coroutine flow callbacks.
  - Cooperative cancellation via atomic flags (`std::atomic<bool>`).
  - Context window management and KV cache allocation sized strictly within calculated device headroom.
  - Unload and memory reclamation procedures when navigating away or under system memory pressure (`ComponentCallbacks2.onTrimMemory`).

### 3.4 Local Python Runtime & Sandboxing
- **Current State:** Greenfield.
- **Runtime Approaches Evaluated:**
  1. *Embedded CPython (Native C/JNI build):* Maximum control, standard POSIX process execution, minimal third-party licensing baggage, zero cloud telemetry.
  2. *Android Python distribution / Process isolation:* Running python in an isolated Android sub-process with redirected standard streams (`stdin`, `stdout`, `stderr`), scoped workspace chroot/path restrictions, and strict execution timeouts.
- **Execution Sandbox:**
  - Isolated working directory (`context.filesDir/projects/{projectId}/`).
  - Strict wall-clock execution timeout (e.g. 10s default with user-configurable limits).
  - Path traversal defense (`..` sanitization).
  - Memory and process monitoring with instant interrupt (`SIGTERM` / `SIGKILL`).
  - Strict separation: untrusted AI-generated code will require explicit user confirmation prior to execution in the sandbox.

### 3.5 Offline Curriculum & Task Challenge Engine
- **Current State:** Specifications defined in `CONTEXT.md` §8 & §9.
- **Architecture:**
  - Pre-bundled, localized JSON/asset curriculum covering 15 levels (Beginner to Project-based).
  - Independent, deterministic test runner executing test suites against student code (e.g. checking stdout or assertions) without requiring AI.
  - AI tutor serves as an optional hint generator and conversational guide, not as an unpredictable test validator.

---

## 4. Reusable Functionality vs. Missing Components

| Component | Status in Workspace | Plan for Implementation |
|---|---|---|
| **Context & Specifications** | Present (`CONTEXT.md`) | Authoritative source of truth for all requirements |
| **Step-by-Step Prompts** | Present (`PROMPTS.md`) | Execution plan (Prompt 01 to Prompt 21) |
| **Android Project Shell** | Missing | Scaffold root `settings.gradle.kts`, `build.gradle.kts`, `gradle.properties`, and `libs.versions.toml` |
| **Core Device Profiling** | Missing | Build hardware detection service (CPU, RAM, Vulkan, Thermal, Battery) |
| **Model Catalog & Recommender** | Missing | Create structured `model-catalog/catalog.json` and algorithmic recommendation engine |
| **Download Manager** | Missing | Implement resumable, checksum-verifying local model download manager |
| **MobileLLM Native Bridge** | Missing | Implement C++ JNI bridge, lifecycle manager, token streaming, and cancellation |
| **AI Tutor Orchestration** | Missing | Build offline prompt templates, chat engine, context window tracker |
| **Python Runtime & Sandbox** | Missing | Build process executor, stream capture, timeout watchdog, and filesystem isolation |
| **Mobile IDE & Terminal** | Missing | Build Compose code editor with keyboard toolbar, line numbers, syntax highlight, and REPL terminal |
| **Curriculum & Tasks Engine** | Missing | Seed JSON curriculum levels 1-15 and deterministic task test runner |
| **Room Database & Storage** | Missing | Set up SQLite/Room entities for models, conversations, projects, and learning progress |

---

## 5. Technical Risks & Mitigations

1. **Host Memory & Android OOM Kills:**
   - *Risk:* Loading models > 2GB on devices with 4GB to 6GB RAM can trigger the Android Low Memory Killer (LMK).
   - *Mitigation:* The recommendation engine will strictly enforce minimum safety headroom (e.g. total RAM minus 2.5GB for OS and app allocations). Memory-mapped files (`mmap`) will be used so clean pages can be discarded and paged by the kernel.
2. **Thermal Throttling & Battery Drain:**
   - *Risk:* Sustained multi-core LLM inference or long Python loops can overheat mobile processors, causing severe CPU frequency throttling.
   - *Mitigation:* Subscribe to Android `PowerManager.OnThermalStatusChangedListener` to throttle thread counts or pause generation if `THERMAL_STATUS_SEVERE` is detected.
3. **Security of Local Code Execution:**
   - *Risk:* Running arbitrary Python code could potentially attempt unauthorized file operations or consume excessive memory.
   - *Mitigation:* Enforce workspace sandboxing, strict timeouts, no dangerous permissions, and never automatically execute AI-generated code without manual user consent.
4. **Vulkan Backend Stability:**
   - *Risk:* Mobile GPU Vulkan drivers differ drastically across SoC vendors (Qualcomm Adreno, ARM Mali, MediaTek).
   - *Mitigation:* CPU inference with NEON vectorization is the primary guaranteed fallback. Vulkan backend is guarded by runtime validation checks.

---

## 6. Recommended Architecture & Implementation Order

According to `PROMPTS.md`, the recommended order of development is:

1. **Prompt 01 — Repository Audit & Architecture Discovery** (*This Document*)
2. **Prompt 02 — Architecture & Technical Planning** (`ARCHITECTURE.md`, `COMPONENTS.md`, `DATA_FLOW.md`, `ADRs`)
3. **Prompt 03 — UI/UX Design System & Compose Scaffolding** (Theme, Typography, Core Components)
4. **Prompt 04 — Device Intelligence & Hardware Profiling** (RAM, CPU, Vulkan, Thermal classification)
5. **Prompt 05 — Local Model Catalog & Recommendation Engine** (Catalog schema, RAM headroom scoring)
6. **Prompt 06 — Model Downloader & Local Model Manager** (Resumable downloads, SHA256, storage management)
7. **Prompt 07 — MobileLLM Engine Integration** (C++ native engine, JNI bridge, streaming inference)
8. **Prompt 08 — AI Tutor & Offline Chat** (Prompt engineering, chat history, modes)
9. **Prompt 09 & 10 — Python Runtime Integration & Sandbox** (Execution engine, security sandbox, timeout)
10. **Prompt 11 & 12 — Mobile IDE & Terminal** (Editor, symbol bar, output console, REPL)
11. **Prompt 13 & 14 — Offline Curriculum & Tasks Engine** (15 levels, test runner, XP/progress tracking)
12. **Prompt 15 & 16 — Projects & AI Code Assistant Integration** (File tree, AI diff review, code actions)
13. **Prompt 17 to 21 — Benchmarking, Optimization, Security, QA & Release Prep**

---

## 7. Conclusion

Phase 0 audit is complete. The repository scope, host capabilities, and implementation pathways are established. We now proceed to **Prompt 02 — Architecture and Technical Planning**.
