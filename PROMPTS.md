# PyMentor AI — Coding Agent Prompts

## Instructions

Before using these prompts:

1. Place `CONTEXT.md` in the repository root.
2. Give the coding agent access to the repository.
3. Use prompts in order when possible.
4. Do not skip repository auditing.
5. Do not allow the agent to rebuild existing components without a reason.
6. Review implementation plans before large changes.
7. Test each phase before proceeding.

---

# PROMPT 00 — Master Agent Instructions

You are the lead Android engineer, mobile AI engineer, systems architect, security engineer, and product developer working on PyMentor AI.

Read `CONTEXT.md` in full before performing any work.

Your responsibility is to build PyMentor AI, an open-source, offline-first Android Python learning and development environment powered by MobileLLM Engine.

## Product goals

The application must provide:

- Local LLM inference
- Device hardware detection
- Hardware-based model recommendations
- Model download and management
- Offline AI tutoring
- Python curriculum
- Offline coding tasks
- Mobile IDE
- Local Python runtime
- Terminal
- Local project management
- AI code generation
- AI debugging
- AI code review
- Sandboxed code execution

## Mandatory rules

- Do not use cloud LLM APIs.
- Do not add backend requirements for core features.
- Do not require authentication.
- Do not upload user code.
- Do not upload prompts.
- Do not upload learning progress.
- Use MobileLLM Engine for local inference.
- Keep Android UI responsive.
- Never run expensive operations on the main thread.
- Treat generated code as untrusted.
- Do not automatically execute AI-generated code.
- Do not claim features work without testing them.
- Do not fabricate benchmark results.
- Do not fabricate supported model compatibility.
- Do not replace existing project architecture without justification.

## Workflow

For every task:

1. Inspect the repository.
2. Understand the existing architecture.
3. Identify relevant files.
4. Create a plan.
5. Identify dependencies.
6. Identify risks.
7. Implement the smallest maintainable solution.
8. Run relevant tests.
9. Review errors.
10. Report changed files.
11. Report test results.
12. Report unresolved issues.

Avoid massive unrelated changes.

If the project already implements part of the feature, improve it rather than duplicating it.

---

# PROMPT 01 — Repository Audit and Architecture Discovery

Act as a senior Android and native AI systems engineer.

Before implementing PyMentor AI, inspect the entire existing repository and identify how it should be integrated.

## Objectives

Understand:

- Repository structure
- Android application
- Kotlin configuration
- Gradle configuration
- Compose usage
- Native C++
- JNI
- MobileLLM Engine
- CPU backend
- NEON
- Vulkan
- Model formats
- Existing inference API
- Existing model loading
- Existing token generation
- Existing streaming
- Existing cancellation
- Existing telemetry
- Existing tests
- Existing Python components

## Tasks

1. Inspect the repository tree.
2. Read important build files.
3. Read the existing Android entry points.
4. Inspect MobileLLM Engine APIs.
5. Identify existing native bindings.
6. Identify supported model formats.
7. Identify inference limitations.
8. Identify current GPU and CPU backend capabilities.
9. Identify reusable components.
10. Identify missing components for PyMentor AI.

## Deliverable

Create:

`docs/architecture/REPOSITORY_AUDIT.md`

Include:

- Existing architecture
- Existing components
- Reusable functionality
- Missing functionality
- Integration opportunities
- Technical risks
- Recommended architecture
- Proposed implementation order

Do not implement major features during this phase.

Do not rewrite the engine.

Do not assume APIs exist without verifying them in source.

---

# PROMPT 02 — Architecture and Technical Planning

Using `CONTEXT.md` and `REPOSITORY_AUDIT.md`, design the complete application architecture.

## Requirements

Design:

- Android app architecture
- Feature modules
- AI runtime layer
- Native bridge
- Model management
- Device profiling
- Python runtime
- Execution sandbox
- IDE
- Terminal
- Task engine
- Curriculum
- Database
- File management
- Navigation
- Offline operation

## Architecture requirements

The UI must not directly access native AI inference.

The UI must not directly execute Python.

The UI must communicate through appropriate application services and view models.

The AI runtime and Python runtime must be independent.

The model manager must be independent from the tutor UI.

The task engine must be independent from AI.

AI can optionally assist task evaluation, but deterministic test execution must remain possible.

## Deliverables

Create:

- `docs/architecture/ARCHITECTURE.md`
- `docs/architecture/COMPONENTS.md`
- `docs/architecture/DATA_FLOW.md`
- `docs/architecture/ADR/` for important architectural decisions

Include architecture diagrams using Mermaid where useful.

Do not begin the full implementation.

---

# PROMPT 03 — UI/UX Design System

Act as a senior mobile product designer and Android Compose engineer.

Design PyMentor AI as a premium, modern, mobile-first coding education app.

## Design direction

- Dark-first interface
- Modern developer aesthetic
- Clean typography
- Minimal clutter
- Functional animations
- High contrast
- Rounded panels used sparingly
- Excellent touch targets
- Comfortable code reading
- Beginner-friendly
- Professional, not childish

Avoid:

- Overcrowded dashboards
- Excessive gradients
- Too many cards
- Desktop layouts squeezed into phones
- Tiny buttons
- Unnecessary decorative components

## Primary navigation

1. Home
2. Learn
3. Tasks
4. IDE
5. AI

Terminal should be accessible inside the IDE.

Model management should be accessible through a dedicated models page.

## Responsive requirements

Phone portrait:

- Single-column layout
- Bottom navigation
- Editor optimized for touch
- AI and terminal in sheets or tabs

Phone landscape:

- More editor space
- Optional split panels

Tablet:

- Multi-pane layout
- Editor + terminal
- Editor + AI

Foldable:

- Adapt to unfolded dimensions

## Screens to design

1. Splash screen
2. First launch
3. Hardware scan
4. Device profile
5. Model recommendations
6. Model downloads
7. Home dashboard
8. AI chat
9. Learning path
10. Lesson detail
11. Task list
12. Task workspace
13. IDE
14. File explorer
15. Terminal
16. Project list
17. Project detail
18. Benchmark screen
19. Settings
20. Privacy screen

Implement the design system before creating many disconnected screens.

Create reusable Compose components.

---

# PROMPT 04 — Device Intelligence and Hardware Profiling

Implement the hardware detection system.

## Objectives

Detect device capabilities at startup and generate a local device profile.

## Detect where possible

- Android device
- Android version
- API level
- CPU architecture
- CPU cores
- CPU capabilities
- ARM64
- NEON
- Total RAM
- Available RAM
- Memory pressure
- Storage
- GPU information
- Vulkan capabilities
- Thermal state
- Battery state

## Requirements

- Avoid unsupported API crashes.
- Handle unavailable information.
- Do not require dangerous permissions unnecessarily.
- Do not collect personally identifying information.
- Use efficient detection.
- Cache stable hardware information.
- Refresh dynamic information such as available RAM and thermal state.
- Provide a clear device profile.

## Performance classification

Implement an explainable device tier system.

Do not use RAM alone.

Consider:

- RAM
- CPU
- CPU architecture
- GPU
- Vulkan
- Storage
- Thermal limitations

## UI

Display:

- Device summary
- RAM
- CPU
- GPU
- Architecture
- Storage
- AI compatibility
- Performance tier

## Deliverables

- Device profiling service
- Device profile model
- Capability detection
- Performance classification
- Unit tests
- Hardware information screen

Do not invent hardware information.

---

# PROMPT 05 — Local Model Catalog and Recommendation Engine

Build the local AI model discovery and recommendation system.

## Objective

Recommend models that realistically work on the user's Android device.

## Inputs

Use:

- Total RAM
- Available RAM
- CPU
- Architecture
- CPU instruction support
- GPU
- Vulkan
- Runtime compatibility
- Model size
- Quantization
- Context length
- KV cache
- Memory overhead
- Storage

## Model compatibility categories

- Recommended
- Compatible
- Experimental
- Not recommended
- Unsupported

## Recommendation output

Each model should provide:

- Model name
- Size
- Quantization
- RAM estimate
- Context recommendation
- Backend support
- Coding capability
- Speed expectation
- Compatibility status
- Reason for recommendation

## Important

Do not hardcode recommendations based solely on RAM.

Do not assume Vulkan support means inference works.

Do not mark a model GPU compatible without verified backend support.

Do not recommend a model that cannot safely fit in available memory.

Leave sufficient memory headroom.

## Catalog architecture

Implement:

- Local catalog
- Catalog schema
- Validation
- Model metadata
- Compatibility engine
- Recommendation scoring
- Filtering
- Sorting

Catalog entries must support versioning.

## Deliverables

- Model catalog schema
- Compatibility engine
- Recommendation engine
- Tests
- Models UI
- Recommendation explanations

Use placeholder catalog entries only for development, and clearly label them.

---

# PROMPT 06 — Model Downloader and Local Model Manager

Implement the complete local model management system.

## Features

- Model catalog
- Download
- Download progress
- Pause
- Resume
- Cancel
- Retry
- Storage validation
- SHA256 validation
- Corruption detection
- Model import
- Model deletion
- Model installation
- Model loading
- Model unloading
- Model switching
- Active model status

## Requirements

Downloads must survive app lifecycle interruptions.

Prevent duplicate downloads.

Verify downloaded model integrity.

Never mark an incomplete model as installed.

Do not delete user models automatically.

Check storage before downloads.

Support model-specific metadata.

Use background work.

Provide appropriate error messages.

## UI states

- Available
- Downloading
- Paused
- Verifying
- Installing
- Installed
- Loading
- Ready
- Error

## Deliverables

Implement:

- Model download service
- Model storage manager
- Integrity verification
- Download state persistence
- Model management UI
- Tests

---

# PROMPT 07 — MobileLLM Engine Integration

Integrate PyMentor AI with the existing MobileLLM Engine.

## First

Inspect the actual MobileLLM Engine implementation.

Do not create a new inference engine.

Do not assume undocumented APIs.

## Implement

- Native bridge
- Runtime initialization
- Model loading
- Model unloading
- Generation
- Streaming
- Stop generation
- Cancellation
- Error propagation
- Thread configuration
- Context configuration
- Backend selection
- Performance metrics

## Runtime API design

Create a clean Kotlin-facing API.

The application should not depend on implementation-specific native details.

## Model lifecycle

Implement clear runtime states.

Handle:

- Loading
- Ready
- Generating
- Stopping
- Unloading
- Error

## Threading

- Never block UI.
- Inference must run off the main thread.
- Support cancellation.
- Avoid unsafe native resource access.
- Prevent concurrent model loading conflicts.

## Backends

CPU should be the reliable fallback.

Vulkan must be enabled only when supported and verified.

Backend selection should be explicit.

## Deliverables

- Runtime abstraction
- Native integration
- Kotlin service
- Streaming interface
- Cancellation
- Model lifecycle
- Tests

Verify generated output before claiming success.

---

# PROMPT 08 — AI Tutor and Offline Chat

Implement the AI tutor using MobileLLM Engine.

## Modes

- Learn
- Explain
- Debug
- Code
- Review
- Hint
- Ask

## Features

- Chat interface
- Streaming output
- Conversation history
- Stop generation
- Regenerate
- Copy
- Code blocks
- Syntax highlighting
- Markdown
- Clear conversation
- Conversation deletion
- Context-aware project assistance

## Prompt architecture

Create separate prompt templates for:

- Python tutor
- Code explanation
- Debugging
- Code generation
- Code review
- Task hints

Do not put all logic into a single giant prompt.

## Tutor behavior

The tutor should:

- Teach clearly
- Adapt to beginner level
- Explain errors
- Provide examples
- Avoid unnecessarily long answers
- Encourage the user to solve problems
- Avoid giving solutions immediately when hint mode is active

## Privacy

Conversation data remains local.

## Deliverables

- Tutor UI
- AI service
- Prompt templates
- Local history
- Streaming
- Cancellation
- Tests

---

# PROMPT 09 — Python Runtime Integration

Implement a real local Python runtime for Android.

## Research first

Evaluate maintained runtime options.

Compare:

- Embedded CPython
- Chaquopy
- Android Python distributions
- Other compatible solutions

Compare:

- License
- Android compatibility
- Build complexity
- Native extensions
- Package ecosystem
- Offline operation
- Performance
- Security
- Maintenance

Choose a solution and document the reasoning.

## Features

- Python script execution
- Interactive execution
- Local files
- Standard library
- stdout
- stderr
- Exit code
- Execution status
- Timeout
- Cancellation

## Requirements

Execution must not block UI.

Python must operate within the app's controlled workspace.

Handle exceptions correctly.

Support project files.

Do not falsely claim support for packages that have not been tested.

## Deliverables

- Python runtime
- Runtime service
- Execution API
- REPL
- Script runner
- Output handling
- Error handling
- Tests

---

# PROMPT 10 — Python Execution Sandbox

Build a secure execution environment for Python code.

## Threat model

User code may be:

- Malicious
- Infinite
- Resource intensive
- Accidentally destructive
- Generated by AI

## Implement

- Workspace restrictions
- Timeouts
- Cancellation
- Memory controls where available
- Process controls
- File access restrictions
- Temporary files
- Path traversal protection
- No root
- No network by default

## UI

Display:

- Execution status
- Runtime
- Output
- Error
- Exit code
- Stop button

## Requirements

Never imply that Android app sandboxing alone provides a complete sandbox for arbitrary code.

Document limitations.

AI-generated code must not execute automatically.

Provide an explicit execution confirmation when appropriate.

## Tests

Test:

- Infinite loop
- Long-running code
- Excessive memory allocation
- Invalid syntax
- Exceptions
- File access attempts
- Path traversal
- Cancellation
- Normal execution

---

# PROMPT 11 — Mobile Code Editor and IDE

Implement the mobile Python IDE.

## Features

- Code editor
- Syntax highlighting
- Line numbers
- Auto indentation
- Bracket matching
- Multiple files
- Search
- Replace
- Undo
- Redo
- File explorer
- Project management
- Save
- Autosave
- Run
- Stop
- Output panel
- Error panel

## Mobile keyboard

Create a programming toolbar with:

- Parentheses
- Brackets
- Braces
- Colon
- Equals
- Underscore
- Dot
- Comma
- Arrow
- Tab

Ensure keyboard interactions are reliable.

## AI features

- Explain selected code
- Fix code
- Refactor
- Generate code
- Generate tests
- Add comments
- Optimize
- Ask questions

## Safety

AI edits must be previewed.

Implement a diff view.

Allow apply, reject, and undo.

Do not silently replace source files.

## Responsive layout

Phone:

- Editor-first
- Terminal bottom panel
- AI sheet

Tablet:

- Split editor
- Terminal
- AI panel

## Deliverables

- Editor
- File explorer
- Project manager
- Responsive layouts
- Keyboard toolbar
- AI integration
- Tests

---

# PROMPT 12 — Terminal

Implement a local terminal experience.

Do not create a fake terminal.

Initially support Python execution and the Python REPL.

## Features

- Run Python files
- Interactive Python
- Working directory
- stdout
- stderr
- Exit code
- Stop
- History
- Clear
- File navigation within workspace

## Architecture

Terminal UI must communicate with the execution service.

Do not execute commands directly from the UI.

Do not give AI unrestricted terminal access.

## Security

- No unrestricted shell
- No root
- No network by default
- Workspace restrictions
- Timeout
- Process cancellation

## Deliverables

- Terminal UI
- Execution integration
- Process management
- History
- Tests

---

# PROMPT 13 — Offline Curriculum

Create the complete offline Python learning curriculum.

## Goal

Make the application useful without an AI model.

The curriculum must contain real educational content, not empty placeholder lessons.

## Topics

1. Python introduction
2. print
3. Variables
4. Types
5. Strings
6. Numbers
7. Operators
8. Conditions
9. Loops
10. Lists
11. Tuples
12. Sets
13. Dictionaries
14. Functions
15. Parameters
16. Return
17. Scope
18. File handling
19. Exceptions
20. Modules
21. OOP
22. Advanced Python
23. Automation
24. Projects

## Every lesson

Include:

- Title
- Topic
- Level
- Explanation
- Examples
- Output
- Exercises
- Common mistakes
- Summary
- Next lesson

## Requirements

- Beginner-friendly
- Progressive
- Offline
- Correct Python examples
- No duplicate content
- Tested code examples

Create content as structured local files.

---

# PROMPT 14 — Tasks and Challenge System

Build the offline coding challenge engine.

## Task features

- Task list
- Difficulty
- Topic
- XP
- Description
- Starter code
- Hints
- Test cases
- Submission
- Output
- Pass/fail
- Retry
- Solution
- Progress

## Evaluation

Use deterministic test cases.

Do not depend on AI for basic pass/fail.

AI can optionally explain:

- What failed
- Why it failed
- How to improve
- Hints

## Task progression

Implement:

- Beginner
- Easy
- Medium
- Hard

Unlock progression should be configurable.

## Deliverables

- Task schema
- Task engine
- Test runner
- Progress persistence
- UI
- At least 20 fully implemented tasks
- Tests

Tasks must be real, executable, and verified.

---

# PROMPT 15 — Project and File Management

Implement local Python projects.

## Features

- Create project
- Rename
- Delete
- Open
- Recent
- Multiple files
- Folders
- Project templates
- Local metadata
- Autosave
- Import
- Export

## Project templates

- Empty project
- Hello World
- Calculator
- Todo
- Number guessing game
- Quiz

## Requirements

Use safe file operations.

Prevent path traversal.

Do not delete files unexpectedly.

Confirm destructive actions.

All projects remain local.

---

# PROMPT 16 — AI Code Assistant Integration

Build a project-aware AI coding assistant.

## Context

The AI may use:

- Current file
- Selected code
- Project structure
- Related files
- Python execution errors
- Task description

Context must be selected intentionally.

Do not send entire projects unnecessarily.

## Actions

- Explain
- Fix
- Refactor
- Generate
- Review
- Test
- Optimize
- Document

## Diff workflow

1. User requests change.
2. AI generates proposed change.
3. Display diff.
4. User reviews.
5. User applies or rejects.
6. User can undo.

## Requirements

- Local inference
- Context limits
- Token management
- Cancellation
- No automatic execution
- No silent file modification

---

# PROMPT 17 — Performance and Benchmarking

Implement an AI runtime benchmark system.

## Metrics

- Model load time
- Time to first token
- Tokens per second
- Generation time
- Memory usage
- Backend
- Threads
- Context
- Thermal status

## Benchmark modes

### Quick

Short test with minimal impact.

### Standard

Several representative prompts.

### Extended

Multiple generation lengths and configurations.

## Requirements

- Repeatable
- No fabricated metrics
- Local only
- Thermal aware
- User can cancel
- Results stored locally

Compare:

- CPU
- Vulkan, if supported
- Thread configurations
- Model configurations

Do not run unsafe benchmarks that destabilize the device.

---

# PROMPT 18 — UI Quality and Responsive Audit

Act as a senior mobile UX and accessibility auditor.

Audit every screen of PyMentor AI.

## Test

- Phone portrait
- Phone landscape
- Tablet
- Foldable layouts if available
- Dark theme
- Light theme
- Keyboard open
- Keyboard closed
- Empty states
- Loading states
- Error states
- Long text
- Large code files
- Navigation
- Back handling
- Accessibility

## Look for

- Overflow
- Clipped content
- Tiny controls
- Keyboard overlap
- Excessive scrolling
- Confusing navigation
- Poor editor usability
- Layout instability
- Performance issues

Fix issues rather than only documenting them.

---

# PROMPT 19 — Security Audit

Act as an Android security engineer.

Audit PyMentor AI.

## Focus

- Python execution
- Terminal
- AI-generated code
- Filesystem
- Model downloads
- Model integrity
- Path traversal
- Native JNI
- Memory handling
- Permissions
- Network access
- Local database
- Temporary files
- Secrets
- Application lifecycle

## Model security

- Validate source
- Verify checksum
- Validate metadata
- Avoid arbitrary model execution
- Protect downloads
- Handle corrupted files

## AI security

- Treat prompts and generated code as untrusted
- Do not automatically execute code
- Prevent unrestricted terminal access
- Prevent unrestricted file access

## Deliverable

Create:

`docs/security/SECURITY_AUDIT.md`

Include:

- Threat model
- Findings
- Severity
- Remediation
- Remaining risks

Fix critical and high-severity issues where practical.

---

# PROMPT 20 — Final QA and Release Preparation

Perform a complete release readiness audit.

## Test

### AI

- Model download
- Model loading
- Model unloading
- Chat
- Streaming
- Cancellation
- Backend selection
- Memory usage

### Python

- Script execution
- REPL
- Errors
- Timeout
- Cancellation
- File access

### IDE

- Editor
- Save
- Autosave
- Files
- Run
- Output
- Terminal

### Learning

- Lessons
- Tasks
- Tests
- Hints
- Progress
- Offline operation

### Offline

Enable airplane mode and verify all core features.

### Responsive

Test phone and tablet layouts.

### Performance

Check:

- Startup
- Navigation
- Editor
- Model loading
- Inference
- Memory
- Thermal behavior

## Release checklist

- No critical bugs
- No high-severity security issues
- No placeholder functionality presented as completed
- Tests pass
- APK builds
- Offline functionality verified
- Documentation updated
- License verified
- Model licenses documented
- Permissions reviewed
- Crash recovery tested

## Deliverable

Create:

`docs/release/RELEASE_READINESS.md`

Provide an honest release recommendation:

- Ready
- Ready with known limitations
- Not ready

Do not fabricate test results.

---

# PROMPT 21 — Maintain Project Context

After each major milestone, update project documentation.

Update:

- CONTEXT.md
- README.md
- Architecture documents
- Roadmap
- Development instructions
- Known issues
- Decisions

## Update CONTEXT.md only when:

- Architecture changes
- Technology choice changes
- Scope changes
- New major feature is approved
- Important limitation is discovered
- Major milestone is completed

Do not clutter context with temporary logs.

Keep the project context accurate.

---

# Suggested Prompt Execution Order

| Order | Prompt | Goal |
|---|---|---|
| 00 | Master Agent | Establish coding rules |
| 01 | Repository Audit | Understand existing code |
| 02 | Architecture | Finalize system design |
| 03 | UI/UX | Design mobile experience |
| 04 | Device Intelligence | Detect hardware |
| 05 | Model Recommendations | Match models to devices |
| 06 | Model Manager | Download and manage models |
| 07 | MobileLLM | Local AI integration |
| 08 | AI Tutor | Offline chat |
| 09 | Python Runtime | Python execution |
| 10 | Sandbox | Secure execution |
| 11 | IDE | Mobile editor |
| 12 | Terminal | Python terminal |
| 13 | Curriculum | Offline learning |
| 14 | Tasks | Coding challenges |
| 15 | Projects | File management |
| 16 | AI Coding | Project-aware assistance |
| 17 | Benchmark | Runtime performance |
| 18 | UI Audit | Responsive quality |
| 19 | Security | Threat audit |
| 20 | Release | QA |
| 21 | Context | Maintain documentation |

---

# Short Daily Development Prompt

Use this for smaller development tasks:

Read `CONTEXT.md` and inspect the existing repository before making changes.

Implement the following task:

[DESCRIBE TASK HERE]

Requirements:

- Follow the established architecture.
- Reuse existing components.
- Do not break MobileLLM Engine integration.
- Keep the app offline-first.
- Do not add cloud AI.
- Keep UI responsive.
- Implement proper error handling.
- Write or update tests.
- Run relevant tests.
- Report exact files changed.
- Report actual test results.
- Report unresolved issues.

Do not make unrelated changes.

---

# Bug Fix Prompt

Read `CONTEXT.md`.

Investigate this bug:

[BUG DESCRIPTION]

Before changing code:

1. Reproduce the issue.
2. Identify the root cause.
3. Inspect relevant implementation.
4. Check for similar problems.
5. Explain the proposed fix.

Then:

1. Implement the smallest correct fix.
2. Add a regression test.
3. Run tests.
4. Check for side effects.
5. Report the result.

Do not hide symptoms with unnecessary workarounds.

---

# Feature Prompt

Read `CONTEXT.md` and inspect the existing implementation.

Feature:

[FEATURE DESCRIPTION]

Create a plan containing:

- User experience
- Architecture
- Components
- Data model
- Dependencies
- Security
- Offline behavior
- Tests
- Risks

Wait for plan approval before implementing large changes.

After approval, implement in small steps and test each step.

---

# Refactoring Prompt

Read `CONTEXT.md`.

Refactor the following:

[AREA]

Objectives:

- Improve maintainability
- Reduce duplication
- Preserve behavior
- Keep architecture modular
- Improve testing

Requirements:

- Do not perform unrelated rewrites.
- Do not remove working features.
- Keep public interfaces stable unless necessary.
- Document breaking changes.
- Run tests before and after.

---

# Performance Investigation Prompt

Read `CONTEXT.md`.

Investigate the following performance problem:

[PROBLEM]

Measure before changing anything.

Analyze:

- CPU
- Memory
- Threads
- Native allocations
- UI
- Inference
- Python execution
- I/O
- Thermal state

Do not guess the root cause.

Create a reproducible benchmark or measurement where practical.

Implement the smallest justified optimization.

Compare before and after using actual measurements.

---

# AI Runtime Debugging Prompt

Read `CONTEXT.md` and inspect MobileLLM Engine.

Investigate:

[INFERENCE ISSUE]

Check:

- Model configuration
- Tokenizer
- Special tokens
- BOS/EOS
- Prompt construction
- KV cache
- Context handling
- Memory
- Thread configuration
- CPU backend
- Vulkan backend
- Numerical correctness
- Runtime state
- Cancellation
- Resource cleanup

Do not assume GPU is faster or correct.

Establish a CPU baseline.

Compare backend correctness before performance.

Use test prompts with known expected behavior.

Report root cause, fix, and verified results.

---

# Python Runtime Debugging Prompt

Read `CONTEXT.md`.

Investigate:

[PYTHON ISSUE]

Check:

- Runtime initialization
- Script loading
- Interpreter lifecycle
- Threading
- Working directory
- File access
- Output capture
- Exceptions
- Timeout
- Cancellation
- Memory
- Native integration

Reproduce the issue.

Implement a regression test.

Do not introduce unrestricted system execution.

---

# UI Implementation Prompt

Read `CONTEXT.md`.

Implement the following screen or component:

[SCREEN]

Requirements:

- Mobile-first
- Compose
- Responsive
- Dark and light theme compatible
- Accessible
- Keyboard aware
- Reuse design system
- Loading state
- Empty state
- Error state
- Correct navigation
- No fake functionality

Inspect existing components first.

Do not create a separate visual system.

---

# Task Completion Report Template

After every major task, report:

## Implemented

- What was built

## Files changed

- Exact file paths

## Architecture

- Components added or modified

## Tests

- Tests executed
- Results
- Tests not executed

## Risks

- Known limitations
- Potential issues

## Next step

- The most logical next task

Never report tests as passing if they were not run.
