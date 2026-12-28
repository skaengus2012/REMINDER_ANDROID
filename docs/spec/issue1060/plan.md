# Plan: [Task] Add a Baseline Profile and regenerate it after the Compose migration (#1060)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1060
- Requirements: docs/spec/issue1060/requirements.md
- Created: 2026-12-28
- Last Updated: 2026-12-28

## Context/Goals
Phase 1 of #1060: an environment that generates and measures a Baseline Profile, and a first profile for startup and Home → All. The branch starts from `master` (`branch-rules.md` Scenario B), because GitHub offers a manual workflow only when its file is on the default branch.

## Requirements
FR-1 to FR-9 and NFR-1 to NFR-3 of `requirements.md`.

## Architecture/Design
- **Module**: `:baselineprofile` (`com.android.test`, target `:app`) with a new convention plugin `nlab.android.test`. `minSdk` 28, the lowest that Macrobenchmark supports.
- **Versions**: `androidx.benchmark` 1.5.0 (the first stable release whose plugin works with AGP 9 without `newDsl=false`), `uiautomator` 2.4.1, `profileinstaller` 1.4.1.
- **Device**: a Gradle Managed Device, Pixel 6 API 33 `aosp`, the same as Now in Android. `-PbaselineProfile.useConnectedDevice=true` switches to a connected device, because the main machine has no emulator (#932 D11).
- **Journeys**: found by the visible text in both languages of `core:translation`. `master` has no test tags, and this phase should not change screens. A text that does not appear fails the test.
- **Startup Profile**: only the startup test sets `includeInStartupProfile`. DEX layout optimization is on by default since AGP 8.3.
- **`runtime-tracing`**: stays `debugImplementation`, against its TODO, and the TODO is removed. As `implementation` it set up a trace driver and opened a trace file on every start of the release app (seen in the first generated `startup-prof.txt`), and `StartupTimingMetric` does not need it. Release does not strip the compiler-injected tracing calls (#856 OQ-4 stays as it is).
- **Generation workflow**: `workflow_dispatch` without inputs. GitHub's own branch picker selects the branch, and `github.ref_name` is the base of the Draft PR. The head branch starts with `feature/` because of the branch ruleset.
- **Two jobs**: `generate` builds with a read-only token, and `publish` opens the PR from the uploaded files.
- **Checks**: `.github/scripts/verify-baseline-profile.sh`, with its own test script. Libraries ship profiles too, so finding `baseline.prof` in the APK is not enough. The script also reads the merged rules of the build.
- **PR check**: a separate workflow with a path filter, so other PRs do not run it at all.
- **Committed files**: `.gitignore` gets an exception for `app/src/release/generated/`.

## Tasks
1. Add the versions, the convention plugin and the module.
   - **Verify**: the `Compile the generator` job passes.
2. Write the journeys, the generator and the startup benchmark.
   - **Verify**: the same job, and Task 5 for the generator.
3. Write `verify-baseline-profile.sh`, test first.
   - **Verify**: `.github/scripts/test-verify-baseline-profile.sh`
4. Add the generation workflow and the PR check.
   - **Verify**: Task 5.
5. Run the generation workflow from the PR with a temporary `pull_request` trigger, then remove the trigger.
   - **Verify**: the run generates both profiles, passes the checks and opens a Draft PR into this branch. Record the time it takes. (Done: run 52202254110, 15m 46s of job time, #1062.)
6. Bring the generated profile into this branch.
   - **Verify**: `git log -- app/src/release/generated` and `verify-baseline-profile.sh` pass.
7. Compare the CI times with NFR-1.
   - **Verify**: the durations of the jobs of the same PR run. (Done on bb0f8664: compile 2m 20s, debug 4m 53s, release 4m 18s.)
8. Document generation and measurement, and hand over the Pixel 6 measurement.
   - **Verify**: numbers in #1060 from the user's device.

## Verification
testStrategy: unit

- The cloud environment cannot reach Google's Maven repository, so every Gradle build is verified in CI.
- No Kotlin production code changes. The existing unit tests run in `Test CI`.
- Known limit: the All screen of `master` still shows `FakeData` with random remote images, so the first profile contains rules of that prototype. They have no effect once the class is gone, and the profile is generated again before a release.
- After the merge only: the **Run workflow** button with a picked branch, and the median wait over at least 10 PR runs.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-28 | Initial draft | requirements.md |
| 2026-12-28 | Two workflow jobs, check of the merged rules, wait for the list on All, known limit of `FakeData` | Design review before the first push |
| 2026-12-28 | Measured results of Tasks 5 and 7; generation limit lowered from 60 to 30 minutes | CI runs of #1061 |
| 2026-12-28 | `runtime-tracing` stays debug only; the first profile is generated again without it | Code review of #1061 |
