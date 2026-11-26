# ADR 0003: Isolated Python Execution & Sandbox Boundaries

## Status
Accepted

## Context
PyMentor AI executes user-authored Python code and AI-suggested code directly on the user's mobile device. Running arbitrary code presents security risks (accessing private application databases or photos) and stability risks (infinite loops, memory exhaustion).

## Decision
1. **Subprocess Isolation:** Python code is executed in an isolated process with standard I/O pipes captured by a background execution service.
2. **Scoped Working Directory:** Code execution is strictly restricted to the user's specific project directory (`context.filesDir/projects/{projectId}/`). Path traversal attacks (`../`) are detected and blocked before launch.
3. **Strict Timeouts & Watchdogs:** Every execution is monitored by a coroutine watchdog with a configurable maximum duration (default 10 seconds). Upon timeout, `SIGTERM` followed by `SIGKILL` is issued to the child process.
4. **AI Code Safety:** Generated code from the AI Tutor is never auto-executed. It must be presented in a diff preview UI and explicitly accepted and run by the user.

## Consequences
- **Positive:** Safe execution boundary protecting user privacy; runaway scripts cannot freeze the application UI.
- **Negative:** Subprocess spawning on mobile has slight initialization overhead (typically 50-100ms) compared to direct in-process interpreter execution.
