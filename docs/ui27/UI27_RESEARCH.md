# UI 27 research: Phase 0 repository audit and Phase 1 research

Status: complete for the planning stage. Date: 10 December 2026. Branch: `ui27-plan`.

This is the record behind every decision in the other UI 27 documents. Where something could not be checked, it says so. The CIEL repository was excluded on the owner's instruction and was not opened.

---

## Part A. Repository audit (Phase 0)

### A1. What exists, and where

| Product | Where the code is | Stack | Public release today | UI 27 role |
|---|---|---|---|---|
| **Rovian Forma** | `thysbango-star/FORMA` | Kotlin 2.1.21, Compose Multiplatform 1.8.2, AGP 8.7.3, compile/target SDK 35, min SDK 29. Modules `shared/`, `androidApp/`, `desktopApp/`. About 9,970 lines of Kotlin. | Windows: `Rovian-Forma-Setup.exe` (91.6 MB) and a portable zip (90.7 MB). Android: `Rovian-Forma.apk` (43.1 MB). | The first app to adopt UI 27, the test bed for Rovian Accounts, and the host of the installer. |
| **Nebula** | `thysbango-star/Nebula` | Android only. Jetpack Compose BOM 2024.12.01, min SDK 29, target SDK 35. About 20,667 lines. | `Nebula.apk` v2.0.91 (72.3 MB). No Windows build. | Consumes UI 27. Main user of the generation box. |
| **Nude** (browser, Nude Search, Rovian Defender, PassGate, Nude Accounts) | `thysbango-star/Nude` | Desktop: Electron/TypeScript (`apps/desktop`). Android: `apps/android/*` (PassGate, Defender). Server: `services/accounts`. | Release v0.1.0: Windows installer (103.3 MB), Windows zip, macOS, Android (2.5 MB), an unsigned iOS build, PassGate (3.3 MB), Rovian Defender (2.7 MB) and Nude Companion. | Holds the existing Meditate sign-in code and a second identity system. |
| **Wave** | `thysbango-star/Wave` | Android client plus a Base44 backend. | `Wave.apk` v1.0.5 (2.7 MB). | Consumes UI 27. Proof that Base44 can back a Rovian app. |
| **Mood** | `thysbango-star/Mood` | Android, Kotlin + Compose. Casting and screen sharing. | A rolling `latest-debug` build only. | Consumes UI 27 later. Not offered by the installer until it has a proper release. |
| **R3cket** | `thysbango-star/R3cket` | Windows game booster. Release on tag. | None yet. | "Coming soon" in the Windows installer. |
| **Flow Share** | `thysbango-star/Bridge` | Android, Compose, Nearby Connections. | `FlowShare.apk` (7.2 MB) on a rolling pre-release. | Installable on Android. Not in the brief's icon list; see the open question in the course of action. |
| **Capture**, **Rovian App**, **Vale**, **Meditate**, **Rovian Account** | Not on GitHub. Vale, Meditate and Rovian Account are Lovable projects. | Unknown until shared. | Unknown. | Capture and Rovian App are central to the briefs; their code is needed before implementation. |
| **Rovian Portal**, **Rovian AI** | Base44 apps `RovianPortal` and `Rovian AI` | Vite SPA on Base44. | Web. | Rovian Portal is in the icon family. |

### A2. Forma's design layer today

- `design/Tokens.kt` (100 lines), `Theme.kt` (293), `Glass.kt` (256), `SpatialGlass.kt` (261).
- Screens in `ui/`: AppIcon, Backdrop, Common, ControlCentre, Home, IntelligenceUi, Island, Library, Onboarding, Root, Search, Settings, SettingsIndex, Studios, SystemWallpaper, WallpaperSets, WallpaperStudio, Widgets.
- **Type:** no bundled font. `TypeScale` uses the system font with iOS-like sizes: display 56, title1 34, title2 22, headline 17, body 17, callout 15, caption 12, label 11 (sp).
- **Shape:** radii sm 10, md 16, lg 28, xl 36 dp.
- **Space:** 4 dp steps (4, 8, 12, 16, 20, 24, 32, 40, 48).
- **Motion:** named springs `settle` (0.58 / 300), `rise` (0.78 / 420), `land` (0.55 / 520), `round` (0.70 / 650), `snapSpring` (0.60 / 900) and `thread` (0.75 / 117). Reduced motion switches to snaps.
- **Widgets:** a `WidgetKind` enum for Forma's own widgets, and `AppWidgetHost` / `AppWidgetManager` in `MainActivity.kt` and `AndroidPlatform.kt` for third-party Android widgets.
- **Theme sharing:** the EXO provider at `content://com.rovian.forma.exo.theme/current` already lets other apps read Forma's theme.
- **Desktop packaging:** Compose `nativeDistributions` with `TargetFormat.Msi` and `TargetFormat.Exe` (jpackage), package name "Rovian Forma". CI in `.github/workflows/build.yml` rebuilds and republishes the latest release on every push to `main`. That is why this planning work sits on a branch.

### A3. Nebula's design layer today

- Fonts bundled in `res/font`: Manrope (regular to extra-bold) and Space Grotesk (regular to semibold).
- Its own Compose theme, separate from Forma's tokens. Nothing is shared in code between Forma and Nebula today.

### A4. Identity: three systems already exist

This is the most important finding for Rovian Accounts.

1. **Meditate** is already wired into Nude's desktop app (`apps/desktop/src/main/meditate-auth.ts`). The file describes it as the Nude sign-in site on Lovable Cloud's managed OAuth server with OIDC. It uses public client `499bced3-ac96-435b-b212-8c6f99c281e3`, redirect `nude://auth/callback`, scopes `openid email profile`, and checks RS256/ES256 tokens against the issuer's JWKS. The issuer URL is blank in Nude's code. **Update, 12 December:** read through the Lovable connector, Meditate is the Lovable project "Rovian Identity Garden" (TanStack Start on Lovable Cloud, Supabase project `paphunkdmywsyxnqviec`). Its discovery document gives the issuer `https://paphunkdmywsyxnqviec.supabase.co/auth/v1`, with authorization code and refresh token grants, PKCE (S256) and the scopes `openid profile email phone offline_access`. It has one registered client (Nude Browser, public, `nude://auth/callback`, added by hand; dynamic registration is off), one user account, `profiles`, `user_roles` and `connected_app_permissions` tables, and a private `user-avatars` bucket. Its discovery document also lists HS256 for ID tokens, so every Rovian client must accept only RS256 or ES256, as Nude's code already does.
2. **Rovian Account** at `rovianaccounts.lovable.app` runs on Supabase Auth's OAuth 2.1 + OIDC server (`https://oaupnrdlgxavdvefhbnp.supabase.co/auth/v1`). Nude's "Rovian Connect" uses it with a PKCE client and a popup that answers by `postMessage`. IDs look like `name@rovian.cloud`. Documented in Nude's `docs/ROVIAN_SIGNIN.md`.
3. **Nude Accounts** (`services/accounts`) is its own OAuth server on SQLite with scrypt passwords, hashed tokens and sync spaces (for example `nebula-chats`). It is deployed on Render's free plan with no persistent disk (`render.yaml`), so **every deploy wipes every account**.

The Accounts brief names Meditate as the identity service. That fits, but the other two have to be retired or folded in, and Meditate's issuer URL is needed.

### A5. What the installer can really offer

From each repository's GitHub releases (read through the API on 12 December 2026, after the repositories were attached to this work):

| App | Windows package | Android package |
|---|---|---|
| Forma | Yes, Setup.exe (91.6 MB) | Yes, APK (43.1 MB) |
| Nude Browser | Yes, Nude v0.1.0 Setup.exe (103.3 MB) | Yes, Nude v0.1.0 (2.5 MB) |
| Nebula | No | Yes, v2.0.91 (72.3 MB) |
| Wave | No | Yes, v1.0.5 (2.7 MB) |
| PassGate | No | Yes, in Nude v0.1.0 (3.3 MB) |
| Rovian Defender | No | Yes, in Nude v0.1.0 (2.7 MB) |
| Flow Share | No | Rolling pre-release only (7.2 MB) |
| Mood | No | Debug builds only, so not offered |
| R3cket | Builds on tag; no release yet | Not an Android app |
| Capture, Rovian App | Code not on GitHub | Code not on GitHub |
| Rovian Portal | Web app | Web app |

The installer brief says only apps with real packages are selectable. So on Windows today the installer can install Forma and Nude Browser; everything else shows "Coming soon" or "Not on Windows". On Android, Nude Browser, Nebula, Wave, PassGate and Rovian Defender can be offered. Flow Share can join once it has a proper release and is added to the family (decision D8 in the course of action).

An earlier pass of this audit, made before the release API could be read, wrongly listed Nude, PassGate and Rovian Defender as CI builds only.

### A6. Contradictions between the briefs

1. **Frozen In Time.** Its own brief is an annual photo and video recap. The Accounts Phase 1.5 brief describes it as a listening recap with top artists and tracks. These cannot both be right. The UI 27 documents follow the Frozen In Time brief; the listening recap reads like a Wave feature.
2. **Type.** UI 27 makes Roboto Flex the only typeface. Forma uses the system font and Nebula uses Manrope and Space Grotesk. Both change.
3. **Springs.** The UI 27 springs (damping 0.85 to 0.95) are much calmer than Forma's current ones (0.55 to 0.78) and differ from the older ecosystem note of "stiffness 300, damping 20". UI 27's values win; Forma's named springs are mapped onto them in the design system.
4. **Shared elements.** The spec asks for thumbnail-to-detail and preview-to-editor shared transitions. Those APIs are stable from Compose 1.10; Forma is on Compose Multiplatform 1.8.2 and Nebula on BOM 2024.12 (Compose 1.7). The directive forbids blind upgrades, so this needs a checked upgrade.
5. **One shared module for every app.** A library built against Compose Multiplatform 1.8 cannot be dropped into Nebula on Compose 1.7 without moving Nebula up as well.

---

## Part B. External research (Phase 1)

### B1. Frosted glass on Android

- `Modifier.blur` blurs a composable's own content, not what is behind it. It cannot make glass on its own.
- Real backdrop blur needs `RenderEffect` (Android 12, API 31, and later). The **Haze** library wraps this: the background is marked as a source and each glass panel draws a blurred copy of it. Below API 31 it falls back to a tinted scrim. Haze 2.0 is in alpha; the 1.x line is stable.
- Window-level blur (`setBackgroundBlurRadius`, `FLAG_BLUR_BEHIND`) is also API 31+. The system can turn cross-window blur off, for example in battery saver, and apps are expected to listen with `addCrossWindowBlurEnabledListener` and swap to an opaque look.
- Conclusion: every UI 27 material needs a no-blur version that still reads as the same material. Contrast must hold on the fallback, not only on the blurred version.

### B2. Roboto Flex in Compose

- Roboto Flex is a variable font with axes for weight, width, slant, grade, optical size and several parametric axes. It is open source (SIL OFL) and can be bundled.
- Compose exposes variable fonts through `FontVariation.Settings`: weight, width, slant, grade (−1000 to 1000) and optical size, from API 26. Every Rovian app's min SDK is 29, so all of them qualify.
- Tabular figures are a font feature: `fontFeatureSettings = "tnum"` on the text style. Use it for clocks, timers, counters, file sizes and progress.
- On Compose Multiplatform desktop, variable font axes are honoured through Skia. This needs a check on Windows during the first milestone.

### B3. Motion

- Compose springs take a damping ratio and stiffness, the same two numbers the UI 27 spec uses, so the spec maps straight onto `spring()`.
- Shared element transitions (`SharedTransitionLayout`, `sharedElement`, `sharedBounds`) are stable in Compose 1.10 and experimental before that.
- Predictive back on Android 14 and later works with these transitions and should drive the panel and app-close animations.

### B4. Widgets

- Glance 1.2.0 is stable (August 2026). Glance turns Compose-like code into `RemoteViews`, so a widget on another launcher cannot use custom fonts, blur, free-form animation or fine gestures. Only taps and a small set of controls work.
- Inside Forma, widgets are ordinary Compose, so they can have glass, rolling digits and expand-in-place. A widget therefore needs one description and two renderers.
- Glance 1.2 can generate widget previews for the picker.

### B5. Media for Capture and Frozen In Time

- The Android photo picker needs no permission and is the right choice when the user picks items.
- A yearly recap needs read access to the library through `MediaStore`. Android 14 added partial access (`READ_MEDIA_VISUAL_USER_SELECTED`), so the recap must work, and say clearly what it is missing, when the user grants only some photos.

### B6. Installing other apps

- **Android:** any app can open a `PackageInstaller` session and write an APK into it. It needs `REQUEST_INSTALL_PACKAGES`, and the user has to allow Forma to install unknown apps. Each new install asks the user to confirm; there is no silent install for a normal app.
- **Windows:** Forma already ships an MSI and EXE through jpackage. A small bootstrapper can download and verify the selected packages and run them. Without an Authenticode certificate, Windows SmartScreen will warn on first run.

### B7. Backend platforms for accounts and storage

**Base44** (checked through the Base44 connector on the account's apps):

- The account is below the Builder plan. Backend functions are on (they come with every plan since the 11 November 2026 changelog). Workflows and the GitHub integration are Builder-only and are off.
- Database: 200 MB per app on the free plan for apps created after 18 October 2026. Files do not count against the database and have no overall cap.
- Per-file upload caps: 40 MB for images, 5 MB for SVG, 100 MB for video and audio, 10 MB for PDF and any other type.
- Private uploads and signed download links can be made from the client; signed links default to 300 seconds.
- Credits: free 25 message / 100 integration credits; Starter 100 / 2,000; Builder 250 / 10,000. Whether a file upload costs integration credits is not documented and has to be measured.

**Hatchable** (checked through the Hatchable connector's own guides):

- Functions run in a V8 isolate with 128 MB of memory and 30 seconds of CPU, with no npm and no build step. Each project gets PostgreSQL.
- Storage is private, S3-backed, with signed links of about an hour; request bodies are capped at 50 MB.
- Its `[auth]` block gives passwordless sign-in to a single app. It is not an OIDC issuer.
- Its crypto can verify RSA/ECDSA signatures but not create them, so Hatchable **can check Meditate's tokens but cannot issue its own**. It could host APIs that trust Meditate. It cannot replace Meditate.
- The account has no Hatchable projects yet.

**Lovable Cloud** (Supabase underneath):

- Supabase Storage takes files up to 2 GB by default, configurable up to 5 GB, with resumable uploads. This is the only one of the three that can hold large video files in one piece.
- The Lovable connector is not connected in this session, so Vale's, Meditate's and Rovian Account's code and settings could not be read.

### B8. Control Centre reference

One UI 8.5's quick panel lets each control be edited on its own, resized, and laid out in different orientations. UI 27's Control Centre follows that model: tiles have sizes, edit mode is entered by a deliberate action, and nothing grows until it is tapped.

---

## Part C. Reference material and what UI 27 takes from each

| Reference | What to take | What not to take |
|---|---|---|
| One UI 8.5 Control Center edit | Per-tile sizes, a clear edit mode, a grid that tiles snap to. | Samsung's flat tile style. |
| Home screen with a large "20:36" clock | A very large clock in heavy tabular numerals, widgets in a calm grid underneath. | The exact layout or wallpaper. |
| "Summer Memories" gallery | Frosted pills sitting over photos, photos edge to edge. | |
| Photography community app | Big image cards with small, quiet metadata. | Social counts that would have to be invented. |
| Music widget | Album art driving the widget's tint. | |
| Two "Your Year, in Photos" recaps and the 2024 photo recap | Chapter cards, one big number per card, a calm pace. | Any statistic the app cannot really compute. |
| Booking app | Clear hierarchy of one primary action per screen. | |
| Dark social sign-in | A dark sign-in screen with one primary button and provider buttons below. Used for the Meditate sign-in screen. | Fake social proof. |
| Video 1, widget grid | A widget expands in place when tapped; the others dim and blur; numbers keep ticking. | Expanding before a tap. |
| Video 2, generation | **The generation box.** A dark rounded square with soft light moving across it while AI makes something. In UI 27 it takes the size the user asked for and the theme's colour. | |
| Video 3, trip albums | Albums by trip, date sections, a map and people. For Capture's albums. | |
| Video 4, heart-rate widget | Digits that roll when a value changes. | |
| Video 5, Spotify Wrapped stories | Full-screen story cards with bold type and quick, purposeful motion. For Frozen In Time. | Music statistics in a photo recap. |
| Video 6, installer | The installer's animation: app tiles and soft shapes falling, bouncing and rolling along the bottom of the window, a headline that crossfades between messages, a thin progress line. In Forma's installer the tiles are the icons of the apps the user chose. | Its exact shapes, colours and brand. |

---

## Sources

Read through connectors and repositories in this session:

- Repositories: FORMA, Nebula, Nude (`docs/ROVIAN_SIGNIN.md`, `docs/NEBULA_SYNC.md`, `apps/desktop/src/main/meditate-auth.ts`, `services/accounts/`, `render.yaml`), Wave, Mood, R3cket and Bridge (READMEs and `.github/workflows`).
- Base44 connector: the app list, the RovianPortal agent profile and entitlements, the file and storage API catalogue, and the public `base44/skills` repository.
- Hatchable connector guides: `platform-constraints`, `enable-app-auth`, `accept-a-file-upload`.

Public documentation:

- [Haze](https://github.com/chrisbanes/haze)
- [Window blurs (Android Open Source Project)](https://source.android.com/docs/core/display/window-blurs)
- [Glance releases](https://developer.android.com/jetpack/androidx/releases/glance)
- [Photo picker](https://developer.android.com/training/data-storage/shared/photopicker)
- [Partial photo and video access, Android 14](https://developer.android.com/about/versions/14/changes/partial-photo-video-access)
- [Fonts in Compose, including variable fonts](https://developer.android.com/develop/ui/compose/text/fonts)
- [Shared element transitions in Compose](https://developer.android.com/develop/ui/compose/animation/shared-elements)
- [PackageInstaller](https://developer.android.com/reference/android/content/pm/PackageInstaller)
- [Roboto Flex](https://github.com/googlefonts/roboto-flex)
- [Supabase Storage file limits](https://supabase.com/docs/guides/storage/uploads/file-limits)
