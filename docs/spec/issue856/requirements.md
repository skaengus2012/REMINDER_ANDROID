# Requirements Analysis: [Feature] Add Compose runtime tracing dependency for composition tracing (#856)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/856
- Parent issue: None (not a sub-issue, and not listed in the #932 sub-issue table)
- Labels: Compose
- Created: 2026-12-14
- Last Updated: 2026-12-14
- Analysis Baseline: 2026-10-29T15:12:46Z (issue `updatedAt`; no comments)

## Background and Problem
Compose composition and recomposition events are not recorded in system traces (Perfetto, Android Studio System Trace). This makes it hard to analyze Compose UI performance in detail and to find unnecessary recompositions. The issue points to the Google guide https://developer.android.com/develop/ui/compose/tooling/tracing.

## Goals
Composable functions appear in system traces taken from Planeat, so Compose UI performance and recompositions can be analyzed in a profiler.

## Scope
### In Scope
- A version catalog entry for `androidx.compose.runtime:runtime-tracing`.
- Adding that dependency to Planeat, either through the Compose convention plugins or in the target Compose modules (which modules and build variants: OQ-2, OQ-3).
- Checking that composition tracing is on and shows up in a captured trace (how: OQ-6).

### Out of Scope
Not named in the issue. Each item is listed as an open question rather than decided here:
- The ProGuard rule that strips the compiler-injected tracing calls from release builds (OQ-4).
- `androidx.tracing:tracing-perfetto` / `tracing-perfetto-binary`, terminal capture, Macrobenchmark full tracing, and the recomposition trace script (OQ-5).
- A profileable, non-debuggable build type or a benchmark / baseline profile module (OQ-3).

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | `gradle/libs.versions.toml` declares a library entry for `androidx.compose.runtime:runtime-tracing`. | Body (Needs 1) |
| FR-2 | `runtime-tracing` is added through the Compose-related convention plugins or to the target Compose modules. | Body (Needs 2) |
| FR-3 | It is confirmed that composition tracing is enabled and that composable functions are captured in a trace taken while profiling. | Body (Needs 3) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | The setup follows the Google guide that the issue references (Composition tracing, https://developer.android.com/develop/ui/compose/tooling/tracing). | Body (Reference) |

## Acceptance Criteria
- [ ] `gradle/libs.versions.toml` has a `runtime-tracing` library entry, placed in alphabetical order as the file header requires (`gradle/libs.versions.toml:1-2`).
- [ ] The modules and variants chosen in OQ-2 and OQ-3 resolve `androidx.compose.runtime:runtime-tracing`; no other module, and no release-variant classpath, resolves it (`:app`'s debug test classpaths inherit `debugImplementation` and do).
- [ ] CI passes for both matrix entries: `assembleDebug` (debug) and `jacocoTestReportJvm` + `jacocoTestReportRelease` (release) (`.github/workflows/ci.yml:17-38`).
- [ ] A system trace captured on a device or emulator at API level 30 or higher shows Planeat composable functions (per the referenced guide), done in the way chosen in OQ-6.

## Impact
Confirmed in the code on `epic/issue932` @ `2f6879b0`. The Compose-related lines below are the same on `master` @ `804d432d`: `build-logic/` has no diff between the two, and the `libs.versions.toml` diff touches only the Hilt/WorkManager entries.

### Versions and catalog
- Compose BOM is `androidxComposeBom = "2026.12.00"` (`gradle/libs.versions.toml:16`), declared as `androidx-compose-bom` (`:60`).
- Compose library entries carry no version and rely on the BOM: `androidx-compose-foundation`, `-material3`, `-runtime`, `-ui`, `-ui-tooling`, `-ui-tooling-preview` (`gradle/libs.versions.toml:61-66`). No `runtime-tracing` entry exists.
- The comment on `androidx-compose-ui` (`gradle/libs.versions.toml:64`) points to `configureStdComposeDependencies` in `AndroidComposeDependencies.kt`. That file does not exist; `ui` is added in `AndroidCompose.kt:40`.
- Kotlin (and so the Compose compiler plugin) is `2.3.21` (`gradle/libs.versions.toml:44`, `:130`). AGP is `9.5.3` (`:12`).

### How Compose is wired
- `configureComposeAndroid` (`build-logic/convention/src/main/kotlin/com/nlab/reminder/AndroidCompose.kt:29-56`) turns on `buildFeatures.compose`, adds `platform(bom)` to `implementation` and `androidTestImplementation` (`:35-37`), adds `runtime`, `ui`, `ui-tooling-preview` as `implementation` and `ui-tooling` as `debugImplementation` (`:39-42`), and sets compiler reports and the stability file (`:45-55`).
- It is called by two plugins only:
  - `nlab.android.application.compose` (`build-logic/convention/src/main/kotlin/nlab.android.application.compose.gradle.kts:20-25`), applied by `app` only.
  - `nlab.android.library.compose` (`nlab.android.library.compose.gradle.kts:21-26`).
- `nlab.android.library.component` applies `nlab.android.library.compose` and adds `foundation` and `material3` (`nlab.android.library.component.gradle.kts:19-27`). `nlab.android.library.feature.impl` applies `nlab.android.library.component` (`nlab.android.library.feature.impl.gradle.kts:21`). `nlab.android.library.feature.api` does not apply Compose (`nlab.android.library.feature.api.gradle.kts:20-27`).

### Modules that get Compose (16)
- Application (1): `:app` (`app/build.gradle.kts:17-18`). It is the only `com.android.application` module.
- Libraries via `nlab.android.library.compose` (6): `:core:androidx:compose`, `:core:androidx:navigation-compose`, `:core:component:usermessage`, `:core:designsystem`, `:core:uitext`, `:statekit:androidx-lifecycle`.
- Libraries via `nlab.android.library.component` (7): `:core:component:bottomappbar`, `:displayformat`, `:schedule`, `:schedulelist`, `:tag`, `:toolbar`, `:usermessage-eventbus`.
- Libraries via `nlab.android.library.feature.impl` (2): `:feature:all:impl`, `:feature:home:impl`.

Adding the dependency inside `configureComposeAndroid` would reach all 16; adding it in `nlab.android.application.compose` or `app/build.gradle.kts` would reach `:app` only.

### Build types and R8
- `app` has two build types (`app/build.gradle.kts:34-56`):
  - `debug`: `isDebuggable = true`, `isMinifyEnabled = false`, suffix `.debug` (`:35-39`).
  - `release`: `isDebuggable = false`, `isMinifyEnabled = true`, `isShrinkResources = true`, signed with the debug key (`:41-46`), with `proguard-android-optimize.txt` and `proguard-rules.pro` (`:48-55`).
- `app/proguard-rules.pro` holds only comments; no file in the repository contains `ComposerKt` or `-assumenosideeffects`.
- Neither `app/src/main/AndroidManifest.xml` nor `app/src/debug/AndroidManifest.xml` declares `<profileable>`.
- `app` already uses `debugImplementation` for debug-only tools (Flocon, LeakCanary; `app/build.gradle.kts:93-96`).

### Existing tracing setup
None. A search of the repository (excluding `docs/`) finds no `androidx.tracing`, `tracing-perfetto`, `runtime-tracing`, `benchmark`, `baselineprofile`, `macrobenchmark`, `profileable` or `Trace.` usage, and no benchmark or baseline-profile module in `settings.gradle.kts`. The only `androidTest` file in `app` is `app/src/androidTest/kotlin/com/nlab/reminder/macro/InsertDummyDataToDatabaseMacro.kt`, an `AndroidJUnit4` test that inserts fake data into the Room database; it is not a Macrobenchmark.

### Google guidance (read 2026-12-14)
From "Composition tracing" (https://developer.android.com/develop/ui/compose/tooling/tracing, "Last updated 2026-12-04 UTC"):
- Composition tracing needs Android Studio Flamingo, Compose UI 1.3.0 and Compose Compiler 1.3.0 or later, a device at API 30 or later, and "a new dependency on Compose Runtime Tracing": `implementation("androidx.compose.runtime:runtime-tracing:1.13.1")`. The page does not say the dependency became unnecessary in newer versions.
- "If you are using the Compose BOM, you don't have to specify the version", shown with `compose-bom:2026.12.00` and `implementation("androidx.compose.runtime:runtime-tracing")`.
- The composition-tracing snippet uses `implementation`; the page does not say whether it should be debug-only. It does not name a module for composition tracing. For recomposition tracing it says "Add a dependency on Compose Runtime Tracing 1.13.0 or higher to your app module" (BOM 2026.11.00+), device API 29+, captured with `record_recomposition_trace.py`.
- Capture in Android Studio: Profiler, CPU timeline, System Trace, Record. For terminal capture the guide adds `androidx.tracing:tracing-perfetto:1.0.0` and `tracing-perfetto-binary:1.0.0` "to your app", warns not to ship `tracing-perfetto-binary` in production, and enables tracing with the `androidx.tracing.perfetto.action.ENABLE_TRACING` broadcast. For Macrobenchmark it adds the same two libraries to the Macrobenchmark module and the `androidx.benchmark.fullTracing.enable=true` instrumentation argument.
- Caveats: the Compose compiler injects unobfuscated tracing strings into all apps from 1.3.0, which grows the APK; a given `-assumenosideeffects public class androidx.compose.runtime.ComposerKt { ... }` rule removes them from production builds, while keeping them means the profiled APK is the one users run. Accurate timing needs a profileable, non-debuggable app.

From "BOM to library version mapping" (https://developer.android.com/develop/ui/compose/bom/bom-mapping): BOM 2026.12.00 maps `androidx.compose.runtime:runtime` to 1.13.1. The page lists `runtime`, `runtime-livedata`, `runtime-rxjava2`, `runtime-rxjava3`, `runtime-saveable`, but not `runtime-tracing`.

From the Compose Runtime release notes (https://developer.android.com/jetpack/androidx/releases/compose-runtime): 1.13.1 (December 02, 2026) is the latest stable; `RecompositionTracer` was added in 1.13.0-alpha01.

Not confirmed: whether the BOM 2026.12.00 POM itself constrains `runtime-tracing`. The two Google pages disagree on this, and the POM on Google Maven could not be read from this environment. A version-less entry would fail dependency resolution in CI if the BOM does not cover it.

## Open Questions
- **OQ-1 Base branch.** #856 has no parent and is not in the #932 dependency tree; the relevant files are the same on both branches.
  - A. `feature/issue856` from `master`, PR to `master` (Scenario B in `docs/guidelines/branch-rules.md`).
  - B. `feature/issue856` from `epic/issue932`, PR to `epic/issue932`.
  - **Recommended: A.** It is a standalone task, and branch rules Scenario B covers exactly this case.
  - **Decision: A** (approved by the user at Gate 1, 2026-12-14).
- **OQ-2 Which modules get the dependency.**
  - A. `:app` only, added in `app/build.gradle.kts`.
  - B. `:app` only, added in the `nlab.android.application.compose` convention plugin.
  - C. All 16 Compose modules, added in `configureComposeAndroid`.
  - **Recommended: A.** The library ends up in the single APK either way, Google names the app module for recomposition tracing, and it keeps library modules unchanged.
  - **Decision: A** (approved by the user at Gate 1, 2026-12-14).
- **OQ-3 Which build variants get the dependency.**
  - A. `debugImplementation`: debug build only; the R8-minified release build is unchanged.
  - B. `implementation`: all builds, as in Google's snippet; release ships the library.
  - C. Add a profileable, non-debuggable build type (or benchmark module) and add the dependency there.
  - **Recommended: A.** It shows composables and recompositions with no release impact; the caveat is that debug timings are not accurate, and C can follow as its own issue.
  - **Decision: A** (approved by the user at Gate 1, 2026-12-14).
- **OQ-4 ProGuard rule that strips compiler-injected tracing calls in release.**
  - A. Leave it out of this issue.
  - B. Add Google's `-assumenosideeffects ... ComposerKt` rule to `app/proguard-rules.pro`.
  - **Recommended: A.** The issue does not ask for it, and it changes the release APK, which is a separate decision.
  - **Decision: A** (approved by the user at Gate 1, 2026-12-14).
- **OQ-5 Perfetto SDK libraries and terminal / Macrobenchmark capture.**
  - A. Not in this issue; capture with Android Studio System Trace only.
  - B. Also add `androidx.tracing:tracing-perfetto` (and `-binary`, debug only) for terminal capture.
  - **Recommended: A.** The issue names only `runtime-tracing`, and the guide says Android Studio performs the terminal steps automatically.
  - **Decision: A** (approved by the user at Gate 1, 2026-12-14).
- **OQ-6 How FR-3 is verified.** No device, emulator or profiler is available to the agent.
  - A. CI build (debug and release) plus a dependency-resolution check, then the user captures a System Trace in Android Studio on a device or emulator at API 30+ and confirms composables show.
  - B. CI build only; FR-3 is left unverified.
  - **Recommended: A.** FR-3 needs a real trace, and only the user can capture one.
  - **Decision: A** (approved by the user at Gate 1, 2026-12-14).
- **OQ-7 How the version is set.**
  - A. Version-less catalog entry managed by the Compose BOM, like the other Compose entries.
  - B. Explicit version (for example `1.13.1`) through a `version.ref`.
  - **Recommended: A.** It matches the catalog style and Google's BOM snippet; CI resolution shows at once if the BOM does not cover it, and B is the fallback.
  - **Decision: A** (approved by the user at Gate 1, 2026-12-14).

## Conflicts and Notes
- No conflicts inside the issue, since it has no comments.
- The Composition tracing guide says the Compose BOM covers `runtime-tracing`; the BOM mapping page does not list it. This could not be settled from here (OQ-7).
- The issue text asks to add the dependency to "Compose-related convention plugins or target Compose modules". Both readings are left open in OQ-2.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-14 | Initial draft | Body, code, Google docs |
| 2026-12-14 | Recorded the Gate 1 decisions: every open question takes its recommended option A | User approval at Gate 1 |
| 2026-12-14 | Clarified the variant acceptance criterion: debug test classpaths also inherit the dependency | Code review round 1 |
