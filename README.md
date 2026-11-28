<div align="center">

<img src="docs/brand/pymentor-horizontal.svg" alt="PyMentor AI Logo" width="420" />

# PyMentor AI

**An offline-first Android Python learning environment, mobile IDE, and on-device JARVIS AI & Voice Mentor.**

[![Release APK](https://github.com/altafpasha/PyMentor-AI/actions/workflows/release.yml/badge.svg)](https://github.com/altafpasha/PyMentor-AI/actions/workflows/release.yml)
[![Latest Release](https://img.shields.io/github/v/release/altafpasha/PyMentor-AI)](https://github.com/altafpasha/PyMentor-AI/releases)
[![GitHub Stars](https://img.shields.io/github/stars/altafpasha/PyMentor-AI?style=flat)](https://github.com/altafpasha/PyMentor-AI/stargazers)
[![GitHub Issues](https://img.shields.io/github/issues/altafpasha/PyMentor-AI)](https://github.com/altafpasha/PyMentor-AI/issues)
[![Pull Requests](https://img.shields.io/github/issues-pr/altafpasha/PyMentor-AI)](https://github.com/altafpasha/PyMentor-AI/pulls)
[![License](https://img.shields.io/badge/license-Non--Commercial%20Source--Available-blue.svg)](LICENSE)

[Features](#key-features) • [Architecture](#architecture-overview) • [Installation](#installation) • [Project Structure](#project-structure) • [Contributing](CONTRIBUTING.md) • [Roadmap](ROADMAP.md)

</div>

---

## Table of Contents

- [Why This Project Exists](#why-this-project-exists)
- [Key Features](#key-features)
- [Screenshots](#screenshots)
- [Architecture Overview](#architecture-overview)
- [Technology Stack](#technology-stack)
- [How It Works](#how-it-works)
- [Installation](#installation)
- [Quick Start](#quick-start)
- [Configuration](#configuration)
- [Usage Examples](#usage-examples)
- [Project Structure](#project-structure)
- [Roadmap](#roadmap)
- [Known Limitations](#known-limitations)
- [Contributing](#contributing)
- [Community & Collaboration](#community--collaboration)
- [Support](#support)
- [License](#license)
- [Acknowledgments](#acknowledgments)

---

## Why This Project Exists

Learning Python on mobile devices usually requires constant internet access, cloud API keys, or stripped-down web sandboxes. **PyMentor AI** puts a complete, private, offline-first Python 3.12 runtime, structured curriculum, coding task verifier, and on-device AI + Voice Mentor directly in a student's pocket—working on phones without connectivity or recurring server costs.

---

## Key Features

- **37-Lesson Synchronized Curriculum**: Guided modules spanning Fundamentals, Control Flow, Functions, Data Structures, OOP, and Error Handling, synchronized across **Learn**, **Tasks**, **Code**, and **AI Tutor**.
- **Mobile-First Python 3.12 IDE**: Local Python execution via Chaquopy with pinned line numbers, syntax highlighting, auto-pairing, undo/redo history, multi-file projects, and a developer symbol toolbar.
- **Interactive Coding Tasks**: Built-in challenges with automated test evaluation, XP & streak tracking, daily missions, and a context-aware Task AI Tutor.
- **On-Device JARVIS AI & Voice Mentor**:
  - Offline LLM inference using verified GGUF models (`SmolLM2 135M`, `Qwen3 0.6B`, `DeepSeek R1 Distill 1.5B`, `Qwen 2.5 Coder 0.5B / 1.5B`).
  - Full two-way voice pipeline (`AudioRecord → Silero VAD → Sherpa-ONNX STT → AI Mentor → SpeechSanitizer → Sherpa-ONNX / Android TTS`) with interruptible playback and Markdown/code rendering.
- **CodeSec Python Certification System**: Three progression tiers (**Python Beginner**, **Python Intermediate**, **Python Advanced**) with real eligibility verification, assessments, and on-device PDF certificate generation & sharing.
- **Verified Model & Voice Managers**: Atomic `.part` downloads, SHA-256 and GGUF header verification, architecture-aware voice asset checks (`.onnx`/`.ort`, `tokens.txt`, `voices.bin`, `espeak-ng-data`), and HTTP health checks.
- **Light, Dark & System Themes**: Centralized semantic color tokens (`PyMentorTheme`) designed for readability across all screens and controls.

---

## Screenshots

> **Maintainer Note:** App screenshots are not yet committed to `docs/screenshots/`. To add them, capture screenshots from a physical device (`adb exec-out screencap -p > docs/screenshots/<name>.png`) and link them here using relative paths.

| Home Dashboard | Learn & Curriculum | Mobile Python IDE | Jarvis Voice Mentor |
| :---: | :---: | :---: | :---: |
| *Add `docs/screenshots/home.png`* | *Add `docs/screenshots/learn.png`* | *Add `docs/screenshots/ide.png`* | *Add `docs/screenshots/voice.png`* |

---

## Architecture Overview

```text
+-------------------------------------------------------------------+
|                        app (Jetpack Compose)                      |
|  Home | Learn | Tasks | Code IDE | AI Chat | Voice | Certificates |
+-------------------------------------------------------------------+
         |                   |                     |
         v                   v                     v
+-----------------+  +----------------+  +--------------------------+
|  feature:ide    |  | feature:tasks  |  |      feature:tutor       |
|  feature:proj   |  |  Test Runner   |  |  TutorOrchestrator       |
+-----------------+  +----------------+  +--------------------------+
         |                   |                     |
         v                   v                     v
+-----------------+  +----------------------------------------------+
| python:executor |  |  ai:prompts | ai:runtime | ai:modelmanager   |
| python:sandbox  |  |  ai:voice (Silero VAD + Sherpa-ONNX STT/TTS) |
+-----------------+  +----------------------------------------------+
         |                                         |
         v                                         v
+-------------------------------------------------------------------+
|       core:model | core:database (Room) | core:storage | device   |
+-------------------------------------------------------------------+
```

For deeper architectural details, see [docs/architecture/ARCHITECTURE.md](docs/architecture/ARCHITECTURE.md) and [docs/architecture/DATA_FLOW.md](docs/architecture/DATA_FLOW.md).

---

## Technology Stack

- **UI & Navigation**: Kotlin, Jetpack Compose, Material 3, Navigation Compose
- **Python Runtime**: Python 3.12 via Chaquopy (`com.chaquo.python`)
- **Local LLM Inference**: GGUF models via native JNI bridge (`mobilellm_bridge` / `llama.cpp`)
- **Voice Pipeline**: [Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx) `v2.0.3`, Silero VAD (`silero_vad.int8.onnx`), Android `AudioRecord` / `AudioTrack` / `TextToSpeech`
- **Persistence**: Room Database, Jetpack DataStore Preferences, Android `PdfDocument`
- **Build & CI**: Gradle `9.9.1`, Android SDK `35` (`minSdk 26`), GitHub Actions APK release pipeline

---

## How It Works

1. **Unified Lesson Sync**: `OfflineCurriculum` (`:core:model`) and `LessonSyncHelper` keep your active lesson synchronized across **Learn**, **Tasks**, **Code**, and **AI Tutor**.
2. **Intent-Aware AI Routing**: `PromptTemplates` separates conversational queries from explicit actions (`TEACH`, `EXPLAIN`, `DEBUG`, `HINT`, `REVIEW`, `QUIZ`) and maintains multi-turn ChatML conversation history.
3. **Voice Interaction Loop**: `VoiceSessionManager` manages `IDLE → INITIALIZING → LISTENING → PROCESSING → THINKING → SPEAKING → IDLE/LISTENING` transitions, sanitizing Markdown/code blocks for natural spoken output via `SpeechSanitizer`.

---

## Installation

### Download APK

Pre-built signed APKs are published on [GitHub Releases](https://github.com/altafpasha/PyMentor-AI/releases).

### Build from Source

**Prerequisites:**
- **JDK 21** (e.g., Temurin / OpenJDK 21)
- **Android SDK** (`compileSdk 35`, `build-tools;35.0.0`, `minSdk 26`)
- **Python 3.12** (required by Chaquopy during build)
- **Gradle 9.9.1**

```bash
git clone https://github.com/altafpasha/PyMentor-AI.git
cd PyMentor-AI/android
gradle :app:assembleDebug
```

Install onto a connected Android device via ADB:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

---

## Quick Start

1. Launch **PyMentor AI** and complete onboarding (enter your name for CodeSec certificates).
2. Open **Settings → Models** to download a verified local LLM (e.g., `SmolLM2 135M Instruct` for low-RAM devices or `Qwen 2.5 Coder 0.5B` / `1.5B`).
3. *(Optional)* Open **Settings → Voice Models** to download **Moonshine Tiny EN (Quantized)** for offline speech-to-text and **Piper Lessac EN** for offline TTS (or use Android System TTS fallback).
4. Start in **Learn**, practice in **Tasks** and **Code**, or tap **Voice** to talk with Jarvis.

---

## Configuration

- **Chaquopy Python Build Path**: Set `CHAQUOPY_BUILD_PYTHON` if `python3.12` is not at `/opt/homebrew/bin/python3.12` or on `PATH`.
- **In-App Settings**: Theme (`Light` / `Dark` / `System`), AI model selection, TTS auto-speak, continuous voice mode, speech speed (`0.85x`–`1.5x`), and editor font/syntax preferences are persisted in DataStore (`UserPreferencesStore`).

---

## Usage Examples

### Run Unit Tests

```bash
cd android
gradle :core:model:testDebugUnitTest :ai:modelmanager:testDebugUnitTest :ai:voice:testDebugUnitTest :feature:ide:testDebugUnitTest :feature:tasks:testDebugUnitTest :feature:tutor:testDebugUnitTest :app:testDebugUnitTest
```

### Build Release APK

```bash
cd android
gradle :app:assembleRelease
```

---

## Project Structure

```text
PyMentor-AI/
├── .github/                  # CI release workflow, PR & Issue templates
├── android/
│   ├── app/                  # Jetpack Compose screens, navigation, PDF certs
│   ├── ai/
│   │   ├── benchmark/        # On-device LLM benchmarking
│   │   ├── modelmanager/     # Verified GGUF download, SHA-256 & health checks
│   │   ├── prompts/          # Intent classification & ChatML prompt builder
│   │   ├── runtime/          # Inference engine & JNI bridge
│   │   └── voice/            # Silero VAD, Sherpa-ONNX STT/TTS, VoiceSessionManager
│   ├── core/
│   │   ├── common/           # Formatters and shared utilities
│   │   ├── database/         # Room entities & DAOs
│   │   ├── device/           # RAM/CPU profiling & model recommendations
│   │   ├── model/            # Curriculum, certificates, VerifiedModelRegistry
│   │   └── storage/          # DataStore preferences & atomic file storage
│   ├── feature/
│   │   ├── ide/              # Editor state, undo/redo, syntax highlighting
│   │   ├── projects/         # Local Python project management
│   │   ├── tasks/            # Task evaluation & TaskTutorViewModel
│   │   └── tutor/            # TutorOrchestrator & session history
│   └── python/               # Chaquopy Python 3.12 executor & sandbox
├── docs/                     # Architecture, brand guidelines, design & audits
├── CONTRIBUTING.md
├── COLLABORATION.md
├── ROADMAP.md
├── CODE_OF_CONDUCT.md
├── SECURITY.md
└── LICENSE
```

---

## Roadmap

See [ROADMAP.md](ROADMAP.md) for completed milestones, active work, and proposed future plans.

---

## Known Limitations

- **On-Device Model Memory**: 1.5B-parameter GGUF models require devices with 4.5 GB+ RAM; lower-RAM devices should use `SmolLM2 135M` or `Qwen 2.5 Coder 0.5B`.
- **Voice Language Support**: Currently ships with English (`en` / `en-US`) STT and TTS voice models.
- **Offline-Only Execution**: Local Python 3.12 runs offline without network package installation at runtime.

---

## Contributing

Contributions of all kinds are welcome! Please read [CONTRIBUTING.md](CONTRIBUTING.md) before opening a Pull Request, and review our [Code of Conduct](CODE_OF_CONDUCT.md).

---

## Community & Collaboration

Looking to collaborate on features, UI/UX, curriculum, or testing? Read [COLLABORATION.md](COLLABORATION.md) to learn how we coordinate work through GitHub Issues and Pull Requests.

---

## Support

- **Bugs & Feature Requests**: Open an issue via [GitHub Issues](https://github.com/altafpasha/PyMentor-AI/issues/new/choose).
- **Security Vulnerabilities**: Follow our private reporting process in [SECURITY.md](SECURITY.md).

---

## License

This project is licensed under the **PyMentor-AI Non-Commercial Source-Available License** — see [LICENSE](LICENSE) for full terms. You may use, study, modify, and redistribute the software for non-commercial purposes; commercial sale or resale requires prior written permission from the copyright holder.

---

## Acknowledgments

- [Sherpa-ONNX](https://github.com/k2-fsa/sherpa-onnx) for on-device VAD, STT, and TTS models
- [Chaquopy](https://chaquo.com/chaquopy/) for embedded Python 3.12 on Android
- [llama.cpp](https://github.com/ggerganov/llama.cpp) & Hugging Face open-weights contributors (`HuggingFaceTB`, `Qwen`, `unsloth`, `bartowski`)
