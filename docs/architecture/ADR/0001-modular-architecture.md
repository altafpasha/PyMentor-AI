# ADR 0001: Multi-Module Architecture & Strict Separation of Concerns

## Status
Accepted

## Context
PyMentor AI brings together multiple distinct workloads on an Android device:
1. Native C++ on-device LLM inference (MobileLLM Engine).
2. Local Python script execution and sandboxing.
3. Interactive learning curriculum and deterministic task evaluation.
4. Rich Jetpack Compose mobile IDE with multi-file management and terminal.

Coupling these concerns directly to the UI layer would lead to memory leaks, state synchronization bugs, main thread freezes, and fragility during Android activity lifecycles and configuration changes.

## Decision
We adopt a clean multi-module architecture:
- Core modules (`core:device`, `core:database`, `core:storage`, `core:security`) provide shared foundational utilities.
- Feature modules (`feature:home`, `feature:tutor`, `feature:learn`, `feature:tasks`, `feature:ide`, `feature:terminal`, `feature:models`) are decoupled from each other and communicate only via navigation and domain use-cases.
- Domain engines (`ai:runtime`, `ai:modelmanager`, `python:executor`, `python:sandbox`) have no dependencies on Jetpack Compose or Android Activity/Fragment lifecycles.
- The UI layer communicates strictly through ViewModels exposing reactive Kotlin `StateFlow` and `SharedFlow`.

## Consequences
- **Positive:** Maximum testability (unit tests can execute on JVM without Android UI dependencies); zero risk of blocking main thread; modular builds.
- **Negative:** Requires boilerplate interfaces and data mappers across module boundaries.
