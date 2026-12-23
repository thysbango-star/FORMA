# Rovian Intelligence · Forma

**Beautiful software should also be effortless software.**

Rovian Intelligence is an alternative Home experience for Samsung Galaxy (Android) with a matching
desktop experience for Windows, built on one shared design system: **Rovian Spatial Glass**.

| Download | |
|---|---|
| Android 8.0 or later (64-bit and 32-bit phones) | [Rovian-Forma.apk](https://github.com/thysbango-star/FORMA/releases/download/latest/Rovian-Forma.apk) |
| Windows installer | [Rovian-Forma-Setup.exe](https://github.com/thysbango-star/FORMA/releases/download/latest/Rovian-Forma-Setup.exe) |
| Windows portable | [Rovian-Forma-Windows-Portable.zip](https://github.com/thysbango-star/FORMA/releases/download/latest/Rovian-Forma-Windows-Portable.zip) |

Every push to `main` builds both and republishes the **latest** release. The UI preview job
screenshots every major screen (artifact: *Rovian-UI-preview*).

Motion design: [Rovian Intelligence — Spatial Glass Motion (Jitter)](https://jitter.video/file/?id=Rdo0xqxQGCq7A3hagwUVvxtS)

## Install on the Galaxy A56

1. Open the APK link on the phone and download it.
2. Allow your browser (or My Files) to install unknown apps when Android asks.
3. Open **Rovian**. The setup explains what making it your Home screen means before Android asks.
   Near the end it offers **Soreno**, Rovian's app store, which comes with Forma: tap **Get** and Forma downloads
   the newest Soreno from GitHub, checks it against the SHA-256 GitHub published, and Android asks you to confirm
   the install. (On Wi-Fi it starts downloading while you set up; never on mobile data.) Missed it? It's at the top
   of All apps and in **Settings › Apps**.
4. To go back at any time: **Rovian Settings › Experience Manager › Switch to Samsung One UI**.
   One UI Home is never removed or modified.

## Project layout

```
shared/       Kotlin Multiplatform + Compose Multiplatform. All UI, design system, state, intelligence.
  design/       Tokens (colour, type, space, radii, motion springs), Theme Engine, Spatial Glass materials
  model/        Layout, widgets, prefs, profiles, notifications, controls
  state/        FormaStore: persistence, layout engine, profiles, weather, suggestions
  intelligence/ On-device summaries, key points, proofreading, event/place/link detection
  ui/           Home, Island, Widgets, Library, Search, Control Centre, Intelligence, Studios, Settings, Onboarding
  platform/     FormaPlatform: the contract each OS implements
androidApp/   Launcher activity (HOME role), AndroidPlatform, NotificationListener, EXO ThemeProvider
desktopApp/   Windows app, DesktopPlatform (Start menu, ms-settings, brightness), screenshot tour
```

## Implementation report

Rovian is honest about what an ordinary Android app can do. Every Control Centre tile shows
whether it acts directly (no mark), opens Android's own panel (↗), or needs a permission (key).

### Works now (no special access)

- **Home**: multiple pages, 3–6 × 4–8 grid, app icons, folders (drop an app on another), widgets
  with resize and per-widget material, widget stacks, a dock (up to 5), labels on/off, icon size,
  spacing, edit mode (move, add pages, remove pages), swipe up for the library, swipe down for the
  Control Centre or notifications (unified or separated by screen half).
- **Context Island**: a pill that shows music, the next event or date and weather, and grows into
  a schedule card ("You have three schedules", free-time gaps, location chips with directions).
- **Icons**: Original, Dark, Tinted, Glass and Spatial, built from Android adaptive icon layers
  (background, foreground, monochrome); flat icons fall back safely instead of being guessed.
  Switching appearance runs a staggered material change. Per-app overrides and reset.
- **Themes**: 10 built-in themes from the references (Rovian Spatial, Rovian Arctic, Ocean Depths,
  Violet Slab, Ember Signal, Arctic Bloom, Aurora Blend, Terracotta Dusk, Sunset Drift, Ivory Taupe).
  Preview before applying, customise (accent, material, widgets, icons, transparency, edge light,
  corners, motion), save as a personal theme, revert, restore default. Theme changes cross-fade.
- **Wallpaper and Rovian Depth**: theme light, your photo, or a Depth scene where the clock sits
  between the photo and the separated subject (ML Kit subject segmentation, on device). Dim, blur,
  parallax, ambient light by time of day. Can also set the system Home and lock wallpaper.
- **App Library**: all apps in one calm grid under Pinned and Suggested, plus categories, recent and hidden; on-device
  suggestions (toggle), search, and an action menu (add to Home, pin, split screen, hide, info, uninstall).
- **Search**: apps, natural-language settings ("make the screen darker" opens Display), contacts
  when allowed, EXO services, Nebula actions and web search.
- **Rovian Intelligence** (all on device): writing tools (proofread, summary, key points, shorter,
  reply ideas), link and article summaries ("View Summary"), photo look-up (labels, text, dates,
  links, "Find this place"), smart replies on messages, and suggestions from notifications
  (add a booking to the calendar, directions, open link, call). Rovian appears in the share sheet
  and in the text-selection menu.
- **Profiles**: save, switch and delete whole setups; starter profiles (Spatial Glass, Minimal,
  Productivity, Gaming, Creative). Export to share and import from the clipboard.
- **Rendering profiles**: Full Spatial, Balanced, Essential. Reduced motion and reduced
  transparency. Rovian follows Android's animation setting, and nothing animates while idle.
- **Experience Manager**: shows the active Home app, "Switch to Samsung One UI", "Make Rovian my
  Home screen" (Android role request), the guide for coming back, and a recovery screen after any crash.
- **Weather**: Open-Meteo by saved city (no location tracking), cached for 30 minutes, works offline with the last forecast.
- **Multitasking**: open in split screen, pop-up view (where the device allows), app pairs.

### Needs the user's permission (asked only when a feature is used)

| Permission | Unlocks |
|---|---|
| Notification access | Rovian notification centre, grouping, summaries, smart replies, media controls |
| Calendar | Island schedule, Calendar widget |
| Contacts | People in search |
| Modify system settings | Brightness slider, auto-rotate tile |
| Do Not Disturb access | DND tile |
| Default Home app | Rovian as the Home screen (fully reversible) |
| Install unknown apps | Installing Soreno, Rovian's app store, from its GitHub release (Android asks you to confirm each install) |

### Opens Android's own panel (Android doesn't let other apps toggle these)

Wi-Fi, mobile data, Bluetooth, airplane mode, location, hotspot, NFC, cast, dark mode, eye comfort, battery saver.

### Needs Samsung / OEM or system privileges (not implemented, and not faked)

- Replacing the lock screen, notification shade, status bar or Recents screen.
- Screen recording from the Control Centre.
- Changing icons inside other apps, Settings or the share sheet.
- True desktop window management (DeX-style) beyond Android's split screen and pop-up.

### Needs EXO services (contract in place, services not yet present)

- Discovery: Rovian apps register an activity for `com.rovian.exo.action.CAPABILITY` with
  `com.rovian.exo.capability` and `com.rovian.exo.label` meta-data; they appear in Search, Nebula
  and EXO Home automatically. On Windows, apps drop a JSON file into `~/.rovian/exo/`.
- Shared theme: `content://com.rovian.forma.exo.theme/current` (permission
  `com.rovian.exo.permission.READ_THEME`) returns the versioned theme JSON.
- Rovian Account, EXO Sync, Handoff and cross-device notifications need the EXO account service.

### Windows

Start-menu apps with system icons, launching, the full theme, icon, wallpaper, search, settings and
intelligence experience, ms-settings routes for every system control, laptop screen brightness
directly, battery level, Ctrl+K search, Ctrl+L library, Esc back. Phone-only features say so.

### Known limits and next steps

- Hosted Android widgets use the system widget picker; some OEM pickers may not support it.
- Writing tools are rule-based on device; generative rewriting will come through Nebula over EXO.
- The APK is signed with a debug key so it installs from GitHub. Use a real signing key before any store release.
- Tested by building on CI and by the desktop screenshot tour. It still needs to be tested by hand on the Galaxy A56.
