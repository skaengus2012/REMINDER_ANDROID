# Baseline Profile

A [Baseline Profile](https://developer.android.com/topic/performance/baselineprofiles/overview) lists the code that Android compiles ahead of time when the app is installed. The profiles of Planeat are generated files, committed under `app/src/release/generated/baselineProfiles/`:

| File | Content |
|------|---------|
| `baseline-prof.txt` | Code used by the journeys: cold startup to Home, and Home → All |
| `startup-prof.txt` | Code used by cold startup only. R8 places it in the first DEX file |

Never edit these files by hand. The journeys are in `baselineprofile/src/main/kotlin/`.

---

## Generate before a release

Generate once, right before a release. No other build or PR check generates the profile.

1. Open the **Actions** tab and select **Generate Baseline Profile**.
2. Press **Run workflow** and pick the branch to release.
3. When the run finishes (the first one took about 16 minutes), it has opened a Draft PR into that branch. Measure it as described below, then merge it.

If the generated files are identical to the committed ones, the run opens no PR and says so in its summary. Small differences between two runs of the same code are normal. If you run it again, close the older Draft PR.

The picked branch must contain `.github/workflows/baseline-profile.yml` and the `:baselineprofile` module. If it does not, merge `master` into it first.

### When the run fails

After a fix, start a new run with **Run workflow**. **Re-run jobs** uses the commit of the failed run, so it fails again.

| Message | What to do |
|---------|------------|
| `… did not appear in … ms` | A screen changed. Update the journey or the texts in `PlaneatJourneys.kt` |
| `is missing or empty` or `has no rule for the app code` | The journey did not reach the app, or the build left the profile out. Check the `baseline-profile-reports` artifact |
| `:app:assembleRelease` fails | The release build itself is broken (for example R8). The profiles are still in the `baseline-profile` artifact |
| `The PR could not be created` | Allow GitHub Actions to create pull requests (Settings > Actions > General), or open the PR from the link in the message |

CI on the Draft PR may wait for approval, because GitHub Actions opened it.

### Without CI

Connect a device that is rooted or runs API 33+:

```bash
./gradlew :app:generateReleaseBaselineProfile -PbaselineProfile.useConnectedDevice=true
.github/scripts/verify-baseline-profile.sh app/src/release/generated/baselineProfiles
```

---

## Measure on a phone

Emulator numbers do not represent a phone, so this is always done on a physical device:

```bash
./gradlew :baselineprofile:connectedBenchmarkReleaseAndroidTest \
  -Pandroid.testInstrumentationRunnerArguments.androidx.benchmark.enabledRules=Macrobenchmark
```

Both tests report `timeToInitialDisplayMs`, the time until the first frame. Home shows its contents a little later, which this number does not include.

- **Effect of compiling ahead of time:** compare the medians of `startupWithoutCompilation` and `startupWithBaselineProfile` in one run. The second one also uses the profiles that libraries such as Compose ship. Both use the Startup Profile, because R8 applies it when the APK is built.
- **Effect of a new profile, Startup Profile included:** compare the same test before and after the Draft PR. If `startupWithBaselineProfile` does not get faster, find out why before merging.

> The generator and the benchmark install the release application ID (`com.nlab.reminder`) and can clear its data. Do not run them on a device whose `com.nlab.reminder` holds data that you want to keep. The debug app (`com.nlab.reminder.debug`) is not affected.

---

## Change a journey

- A journey must fail when a screen it needs does not appear. Use `waitFor`, never skip a missing element.
- `PlaneatJourneys.kt` keeps a copy of the texts it looks for, because the module cannot read the resources of the app. Update both together.
- Put only startup code in the test with `includeInStartupProfile = true`.
