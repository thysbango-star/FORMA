# UI 27 technical architecture

Status: proposal for review. Date: 10 December 2026.

This covers how UI 27, Rovian Accounts, Capture, Frozen In Time, the Rovian App, Vale storage and the Forma installer fit together, and what each one is built on. It follows four rules from the briefs: reuse what already works, no blind dependency upgrades, no fake authentication or data, and no secrets in client code.

---

## 1. Overview

```
                    ┌────────────────────────────────────────┐
                    │  rovian-design (shared KMP module)      │
                    │  Typography · Motion · Colours ·        │
                    │  Materials · Shapes · Components        │
                    └───────────────┬────────────────────────┘
          ┌───────────┬─────────────┼─────────────┬───────────────┐
        Forma       Capture     Rovian App      Nebula     Wave · Mood · …
     (Android +    (Android)    (Android +     (Android)     (later)
      Windows)                   Windows)
          │            │             │
          └──────┬─────┴──────┬──────┘
                 │            │
        Meditate (OIDC)   Vale API (Base44 backend functions)
        sign-in, tokens,  metadata, folders, shares, quotas
        profile, friends           │
                                   ▼
                       File bytes: Vale's Lovable Cloud bucket
                       (or Cloudflare R2), reached by signed links
```

---

## 2. The shared design module

### 2.1 Where it lives

Phase one: a new Gradle module `rovian-design/` inside the FORMA repository, used by `shared/`. Forma proves it first.

Phase two, once it is stable: move it to its own repository and publish it as a versioned library (GitHub Packages), so Nebula, Wave, Mood, Capture and the Rovian App depend on one version of it.

### 2.2 What is in it

| File | Contents |
|---|---|
| `RovianTypography.kt` | The bundled Roboto Flex `FontFamily` with variation settings, and the 15 `TextStyle`s with tabular figures where needed |
| `RovianMotion.kt` | Duration, easing and spring tokens, the named animations, and a `LocalReducedMotion` |
| `RovianColors.kt` | Semantic colour tokens and the light/dark theme builder |
| `RovianMaterials.kt` | Frosted, Elevated, Solid and Ambient as modifiers, each with its no-blur version |
| `RovianShapes.kt` | The radius scale and a continuous-corner `Shape` |
| `components/` | GenerationBox, RollingDigits, buttons, glass panel, widget frame, tiles, story card |
| `RovianTheme.kt` | One composable that provides all of the above |

### 2.3 Compatibility

- Forma (Compose Multiplatform 1.8.2) can use it straight away.
- Nebula uses Compose 1.7 (BOM 2024.12.01). A library built on 1.8 will pull Nebula up to 1.8. That move gets its own branch, a full build and a device check before it is merged.
- Shared element transitions need Compose 1.10 to be stable. Until each app has moved up, the module offers the same transitions as a fade-and-scale fallback with the same API, so screens do not change when the upgrade lands.
- The font file is bundled in the module's resources, so every app gets the same version.

### 2.4 Enforcement

Each app's CI fails the build if a screen uses a raw colour, a raw `FontFamily` or a hard-coded duration outside the design module. This is a simple source check (a lint rule or a grep step), added per app as it moves over.

---

## 3. Glass rendering

- API 31 and later: backdrop blur through Haze (stable 1.x line). The wallpaper or page is the source; each glass surface is an effect over it.
- API 29 and 30: the no-blur version of each material.
- When the system turns blur off (battery saver, or the user's reduced-transparency choice), every material swaps to its no-blur version through one `LocalGlassEnabled` value, listening for changes with `addCrossWindowBlurEnabledListener`.
- Budget: no more than three blurred layers on screen at once. Expanded widgets blur the page once, not each widget.
- Windows: Compose Desktop uses Skia, which can blur. Check performance on a low-end laptop before turning it on by default there.

---

## 4. Theme engine

- A `ThemeSpec` holds the mode (light, dark, automatic), the accent (chosen or taken from the wallpaper), material strength, reduced motion and reduced transparency.
- **Theme change in 450 ms with no flash:** the new colour set is computed first, then every token animates from old to new values through one shared transition. Screens never redraw with default colours in between. The window background is updated in the same frame, so there is no white or black frame.
- Forma's existing EXO provider (`content://com.rovian.forma.exo.theme/current`) gets a version 2 schema: the same fields plus the semantic tokens, reduced motion and reduced transparency. Other Rovian apps on the device read it and follow Forma's theme, and listen for changes.

---

## 5. Widgets

One description, two renderers.

- **`WidgetSpec`** describes a widget's data, its sizes, its compact and expanded layouts and its actions.
- **Forma renderer:** full Compose inside the launcher. Glass, rolling digits, tap to expand in place, placement with grid snap.
- **Glance renderer:** the compact layout only, for other launchers. No custom font (system font fallback), no blur, tap opens the app.
- Third-party Android widgets keep working through Forma's existing `AppWidgetHost` and sit in a plain UI 27 frame.

| Capability | Inside Forma | On another launcher |
|---|---|---|
| Roboto Flex | Yes | No |
| Glass | Yes | No (solid) |
| Rolling digits | Yes | No |
| Expand in place | Yes | No (opens the app) |
| Live updates | Yes | Limited by the system's update rules |

---

## 6. Generation box

- A component in `rovian-design`: `GenerationBox(request, state)`.
- `request` carries what the user asked for: the kind (image, wallpaper, widget, layout) and its size and aspect ratio. The box takes that size.
- `state` is `Pending`, `Running(progress: Float?)`, `Done(content)` or `Failed(reason)`. `progress` is shown only when the generator reports it; otherwise the box shows no number.
- Colours come from the current theme tokens, so it changes with the theme.
- Nebula is the first user (image and wallpaper generation). Forma uses it when Rovian Intelligence builds a widget.

---

## 7. Identity: Rovian Accounts on Meditate

### 7.1 Decision

**Meditate is the only identity issuer.** Every Rovian app signs in through it with OAuth 2.0 / OIDC, authorization code with PKCE, as a public client with no client secret.

- Nude Accounts on Render is retired. Its free plan has no disk, so its accounts are wiped on every deploy anyway. Its sync spaces move behind Meditate tokens later.
- Rovian Account (`rovianaccounts.lovable.app`) either becomes the account-management site on top of Meditate or its users move to Meditate. That decision needs the owner (see the course of action).
- Hatchable cannot issue tokens (it cannot sign), so it is not an identity option. It can host APIs that check Meditate tokens.

### 7.2 Phase 1: Forma only

| | Android | Windows |
|---|---|---|
| Sign-in | System browser (Custom Tab) with PKCE | System browser with a loopback redirect on 127.0.0.1 (the pattern Nude already uses) |
| Redirect | `rovian-forma://auth/callback`, later an App Link | `http://127.0.0.1:<port>/callback` |
| Token storage | Encrypted with an Android Keystore key | Windows Credential Manager (DPAPI) |
| Token check | ID token signature checked against Meditate's JWKS; `iss`, `aud`, `exp` and `nonce` checked | Same |
| Refresh | Refresh token, rotated | Same |
| Sign out | Local tokens deleted; Meditate's end-session endpoint called | Same |

Nothing in Forma pretends to be signed in. If Meditate cannot be reached, Forma says so and keeps working signed out.

Meditate's issuer is `https://paphunkdmywsyxnqviec.supabase.co/auth/v1`. Still needed: a public client for Forma with the two redirect URIs, registered by hand the way Nude's was (Meditate keeps dynamic registration off), and the redirect URIs added to Lovable Cloud's allowed list. ID tokens are accepted only when signed with RS256 or ES256.

### 7.3 Phase 1.5: Capture and friends

- Capture registers as a second public client.
- Profiles, friendships, friend requests, shares and feed items live next to identity in Meditate's database (Supabase underneath), with row-level security keyed on the signed-in user, so one user can never read another's private rows.
- A Frozen In Time recap is shared as a finished, rendered recap, and only after the user picks who sees it. Raw photo libraries are never uploaded for sharing.
- The friends feed shows only what friends chose to share.

### 7.4 Phase 1.75: Rovian App

The Rovian App is a third client. It reads the same profile and shows products, settings, reviews and the profile (section 9).

---

## 8. Capture and Frozen In Time

Capture's code is not on GitHub yet, so this is the shape the code should take, not a plan for existing code.

- **Media index:** reads the library through `MediaStore`, on the device only. Handles Android 14 partial access and says clearly how much of the library it can see.
- **Moments:** groups items by time and place. Grouping by people is opt-in and on-device.
- **Frozen In Time engine:** builds the year from the index: chapters (by season, trip or theme), Little Moments (small, unremarkable photos worth a second look) and a closing card. Every number it shows is counted from the user's own library.
- **Privacy:** hidden albums, excluded albums and anything the user marks as private never enter a recap. The recap is built on the device. Nothing leaves the device unless the user exports or shares it.
- **Export:** a video built on the device (Media3 Transformer) and still images of each card.
- **UI:** full-screen story cards in UI 27, `Immersive` timing between cards, tap and hold to pause.

---

## 9. Rovian App

Sections: Home, My Products, Settings, Reviews and Feedback (Rovian Voice) and Profile.

- **Product catalogue:** the same `catalog.json` the installer uses (section 11), so both always agree on what exists and what can be installed.
- **My Products:** Forma and Capture are the first real integrations: installed version, updates, and a link into each app's account settings. Every other product is listed as "Not integrated yet", with nothing pretended.
- **Rovian Voice:** reviews and feedback per product, stored against the signed-in Meditate user. Reviews show only what real users wrote. No ratings until there are real ratings.
- **Profile:** read from Meditate; edits go back to Meditate.

---

## 10. Vale storage on Base44

### 10.1 The problem

Vale was built on Lovable as a cloud drive with 1 TB per user on Lovable Cloud. The goal is for Rovian apps to use it. The Base44 account is below the Builder plan, so it has backend functions but no workflows and no GitHub integration.

### 10.2 What Base44 can and cannot do here

- It can hold the drive's **metadata** (files, folders, shares, quotas) and run its **API** as backend functions, which every plan now has.
- It cannot be the place where file bytes live for a 1 TB drive: its per-file caps (100 MB for video, 10 MB for most other files) are far too small, and its credit cost for uploads is not documented.

### 10.3 Design: Base44 is the brain, the bytes live elsewhere

| Part | Where | Why |
|---|---|---|
| Metadata: `Drive`, `Folder`, `File`, `Share`, `UploadSession`, `Quota` | Base44 entities in a new Base44 app "Vale" | Fits easily in the database quota; Base44's admin and data tools come free |
| API: create upload, finish upload, list, move, rename, delete, share, get download link | Base44 backend functions | On every plan |
| Who is calling | Each function checks the Meditate access token against Meditate's JWKS | One account across every app |
| File bytes | Vale's existing Lovable Cloud bucket (Supabase Storage, up to 5 GB per file, resumable) | The only option here that holds large videos in one piece. Cloudflare R2 is the alternative if Lovable Cloud's storage costs do not work |
| Upload and download | Signed, short-lived links made by a backend function with a storage key kept as a Base44 secret | The app never holds a storage key |
| Clean-up jobs (abandoned uploads, emptied trash) | A scheduled GitHub Actions job calling one backend function with a shared secret, plus lazy clean-up whenever a user's drive is read | Replaces Base44 workflows, which need Builder |
| Source control | Code written through the Base44 connector's file tools and mirrored to a GitHub repository from this workspace | Replaces Base44's GitHub integration, which needs Builder |

### 10.4 Quota

The 1 TB figure is a product promise, and storage at that size is paid storage. The quota number lives in the `Quota` entity and is enforced by the create-upload function. What can really be offered per user depends on the storage bill, which has to be checked in Lovable Cloud's billing before the number is shown to anyone.

### 10.5 Needed before building

- Connect the Lovable connector so Vale's existing code, bucket and settings can be read.
- Confirm Vale's storage bucket and its limits on the current Lovable plan.
- One measured test of whether Base44 backend function calls and secret reads cost integration credits.

---

## 11. Forma installer and the shared catalogue

### 11.1 Catalogue

One signed `rovian-catalog.json`, published as an asset on FORMA's releases and read by both the installer and the Rovian App.

```json
{
  "version": 1,
  "generated": "2026-12-10T12:00:00Z",
  "apps": [
    {
      "id": "forma",
      "name": "Rovian Forma",
      "required": true,
      "packages": {
        "windows": { "version": "…", "url": "…", "size": 0, "sha256": "…" },
        "android": { "version": "…", "url": "…", "size": 0, "sha256": "…" }
      }
    },
    { "id": "r3cket", "name": "R3cket", "status": { "windows": "coming_soon" } }
  ]
}
```

An app is selectable only when the catalogue has a package for the platform, with a URL, a size and a checksum. Everything else is "Coming soon" or "Not available on this device". Sizes shown in the installer come from the catalogue, never from guesses.

### 11.2 Release pipeline

- Each app's workflow publishes a versioned release with its package, a `SHA256SUMS` file and release notes.
- A workflow in FORMA collects the latest release of each app, builds the catalogue, signs it with an Ed25519 key held only in GitHub Actions secrets, and publishes it with the signature.
- The installer has the matching public key built in and refuses a catalogue whose signature does not match.
- Windows code signing (Authenticode) needs a certificate that is not available yet. Until there is one, SmartScreen will warn on first run, and the docs say so.

### 11.3 Windows: "Rovian Setup"

A small bootstrapper built with Compose Desktop, using the UI 27 module:

1. Reads and checks the signed catalogue.
2. Shows the six screens from the brief.
3. Downloads each selected package, showing real bytes received.
4. Checks every SHA-256 before running anything.
5. Runs each installer (Forma's MSI) and reports each real step.
6. Offers to launch Forma at the end.

### 11.4 Android: Forma's first run

The same six screens inside Forma's onboarding. Forma is already installed, so it is shown as installed. Selected apps are downloaded, checked against the catalogue's SHA-256 and handed to `PackageInstaller`. Android asks the user to confirm each install, and the progress screen says so. If the user has not allowed Forma to install apps, the screen takes them to the setting and explains why.

### 11.5 The installer animation

While installing, the icons of exactly the apps the user picked fall into the bottom of the window, bounce and roll, with soft shapes in the theme's colours. The headline crossfades between short, true messages about the current step. The progress line moves only with real progress. With reduced motion, the icons sit still in a row.
