# Schedule list parity checklist

Each item is a behavior of the View schedule list that the Compose list must match (#932 D7, D12).
Record the View list as the baseline first, then run the same items against the Compose list
with the same device settings (`scripts/env-record.sh`).

**Method**
- **M**: Maestro flow (gesture scenarios add `scripts/gesture.sh`); pass or fail by assertion.
- **R**: screen recording of the run, compared side by side by eye.
- **H**: manual check by hand, following the item text.
- **O**: other machine or tool (for example profiling on a separate setup).

**Status**: `flow` (a flow exists), `planned (#951)` (flow or recording to be added in #951), `-` (not started).

Areas A, B and I are detailed here and covered by #948. The rest are outlined so #951 can fill them in.

## A. List update and undo replay
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| A1 | Plans added through the footer form appear at the end of the list, in the order they were added. | M | `flows/a/a1_add_items.yaml` | flow |
| A2 | Dropping an uncompleted plan below a completed one is undone, and the original order comes back. | M | `flows/a/a2_undo_replay/` (the gesture checks the drop happened) | flow |
| A3 | The undo in A2 animates the plan back to its place without a flash or a jump of other rows. | R | recording of A2 | planned (#951) |
| A4 | A plan added while the list is scrolled keeps the scroll position steady. | R | - | planned (#951) |

## B. Completion toggle
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| B1 | Tapping the complete button marks the plan complete, and tapping it again marks it not complete; other plans do not change. | M | `flows/b/b1_completion_toggle.yaml` | flow |
| B2 | With completed plans hidden, a plan completed by a tap leaves the list after the short delay, not at once. | M + R | - | planned (#951) |
| B3 | With completed plans shown, a completed plan moves below the uncompleted ones. | M | `flows/b/b1_completion_toggle.yaml` (waits for the move) | flow |
| B4 | The complete button and the completed overlay animate the same way (timing and look). | R | - | planned (#951) |

## C. Headline and clearable completed section
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| C1 | The headline title and the completed count with its clear action look and behave the same. | M + R | - | planned (#951) |

## D. Group and sticky headers
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| D1 | Group headers and sticky headers appear, stick and hand over the same way while scrolling. | R | - | planned (#951) |

## E. Content item layout
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| E1 | Title, note, details, spacing and the bottom line match for each combination of fields. | R + H | - | planned (#951) |

## F. Link card and thumbnail
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| F1 | The link card, its thumbnail ratio and the browser icon match, with and without a thumbnail. | R + H | - | planned (#951) |

## G. Inline title and note editing
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| G1 | Editing a title or note in place saves on leaving the field, with the same cursor and IME behavior. | M + R | - | planned (#951) |

## H. Timing and tag field
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| H1 | The details line shows timing and tags in the same format, time zone and style. | M + H | - | planned (#951) |

## I. Selection mode and drag-to-select
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| I1 | The menu enters selection mode and the toolbar complete button leaves it; selection buttons take touches only in selection mode. | M | `flows/i/i1_selection_mode.yaml` | flow |
| I2 | In selection mode, tapping a plan's selection button selects it and tapping again deselects it. | M | `flows/i/i2_tap_select.yaml` | flow |
| I3 | Pressing a selection button and moving across rows selects every plan passed over. | M | `flows/i/i3_drag_select/` | flow |
| I4 | Drag-to-select starting on a selected plan deselects the plans passed over. | M | - | planned (#951) |
| I5 | Drag-to-select near the top or bottom edge scrolls the list and keeps selecting. | M + R | - | planned (#951) |
| I6 | Entering and leaving selection mode animates the complete and selection buttons the same way. | R | - | planned (#951) |
| I7 | The bottom app bar shows the selected count and its actions work on the selected plans. | M | - | planned (#951) |

## J. Drag reorder and drag mirror
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| J1 | Long-press drag (and the drag handle in selection mode) reorders plans with the same mirror, lift and drop. | M + R | - | planned (#951) |

## K. Swipe clamp
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| K1 | Swiping a plan opens the details and delete buttons at the same clamp points, and they work. | M + R | - | planned (#951) |

## L. Footer and inline form
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| L1 | The footer form and inline forms add plans the same way, including a blank title and the default title. | M | - | planned (#951) |

## M. Focus and IME scroll
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| M1 | Focusing a field scrolls it above the keyboard, and the edit complete button appears and clears focus. | M + R | - | planned (#951) |

## N. Lifecycle
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| N1 | Rotation, going to the background and process death keep the list, scroll and pending edits the same way. | M + H | - | planned (#951) |

## O. Theme and font scale
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| O1 | Light and dark theme, and the largest and smallest font scale, look the same. | R + H | - | planned (#951) |

## P. Toolbar and bottom app bar
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| P1 | Toolbar title and background alpha follow scrolling the same way, and the scroll position is restored on return. | R | - | planned (#951) |

## Q. Performance
| ID | Behavior | Method | Source | Status |
|----|----------|--------|--------|--------|
| Q1 | Scrolling and dragging frame times are no worse than the View list. | O | - | planned (#951) |
