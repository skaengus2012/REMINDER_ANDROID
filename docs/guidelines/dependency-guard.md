# Dependency Guard

[Dependency Guard](https://github.com/dropbox/dependency-guard) records every external library of the release app, with its resolved version, in `app/dependencies/releaseRuntimeClasspath.txt`. `Build check (debug)` fails when the app and the file differ, so a PR shows each version that moves, including the ones pulled in by other libraries.

Never edit the file by hand.

---

## When the check fails

| Message | What to do |
|---------|------------|
| `Dependencies Changed in :app` | Read the listed changes. If they are intended, update the file and commit it with the change that caused them |
| `Disallowed Dependencies found in :app` | A debug or test library, or a test module, would ship. Move it back to `debugImplementation` or `testImplementation` |

```bash
./gradlew :app:dependencyGuardBaseline
```

After a merge conflict in the file, take either side, run the same command and commit the result.

If the file is missing, the plugin creates it and the check passes. Never delete it.

---

## Block list

The libraries and modules that must never ship are listed in `dependencyGuard { }` in `app/build.gradle.kts`. When you add another library that must never ship, add it there too.

---

## Dependabot PRs

Dependabot cannot update the file, so its PRs that change a library of the release app fail the check at first. The workflow [Dependency Guard refresh](../../.github/workflows/dependency-guard-refresh.yml) then commits the new file to the PR. Read that commit before you merge. The first run still reports a failure to Slack.

If such a PR has a merge conflict, comment `@dependabot rebase`. If it refuses because the PR has commits of others, merge `master` into the branch, take either side of the list, and run the command above. Use `@dependabot recreate` only when no commit has to be kept, because it overwrites them all. GitHub runs no workflow on a PR with a conflict, so the refresh waits until it is solved.

What happens next depends on the token that pushes the commit:

| Secret `DEPENDENCY_GUARD_PUSH_TOKEN` | CI on the refresh commit |
|--------------------------------------|--------------------------|
| Not set | GitHub holds it. Press **Approve workflows to run** on the PR |
| Set | Starts by itself |

Without the secret, each new refresh commit needs the button again, also after a rebase by Dependabot. If the PR is only behind `master`, press **Update branch** instead: it keeps the refresh commit, and CI starts by itself.

To set the secret:

1. Create a [fine-grained personal access token](https://github.com/settings/personal-access-tokens/new) for this repository only, with the repository permission **Contents: Read and write** and nothing else.
2. In the repository, open **Settings > Secrets and variables** and save it as `DEPENDENCY_GUARD_PUSH_TOKEN` under both **Dependabot** and **Actions**. GitHub reads the first when Dependabot updates the PR, and the second when a person does, for example with **Update branch**.

When the token expires, the job `Push the baseline` fails. Replace it in both places, or delete both to go back to the button.
