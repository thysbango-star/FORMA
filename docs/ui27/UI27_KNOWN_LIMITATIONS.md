# UI 27 known limitations and implementation risks

Status: living document. Date: 10 December 2026.

## Implementation risks

| # | Risk | Likelihood | Impact | What we do about it |
|---|---|---|---|---|
| R1 | Backdrop blur is too slow on mid-range phones, or the system turns it off (battery saver, older Android) | Medium | High | Every material has a no-blur version that still meets contrast. At most three blurred layers at once. Frame timing measured in Milestone 1 before blur goes on by default. |
| R2 | Moving Nebula from Compose 1.7 to 1.8 (and later every app to 1.10 for shared elements) breaks existing screens | Medium | High | One app at a time on its own branch, with a full build and device check. Shared transitions have a fallback with the same API until the upgrade lands. |
| R3 | Roboto Flex variable axes do not behave the same on Windows (Skia) as on Android | Low | Medium | The typography specimen is checked on both in Milestone 1. Fallback: bundle static instances at weights 400 to 800. |
| R4 | Three identity systems confuse users or split accounts | High today | High | Meditate becomes the only issuer (decision D2). Nude Accounts is retired. |
| R5 | Meditate's issuer URL and client settings are not known | Certain until answered | Blocks Milestone 5 | Decision D1. |
| R6 | The Frozen In Time briefs contradict each other | Certain | Medium | Decision D3. The UI 27 docs follow the photo recap brief. |
| R7 | Capture's and the Rovian App's code is not available | Certain until shared | Blocks Milestones 7 and 8 | Decision D5. |
| R8 | Base44's per-file caps (100 MB video, 10 MB most other files) | Certain | High for Vale | File bytes live in Vale's Lovable Cloud bucket or R2; Base44 holds only metadata and the API. |
| R9 | Base44 credits run out under real use (upload calls, function calls) | Unknown | Medium | Measure the credit cost of one upload and one listing before launch. Batch metadata writes. |
| R10 | No Base44 workflows or GitHub integration below Builder | Certain | Low | Scheduled GitHub Actions call a backend function; code mirrored to GitHub from the workspace. |
| R11 | 1 TB per user costs real money | Certain | High | Quota is a server-side setting; the number shown to users is set only after the storage bill is checked (D6). |
| R12 | No Windows code-signing certificate | Certain | Medium | SmartScreen warns on install. Checksums and a signed catalogue still protect the download. Certificate before wide release (D7). |
| R13 | Android asks the user to confirm every app the installer adds | Certain (platform rule) | Low | The progress screen says so and waits; it never claims an app is installed until the system confirms it. |
| R14 | Glance widgets on other launchers cannot match Forma's look | Certain | Low | Compact layout only on other launchers; the capability table is in the architecture document. |
| R15 | Partial photo access on Android 14 gives an incomplete recap | Medium | Medium | The recap says how much of the library it could see, and offers to ask for full access. |
| R16 | A push to Forma's `main` republishes the public release | Certain | High | All UI 27 work on branches; merge only after checks. |
| R17 | Package sizes or availability change after the catalogue is built | Medium | Low | The catalogue is rebuilt by CI on every app release; the installer shows sizes from the catalogue only. |

## Known limitations of what exists today

- **Installer prototype.** The prototype is a web page that shows the design and animation. It downloads nothing and installs nothing. Its progress is simulated and labelled as a prototype. The real installer is Milestone 6.
- **App availability in the prototype** reflects public GitHub releases as of 10 December 2026: on Windows only Forma; on Android Forma, Nebula and Wave. Flow Share also has an Android release but is not in the brief's list of ten, so it is left out until decision D8. Sizes are shown only where the release page gave a real size (Forma, Nebula); Wave shows "Size not published".
- **The prototype has not been watched running** from this workspace. Its layout and logic were checked by reading the source; frame rate and the feel of the bouncing need a look on a real screen.
- **Icon family.** A first draft made in the prototype. The final icons need a design pass and export at every Android and Windows size.
- **Sound.** The installer reference had no sound worth copying, and no sound effects were added. Sound libraries on freesound.org were not reachable from this workspace.
- **Not inspected:** Vale, Meditate and Rovian Account (Lovable, not connected), Capture and the Rovian App (not on GitHub), Mood's and Nude's release pages (not readable from here; inferred from their workflow files). CIEL was excluded on purpose.
- **Device testing.** Nothing in UI 27 has been run on a device yet. Hardware checks start in Milestone 1.
