# Plan: [Task] Review adopting Dependency Guard for the release dependencies of `app` (#1070)

- Issue: https://github.com/skaengus2012/REMINDER_ANDROID/issues/1070
- Requirements: docs/spec/issue1070/requirements.md
- Created: 2026-12-30
- Last Updated: 2026-12-30

## Context/Goals
Try Dependency Guard on the real build and leave a Draft PR to `master` that can be merged if the maintainer adopts it.

## Requirements
FR-1 to FR-6 and NFR-1 to NFR-3 of `requirements.md`.

## Architecture/Design
- **Plugin**: `com.dropbox.dependency-guard` 0.5.0 from the version catalog, applied only in `app/build.gradle.kts`.
- **Block list**: an `allowedFilter` in the same file. It compares whole groups, `group:artifact` names and project paths. The plugin passes project modules to the filter even though the list leaves them out.
- **CI**: `dependencyGuard` runs in the existing debug step, so there is no second Gradle start and no new required check. `--continue` and `fail-fast: false` keep an outdated list from hiding whether the change compiles and passes the tests.
- **Refresh**: `dependency-guard-refresh.yml`, two jobs. `build` runs the PR with a read-only token and no secrets. `push` can write, runs nothing from the PR, and accepts only a plain list.
- **Trigger**: `pull_request`, not `pull_request_target`. The split protects the credentials in both, and this one can be tried before the merge. The job looks at the author of the PR, because **Update branch** makes a person the actor.
- **Token**: the default token, or `DEPENDENCY_GUARD_PUSH_TOKEN` when it is set. With the default token, a person starts CI with **Approve workflows to run**.
- **`ci.yml` token**: read-only. The default token of this repository can write, and a run approved by a person no longer has the limits of a run started by Dependabot.

## Tasks
1. Add the plugin and the block list, and generate the first baseline.
   - **Verify**: `:app:dependencyGuardBaseline`, then `dependencyGuard` twice, in CI. The second run reuses the configuration cache. (Done)
2. Try a library bump, and move debug and test dependencies to `implementation`, on a throwaway branch.
   - **Verify**: `dependencyGuard` fails and names them. (Done)
3. Add the check to `ci.yml` and measure it.
   - **Verify**: `assembleDebug` with and without `dependencyGuard`, 6 runs each. (Done)
4. Add the refresh workflow and try it on a throwaway Draft PR.
   - **Verify**: the workflow commits the new list, and CI on that commit waits for approval. (Done)
5. Document it in `docs/guidelines/dependency-guard.md`.

## Verification
testStrategy: unit

- The cloud environment cannot reach Google's Maven repository, so every Gradle build runs in CI.
- No Kotlin production code changes. The existing unit tests run in `Test CI`.
- After the merge only: a run started by Dependabot itself.

---

## Change History
| Date | Change | Source |
|------|--------|--------|
| 2026-12-30 | Initial draft | requirements.md, trial runs, design review |
