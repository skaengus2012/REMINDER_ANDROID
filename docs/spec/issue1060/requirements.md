# Requirements Analysis: [Task] Add a Baseline Profile and regenerate it after the Compose migration (#1060)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1060
- Parent issue: None (follow-up of #932)
- Labels: Performance, buildScript
- Created: 2026-12-28
- Last Updated: 2026-12-28
- Analysis Baseline: 2026-12-28T01:11:13Z

## Background and Problem
Planeat has no Baseline Profile, no benchmark module and no way to compare startup time before and after a change. The profile that Compose ships covers only the Compose library. #932 lists a Baseline Profile as a follow-up.

## Goals
Set up generation and measurement now, and commit a first profile for startup and Home → All. Generate again, with the schedule list, after the Compose migration.

## Scope
### In Scope
- Phase 1 of the issue.
### Out of Scope
- Phase 2: schedule list journeys and regeneration, after #968 and #969.
- Building the release APK on every PR, Gradle caching in CI, and CI for stacked PRs.
- The View and Compose performance comparison of #968.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | A `:baselineprofile` test module uses the `androidx.baselineprofile` plugin and is wired through `build-logic` and the version catalog. | Body (Needs) |
| FR-2 | A generator covers cold startup to Home with `includeInStartupProfile = true`, and a separate one covers Home → All. | Body (Needs) |
| FR-3 | A startup Macrobenchmark compares no compilation with the Baseline Profile. | Body (Needs) |
| FR-4 | The `runtime-tracing` TODO in `app/build.gradle.kts` is resolved. | Body (Needs) |
| FR-5 | A manual workflow generates the profile for a branch that a person picks, and opens a Draft PR with only the generated files into that branch. | Body (Generation strategy), user decision (2026-12-28) |
| FR-6 | A stale or broken profile is noticed: a missing element fails the journey, a profile without app rules fails the workflow, and the release APK is checked for `assets/dexopt/baseline.prof`. | Body (Noticing a stale or broken profile) |
| FR-7 | The generator is compiled in a separate PR job that runs only when related files change. | Body (Keep PR checks fast) |
| FR-8 | The first generated profile is committed. | Body (Needs) |
| FR-9 | Generation and measurement are documented under `docs/`. | Body (Needs) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | PR checks do not get noticeably slower: the new job is never the last to finish, and the median wait does not grow by more than 30 seconds from 5m 53s. | Body (Keep PR checks fast), user request (2026-12-28) |
| NFR-2 | Speed is measured only on a physical device. | Body (Generation strategy) |
| NFR-3 | `assembleRelease` never starts an emulator. | Body (Generation strategy) |

## Acceptance Criteria
- [x] The generator produces both profiles on a managed device in CI, with rules for the app code.
- [x] The release APK packages the compiled profile.
- [x] The workflow opens a Draft PR into the branch it runs for (checked with a temporary PR trigger; the branch picker can be checked after the merge).
- [x] The compile job finishes before the slower existing job.
- [ ] The Pixel 6 numbers are recorded in the issue.

## Impact
- New: `baselineprofile/`, `.github/workflows/baseline-profile.yml`, `.github/workflows/baseline-profile-check.yml`, `.github/scripts/`, `docs/guidelines/baseline-profile.md`.
- Changed: `app/build.gradle.kts`, `build-logic`, `gradle/libs.versions.toml`, `settings.gradle.kts`, `.gitignore` (it ignores every `generated/` folder, which is where the plugin writes the profile), `AGENTS.md`.
- No screen or app logic changes.

## Open Questions
None. Design choices were left to the agent and are recorded in a PR comment (user decision, 2026-12-22 and 2026-12-28).

## Conflicts and Notes
- #932 D25 ("no extra build type") covers the per-issue comparison inside #932. The plugin adds `nonMinifiedRelease` and `benchmarkRelease` to `:app`; both exist only for generation and measurement.
- The **Run workflow** button appears only after the workflow is on `master`, so picking a branch in the GitHub UI can be checked only after the merge.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-28 | Initial draft | Body |
| 2026-12-28 | Acceptance criteria checked against the CI runs of #1061 | CI |
