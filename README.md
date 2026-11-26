# PyMentor-AI

An offline-first Android Python IDE and local AI programming mentor powered by on-device inference.

## Features

- **100% Offline Local AI Mentor**: Intent-aware conversational tutoring (`LEARN`, `HINT`, `EXPLAIN`, `DEBUG`, `REVIEW`, `QUIZ`, `SOLVE`) running locally on-device with no cloud fallback.
- **Mobile-First Python IDE**: Single-source-of-truth editor state (`TextFieldValue` + undo/redo history), pinned line numbers, syntax highlighting, auto-pairing, and a compact horizontal programming shortcut toolbar (`PAIR`, `TAB`, `IND`, `OUT`, `:`, `=`, `()`, `[]`, `{}`).
- **Interactive Coding Tasks**: Built-in Python challenges with automated test verification and a collapsible, dismissible context-aware **AI Tutor** card.
- **Collapsible Workspace**: Editor-first layout where `OUTPUT`, `TERMINAL`, `PROBLEMS`, and `AI` panels collapse by default and auto-collapse when the keyboard opens.
- **On-Device Model Catalog**: Hardware-aware model recommendations, download management, and local GGUF model loading.

## Project Structure

- `android/app` — Jetpack Compose UI (`Home`, `Learn`, `Tasks`, `Code` IDE, `AI` Chat, `Models`)
- `android/ai/prompts` — Intent classifier and mode-specific prompt templates
- `android/ai/runtime` — Local inference engine interface and native JNI bridge
- `android/ai/modelmanager` — Model catalog, hardware recommendation, and download manager
- `android/feature/ide` — Editor state, undo/redo history, syntax highlighting
- `android/feature/tasks` — Task test runner and collapsible Task AI Tutor ViewModel
- `android/feature/tutor` — Conversational AI Mentor orchestrator
- `android/python/executor` — Local Python execution & sandboxing

## Building & Testing

```bash
cd android
./gradlew :feature:ide:test :feature:tutor:test :feature:tasks:test :app:assembleDebug
```

## License

This project is licensed under the **PyMentor-AI Non-Commercial Source-Available License** — see the [LICENSE](LICENSE) file for details. You may use, study, and modify the source code for non-commercial purposes, but commercial sale or resale is not permitted without written permission.
