# UI 27 course of action

Status: proposal for review. Date: 10 December 2026.

Work is split into milestones that each end in something that can be tested on a device. Each one lands on its own branch and goes into `main` only after it passes its checks, because a push to Forma's `main` rebuilds and republishes the public release.

---

## Decisions needed from the owner

| # | Decision | Why it blocks | Suggested answer |
|---|---|---|---|
| D1 | A public OAuth client for Forma in Meditate (redirects `rovian-forma://auth/callback` and `http://127.0.0.1/callback`). The issuer is now known: `https://paphunkdmywsyxnqviec.supabase.co/auth/v1` | Milestone 5 cannot start without the client | Register it by hand in Meditate, as Nude's was |
| D2 | What happens to Rovian Account (`rovianaccounts.lovable.app`) and Nude Accounts | Three identity systems today | Retire Nude Accounts; make Rovian Account the account-management site on top of Meditate |
| D3 | Is Frozen In Time a photo recap (its own brief) or a listening recap (Accounts 1.5 brief)? | The two briefs disagree | Photo recap in Capture. The listening recap becomes a separate Wave feature |
| D4 | Give access to Vale and Rovian Account | The Lovable connector is connected and Meditate is readable, but Vale and Rovian Account are not in the "Thys's Lovable" workspace | Move both projects into that workspace, or connect Lovable with the account that owns them |
| D5 | Share Capture's and the Rovian App's code | Neither is on GitHub | Push each to a GitHub repository |
| D6 | Real storage per user for Vale | 1 TB per user is paid storage | Check Lovable Cloud billing, then set the quota |
| D7 | A Windows code-signing certificate | Without it SmartScreen warns on install | Ship unsigned with a clear note now; buy a certificate before a wide release |
| D8 | Should Flow Share (Android, pre-release only) and R3cket (Windows, not released yet) appear in the installer and Rovian App? | Neither is in the brief's list of ten, so the prototype leaves them out | Yes, each with its own icon in the family |
| D9 | UI 27 type versus the Rovian design system | The Rovian design system (5 December) uses Inter; UI 27 makes Roboto Flex the only typeface | Update the design system to Roboto Flex; the prototype already uses it |

---

## Milestone 0: research and plan (done)

- Repository audit, external research, design system, architecture, this plan, and the risk list.
- An interactive prototype of the Forma installer: six screens, the first draft of the ten-icon family, and the bouncing-icons animation using the apps the user selects.

---

## Milestone 1 (recommended first): UI 27 foundation in Forma

**Goal:** Forma gets the new type, motion and materials, with demo screens that prove them, without changing how any existing screen works.

**Work**

1. Add a `rovian-design` module to the FORMA repository.
2. Bundle Roboto Flex (variable). Build `RovianTypography.kt` with the 15 styles, weights 400 to 800, width 100, slant 0, grade 0, optical size per style, and tabular figures for changing numbers.
3. Build `RovianMotion.kt` with the durations, easings and springs from the spec, plus reduced motion.
4. Build `RovianMaterials.kt` (Frosted, Elevated, Solid, Ambient) on Haze with no-blur versions, and `RovianShapes.kt` with continuous corners.
5. Map Forma's current tokens onto the new ones behind a developer setting, "Use UI 27", off by default.
6. Add four demo screens under Developer settings:
   - **Typography specimen:** all 15 styles, every weight, tabular against proportional figures, text at 100% and 200% system size.
   - **Motion demo:** each named animation, played and scrubbed, with reduced motion on and off.
   - **Theme transition demo:** switching light, dark and accents in 450 ms with no flash.
   - **Widget interaction demo:** expand in place, dim and blur the rest, rolling digits, placement with grid snap and return.
7. Add the frame-timing check used by the device performance report.

**Done when**

- The four demo screens run on an Android phone and on Windows.
- The specimen shows Roboto Flex on both, including variable weights on Windows.
- Theme switching shows no white or black frame in a 240 fps screen recording.
- The motion demo holds 60 fps on the test phone (frame timing log attached to the test report).
- With "Use UI 27" off, Forma looks and behaves exactly as before.

**Why first:** everything else (installer, Rovian App, Capture, Nebula) is built from these pieces. It touches no accounts, no servers and no other repository, so it can start today.

---

## Milestone 2: theme engine and Control Centre

- `ThemeSpec`, the 450 ms theme crossfade across the whole launcher, and the EXO theme provider version 2.
- Control Centre rebuilt: follows the finger in 360 ms, the screen behind scales to 0.985 and blurs progressively, tiles in 1 × 1, 2 × 1 and 2 × 2, an edit mode for moving and resizing.
- Done when: a full theme change and a Control Centre pull both hold 60 fps on the test phone, and Nebula reads the new theme through EXO version 2.

## Milestone 3: widgets

- `WidgetSpec`, the Forma renderer, the Glance renderer for two widgets (clock and battery).
- Tap to expand in place, rolling digits, placement with grid snap and spring back.
- Done when: both widgets work in Forma and on the stock launcher, and placement can't leave a widget on an invalid spot.

## Milestone 4: generation box and Nebula

- `GenerationBox` in the design module.
- Nebula moves to the design module. This includes moving Nebula from Compose 1.7 to 1.8 on its own branch with a full device check.
- Nebula's image and wallpaper generation use the box at the requested size.
- Done when: the box matches the requested aspect ratio, follows a theme change while running, and Nebula's existing features all still pass.

## Milestone 5: Rovian Accounts Phase 1 (Forma)

Needs D1 and D2.

- Sign-in with Meditate on Android (Custom Tab, PKCE) and Windows (loopback, PKCE).
- Tokens encrypted at rest; ID tokens checked against Meditate's JWKS.
- A sign-in screen in UI 27 based on the dark sign-in reference.
- Done when: sign-in, refresh and sign-out work on both platforms against the real issuer; no secret is in the app; a tampered token is rejected.

## Milestone 6: the Forma installer for real

Needs D7 (or an accepted warning) and D8.

- Release pipeline: `SHA256SUMS` and notes for each app, and the signed catalogue built in FORMA.
- "Rovian Setup" for Windows and the six-screen first run on Android.
- The acceptance tests from the installer brief, run on both platforms.
- Done when: a clean Windows machine installs Forma from the bootstrapper with every checksum checked, and an Android phone installs Forma's optional apps through `PackageInstaller`.

## Milestone 7: Capture and Frozen In Time

Needs D3 and D5.

- Capture adopts the design module.
- Media index, moments, and the Frozen In Time engine with chapters, Little Moments, privacy rules and video export.
- Done when: a recap is built on the device from a real library, shows only counted numbers, and leaves out hidden and excluded albums.

## Milestone 8: Accounts Phase 1.5 and the Rovian App

- Capture signs in with Meditate. Friends, friend requests, recap sharing and the friends feed, with row-level security.
- The Rovian App with Home, My Products (Forma and Capture integrated, the rest marked "Not integrated yet"), Settings, Rovian Voice and Profile, reading the shared catalogue.

## Milestone 9: Vale storage

Needs D4 and D6.

- A Base44 app "Vale" holding metadata and the API as backend functions.
- File bytes in Vale's Lovable Cloud bucket through signed links.
- Clean-up on a GitHub Actions schedule.
- Capture's backup and Forma's files use it.
- Done when: a 2 GB video uploads with resume, a quota is enforced on the server, and a shared link expires on time.

## After that: every app on the shared module

The design module moves to its own repository and is published. Wave, Mood, the Nude apps and PassGate move over one at a time, each with the CI check that blocks raw colours, fonts and durations.

---

## Order and dependencies

```
M1 ─▶ M2 ─▶ M3
 │     └──▶ M4 (Nebula)
 ├──▶ M5 (needs D1, D2) ─▶ M8 (needs D3, D5)
 ├──▶ M6 (needs D7, D8)
 └──▶ M7 (needs D3, D5) ─▶ M9 (needs D4, D6)
```
