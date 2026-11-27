# PyMentor-AI

An offline-first Android Python learning environment, mobile IDE, and on-device **JARVIS AI & Voice Mentor** powered by local LLM, STT, VAD, and TTS inference.

> **Latest Release:** [v1.1.0](https://github.com/altafpasha/PyMentor-AI/releases/tag/v1.1.0) — Adds the lightweight on-device JARVIS Voice Mentor and global Light/Dark/System theme contrast fixes.

---

## Features

- **On-Device JARVIS Voice Mentor (`:ai:voice`)**:
  - **100% Offline Voice Pipeline**: `Microphone → Silero VAD → Local STT → PyMentor AI Agent → Sentence-Chunked Streaming TTS → Speaker` powered by [Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx) `v2.0.3`.
  - **Interruptible Speech**: Tap the mic, **Interrupt**, **Pause**, or **Stop** at any time to immediately halt audio playback, clear queued TTS chunks, and cancel AI generation.
  - **Speech Sanitization & Streaming**: Strips Markdown and raw code blocks before speaking, chunks responses at natural sentence boundaries, and begins speaking the first sentence while the AI streams the rest.
  - **Lesson & Code-Aware Voice Actions**: Quick actions for *Explain my code*, *Explain this lesson*, *Help with my task*, *Debug my error*, *Give me a hint*, and *Quiz me*.
  - **Offline Voice Commands**: Supports local navigation and control (*"Open Learn"*, *"Open Code"*, *"Open Tasks"*, *"Open Home"*, *"Next lesson"*, *"Repeat that"*, *"Stop speaking"*, *"Go back"*).
  - **System Voice Fallback & Memory Awareness**: Gracefully falls back to Android `TextToSpeech` if no local TTS model is installed or on low-RAM devices.
- **100% Offline Local AI Mentor**: Intent-aware conversational tutoring (`LEARN`, `HINT`, `EXPLAIN`, `DEBUG`, `REVIEW`, `QUIZ`, `SOLVE`, `ASK`) running locally on-device via GGUF models.
- **37-Lesson Curriculum & Daily Missions**: Guided Python lessons, XP & streak tracking, adaptive daily missions, and smart next-step recommendations.
- **Mobile-First Python IDE & Local Python 3.12**: Single-source-of-truth editor state (`TextFieldValue` + undo/redo history), pinned line numbers, syntax highlighting, auto-pairing, symbol keyboard bar (`PAIR`, `TAB`, `IND`, `OUT`, `:`, `=`, `()`, `[]`, `{}`), and local Python 3.12 execution via Chaquopy.
- **Interactive Coding Tasks**: Built-in Python challenges with automated test verification and a context-aware AI Tutor.
- **Voice & LLM Model Managers**: Download, pause, resume, cancel, verify, and delete GGUF LLM models and `.tar.bz2` STT/TTS voice models from Settings.
- **Light, Dark & System Themes**: Centralized semantic color tokens (`PyMentorTheme`) with WCAG-verified contrast across all screens, cards, badges, code blocks, terminal, and controls, with instant live switching.

---

## Voice Pipeline & Supported Models

### Architecture

```text
Microphone (AudioRecord 16 kHz)
  → Silero VAD (silero_vad.int8.onnx, 208 KB bundled)
  → Local STT (Sherpa-ONNX: Moonshine Tiny / Whisper Tiny)
  → PyMentor AI Agent (Lesson + Code + Error + Progress Context)
  → SentenceChunker + SpeechSanitizer
  → Local TTS (Sherpa-ONNX: Piper / Kitten Nano / Kokoro + System TTS fallback)
  → AudioPlaybackEngine (AudioTrack + AudioFocus)
```

### Downloadable Voice Models (Settings → Voice Models)

| Type | Model | Download Size | License | Notes |
| :--- | :--- | :--- | :--- | :--- |
| **STT** | **Moonshine Tiny EN (Quantized)** | ~28.5 MB | MIT / Moonshine | Default recommended, fast ARM64 |
| **STT** | Moonshine Tiny EN (Int8) | ~102.6 MB | MIT | Balanced v1 Int8 model |
| **STT** | Whisper Tiny EN | ~112.6 MB | MIT | Strong on technical terms |
| **TTS** | **Piper Lessac EN (Int8)** | ~20.1 MB | MIT | Default recommended, smallest |
| **TTS** | Piper Amy EN (Int8) | ~20.1 MB | MIT | Compact female English voice |
| **TTS** | Kitten Nano EN v0.2 (FP16) | ~25.4 MB | Apache-2.0 | Natural compact prosody |
| **TTS** | Kitten Nano EN v0.8 (Int8) | ~29.8 MB | Apache-2.0 | Expressive multi-voice |
| **TTS** | Kokoro EN v0.19 (Int8) | ~98.5 MB | Apache-2.0 | High-quality optional (82M) |

---

## Project Structure

- `android/app` — Jetpack Compose UI (`Home`, `Learn`, `Tasks`, `Code` IDE, `AI` Chat, `Voice` Assistant, `Models`, `Voice Models`, `Settings`)
- `android/ai/voice` — Silero VAD, Sherpa-ONNX STT/TTS engines, `VoiceSessionManager`, `SentenceChunker`, `SpeechSanitizer`, `VoiceModelDownloadManager`
- `android/ai/prompts` — Intent classifier and lesson/voice-aware prompt templates
- `android/ai/runtime` — Local LLM inference engine interface and native C++ JNI bridge
- `android/ai/modelmanager` — GGUF model catalog, hardware recommendation, and download manager
- `android/ai/benchmark` — Device inference benchmarking
- `android/core/*` — `common`, `database` (Room), `device` (hardware profiling), `model` (curriculum), `storage` (DataStore & file management)
- `android/feature/ide` — Editor state, undo/redo history, Python syntax highlighting
- `android/feature/tasks` — Task test runner, smart recommendations, and Task AI Tutor
- `android/feature/tutor` — Conversational AI Mentor orchestrator
- `android/feature/projects` — Local Python project management
- `android/python/*` — Local Python 3.12 execution & sandboxing

---

## Building & Testing

Requires JDK 21 and Android SDK (compileSdk 35, minSdk 26).

```bash
cd android
gradle :app:testDebugUnitTest :ai:voice:testDebugUnitTest :feature:ide:testDebugUnitTest :feature:tutor:testDebugUnitTest :feature:tasks:testDebugUnitTest
gradle :app:assembleDebug
gradle :app:assembleRelease
```

---

## License

This project is licensed under the **PyMentor-AI Non-Commercial Source-Available License** — see the [LICENSE](LICENSE) file for details. You may use, study, and modify the source code for non-commercial purposes, but commercial sale or resale is not permitted without written permission.
