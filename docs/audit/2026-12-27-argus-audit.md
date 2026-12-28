# Audit 2026-12-27: design, functions and Argus (version 5.0)

Branch `feature/argus-style`. Scope: the design and functions of Monitor compared with
[Argus](https://github.com/Ray-lea/Argus) (task manager for Windows, AGPL-3.0), temperature readings, and what
works with root, with Shizuku and with neither. Tested on one rooted phone with Android 16 (1080×2400).

## Findings

| ID | Sev. | Area | Problem | Status |
|---|---|---|---|---|
| T1 | High | Temperature | With no readable processor sensor, the battery's or another part's temperature was shown as the processor's | Fixed: "not available" instead |
| T2 | High | Temperature | On phones that use Android's thermal service, battery voltage and current were listed as temperatures | Fixed |
| T3 | Medium | Temperature | Performance, floating monitor, widget, alerts and game mode each read sensors their own way and disagreed | Fixed: one reader, `Thermal.kt` |
| T4 | Medium | Temperature | Sensors that are off, stuck or out of range were shown | Fixed: discarded |
| A1 | High | Access | Without root or Shizuku the app could not be opened | Fixed: basic mode |
| F1 | Medium | Efficiency mode | "Remove all" did not restore the priority (`renice -n` adds to the current value) | Fixed |
| F2 | Low | Readings | The time each reading takes was added to the interval | Fixed |
| D1 | Medium | Charts | Sliding charts jumped back and braked after each slow reading (one in five on Performance) | Fixed: one shared clock, `ChartClock`; checked frame by frame on a screen recording |
| D2 | Low | Tabs | The current tab could stay cut at the edge of the screen | Fixed |
| D3 | Low | Users | The owner showed as "null" on systems that do not give it a name | Fixed |

## Functions taken from Argus

Added: views by app, tree, list and map; details panel; network speed per app; rules per app (priority and
cores); open files; 24-hour history; kernel time in the processor chart; the whole interface as a third style.

Not possible on Android: GPU use per process (the system does not publish it).

## What each access allows

| | Root | Shizuku | Basic |
|---|---|---|---|
| All processes and their use | Yes | Yes | Only Monitor's own |
| Close apps | Yes | Yes | No |
| Memory, network and battery of the phone | Yes | Yes | Yes |
| Rules per app, open files, processor and GPU settings | Yes | No | No |
