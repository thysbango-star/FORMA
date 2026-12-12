# UI 27 test report

Status: test plan, with the results so far. Date: 10 December 2026.

Nothing in UI 27 runs on a device yet, so most rows below are "Not run". A row is marked passed only when it was actually run.

## 1. Results so far

| Check | Where | Result |
|---|---|---|
| Installer prototype: all six screens reachable, exact copy | Source review | Passed (source review only) |
| Installer prototype: bouncing icons are the selected apps only | Source review | Passed (source review only) |
| Installer prototype: unavailable apps can't be selected | Source review | Passed (source review only) |
| Installer prototype: reduced motion stops the animation | Source review | Passed (source review only) |
| Installer prototype: watched running in a browser | Not run | Not run from this workspace |

### Prototype check

The prototype's source was read through screen by screen:

- **Copy:** the text on screens 1, 2, 3 and 6 matches the brief word for word. Screen 3's text is split into a heading and a line under it, with no words changed. Screens 4 and 5 had no copy in the brief; their wording is new.
- **Bouncing icons:** the icons come only from the apps that are selected and have a package for the chosen platform, with Forma always first. Soft shapes are mixed in between them.
- **Availability:** rows that have no package can't be selected. On Windows, Forma and Nude Browser are available; on Android, Nude Browser, Nebula, Wave, PassGate and Rovian Defender can be added and Forma shows as installed. Sizes come from the real releases. A third option, clearly labelled "Every app, design preview", pretends every app has a package so the animation can be judged with all ten icons.
- **Fit:** text heights and widths were added up for both window sizes; nothing overflows its box.
- **Reduced motion:** the floating, the panel entrance and the sheen stop, and the icons sit still in a row on the floor.

Not yet done: watching it run. The animation has not been played in a browser here, so frame rate and how the bouncing feels still need a look on a real screen.

### Milestone 1 so far (12 December, branch `ui27-m1`)

| Check | Result |
|---|---|
| Shared code compiles for Android (`:androidApp:assembleDebug`) | Passed |
| Full Forma workflow: Android APK, Windows EXE, desktop screenshot tour, glass contrast check, Android emulator smoke test | Passed |
| UI 27 film renders offscreen from the real composables | Passed (56 s, 780 x 1688, 30 fps) |
| Roboto Flex shows on desktop | Failed on the first film (default font shown); fixed by using the raw `opsz` axis. Passed on the third film |
| Installer catalogue workflow (real release sizes and SHA-256) | Passed; the catalogue is unsigned until a signing key is added |
| Nebula `motion-fluid`: build and Edge film | Passed |
| Nebula iOS 27-style voice orb: build | Passed |
| Nebula voice orb film | Failed on the first run (the workflow's test filter matched only the Edge film); fixed the filter. Passed on the second run (15.7 s, 471 frames): drops from the cut-out, waveform, thinking ring, answer card, closes, then a live task with progress |
| Combined update video (Forma film, voice orb film, Edge film, title cards) | Made locally with ffmpeg: 1 min 47 s, 780 x 1690 |
| Inter replaces Roboto Flex (desktop film, 15 styles) | Passed |
| Control Centre follows the finger (open and close) | Builds; not in a film yet; not tried on a phone |
| Full Forma workflow after both, then merged to `main` | Passed; the public release rebuilt at 06:10 UTC |
| Catalogue: keyless GitHub attestation | Passed (attestation found for the published file) |
| On a real phone | Not run |

## 2. Plan: Milestone 1 (foundation)

| # | Check | Pass when | Result |
|---|---|---|---|
| T1 | Typography specimen, Android | All 15 styles render in Roboto Flex; weights 400 to 800 are distinct | Not run |
| T2 | Typography specimen, Windows | Same as T1 | Not run |
| T3 | Tabular figures | A counter running from 0 to 1,000 never changes width | Not run |
| T4 | Text at 200% | No clipped or overlapping text on the specimen and demo screens | Not run |
| T5 | Theme change | No white or black frame in a 240 fps recording of 10 switches | Not run |
| T6 | Motion frame rate | Each named animation at 60 fps or better, under 1% janky frames | Not run |
| T7 | Reduced motion | Movement becomes fades; tilt and parallax off; rolling digits change in place | Not run |
| T8 | Blur off | With battery saver on, every glass surface swaps to its no-blur version and still meets 4.5:1 contrast | Not run |
| T9 | "Use UI 27" off | Forma looks and behaves as before (screenshot comparison of every screen) | Not run |
| T10 | Widget demo | Expand in place, dim and blur the rest, rolling digits, invalid placement returns | Not run |

## 3. Plan: the installer (Milestone 6), from the installer brief

| # | Check | Pass when | Result |
|---|---|---|---|
| I1 | Copy | Every screen's text matches the brief word for word | Not run |
| I2 | Forma required | Forma is preselected and can't be deselected | Not run |
| I3 | Real packages only | Only apps with a catalogue package for the platform can be selected | Not run |
| I4 | Select all available | Selects every available app and nothing unavailable | Not run |
| I5 | Total size | Equals the sum of the catalogue sizes of the selected packages | Not run |
| I6 | Continue without optional apps | Installs Forma only | Not run |
| I7 | Preferences | Install folder, shortcuts and launch-after-install are respected | Not run |
| I8 | Real progress | Progress moves only with bytes received and real install steps | Not run |
| I9 | Checksums | A package with a wrong SHA-256 is refused and the user is told | Not run |
| I10 | Signed catalogue | A catalogue with a wrong signature is refused | Not run |
| I11 | Failure | Losing the network mid-download shows a clear error and a retry, and leaves nothing half-installed | Not run |
| I12 | Android confirmation | Each optional app is shown as installed only after Android confirms it | Not run |
| I13 | Bouncing icons | The animation shows exactly the selected apps' icons | Not run |
| I14 | Reduced motion | The icons sit still; headline changes are fades | Not run |

## 4. Device performance report (template)

To be filled in on real hardware for each milestone.

| Device | Android / Windows version | Refresh rate | Animation | Median frame time | Janky frames | Notes |
|---|---|---|---|---|---|---|
| | | | | | | |
