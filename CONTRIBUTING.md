# Contributing to PyMentor AI

Thank you for your interest in contributing to **PyMentor AI**! Every contribution helps make offline Python education more accessible on Android.

## Values & What We Welcome

We welcome contributions across:

- Bug fixes and crash/ANR resolution
- Feature improvements (curriculum, IDE, tasks, voice, certifications)
- UI/UX and accessibility refinements (Light/Dark/System contrast, responsive layouts)
- Performance optimization (startup time, memory usage, inference latency)
- Automated unit and instrumentation tests
- Documentation improvements
- Security hardening and privacy improvements

## Before Contributing

1. **Search Existing Issues**: Check [GitHub Issues](https://github.com/altafpasha/PyMentor-AI/issues) and [Pull Requests](https://github.com/altafpasha/PyMentor-AI/pulls) to avoid duplicate work.
2. **Discuss Major Changes First**: For architectural changes, new Gradle modules, or major UI redesigns, open an issue to align on scope before writing code.
3. **Check the Roadmap**: Review [ROADMAP.md](ROADMAP.md) to see what is already completed or planned.

## Development Setup

### Prerequisites

- **JDK 21** (OpenJDK 21 / Temurin 21)
- **Android Studio** (Ladybug or newer) or Android SDK CLI tools:
  - `compileSdk = 35`, `targetSdk = 35`, `minSdk = 26`
  - `build-tools;35.0.0`
- **Python 3.12** (required at build time by Chaquopy)
- **Gradle 9.9.1**

### Environment Setup

1. Fork and clone the repository:
   ```bash
   git clone https://github.com/<your-username>/PyMentor-AI.git
   cd PyMentor-AI
   ```
2. Ensure Python 3.12 is available. If it is not at `/opt/homebrew/bin/python3.12` or on your `PATH`, export:
   ```bash
   export CHAQUOPY_BUILD_PYTHON=$(which python3.12)
   ```
3. Build the debug APK from `android/`:
   ```bash
   cd android
   gradle :app:assembleDebug
   ```
4. Run unit tests:
   ```bash
   cd android
   gradle :core:model:testDebugUnitTest :ai:modelmanager:testDebugUnitTest :ai:voice:testDebugUnitTest :feature:ide:testDebugUnitTest :feature:tasks:testDebugUnitTest :feature:tutor:testDebugUnitTest :app:testDebugUnitTest
   ```

## Contribution Workflow

1. **Fork** the repository on GitHub.
2. **Create a branch** from `main`:
   ```bash
   git checkout -b feature/your-feature-name
   ```
3. **Make focused changes** following the codebase conventions.
4. **Run relevant unit tests** and verify `:app:assembleDebug` succeeds.
5. **Commit** with a clear, descriptive message.
6. **Push** to your fork and **open a Pull Request** against `main`.

## Branch Naming Conventions

- `feature/short-description` — new features or enhancements
- `fix/short-description` — bug fixes
- `docs/short-description` — documentation updates
- `refactor/short-description` — internal refactoring without behavior changes
- `test/short-description` — adding or improving tests

## Commit Message Conventions

Use clear, imperative commit messages with an optional conventional prefix:

- `feat: add offline model health check`
- `fix: resolve voice playback interruption race`
- `docs: update Android build prerequisites`
- `refactor: centralize verified model registry`
- `test: add HTTP 404 and 429 download tests`

## Pull Request Guidelines

Every Pull Request should include:

- **Summary & Motivation**: What changed and why.
- **Testing Performed**: Exact Gradle test commands run and device/emulator verification notes.
- **Screenshots**: Required for any UI or theme changes (both Light and Dark modes if applicable).
- **Breaking Changes**: Explicitly note any schema, preference, or API changes.

Please keep PRs focused:
- Avoid unrelated formatting or whitespace diffs.
- Do not add unnecessary third-party dependencies.
- Update documentation when adding user-facing features or configuration options.

## Code Quality Expectations

- **Kotlin & Jetpack Compose**: Follow existing module boundaries (`core/*`, `ai/*`, `feature/*`, `app`). Keep composables clean and use semantic theme tokens from `PyMentorTheme` (avoid hardcoded light/dark colors).
- **Error Handling & Logging**: Never swallow network, TTS, or inference failures silently. Use clear log tags (e.g., `PyMentorVoice`, `PyMentorVoiceAI`) and never log secrets or user PII.
- **Performance & Memory**: Respect low-RAM mobile constraints; keep heavy I/O and inference off the main thread (`Dispatchers.IO` / `Dispatchers.Default`).
- **Testing**: Add unit tests for new business logic, download handling, prompt routing, or progression rules.

## Security

Do **not** report security vulnerabilities in public GitHub issues. Please follow the private reporting instructions in [SECURITY.md](SECURITY.md).
