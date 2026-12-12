# UI 27 implementation log

Newest first. Each entry says what changed, where, and what was checked.

---

## 12 December 2026 (later): Milestone 1 started, and a fluid motion pass

**Forma, branch `ui27-m1`** (not merged; `main` and the public release are untouched)

Made:
- `design/RovianTypography.kt`: Roboto Flex (variable, bundled under `composeResources/font`, OFL licence in `third_party/roboto-flex`), the 15-style scale, weights 400 to 800, width 100, slant 0, grade 0, five optical-size bands, and `tabular()`.
- `design/RovianMotion.kt`: UI 27 durations, curves and springs; `project()` (momentum), `rubberBand()`, `organic()` (non-repeating waves), `rememberLivingTime()` and `pressScale()`.
- `design/RovianShapes.kt`: the UI 27 radius scale and a continuous-corner shape.
- `design/components/`: `RollingNumber`, `GenerationBox`, `IntelligenceOrb`, `ExpandingWidgetGrid`, `FluidPullPanel`, `ThemeMorph`, sample content, and `Ui27Film` (the film timeline).
- `ui/Ui27Lab.kt`: the UI 27 lab (Type, Motion, Fluid, Widgets, Intelligence, Theme), reached from Settings › Motion and effects › UI 27 lab, and from Settings search.
- `desktopApp/.../Film.kt`: renders the film offscreen frame by frame from the app's own composables.
- `.github/workflows/film.yml`: renders the film on every push to a `ui27-*` branch and publishes it to the `ui27-film` branch; also checks the Android build.
- `catalog/apps.json`, `tools/catalog/build_catalog.py`, `.github/workflows/catalog.yml`: the installer catalogue, built from real releases with SHA-256, published to the `catalog` branch, signed once a key exists.

Changed:
- Screen transitions in `ui/Root.kt` are springs now (interruptible, keep their speed), with UI 27 Enter and Exit fades.
- `shared/build.gradle.kts`: Compose resources added (for the bundled font).
- Settings › Motion and effects gains a "UI 27 lab" row; the CI tour takes a lab screenshot.

Checked: the full Forma workflow (Android, Windows, desktop tour with the glass contrast check, Android emulator smoke test) passed on the branch; the film rendered. The first film showed the desktop falling back to the default font; fixed by setting optical size through the raw `opsz` axis.

**Nebula, branch `motion-fluid`** (not merged)

Made `edge/NebulaVoice27.kt`: voice in the iOS 27 Siri style (a Liquid Glass orb from the cut-out, live waveform, thinking ring with real task progress, a frosted answer card sized to its text, tap outside or flick up to close); `EdgeController` uses it for voice and keeps the edge for circle to find; `EdgeFilmVoice27` films it. Changed in `edge/NebulaEdge.kt` and `edge/EdgeDraw.kt`: liquid springs for shapes growing out of the edge, a breathing screen shrink, a popping orb, edge light whose speed follows the voice and drifts, organic orb breathing and colour drift, a liquid jiggle while talking. Checked: Nebula's build and the Edge film both passed; the new Edge film is on Nebula's `edge-film` branch.

See `UI27_MOTION_REVIEW.md` for the references and reasoning.

---

## 12 December 2026: repository access and real release data

- Nude, Wave, Mood, R3cket and Bridge were attached to this work with API access, so their GitHub releases can now be read directly.
- Correction: Nude v0.1.0 is a real release with a Windows installer (103.3 MB) and Android builds of Nude (2.5 MB), PassGate (3.3 MB) and Rovian Defender (2.7 MB). Wave v1.0.5 is 2.7 MB. The audit had listed these as CI builds only.
- The installer prototype now offers Nude Browser on Windows, and Nude Browser, PassGate and Rovian Defender on Android, with real sizes. `UI27_RESEARCH.md`, `UI27_KNOWN_LIMITATIONS.md` and `UI27_TEST_REPORT.md` updated to match.
- Lovable connector connected (the Supabase connector could not be connected, and is not needed for Lovable Cloud projects). Meditate found as the project "Rovian Identity Garden"; its live issuer, clients, tables and storage were read without changing anything. Vale and Rovian Account are not in the connected workspace.

---

## 10 December 2026: Phase 0 and Phase 1, plan and installer prototype

**Branch:** `ui27-plan` (FORMA). No code in any app was changed.

**Done**

- Audited FORMA, Nebula, Nude, Wave, Mood, R3cket and Bridge (Flow Share). CIEL was excluded on the owner's instruction and not opened.
- Found three identity systems (Meditate, Rovian Account, Nude Accounts) and recorded them.
- Worked out which apps have real packages for the installer on each platform.
- Researched glass and blur on Android, Roboto Flex in Compose, springs and shared transitions, Glance widgets, photo access, `PackageInstaller`, and Base44, Hatchable and Lovable Cloud for accounts and storage.
- Studied the ten reference images and six reference videos.
- Wrote `UI27_RESEARCH.md`, `UI27_DESIGN_SYSTEM.md`, `UI27_ARCHITECTURE.md`, `UI27_COURSE_OF_ACTION.md`, `UI27_KNOWN_LIMITATIONS.md`, `UI27_TEST_REPORT.md` and this log.
- Built an interactive prototype of the Forma installer on a design canvas ([Forma installer](https://claude.ai/artifact/JXsb69poV2dqFtqoBjUzyF), private): six screens, a Windows, Android and "every app" preview switch, light and dark themes, a first draft of the ten app icons in four theme variants, and the falling, bouncing, rolling icons of exactly the apps the user picks. It uses the Rovian design system's colours, glass and toggle, with Roboto Flex in place of the system's Inter (see D9). Source copied to `prototype/`.

**Not done, and why**

- No implementation in Forma: the directive says to document research, architecture and design direction first.
- Vale, Meditate and Rovian Account not inspected: the Lovable connector is not connected.
- Capture and the Rovian App not inspected: their code is not on GitHub.

**Next:** Milestone 1, the UI 27 foundation in Forma, once this plan is approved.
