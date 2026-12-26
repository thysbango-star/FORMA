# Rovian Forma

Forma's user interface was removed on 26 December 2026, so a new one can be built. Every screen, the design
system (Rovian Spatial Glass), the icon styles, the themes and the Windows version were deleted. Git history
keeps them.

What stays in this repository:

| Part | Where | What it is |
|---|---|---|
| Forma's Android side | `androidApp`, `shared` (`model`, `platform`, `state`, `intelligence`, `perf`) | The app list and launching, widgets, notifications, permissions and roles, the Home layout and settings data, EXO's app registry and theme contract, Soreno installs, and HyperOH. A new UI builds on this. Until then, Home shows the wallpaper only, and CI compiles it without publishing it. |
| BootUp | `bootupApp` | The Rovian startup after Android starts, plus device care (Android 8 and up). |
| The Space | `spaceApp` | Rovian's playground: pictures from ideas, styles and people, and new emoji (your own Gemini key). |
| Rovian Workspace | `workspaceApp` | The Rovian Workspace web app as an Android app. |
| Soreno catalogue | `catalog`, `tools/catalog` | The list of Rovian apps that Soreno offers. |

## Downloads

The [latest release](https://github.com/thysbango-star/FORMA/releases/tag/latest) has BootUp, The Space and Rovian
Workspace. It still holds the last Forma with its UI (24 December 2026), for Android and Windows; a push to `main`
replaces only the files it builds.

## Build

```
./gradlew :androidApp:assembleRelease :bootupApp:assembleRelease :spaceApp:assembleRelease :workspaceApp:assembleRelease
```

Release builds are signed with the Rovian key when the `ROVIAN_KEYSTORE_BASE64` and `ROVIAN_KEY_PASSWORD`
secrets are set, and with a throwaway key otherwise (then an update won't install over an earlier build).
