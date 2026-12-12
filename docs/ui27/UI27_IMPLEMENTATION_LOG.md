# UI 27 implementation log

Newest first. Each entry says what changed, where, and what was checked.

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
