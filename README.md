# Rovian Forma

Forma is the Rovian launcher for Android. Its new UI (26 December 2026) replaced the old one, which git
history keeps along with the old Windows version.

| Part | Where | What it is |
|---|---|---|
| Forma | `androidApp`, `shared` | The launcher. `shared/ui` is the new UI: Home (date card, widgets, dock, Search pill), the app library with its Rovian tab, Control Centre and Search, on the Liquid Glass engine (`glass`) and colour engine (`color`). Under it: the app list and launching, widgets, notifications, permissions and roles, Home layout and settings data, EXO's app registry and theme contract, Soreno installs and HyperOH. |
| Rovian installer | `shared/state/RovianInstaller.kt`, `androidApp/.../GitHubInstaller.kt` | The Rovian tab gets Rovian apps from their GitHub releases, checks each file and hands it to Android's installer. Apps that need a newer Android say so. |
| BootUp | `bootupApp` | The Rovian startup after Android starts, plus device care (Android 8 and up). |
| The Space | `spaceApp` | Rovian's playground: pictures from ideas, styles and people, and new emoji (the Gemini key saved in Nebula, or its own). |
| Rovian Workspace | `workspaceApp` | The Rovian Workspace web app as an Android app. |
| Soreno catalogue | `catalog`, `tools/catalog` | The list of Rovian apps that Soreno offers. |

## Downloads

The [latest release](https://github.com/thysbango-star/FORMA/releases/tag/latest) has Forma, BootUp, The Space and
Rovian Workspace for Android. Its Windows downloads are from the old UI (24 December 2026); the new UI is Android
only for now. A push to `main` replaces only the files it builds.

## Build and check

```
./gradlew :androidApp:assembleRelease :bootupApp:assembleRelease :spaceApp:assembleRelease :workspaceApp:assembleRelease
./gradlew :shared:desktopTest    # renders the UI screens to shared/build/ui-shots
```

A push to the `forma-ui` branch also walks through the release build on an Android 8 emulator and puts the
screenshots, film and log on the `forma-ui-preview` branch.

Release builds are signed with the Rovian key when the `ROVIAN_KEYSTORE_BASE64` and `ROVIAN_KEY_PASSWORD`
secrets are set, and with a throwaway key otherwise (then an update won't install over an earlier build).
