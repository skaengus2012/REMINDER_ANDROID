# Requirements Analysis: [Task] Review adopting Dependency Guard for the release dependencies of `app` (#1070)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1070
- Parent issue: None
- Labels: buildScript
- Created: 2026-12-30
- Last Updated: 2026-12-30
- Analysis Baseline: 2026-12-30T04:12:11Z

## Background and Problem
A PR shows the line that changed in `gradle/libs.versions.toml`, but not the transitive versions that move with it, and CI never resolves the release dependencies of the app.

## Goals
Find out on the real project whether Dependency Guard is worth adopting, and leave a Draft PR that can be merged if the answer is yes.

## Scope
### In Scope
- The "Try it" list of the issue.
### Out of Scope
- The decision itself, and merging.
- Changing the Kotlin or `kotlinx-serialization` version.
- The build plugins' own dependencies, and modules other than `:app`.
- Vulnerability and license scanning, and checksums.

## Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| FR-1 | The plugin 0.5.0 guards `releaseRuntimeClasspath` of `:app` only, as a list of external libraries, and the first baseline is committed. | Body (What it would do here) |
| FR-2 | The block list covers Flocon, LeakCanary, `runtime-tracing`, `ui-tooling`, MockK, JavaFaker, JUnit, Turbine, `:testkit` and the `-test` modules, with exact names. | Body (What it would do here, Watch out for) |
| FR-3 | CI calls `dependencyGuard` itself. | Body (Watch out for) |
| FR-4 | The first baseline is read: which `kotlin-stdlib` ships, and whether anything on the block list is in it. | Body (Try it) |
| FR-5 | One real library bump and one moved debug library are tested, and neither stays in the PR. | Body (Try it) |
| FR-6 | On Dependabot PRs the baseline is refreshed automatically: a build job without secrets, a push job that never runs PR code, only the baseline file between them, and `[dependabot skip]` in the commit message. | Body (Refreshing the baseline automatically, Try it) |

## Non-Functional Requirements
| ID | Requirement | Source |
|----|-------------|--------|
| NFR-1 | It works with the configuration cache and without workarounds or a fork. | Body (Decide) |
| NFR-2 | The median PR wait grows by less than 30 seconds. | Body (Decide) |
| NFR-3 | Measured times replace the estimates of the issue, and the two are kept apart. | Body (Try it) |

## Acceptance Criteria
See the verdict table in the PR description.

## Impact
- New: `app/dependencies/`, `.github/workflows/dependency-guard-refresh.yml`, `docs/guidelines/dependency-guard.md`.
- Changed: `app/build.gradle.kts`, `build.gradle.kts`, `gradle/libs.versions.toml`, `.github/workflows/ci.yml`, `AGENTS.md`.
- No app code changes, and nothing is added to the app.

## Open Questions
- How the refresh commit is pushed in the long run. The issue leaves this to the maintainer (Decide).

## Conflicts and Notes
- The issue names a `workflow_dispatch` run of `ci.yml` as a way to satisfy the required checks without a secret. GitHub's documentation says the opposite: checks of a `workflow_dispatch` run [do not satisfy a required status check in a ruleset](https://docs.github.com/en/pull-requests/how-tos/merge-and-close-pull-requests/troubleshooting-required-status-checks).

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-30 | Initial draft | Body |
