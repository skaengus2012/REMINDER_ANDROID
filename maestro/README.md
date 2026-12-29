# Maestro baseline for the schedule list

Flows and scripts that record how the View schedule list behaves on one physical device,
so the Compose list (#932, #953 onward) can be compared against it.

This is migration tooling for #932, not long-term test code. #969, which removes the View list,
decides whether to delete `maestro/` or keep the flows as regression tests renamed by behavior.

<<<<<<< HEAD
- `flows/`: Maestro flows. `common/` holds subflows; `a/`, `b/`, `d/`, `i/`, `j/` hold the area flows.
  A directory such as `a/a2_undo_replay/` is a gesture scenario: `setup.yaml`, `gesture.sh`, `assert.yaml`.
||||||| 72caec70
- `flows/`: Maestro flows. `common/` holds subflows; `a/`, `b/`, `i/`, `j/` hold the area flows.
  A directory such as `a/a2_undo_replay/` is a gesture scenario: `setup.yaml`, `gesture.sh`, `assert.yaml`.
=======
- `flows/`: Maestro flows. `common/` holds subflows; `a/`, `b/`, `h/`, `i/`, `j/`, `m/` hold the area flows.
  A directory such as `a/a2_undo_replay/` is a scenario: `setup.yaml`, then a `seed` file (the
  fixture `scripts/seed.sh` adds) and/or `gesture.sh`, then `assert.yaml`.
>>>>>>> origin/feature/issue951-tag-focus
- `scripts/`: gesture, element-position and environment scripts, plus their tests in `scripts/test/`.
- [`id-contract.md`](id-contract.md): the ids the flows use and the list-implementation launch argument.
- [`parity-checklist.md`](parity-checklist.md): areas A–Q with item IDs and how each is checked.

## What you need
- One physical Android device with Android 12 or later (`input motionevent` takes `CANCEL`
  from Android 12, and the gesture scripts use it). No emulator.
- USB debugging on, and the device as the only one listed by `adb devices`
  (or set `ANDROID_SERIAL=<serial>`: the scripts pass it to adb and to Maestro as `--udid`).
- The device keyboard on an English layout. `inputText` goes through it, so a Korean layout
  types `A1-1` as `ㅁ1-1`.
- Android platform tools (`adb`), Java 17 or later, `python3` and `bash`.
- Maestro CLI:
  ```bash
  curl -fsSL "https://get.maestro.mobile.dev" | bash
  maestro --version
  ```
  `flows/common/wait_row_button_state.yaml` uses `runFlow` with inline `commands:` and `when`, which needs
  Maestro 1.25 or later.
- The debug build installed. The flows target `com.nlab.reminder.debug`.
  ```bash
  ./gradlew installDebug
  ```
  The H and M scenarios also need its debug-only seed receiver (`MaestroSeedReceiver`), so
  install a build from this branch or later.

## Before a baseline run
Every flow starts with `launchApp: clearState: true`, so running one erases all data of the
debug app (`com.nlab.reminder.debug`) on the device.

1. Keep the device settings the same for the View baseline and every later comparison:
   language, theme, font size, display size and the three animation scales.
2. Record them with the run (`run-baseline.sh` does this for you):
   ```bash
   bash maestro/scripts/env-record.sh
   ```
3. Unlock the screen and keep it awake (Developer options > Stay awake while charging helps).
4. Start a screen recording when an item's method includes **R**
   (`adb shell screenrecord /sdcard/<name>.mp4`, stop with Ctrl+C, then `adb pull`).

## Running
All commands run from the repository root.

Everything, with the environment record and a pass/fail summary:
```bash
bash maestro/scripts/run-baseline.sh            # results in maestro/results/<timestamp>/
```
On the View list, H2 fails in its assertion flow because of the known defect #1018; the
summary counts that as an expected failure, not a failure, and says so if it ever passes.

One flow (add `--udid <serial>` after `maestro` when more than one device is connected):
```bash
maestro test maestro/flows/a/a1_add_items.yaml
maestro --udid "$ANDROID_SERIAL" test maestro/flows/a/a1_add_items.yaml
```

One scenario (setup flow, then the seed and the gesture, then the assertion flow):
```bash
bash maestro/scripts/run-scenario.sh maestro/flows/a/a2_undo_replay
```
The scenario halves have no tags and are not meant to run on their own.

Running `maestro test` on a whole folder also runs the subflows and the scenario halves on their
own, so use `run-baseline.sh` or name the files.

The debug app's list toggle (#953) runs the same flows against the Compose list with:
```bash
maestro test -e SCHEDULE_LIST_IMPL=compose maestro/flows/a/a1_add_items.yaml
```
`run-baseline.sh` and `run-scenario.sh` pass extra `maestro test` options through:
```bash
bash maestro/scripts/run-baseline.sh maestro/results/compose-1 -e SCHEDULE_LIST_IMPL=compose
```

## Gesture scripts
Maestro flows cannot hold, move slowly, pause or cancel a touch, so gesture scenarios send raw
touch events with `adb shell input motionevent`.

```bash
# Where an element is: center "x y", or "left top right bottom" with --edges.
bash maestro/scripts/bounds.sh --id button_complete --near-text A2-2
bash maestro/scripts/bounds.sh --id layout_content --near-text A2-1 --edges
# Only if it has input focus (exit 1 when that row's field is not focused).
bash maestro/scripts/bounds.sh --id edittext_title --near-text A2-1 --focused

# Long-press, move in 20 steps, pause, release. hold and cancel work the same way.
bash maestro/scripts/gesture.sh drag 120 900 120 1300 --hold-ms 800 --steps 20 --step-ms 30
bash maestro/scripts/gesture.sh cancel 120 900 120 1300 --hold-ms 800

# The same in parts, to look at the screen while the finger is still down.
bash maestro/scripts/gesture.sh down 120 900 --hold-ms 800
bash maestro/scripts/gesture.sh move 120 900 120 1300 --steps 20
bash maestro/scripts/bounds.sh --text A2-2 --all
bash maestro/scripts/gesture.sh up 120 1300

# Print the events without sending them.
DRY_RUN=1 bash maestro/scripts/gesture.sh drag 120 900 120 1300 --hold-ms 800

# Whether the soft keyboard is up ("shown" or "hidden"); --expect exits 1 on a mismatch.
bash maestro/scripts/ime.sh --expect shown

# How many popup windows the app shows; text selection opens them (handles and toolbar).
# Counted by window type, so Compose popups count too whatever the device language.
bash maestro/scripts/popups.sh --expect none

# A field's current text (for example a details line with its timing prefix).
bash maestro/scripts/bounds.sh --id edittext_detail --near-text H-TIME --print-text

# Tap a field past the end of its text, or on its first characters (--inset moves it in).
bash maestro/scripts/tap-field.sh --end --id edittext_detail --near-text H-TAG
bash maestro/scripts/tap-field.sh --start --inset 45 --id edittext_detail --near-text H-TAG
```

## Seed data
No screen of the app adds tags or a timing yet, so the H scenarios add their plans through a
debug-only receiver in the app (`app/src/debug/.../maestro/MaestroSeedReceiver.kt`), after
`setup.yaml` has cleared the data and opened the list:
```bash
bash maestro/scripts/seed.sh tags   # H-TAG (#alpha #beta), H-TIME (#gamma, overdue 2026-01-01 timing)
bash maestro/scripts/seed.sh many   # M-01 to M-20
```
Only adb's shell can send to the receiver (it requires the DUMP permission). The list shows the
new plans without a restart. H6 switches the device time zone for a few seconds and sets it
back; a run killed with SIGKILL leaves the other zone set.

Coordinates always come from `bounds.sh` at run time, never from fixed numbers, so the
scenarios work on any screen size. Each event is its own `adb shell` call, which takes a few
hundred milliseconds on most devices, so a 20-step move lasts several seconds; the pauses
given are extra on top of that. Long presses hold longer than the device's touch-and-hold
delay (`long_press_timeout`, recorded by `env-record.sh`).

Script tests (no device needed):
```bash
bash maestro/scripts/test/bounds_test.sh
bash maestro/scripts/test/gesture_test.sh
bash maestro/scripts/test/ime_test.sh
bash maestro/scripts/test/popups_test.sh
bash maestro/scripts/test/seed_test.sh
bash maestro/scripts/test/tap_field_test.sh
```

## Checks for the first device run
These were written without a device, so the first run (#948, task 8) confirms them:
- Maestro matches View ids written as `"(.*:id/)?<name>"` and Compose tags written as the bare tag.
- `childOf` with `containsDescendants` picks the right list row by its title.
- Tapping the footer form's title field focuses it, and the toolbar's edit complete button
  saves the plan.
- The long press in A2 starts a drag, and the screen can be read while the finger is down.
  A2's gesture fails (exit 1) if the list did not reorder, and exits 3 if it could not read the
  screen mid-drag; `run-baseline.sh` counts both as a failure.
- Maestro fills in `scheduleListImpl` in `launch.yaml`: the command list in the debug output
  should show `scheduleListImpl: view`.
- Pressing a selection button and moving starts drag-to-select in I3.

Checks for the first run of the H and M scenarios (#951), confirmed on the View list in the
#1049 device run (Pixel 6, Android 17):
- `seed.sh tags` prints `seeded tags 2`, and H-TAG and H-TIME appear in the list without a restart.
- `tap-field.sh --end` puts the cursor at the end of a details line without selecting a tag, and
  `--start` lands on H-TIME's timing prefix.
- Maestro's `inputText` confirms `#delta` with the space (H2; the View shows `##delta`, #1018),
  and `pressKey: Backspace` is one backspace (H3).
- `input keycombination 113 29` (Ctrl+A) selects the text in the details field (H5).
- The time zone change refreshes the prefix (H6); which of `cmd alarm` and
  `cmd time_zone_detector` did it was not recorded.
- The swipes in M2 move M-02 off the top of the screen with the keyboard up.
- M3 (reworked after that run, not yet run on a device): one short swipe scrolls the seeded list
  so that M-05 and M-06 stay above the keyboard.
- With text selected, `popups.sh` counts 3 windows on both lists: the toolbar
  (`PopupWindow:`) and two handles, which the Compose list titles `팝업 창`.

If a selector or timing needs changing, update the flow, `id-contract.md` if an id changed, and
the environment record below.

## Troubleshooting
- `ERROR: could not get idle state` from `uiautomator dump`: an animation was still running.
  Wait a moment and run the scenario again.
- `more than one device/emulator`: set `ANDROID_SERIAL` (and pass `--udid` when you run
  `maestro test` yourself).
- A title typed as `ㅁ1-1` instead of `A1-1`: switch the keyboard to an English layout.
- A flow cannot find a tag inside a popup or dialog: that window needs its own
  `testTagsAsResourceId`. The design system popups apply it; any other popup needs
  `Modifier.testTagsAsResourceId()` inside its window (see `id-contract.md`).

## Baseline environment
Recorded by `env-record.sh` on the first passing View run (6/6, #948), at `f936396a`. Keep these settings for later comparisons.

```
recorded_at: 2026-12-19T00:20:17Z
device_model: Pixel 6
android_version: 17
sdk: 37
screen_size: Physical size: 1080x2400
screen_density: Physical density: 420
locale: ko-KR
font_scale: 1
window_animation_scale: 1.0
transition_animation_scale: 1.0
animator_duration_scale: 1.0
long_press_timeout_ms: 400
night_mode: no
app_id: com.nlab.reminder.debug
app_version: 1.0.0
```

Not recorded by the script:
- Maestro 2.12.0
- Gboard 18.8.4.1022711984 on the English (US) layout
- adb over Wi-Fi
