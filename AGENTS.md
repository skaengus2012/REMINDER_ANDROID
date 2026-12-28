# Reminder Android Project (AI Agent Guide)

## 📋 Guidelines Index

Detailed guidelines are in `docs/guidelines/`. Read the relevant file before performing the task.

| File | When to read |
|------|--------------|
| [`.agents/skills/`](.agents/skills/) | For any project custom automation tasks (e.g. creating git worktrees, etc.) |
| [`.agents/skills/create-pr`](.agents/skills/create-pr/SKILL.md) | When the user asks to create or open a pull request |
| [`.agents/skills/create-mockup`](.agents/skills/create-mockup/SKILL.md) | When the user asks to design a screen or create a UI mockup for an issue |
| [`.agents/skills/issue-to-pr`](.agents/skills/issue-to-pr/SKILL.md) | When the user asks to take a GitHub issue all the way to a Draft PR (requirements, plan, implementation, review, PR) in one flow |
| [`docs/guidelines/branch-rules.md`](docs/guidelines/branch-rules.md) | Before creating or merging any git branch |
| [`docs/guidelines/commit-rules.md`](docs/guidelines/commit-rules.md) | Before creating any git commit |
| [`docs/guidelines/baseline-profile.md`](docs/guidelines/baseline-profile.md) | Before a release, or when changing startup, the Home → All navigation, or `:baselineprofile` |
| [`docs/guidelines/spec-docs.md`](docs/guidelines/spec-docs.md) | Before implementing a GitHub issue (read `docs/spec/issue<number>/requirements.md` and `docs/spec/issue<number>/mockup/` if they exist), or when creating or updating a document under `docs/spec/` |

---


This file serves as a guide for AI coding assistants (agents) to understand the architecture, module layout, and build/test workflows of the **REMINDER_ANDROID** project.

---

## 🏗️ Architecture & Tech Stack

This project is a modular, reactive Android application that focuses on clean architecture, loose coupling, and testability.

*   **State Management / Architecture:** Strictly follows the **MVI (Model-View-Intent)** architecture pattern.
    *   State flows are managed using **StateKit** (`:statekit` modules), which is a custom lightweight MVI/state management framework leveraging Kotlin Coroutines and Flows.
*   **Dependency Injection (DI):** Managed via **Hilt**. Convention plugins (e.g., `nlab.android.hilt`, `nlab.android.library.di`) are defined under `build-logic` to enforce consistent DI setups.
*   **UI:** Built primarily with **Jetpack Compose** (via `nlab.android.library.compose` convention) alongside traditional view architecture components where necessary.
*   **Asynchronous Processing:** Powered by **Kotlin Coroutines** and **Flows**.
*   **Testing Strategy:** Heavily practices **TDD (Test-Driven Development)**, aiming for near 100% test coverage. Jacoco plugins (`nlab.android.library.jacoco`, `nlab.android.application.jacoco`) are integrated for code coverage reporting.

---

## 📦 Module Structure

The project is highly modularized to ensure separation of concerns and faster build times:

```
REMINDER_ANDROID/
├── app/                      # Main application entry point & Hilt setup
├── baselineprofile/          # Baseline Profile generator and startup benchmark (runs against app)
├── feature/                  # Feature-level modules
│   ├── home/                 # Main home screen feature
│   │   ├── api/              # HomeNavKey (public navigation key only)
│   │   └── impl/             # Screen, ViewModel/state, homeEntry (depends on other features' api only)
│   └── all/                  # Aggregate or common feature entry points
│       ├── api/              # AllNavKey and Navigator.navigateToAll()
│       └── impl/             # Screen and allEntry
├── core/                     # Shared foundation and utility modules
│   ├── component/            # Reusable UI modules (e.g., blurlayer, schedulelist, tag, toolbar, usermessage)
│   ├── data/                 # Data layer definitions
│   ├── data-impl/            # Repository and data access implementations
│   ├── local/                # Local database / Room persistence
│   ├── network/              # Remote network API access (Retrofit, etc.)
│   ├── designsystem/         # Design system tokens, themes, and generic UI components (e.g., PlaneatButton)
│   ├── android/              # Platform wrappers and context utilities
│   ├── androidx/             # Thin androidx wrappers, split by androidx artifact
│   │   └── compose/
│   │       ├── ktx/                 # Compose helpers (throttleClick, IdentityList, DelayedContent, ...)
│   │       └── ui-tooling-preview/  # Shared @ComponentPreviews and @DevicePreviews annotations
│   └── ui/                   # UI foundations shared by app and components (e.g., LocalTimeZone)
├── statekit/                 # Custom state management framework (core, dsl, lifecycle, foundation)
└── testkit/                  # Shared test utilities and helper modules
```

*   **Feature Modules:** each feature is split into `api` (navigation keys and navigation extension functions) and `impl` (screens, ViewModels, entry functions). An `impl` module never depends on another feature's `impl`, only on its `api`.
*   **Core Placement Rules:**
    *   `core:androidx:*` = thin wrappers split by androidx artifact. They depend on neither `core:designsystem`, `core:ui` nor any domain module.
    *   `core:designsystem` = theme, tokens, and generic components that do not know the domain. May depend on `core:androidx:*`.
    *   `core:component:*` = reusable UI modules that may or may not know the domain. They depend on `core:ui`, `core:designsystem`, and `core:androidx:*`.
    *   `core:ui` = UI foundations shared by the app and `core:component:*` that are neither androidx wrappers nor design-system tokens/components (e.g., app-wide CompositionLocals such as `LocalTimeZone`). No domain knowledge. May depend on `core:androidx:*` and `core:kotlinx:*` (and `core:designsystem` only if needed).
    *   Dependency direction: `core:component:* -> core:ui`, `core:component:* -> core:designsystem`, `core:component:* -> core:androidx:*`, `core:designsystem -> core:androidx:*`, `core:ui -> core:androidx:*`, `core:ui -> core:kotlinx:*`.
*   **Helper Test Modules:** Core component modules have matching `-test` modules (e.g., `:core:component:tag-test`, `:core:component:schedulelist-test`) containing mock data, test configurations, and utilities to isolate test scopes.

---

## 🛠️ Build & Test Commands

Use the following Gradle commands to compile, check code formatting, and run tests.

### Build and Compile
*   **Assemble Debug APK:**
    ```bash
    ./gradlew :app:assembleDebug
    ```
*   **Clean Build:**
    ```bash
    ./gradlew clean build
    ```

### Running Tests (TDD)
This project requires high code coverage. Always verify your changes with tests before submitting code reviews.

*   **Run All Unit Tests:**
    ```bash
    ./gradlew test
    ```
*   **Run Tests for a Specific Module:**
    ```bash
    ./gradlew :core:component:schedulelist:test
    ```
*   **Run Instrumented/Android Tests:**
    ```bash
    ./gradlew connectedAndroidTest
    ```

### Code Coverage (Jacoco)
*   **Generate Jacoco Test Reports:**
    ```bash
    ./gradlew jacocoTestReport
    ```
