# PyMentor AI — UI/UX Design System & Mobile Design Architecture

> **Aesthetic Direction:** Premium Developer Dark-First, Precision Engineering, High-Contrast Typography, Purposeful Motion.

---

## 1. Design Philosophy

PyMentor AI is designed from the ground up for smartphones and tablets. It is **not** a desktop IDE shrunk down to fit a mobile screen, nor is it a gamified toy. It treats mobile coding as a first-class engineering experience:
- **Dark-First:** Saves battery on OLED/AMOLED displays during long coding sessions; minimizes eye strain.
- **Precision Contrast:** High-contrast syntax tokens against rich dark surfaces (`#0D1117`, `#161B22`, `#21262D`).
- **Touch Ergonomics:** Interactive targets meet or exceed 48x48 dp. Frequently touched actions reside in the lower third of the display (thumb-zone reachable).
- **Zero Decorative Fluff:** No distracting animations, oversized marketing banners, or nested gradients. Animations are utilitarian (e.g. streaming tokens, test pass/fail indicators, tab transitions).

---

## 2. Design Tokens

### 2.1 Color Palette

| Token Name | Hex Code | Role |
|---|---|---|
| `PyBackground` | `#0D1117` | Canvas background for main screens |
| `PySurfaceDark` | `#161B22` | Cards, panels, bottom navigation, sheets |
| `PySurfaceElevated` | `#21262D` | Modals, active list items, toolbars |
| `PyBorderSubtle` | `#30363D` | Borders, dividers, subtle section splits |
| `PyBorderFocus` | `#58A6FF` | Active input border, focused code line |
| `PyTextPrimary` | `#F0F6FC` | Primary headings, code text, body labels |
| `PyTextSecondary` | `#8B949E` | Secondary captions, file timestamps, metadata |
| `PyTextMuted` | `#484F58` | Disabled states, line numbers |
| `PyAccentBlue` | `#58A6FF` | Primary actions, links, active nav item |
| `PyAccentGreen` | `#3FB950` | Passed tests, running status, success state |
| `PyAccentAmber` | `#D29922` | Warnings, experimental models, pending review |
| `PyAccentRed` | `#F85149` | Syntax errors, failed tests, critical alerts |
| `PyAccentPurple` | `#BC8CFF` | AI Tutor messages, prompt suggestions, tokens |

### 2.2 Typography
- **Headings & Body:** System Sans-Serif (`Inter` / `Roboto`) with distinct weights (SemiBold 600 for headings, Regular 400 for prose).
- **Code & Terminal:** Monospace (`JetBrains Mono` / Android system monospace), line height 1.4x for optimal legibility on compact displays.
- **Scale:**
  - `Display`: 28sp / LineHeight 34sp
  - `Headline`: 20sp / LineHeight 26sp
  - `Title`: 16sp / LineHeight 22sp
  - `BodyLarge`: 15sp / LineHeight 22sp
  - `BodyMedium`: 14sp / LineHeight 20sp
  - `CodeMedium`: 13sp / LineHeight 18sp
  - `LabelSmall`: 11sp / LineHeight 14sp

### 2.3 Spacing & Shapes
- **Grid Unit:** 4dp base grid (4dp, 8dp, 12dp, 16dp, 24dp, 32dp).
- **Radius Tokens:**
  - Small: 6dp (Badges, tags, code chips)
  - Medium: 10dp (Buttons, cards, input text fields)
  - Large: 16dp (Bottom sheets, elevated dialogs)

---

## 3. Navigation Hierarchy & Shell

PyMentor AI uses a 5-pillar top-level navigation:

```mermaid
graph TD
    Root[App Navigation Shell]
    Root --> Home[1. Home: Hardware & Progress Dashboard]
    Root --> Learn[2. Learn: 15-Level Python Curriculum]
    Root --> Tasks[3. Tasks: Interactive Challenges & Test Runner]
    Root --> IDE[4. IDE: Mobile Editor, Files & Terminal]
    Root --> AI[5. AI: Offline Tutor & Conversational Assistant]

    IDE --> TerminalSheet[Integrated Terminal Drawer / Tab]
    Home --> ModelsScreen[Model Catalog & Download Manager]
    Home --> SettingsScreen[Local Settings & Privacy Policy]
```

---

## 4. Responsive Adaptation Matrix

| Screen Dimension | Navigation Model | Layout Strategy |
|---|---|---|
| **Phone Portrait** (`<600dp`) | Bottom Navigation Bar | Single-column stack, full-screen IDE with bottom symbol bar; AI & Terminal as bottom sheets or dedicated tabs |
| **Phone Landscape** (`<900dp` h<500dp) | Navigation Rail (Left) | Maximized horizontal editor area; collapsible symbol bar; side-by-side terminal toggle |
| **Tablet / Foldable** (`>=600dp`) | Navigation Rail (Expanded) | Multi-pane layout: [Curriculum + Workspace] or [Editor + Terminal Console] or [Editor + AI Chat] |

---

## 5. Screen Specifications (20 Key Screens)

1. **Splash Screen:** Instant local cold-start; verifies internal database and storage sanity without network stalls.
2. **First Launch Welcome:** Explains offline-first philosophy, privacy guarantee (no account, no telemetry), and guides into hardware detection.
3. **Hardware Scan Animation:** Visual diagnostics showing CPU cores, RAM, Vulkan support, and thermal state scan.
4. **Device Profile:** Card-based summary of SoC, RAM headroom, storage, and detected performance tier (`Entry` to `Enthusiast`).
5. **Model Recommendations:** Ranked list of local models specifically tagged as `Recommended`, `Compatible`, or `Experimental`.
6. **Model Downloads:** Card list of models with download progress bar, resume button, SHA256 integrity indicator, and disk space tracker.
7. **Home Dashboard:** Quick-resume current lesson/task, loaded model status pill, storage stats, and daily streak.
8. **AI Tutor Chat:** Clean message bubbles; AI messages highlighted in subtle purple border with streaming cursor; code snippets formatted with "Insert into IDE" button.
9. **Learning Path:** Visual timeline of the 15 Python levels with completion checkmarks, locked/unlocked indicators, and XP count.
10. **Lesson Detail:** Markdown-rendered lesson text, interactive code examples, and "Try Exercise" action button.
11. **Task List:** Filterable by topic (Loops, Functions, Strings) and difficulty (Easy, Medium, Hard).
12. **Task Workspace:** Split screen: Problem description + instructions on top; Code editor + "Run Tests" action at bottom.
13. **Mobile IDE:** Multi-tab editor with line numbers, indentation guidelines, syntax styling, undo/redo, and run buttons.
14. **Programming Symbol Toolbar:** Fixed sticky bar above keyboard: `( ) [ ] { } : = " ' -> _ Tab # < >`.
15. **File Explorer:** Project tree with create file/folder, rename, delete, and file search.
16. **Terminal / Output Console:** Interactive black console with colored stdout/stderr streams, exit code pill, and abort execution button (`SIGINT`).
17. **Project List:** Grid/list of local projects with timestamps, file counts, and "New Project" FAB.
18. **Project Detail:** Metadata, dependencies, runnable entry points, and workspace export.
19. **Benchmark Screen:** Local performance test measuring Tokens Per Second (TPS), Time To First Token (TTFT), and memory overhead.
20. **Privacy & Offline Settings:** Explicit confirmations showing 0 bytes transmitted, cache clearing, and local data export.
