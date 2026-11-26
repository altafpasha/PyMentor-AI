# PyMentor AI — Project Context

> Offline-first Android Python learning and development environment powered by local LLMs and MobileLLM Engine.

## 1. Project Overview

**Project Name:** PyMentor AI  
**Project Type:** Open-source Android application  
**Primary Platform:** Android  
**Core Language:** Python  
**AI Runtime:** MobileLLM Engine (local inference)  
**Connectivity:** Offline-first; no cloud AI dependency  
**License:** Apache-2.0 (proposed)

PyMentor AI is an Android application that transforms a mobile phone into a complete, offline-first Python learning and development environment.

The application combines:

- Local AI tutor
- Python learning curriculum
- Interactive coding tasks
- AI-powered debugging
- Python code editor
- Local Python execution
- Terminal
- Project and file management
- Device hardware detection
- Local AI model recommendations
- Downloadable AI models
- AI-assisted code generation
- AI-assisted project development

The application must work without internet connectivity after the initial installation, downloading models, and any optional setup required.

The fundamental principle is:

**The phone is the computer, the local LLM is the tutor, and the user owns their code, models, and learning data.**

---

## 2. Product Vision

Make programming education and AI-assisted development accessible to anyone with an Android phone.

A user should be able to:

1. Install the application.
2. Have their phone hardware automatically analyzed.
3. Receive recommendations for compatible local AI models.
4. Download a model suitable for their device.
5. Start learning Python.
6. Complete interactive coding tasks.
7. Write Python code in a mobile IDE.
8. Run Python programs locally.
9. Use a terminal.
10. Ask AI questions about their code.
11. Debug programs with local AI.
12. Build projects completely offline.

No account should be required.

No backend should be required for core functionality.

No AI inference should require an external API.

---

## 3. Target Users

### Beginners

People who want to learn Python using only a smartphone.

### Students

People who need offline programming education and exercises.

### Developers

People who want a portable Python environment with local AI assistance.

### Low-connectivity users

People who don't have reliable internet access.

### Privacy-focused users

People who do not want to upload source code, prompts, projects, or personal data to cloud AI services.

---

## 4. Product Principles

Every development decision must follow these principles:

### 4.1 Offline-first

Internet access is not a runtime dependency.

Core functionality must work in airplane mode.

### 4.2 Local AI

All AI inference runs on the user's device through MobileLLM Engine.

### 4.3 Hardware-aware

The app must adapt to each Android device's actual capabilities.

Do not assume all devices can run the same model.

### 4.4 Mobile-first

The application must be designed for phones first, not a desktop IDE squeezed into a mobile screen.

### 4.5 Beginner-friendly

The UI and AI must explain concepts clearly without overwhelming the user.

### 4.6 Privacy-first

Projects, conversations, task progress, models, and learning history remain local.

### 4.7 Modular

AI runtime, Python execution, editor, task engine, model manager, and UI should be independently maintainable.

### 4.8 Honest capability reporting

Never claim a model is compatible, a GPU is working, or code executed successfully unless it was actually verified.

---

# 5. Core Application Features

## 5.1 First Launch and Device Analysis

On first launch, the app must perform a hardware analysis.

Collect device capabilities where available:

- Device manufacturer
- Device model
- Android version
- API level
- CPU architecture
- CPU core count
- CPU topology, if available
- ARM64 support
- NEON support
- Available CPU instruction capabilities
- Total RAM
- Available RAM
- Memory pressure
- GPU information
- Vulkan availability
- Vulkan device capabilities
- Storage capacity
- Available storage
- Thermal status
- Battery status

Do not collect unnecessary personal information.

Hardware detection should never crash when information is unavailable. Every field should support an unknown or unavailable state.

### Device profile

Create a local device profile:

```json
{
  "device_name": "Detected Android Device",
  "architecture": "arm64-v8a",
  "android_version": 0,
  "api_level": 0,
  "cpu_cores": 8,
  "total_ram_bytes": 0,
  "available_ram_bytes": 0,
  "available_storage_bytes": 0,
  "gpu_name": "Unknown",
  "vulkan_supported": false,
  "neon_supported": true,
  "thermal_status": "unknown",
  "performance_tier": "unknown"
}
```

Values above are placeholders. The implementation must populate real detected values.

### Device tiers

Classify devices into capability tiers:

- Entry
- Low
- Medium
- High
- Enthusiast

Tier must be calculated from multiple hardware characteristics, not RAM alone.

---

## 5.2 Local Model Catalog

The app should maintain a catalog of downloadable models.

Model catalog information:

- Model name
- Model family
- Developer / publisher
- Model description
- License
- Model download URL
- Download size
- File format
- Quantization
- Parameter count
- Context window
- Recommended RAM
- Minimum RAM
- Runtime compatibility
- MobileLLM compatibility
- CPU support
- Vulkan support
- GPU compatibility
- Capabilities
- Coding ability
- Reasoning ability
- Instruction-following ability
- Language support
- SHA256 checksum
- Version
- Model configuration
- Source repository
- License URL

Models must not be downloaded from untrusted or unknown sources.

The model catalog should be versioned and validated.

### Model categories

- General-purpose
- Python coding
- Small / fast
- Reasoning
- Instruction following
- Multilingual

### Model catalog example

```json
{
  "id": "example-model",
  "name": "Example Local Model",
  "family": "example",
  "parameters": "1B",
  "quantization": "Q4",
  "format": "GGUF",
  "size_bytes": 0,
  "context_length": 4096,
  "minimum_ram_bytes": 0,
  "recommended_ram_bytes": 0,
  "capabilities": [
    "python",
    "coding",
    "instruction_following"
  ],
  "supported_backends": [
    "cpu"
  ],
  "license": "model-specific-license",
  "download_url": "https://example.invalid/model",
  "sha256": "expected-checksum",
  "source_url": "https://example.invalid/source"
}
```

The above is a schema example, not a real model download entry.

### Model recommendation engine

Recommendations must use:

- Total RAM
- Available RAM
- Model memory requirements
- Context length
- KV-cache requirements
- CPU architecture
- CPU performance
- GPU capabilities
- Runtime backend support
- Available storage
- Thermal limitations
- Model quantization
- Estimated memory overhead

A device with 8 GB RAM should not automatically be recommended a 7 GB model.

The system must leave enough memory for:

- Android operating system
- Application UI
- Python runtime
- AI runtime
- Model
- KV cache
- Other allocations

### Model recommendations

Each model should be classified as:

- Recommended
- Compatible
- Experimental
- Not recommended
- Unsupported

The model catalog should distinguish theoretical compatibility from tested compatibility.

### Model download manager

Requirements:

- Download progress
- Pause
- Resume
- Cancel
- Retry
- Storage check
- SHA256 validation
- Corrupted download detection
- Download persistence
- Background download handling where supported
- Duplicate download prevention
- Model deletion
- Model import
- Model storage information

Models should be stored in a dedicated directory and never mixed with user projects.

---

# 6. MobileLLM Engine Integration

MobileLLM Engine is the primary inference engine.

The engine should support a clean application interface rather than exposing native runtime details directly to the UI.

### Responsibilities

- Load models
- Unload models
- Initialize runtime
- Select backend
- Configure threads
- Configure context
- Configure memory
- Generate tokens
- Stream responses
- Stop generation
- Cancel generation
- Report performance
- Report errors
- Release native resources

### Runtime backends

Potential backends:

- CPU
- ARM64
- NEON
- Vulkan GPU acceleration, if supported and validated

GPU acceleration must never be enabled solely because Vulkan exists.

The app must verify that:

1. The GPU is supported.
2. The model supports the backend.
3. The runtime supports the required operators.
4. The backend is functional.
5. Output correctness is validated.
6. The backend is stable on the device.

CPU inference must remain the fallback.

### Native integration

Use JNI or an equivalent native bridge to communicate with MobileLLM Engine.

The UI must never call native inference synchronously.

Inference must run on dedicated background execution infrastructure.

### Model lifecycle

```text
UNLOADED
    ↓
LOADING
    ↓
READY
    ↓
GENERATING
    ↓
READY
    ↓
UNLOADING
    ↓
UNLOADED
```

Errors must transition to an appropriate recoverable state.

### Runtime metrics

Track locally:

- Model load duration
- Time to first token
- Tokens per second
- Generation duration
- Prompt tokens
- Output tokens
- Peak memory, where available
- Backend
- CPU thread count
- Thermal status

Metrics are local diagnostics and should not be transmitted.

---

# 7. AI Tutor

The tutor should be context-aware and understand the current learning stage.

### Tutor modes

- Learn
- Explain
- Ask
- Debug
- Code
- Review
- Hint
- Practice

### Learn mode

Teach concepts gradually.

Prefer:

1. Simple explanation
2. Example
3. Expected output
4. User exercise
5. Feedback

### Explain mode

Explain:

- Selected code
- Functions
- Variables
- Errors
- Output
- Programming concepts

### Debug mode

Help identify:

- Syntax errors
- Runtime errors
- Logic errors
- Incorrect outputs
- Potential improvements

The AI must not claim to have executed code when it did not.

### Hint mode

Hints should progress in levels:

- Hint 1: Conceptual hint
- Hint 2: More specific hint
- Hint 3: Code structure guidance
- Solution: Full answer

### Review mode

Review code for:

- Correctness
- Readability
- Naming
- Simplicity
- Beginner-friendly practices
- Performance, when relevant

AI responses should be structured when appropriate but not forced into rigid JSON for normal conversations.

---

# 8. Python Learning Curriculum

The application must ship with an offline curriculum.

Curriculum content must not require AI to load or display.

### Level 1: Introduction

- What is Python?
- Installing concepts
- Running Python
- print()
- Comments

### Level 2: Variables

- Variables
- Strings
- Numbers
- Booleans
- Type conversion

### Level 3: Operators

- Arithmetic
- Comparison
- Logical operators

### Level 4: Conditions

- if
- elif
- else
- Nested conditions

### Level 5: Loops

- for
- while
- range
- break
- continue

### Level 6: Data structures

- Lists
- Tuples
- Sets
- Dictionaries

### Level 7: Strings

- Indexing
- Slicing
- Formatting
- Common methods

### Level 8: Functions

- Parameters
- Arguments
- Return values
- Scope
- Default parameters

### Level 9: Files

- Reading
- Writing
- File paths
- Exceptions

### Level 10: Error handling

- Exceptions
- try
- except
- finally

### Level 11: Modules

- Imports
- Standard library
- Custom modules

### Level 12: Object-oriented programming

- Classes
- Objects
- Attributes
- Methods
- Inheritance
- Composition

### Level 13: Advanced Python

- Iterators
- Generators
- Decorators
- Context managers
- Type hints

### Level 14: Practical Python

- Automation
- File processing
- Data processing
- CLI applications

### Level 15: Projects

- Calculator
- Number guessing game
- Todo app
- Password generator
- Text analyzer
- File organizer
- Simple expense tracker
- Quiz application

All curriculum content must be local.

---

# 9. Tasks and Challenge Engine

The task engine is a major feature.

Each task must support:

- Unique ID
- Title
- Description
- Level
- Topic
- Difficulty
- Instructions
- Starter code
- Expected output
- Hints
- Test cases
- Solution
- Completion criteria
- XP
- Estimated time

Example task:

```json
{
  "id": "python-loops-001",
  "title": "Print Numbers",
  "topic": "loops",
  "difficulty": "easy",
  "description": "Print numbers from 1 to 10.",
  "starter_code": "",
  "hints": [
    "Think about the for loop.",
    "The range function can help.",
    "Remember that range excludes its endpoint."
  ],
  "tests": [],
  "xp": 10
}
```

### Task execution

The app should run user code and evaluate it against test cases.

Task evaluation should preferably use deterministic tests.

Local AI can provide optional:

- Explanation
- Hints
- Code review
- Personalized feedback

AI should not be the sole judge of task correctness when deterministic validation is possible.

### Progress

Track:

- Tasks completed
- Tasks attempted
- Success rate
- Current learning level
- XP
- Streak, if implemented
- Topic mastery

All progress remains local.

---

# 10. Mobile IDE

The IDE must be designed for phones.

### Core features

- Python code editor
- Syntax highlighting
- Line numbers
- Indentation
- Bracket matching
- Code selection
- Undo / redo
- Find
- Replace
- Multiple files
- File explorer
- Projects
- Save
- Autosave
- Run
- Stop
- Output
- Error panel

### Programming keyboard toolbar

Provide quick access to:

- ()
- []
- {}
- :
- =
- _
- ->
- .
- ,
- Tab
- Indentation
- Comment controls

### AI editor features

- Explain selected code
- Generate code
- Fix code
- Refactor
- Add comments
- Add type hints
- Generate tests
- Optimize
- Ask about project

### AI modifications

AI modifications must not silently overwrite the user's work.

Use:

1. Original source
2. AI proposed change
3. Diff preview
4. Apply
5. Reject

Allow undo after applying changes.

---

# 11. Terminal

The app must provide a terminal interface for local Python development.

Initial terminal capabilities:

- Execute Python files
- Python REPL
- Show stdout
- Show stderr
- Show exit code
- Interrupt execution
- Working directory
- File operations inside workspace
- Environment information

Example:

```bash
python main.py
```

Example output:

```text
Hello World
Process completed.
Exit code: 0
```

### MVP limitations

Initially, the terminal should focus on Python execution.

Do not claim to provide a complete Linux shell unless a real shell environment has been implemented.

### Future capabilities

- Package management
- Virtual environments
- Git
- Shell commands
- Additional languages

---

# 12. Python Runtime

Python must execute locally.

The runtime must support:

- Python scripts
- Interactive execution
- Standard library
- Local files
- Multiple projects
- Error reporting
- Execution cancellation

Evaluate appropriate Android-compatible Python runtime approaches before implementation.

Possible approaches include:

- Embedded CPython
- Android Python distribution
- Chaquopy
- Other maintained embeddable Python solutions

The choice must be based on:

- License
- Android compatibility
- Native extension support
- Build complexity
- Package ecosystem
- Offline capability
- Runtime performance
- Integration with sandboxing
- Maintenance status

Do not assume one runtime approach is automatically best.

---

# 13. Execution Sandbox and Security

Executing code is security-sensitive.

Python code must not have unrestricted access to Android or application-private resources.

### Security requirements

- Isolated execution
- Workspace-scoped file access
- Execution timeout
- Memory limits where possible
- CPU restrictions where possible
- Process restrictions
- Restricted filesystem access
- No root access
- No network by default
- No unrestricted shell access
- Ability to terminate runaway code
- Protection against path traversal
- Safe temporary file handling

### AI safety

AI-generated code must be treated as untrusted.

Never automatically execute generated code.

User confirmation is required before executing new AI-generated code.

The AI must not be given unrestricted system access.

Terminal execution must be separated from AI inference.

---

# 14. Responsive UI and Navigation

The app must adapt to screen size and orientation.

### Phone portrait

Prioritize:

- Learning
- Task completion
- AI
- Editor

Use bottom navigation and sheets.

### Phone landscape

Provide more horizontal workspace.

### Tablet

Allow multi-pane layout.

### Foldable

Adapt to unfolded width.

### UI principles

- Dark theme as initial default
- Light theme support
- Accessible contrast
- Readable typography
- Large touch targets
- Smooth transitions
- Avoid desktop-only interaction patterns
- Avoid overcrowding
- Keyboard-aware layouts
- Safe areas
- Predictable navigation

### Navigation

Suggested primary navigation:

- Home
- Learn
- Tasks
- IDE
- AI

Terminal should be accessible from the IDE.

Models and settings should be accessible from the profile/settings area.

---

# 15. Home Dashboard

The home screen should show:

- Device profile
- Active model
- Model status
- Quick AI chat
- Continue learning
- Continue task
- Recent projects
- Downloaded models
- Learning progress
- Performance information

The home screen should prioritize action over displaying too many statistics.

---

# 16. Projects and File Management

Users can create local Python projects.

Project features:

- Create project
- Rename
- Delete
- Open
- Multiple files
- Folder structure
- Python source files
- Local assets
- Project metadata
- Autosave
- Recent projects

Example:

```text
MyProject/
├── main.py
├── utils.py
├── README.md
└── data/
```

All projects remain on the device.

Project deletion must require confirmation.

---

# 17. Local Database

Use local storage such as Room / SQLite.

Potential entities:

- DeviceProfile
- Model
- ModelDownload
- Conversation
- Message
- Project
- ProjectFile
- Lesson
- Task
- TaskAttempt
- UserProgress
- Settings
- Benchmark

Database design should be modular and migration-ready.

Do not store model binary data inside SQLite.

---

# 18. Privacy and Offline Policy

### The application must not:

- Require registration
- Require an account
- Send user code to cloud servers
- Send prompts to cloud AI
- Upload learning progress
- Upload files
- Collect unnecessary telemetry
- Require cloud services for AI

### The application may use internet only for explicit operations such as:

- Downloading models
- Checking optional application updates
- Downloading explicitly requested external packages
- Importing external repositories, if supported

All external operations must be clearly identified.

### Offline verification

Core functionality must be tested with internet disabled:

- AI inference
- Python execution
- Editor
- Projects
- Tasks
- Curriculum
- Progress
- Model switching

---

# 19. Performance and Reliability

The app must not block the main UI thread.

### Requirements

- Background inference
- Background downloads
- Streaming output
- Cancellation
- Native resource management
- Memory monitoring
- Thermal awareness
- Model unloading
- Error recovery
- Crash prevention
- App lifecycle handling

### Thermal adaptation

If the device overheats:

- Reduce inference threads
- Reduce generation workload if possible
- Notify the user
- Avoid prolonged benchmarks
- Allow inference to pause or stop

### Memory adaptation

When memory pressure is high:

- Reduce context length
- Unload unused models
- Stop unnecessary allocations
- Avoid running multiple models simultaneously
- Protect the Android system from memory exhaustion

---

# 20. Model Performance Benchmarking

After a model is downloaded, optionally benchmark it.

Measurements:

- Model loading time
- Time to first token
- Tokens per second
- Memory usage
- Context performance
- Backend correctness

Benchmarking must not damage device usability.

Provide a short benchmark option and an extended benchmark option.

Benchmarks should be repeatable and clearly state that results depend on temperature, power state, and workload.

---

# 21. Recommended Technology Stack

Evaluate and use the following as the initial preferred stack.

| Component | Preferred Technology |
|---|---|
| Android application | Kotlin |
| UI | Jetpack Compose |
| Native AI engine | MobileLLM Engine |
| Native code | C++ |
| Native integration | JNI |
| CPU backend | ARM64 / NEON |
| GPU backend | Vulkan, when validated |
| Database | Room / SQLite |
| Python | Android-compatible local Python runtime |
| IDE | Mobile code editor component |
| Local model format | Runtime-supported formats |
| Tasks | JSON curriculum |
| Projects | Local filesystem |
| State management | ViewModels / StateFlow |
| Async operations | Kotlin coroutines |

These are architectural preferences, not permission to add unnecessary dependencies.

---

# 22. Proposed Project Structure

```text
PyMentorAI/
│
├── README.md
├── CONTEXT.md
├── PROMPTS.md
├── LICENSE
├── CONTRIBUTING.md
│
├── android/
│   ├── app/
│   ├── core/
│   │   ├── device/
│   │   ├── storage/
│   │   ├── database/
│   │   ├── model/
│   │   ├── security/
│   │   └── common/
│   │
│   ├── feature/
│   │   ├── home/
│   │   ├── tutor/
│   │   ├── learn/
│   │   ├── tasks/
│   │   ├── ide/
│   │   ├── terminal/
│   │   ├── projects/
│   │   ├── models/
│   │   └── settings/
│   │
│   ├── ai/
│   │   ├── runtime/
│   │   ├── inference/
│   │   ├── modelmanager/
│   │   ├── prompts/
│   │   └── benchmark/
│   │
│   ├── python/
│   │   ├── runtime/
│   │   ├── executor/
│   │   ├── sandbox/
│   │   └── packages/
│   │
│   └── native/
│       ├── mobilellm/
│       └── bridge/
│
├── curriculum/
│   ├── python/
│   │   ├── beginner/
│   │   ├── intermediate/
│   │   ├── advanced/
│   │   └── projects/
│   │
├── model-catalog/
│   ├── catalog.json
│   └── schemas/
│
├── docs/
│   ├── architecture/
│   ├── security/
│   └── development/
│
└── tests/
    ├── unit/
    ├── integration/
    ├── android/
    └── runtime/
```

The actual structure should be adjusted to the existing repository and existing MobileLLM Engine integration rather than creating unnecessary duplication.

---

# 23. Development Roadmap

## Phase 0 — Repository and architecture audit

- Inspect repository
- Inspect MobileLLM Engine
- Identify Android setup
- Identify existing runtime APIs
- Identify supported model formats
- Identify current CPU and Vulkan backends
- Inspect build system
- Document constraints

Do not rewrite the engine.

## Phase 1 — Android foundation

- Application shell
- Navigation
- Responsive design
- Theme
- Database
- Settings

## Phase 2 — Device intelligence

- Hardware detection
- Device profile
- Performance tier
- Model compatibility system
- Recommendation UI

## Phase 3 — Local AI

- Integrate MobileLLM Engine
- Model management
- Download manager
- Inference
- Streaming
- Cancellation
- AI chat

## Phase 4 — Python runtime

- Integrate Python
- Execution
- Output
- Errors
- Timeout
- Sandboxing

## Phase 5 — Mobile IDE

- Editor
- Files
- Projects
- Run
- Terminal
- Save
- Autosave

## Phase 6 — Learning system

- Curriculum
- Tasks
- Test engine
- Progress
- Hints
- AI feedback

## Phase 7 — AI developer features

- Debug
- Explain
- Code generation
- Refactor
- Code review
- Diff preview

## Phase 8 — Performance and release

- Benchmarking
- Memory optimization
- Thermal management
- Offline testing
- Security review
- Release build
- Documentation

---

# 24. MVP Definition

The MVP is considered complete when a user can:

1. Install PyMentor AI on Android.
2. Open it without registration.
3. View automatically detected device capabilities.
4. See suitable local model recommendations.
5. Download a supported model.
6. Load a model using MobileLLM Engine.
7. Ask the model a Python question offline.
8. Create a Python project.
9. Write Python code.
10. Execute Python locally.
11. See program output and errors.
12. Complete at least 20 offline learning tasks.
13. Save learning progress.
14. Use the app in airplane mode.
15. Switch between the tutor, tasks, editor, and terminal.
16. Recover safely from inference or execution errors.

---

# 25. Definition of Done

A feature is not complete merely because its UI exists.

Every feature must have:

- Working implementation
- Error states
- Loading states
- Empty states
- Tests where appropriate
- Responsive behavior
- Offline behavior
- Accessibility considerations
- Documentation

For AI features:

- Verify inference
- Verify cancellation
- Verify streaming
- Verify model unload
- Verify error handling

For Python execution:

- Verify execution
- Verify timeout
- Verify cancellation
- Verify error output
- Verify sandbox boundaries

For downloads:

- Verify resume
- Verify checksum
- Verify storage errors
- Verify corruption handling

---

# 26. AI Coding Agent Instructions

When working on PyMentor AI, the coding agent must:

1. Read this CONTEXT.md first.
2. Read the repository before making modifications.
3. Determine whether the repository already contains functionality.
4. Reuse existing architecture.
5. Avoid unnecessary rewrites.
6. Never fabricate implementation results.
7. Never claim tests passed unless they were executed.
8. Never replace MobileLLM Engine with a cloud API.
9. Never introduce cloud AI into the core architecture.
10. Keep all core features offline-capable.
11. Prioritize Android usability.
12. Keep UI responsive.
13. Use background execution for heavy tasks.
14. Treat generated code as untrusted.
15. Avoid executing AI-generated code automatically.
16. Maintain clear separation of concerns.
17. Use modular architecture.
18. Write tests for important functionality.
19. Document architectural decisions.
20. Update this file when major architecture decisions change.

Before large implementations, create an implementation plan and identify risks.

Do not blindly implement every feature at once.

Prefer working, testable milestones.

---

# 27. Long-Term Vision

PyMentor AI can eventually become an offline mobile development platform.

Potential future features:

- JavaScript
- TypeScript
- Rust
- C
- C++
- SQL
- Local documentation
- AI project agent
- Git
- Project templates
- Offline package manager
- Custom models
- Model benchmarking
- Learning paths
- AI-generated challenges
- Local coding competitions
- Project-based learning
- Plugin ecosystem

The long-term goal is not merely a Python tutorial.

The goal is to make an Android device a self-contained, local AI-assisted programming environment.

---

# 28. Final Project Direction

**PyMentor AI**

> Learn Python. Build projects. Run code. Ask AI. Stay offline.

Core pillars:

1. Local AI
2. Offline learning
3. Interactive coding tasks
4. Python IDE
5. Terminal
6. Local Python execution
7. Device-aware AI model recommendations
8. Privacy

Every future design and implementation decision should support these pillars.

---

# 29. Implementation Status & Milestone Delivery Log

As of November 2026, the complete end-to-end foundation for PyMentor AI has been implemented across Prompts 01 through 21:

- **Prompt 01:** Comprehensive repository audit completed (`docs/architecture/REPOSITORY_AUDIT.md`).
- **Prompt 02:** Full system architecture, component contracts, data flow diagrams, and ADRs completed (`docs/architecture/ARCHITECTURE.md`, `COMPONENTS.md`, `DATA_FLOW.md`, `ADR/`).
- **Prompt 03:** Jetpack Compose developer dark-first design system, typography, colors, and reusable UI tokens completed (`docs/design/DESIGN_SYSTEM.md`, `android/app/src/main/java/com/pymentor/ai/ui/`).
- **Prompt 04:** Hardware scanner, explainable performance tier classifier (`Entry` to `Enthusiast`), memory headroom calculation, and UI profiler completed (`core:device`).
- **Prompt 05:** Curated local model catalog schema, memory-headroom recommendation engine, and catalog UI completed (`model-catalog/catalog.json`, `ai:modelmanager`).
- **Prompt 06:** Resumable model downloader with SHA-256 integrity verification, storage pre-validation, and management UI completed (`ai:modelmanager`).
- **Prompt 07:** Embedded MobileLLM C++ inference engine, JNI bridge, coroutine Flow streaming, and atomic cancellation completed (`android/native/bridge/`, `ai:runtime`).
- **Prompt 08:** Multi-mode AI Tutor (Learn, Explain, Debug, Code, Review, Progressive Hints), local chat persistence, and chat UI completed (`ai:prompts`, `feature:tutor`).
- **Prompt 09 & 10:** Local Python execution service, subprocess isolation, path traversal defense, timeout watchdog, and AI confirmation guard completed (`python:executor`, `python:sandbox`).
- **Prompt 11 & 12:** Mobile IDE with syntax highlighting, line numbers, programming keyboard toolbar, REPL, and console completed (`feature:ide`, `feature:terminal`).
- **Prompt 13 & 14:** 15-level offline Python curriculum and deterministic challenge evaluation runner completed (`curriculum/`, `feature:tasks`).
- **Prompt 15 & 16:** Local project manager with templates (Calculator, Todo, Quiz, etc.), file tree operations, and AI Diff Review assistant completed (`feature:projects`).
- **Prompt 17:** AI performance benchmarking suite measuring TTFT, TPS, load duration, and thermal status completed (`ai:benchmark`).
- **Prompt 18 & 19:** Responsive layout audit and security audit completed (`docs/audit/UI_RESPONSIVE_AUDIT.md`, `docs/security/SECURITY_AUDIT.md`).
- **Prompt 20 & 21:** Proguard rules, release preparation, and project context maintenance finalized (`android/app/proguard-rules.pro`, `docs/release/RELEASE_PREPARATION.md`).

