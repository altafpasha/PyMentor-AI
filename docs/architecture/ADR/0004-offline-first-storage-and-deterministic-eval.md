# ADR 0004: Offline-First Storage & Deterministic Task Evaluation

## Status
Accepted

## Context
PyMentor AI must function completely offline in airplane mode. The application contains an educational curriculum with coding tasks. Relying on an LLM to evaluate student code for correctness introduces non-determinism, hallucinations, and high compute overhead on battery life.

## Decision
1. **Local-First Persistence:** All user progress, chat history, projects, and settings are stored locally in Room SQLite database and local app files. No cloud sync or login is required.
2. **Deterministic Task Testing:** Task completion is evaluated deterministically using unit assertions and stdout comparison executed inside the local Python sandbox.
3. **Auxiliary AI Tutoring:** Local LLMs are used exclusively as supportive tutors (providing progressive hints, syntax explanations, and conversational encouragement), never as the sole judge of task correctness.

## Consequences
- **Positive:** 100% offline reliability; zero API costs; immediate and verifiable feedback for students.
- **Negative:** Curriculum tasks must include structured test harnesses and expected outputs alongside starter code.
