# PyMentor AI Roadmap

> **Note:** Completed and in-progress items reflect the current codebase (`v1.2.4`). Planned and future items are **proposed** and open to community discussion via [GitHub Issues](https://github.com/altafpasha/PyMentor-AI/issues).

## Completed

- **Offline Python 3.12 Runtime**: Embedded Chaquopy execution and sandboxed project workspace (`:python:executor`, `:python:sandbox`).
- **37-Lesson Synchronized Curriculum**: Unified `OfflineCurriculum` and `LessonSyncHelper` synchronizing **Learn**, **Tasks**, **Code**, and **AI Tutor**.
- **Mobile Python IDE**: Undo/redo history, syntax highlighting, auto-pairing, symbol bar, and project file management (`:feature:ide`, `:feature:projects`).
- **Local GGUF AI Mentor**: On-device inference (`:ai:runtime`), intent-aware interactive `PromptTemplates` (`:ai:prompts`), and multi-turn ChatML conversation memory (`:feature:tutor`).
- **Jarvis Voice Mentor**: Offline Silero VAD + Sherpa-ONNX STT/TTS + Android `TextToSpeech` fallback, speech sanitization, Markdown/code rendering, and interruptible voice state machine (`:ai:voice`).
- **Verified Model & Voice Managers**: Centralized `VerifiedModelRegistry` with SHA-256 verification, GGUF header checks, `.ort`/`.onnx` voice asset validation, and atomic downloads (`:ai:modelmanager`).
- **CodeSec Python Certification System**: Three tiers (Beginner, Intermediate, Advanced) with eligibility checks, assessments, and dynamic PDF generation/sharing.
- **Global Light / Dark / System Theme**: Semantic color system with contrast fixes across screens and controls.
- **Automated CI Release Pipeline**: GitHub Actions workflow building, testing, signing, and releasing APKs.

## Currently in Progress

- **Real-Device QA & Screenshot Documentation**: Capturing verified screenshots across diverse Android OEMs and adding them to `docs/screenshots/`.
- **Voice & Inference Diagnostics**: Monitoring real-world latency and audio focus behavior across physical devices.

## Planned (Proposed)

- **In-App Catalog Health Refresh UI**: Surface live `HEAD`/`Range` source verification results directly in the Models & Voice Models screens.
- **Additional Curriculum Tracks**: Expand intermediate/advanced practical projects and Python data-handling exercises.
- **UI & Compose Screenshot Tests**: Automated Compose UI tests for Learn, Tasks, IDE, Voice, and Light/Dark theme contrast.

## Future Ideas (Proposed)

- **Multilingual Voice & Curriculum Support**: Non-English STT/TTS voice packs and localized lesson tracks.
- **Custom User-Imported GGUF Models**: Safe local file picker with GGUF header and RAM compatibility checks.
- **Interactive Debugging Visualizer**: Step-by-step variable state inspection inside the mobile IDE.
