# Plan: [Feature] Add Compose runtime tracing dependency for composition tracing (#856)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/856
- Requirements: docs/spec/issue856/requirements.md
- Created: 2026-12-14
- Last Updated: 2026-12-14

## Context/Goals
Compose composition and recomposition events do not show in system traces of Planeat, so Compose UI performance and
needless recompositions cannot be analyzed in a profiler. Adding `androidx.compose.runtime:runtime-tracing` makes
composable functions appear in a System Trace, following Google's "Composition tracing" guide.

The work branches from `master` as `feature/issue856` and opens its PR to `master` (OQ-1 A,
`docs/guidelines/branch-rules.md` Scenario B). It is not part of the #932 Compose migration, but the same trace setup
can later be used to check performance after that migration.

## Requirements
Decisions accepted at Gate 1 (requirements.md, every open question option A):

| ID | Requirement | Decision |
|----|-------------|----------|
| FR-1 | `gradle/libs.versions.toml` declares a library entry for `androidx.compose.runtime:runtime-tracing`. | Version-less entry managed by the Compose BOM (OQ-7 A). |
| FR-2 | The dependency is added to Planeat. | `:app` only, in `app/build.gradle.kts` (OQ-2 A), as `debugImplementation` (OQ-3 A). |
| FR-3 | Composable functions are confirmed in a captured trace. | CI plus one System Trace by the user in Android Studio on an API 30+ device (OQ-6 A). |
| NFR-1 | The setup follows Google's Composition tracing guide. | Same artifact and BOM usage as the guide's snippet. |

Out of scope (Gate 1): the release ProGuard strip rule (OQ-4), Perfetto SDK libraries and terminal or Macrobenchmark
capture (OQ-5), and a profileable non-debuggable build type (OQ-3 C).

## Architecture/Design
- **Catalog**: add `androidx-compose-runtime-tracing = { group = "androidx.compose.runtime", name = "runtime-tracing" }`
  right after `androidx-compose-runtime` in `gradle/libs.versions.toml`, which keeps the file's alphabetical order
  (`runtime` < `runtime-tracing` < `ui`). No `version.ref`, like the other Compose entries.
- **Where it is added**: `app/build.gradle.kts`, as `debugImplementation(libs.androidx.compose.runtime.tracing)`, first in
  the existing `debugImplementation` group (alphabetical: `androidx...` before `flocon`). The convention plugins and the
  15 library modules stay unchanged.
- **Version**: `:app` applies `nlab.android.application.compose`, whose `configureComposeAndroid` adds
  `platform(androidx-compose-bom)` to `implementation`. `debugRuntimeClasspath` and `debugCompileClasspath` extend
  `implementation`, so the BOM constraint reaches the `debugImplementation` entry. If the BOM does not constrain
  `runtime-tracing`, CI's `assembleDebug` fails to resolve it (requirements.md could not settle this from the BOM POM),
  and Task 3 applies.
- **Release**: unchanged. `releaseRuntimeClasspath` does not see `debugImplementation`, so the R8-minified release
  APK neither ships the library nor changes. The compiler-injected tracing calls that exist in every build today stay
  as they are (OQ-4 A).
- **No code changes**: composition tracing needs only the library on the classpath; nothing in Kotlin sources or
  manifests changes.

## Tasks
1. Add the `androidx-compose-runtime-tracing` catalog entry.
   - **Verify**: `grep -n "runtime-tracing" gradle/libs.versions.toml` shows one entry between
     `androidx-compose-runtime` and `androidx-compose-ui`, with no `version` or `version.ref`.
2. Add `debugImplementation(libs.androidx.compose.runtime.tracing)` to `app/build.gradle.kts`.
   - **Verify**: the line sits at the top of the `debugImplementation` group, and no other `build.gradle.kts` or
     convention plugin references `runtime-tracing` (`grep -rn "runtime.tracing" --include=*.kts .`). CI
     `Build check (debug)` (`assembleDebug`) resolves the debug classpath and passes.
3. Fallback, only if Task 2's CI run fails to resolve `runtime-tracing` without a version: add
   `androidxComposeRuntimeTracing = "1.13.1"` (the runtime version that BOM 2026.12.00 maps to) to `[versions]` in
   alphabetical order and set `version.ref = "androidxComposeRuntimeTracing"` on the entry. Record the change in this
   plan's Change History.
   - **Verify**: CI `Build check (debug)` passes.
4. Run the full CI on the PR.
   - **Verify**: `Build check (debug)` and `Build check (release)` (`jacocoTestReportJvm`, `jacocoTestReportRelease`)
     pass, and codecov reports no coverage change (no source changes).
   - CI does not build the release APK, so it cannot show that `releaseRuntimeClasspath` leaves the library out; that
     rests on Gradle's `debugImplementation` scope. The Task 5 checklist adds an optional local check:
     `./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep runtime-tracing` prints nothing.
5. Post a device checklist comment on #856 for FR-3: install the debug build on an API 30+ device or emulator, record
   a System Trace in Android Studio (Profiler > CPU > System Trace > Record) while opening Home and the All screen, and
   confirm Planeat composables (for example `HomeScreen`, `AllScreen`) appear in the trace.
   - Optional on the same machine: `./gradlew :app:dependencies --configuration releaseRuntimeClasspath | grep runtime-tracing`
     prints nothing.
   - **Verify**: the comment is on #856, and the user's result is posted there before the issue closes.

## Verification
testStrategy: unit

- No Kotlin source, layout or Compose UI code changes, so no new unit tests and no automated UI QA. The existing unit
  tests run in CI's release job.
- Local Gradle builds cannot run in this environment, so dependency resolution and the build are checked by CI
  (Tasks 2 to 4).
- FR-3 is confirmed by the user's System Trace (Task 5); the agent has no device or profiler.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-14 | Initial draft | requirements.md with the Gate 1 decisions |
| 2026-12-14 | Task 4 notes that CI does not check the release classpath; optional local check added to the Task 5 checklist | Code review rounds 1 and 2 |
| 2026-12-20 | Keep `debugImplementation`; a TODO in `app/build.gradle.kts` moves it to `implementation` with a benchmark module and revisits the release strip rule (OQ-4) then | PR #997 review |
