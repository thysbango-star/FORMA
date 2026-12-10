# UI 27 design system

Status: proposal for review. Nothing here is built yet. Date: 10 December 2026.

UI 27 is the shared visual and motion language for every Rovian app. It uses balanced 3D frosted glass: glass that has real depth but stays calm. It is not a skin. Every app takes its tokens and components from one shared module, so a change to a token changes every app at the same time.

Three rules carry over from Forma and do not change:

1. **No sharp corners.** Every surface, image, button, field and focus ring is rounded.
2. **Nothing expands before it is tapped.** No hover growth, no auto-expanding cards, no preview that opens itself.
3. **Never fake anything.** No invented numbers, progress, people, reviews or install options.

---

## 1. Typography

### 1.1 Typeface

**Roboto Flex** (variable) is the only typeface in every Rovian app. It is bundled with each app, never downloaded at runtime.

| Axis | Value |
|---|---|
| Weight (`wght`) | 400, 500, 600, 700, 800 only |
| Width (`wdth`) | 100 |
| Slant (`slnt`) | 0 |
| Grade (`GRAD`) | 0 |
| Optical size (`opsz`) | follows the text size, set automatically per style |

**Tabular numerals** (`tnum`) are on for any number that changes while you look at it: clocks, timers, counters, progress, file sizes, battery, download speed and prices that update. Static numbers in running text keep proportional figures.

What this replaces: Forma's system-font scale and Nebula's Manrope and Space Grotesk.

### 1.2 The 15 styles (`RovianTypography.kt`)

Size and line height in sp. Letter spacing in sp, inside the ranges the spec sets: display −0.5 to −0.25, headline −0.25 to 0, title 0, body 0 to 0.15, label 0.1 to 0.25.

| Style | Size / line | Weight | Letter spacing | Use |
|---|---|---|---|---|
| `displayLarge` | 57 / 64 | 700 | −0.50 | Home clock base, recap hero numbers |
| `displayMedium` | 45 / 52 | 700 | −0.40 | Installer greeting, story titles |
| `displaySmall` | 36 / 44 | 600 | −0.25 | Section heroes |
| `headlineLarge` | 32 / 40 | 600 | −0.25 | Screen titles |
| `headlineMedium` | 28 / 36 | 600 | −0.15 | Large panel titles |
| `headlineSmall` | 24 / 32 | 600 | 0 | Sheet titles |
| `titleLarge` | 22 / 28 | 600 | 0 | Card titles |
| `titleMedium` | 17 / 24 | 600 | 0 | List titles, widget titles |
| `titleSmall` | 15 / 20 | 600 | 0 | Group headers |
| `bodyLarge` | 17 / 24 | 400 | 0 | Main reading text |
| `bodyMedium` | 15 / 22 | 400 | 0.10 | Secondary text |
| `bodySmall` | 13 / 18 | 400 | 0.15 | Supporting lines |
| `labelLarge` | 15 / 20 | 500 | 0.10 | Buttons |
| `labelMedium` | 13 / 16 | 500 | 0.15 | Chips, tabs, tile labels |
| `labelSmall` | 11 / 14 | 500 | 0.25 | Small badges, captions on glass |

Weight 800 is not a style of its own. It is used only for numerals set very large: the home clock (from `displayLarge`, scaled up by the component) and the main number on a Frozen In Time card.

Labels are sentence case and never tracked capitals.

All text scales with the system font size up to 200%. Layouts reflow; they do not shrink text to fit.

---

## 2. Motion (`RovianMotion.kt`)

### 2.1 Durations

| Token | ms | Typical use |
|---|---|---|
| `Instant` | 100 | State flips, checkmarks |
| `Quick` | 160 | Small fades, chip selection |
| `Standard` | 240 | Most transitions |
| `Expressive` | 320 | Panels arriving |
| `Spatial` | 420 | Large spatial moves |
| `Immersive` | 500 | Full-screen story changes |

### 2.2 Easing

| Token | Curve | Use |
|---|---|---|
| `Standard` | cubic-bezier(0.2, 0, 0, 1) | Things moving on screen |
| `Enter` | cubic-bezier(0, 0, 0.2, 1) | Things arriving |
| `Exit` | cubic-bezier(0.4, 0, 1, 1) | Things leaving |
| `Linear` | linear | Progress, colour cycles, the generation box's light |

### 2.3 Springs

| Token | Damping ratio | Stiffness | Use |
|---|---|---|---|
| `Soft` | 0.90 | 350 | Panels, sheets, floating surfaces |
| `Standard` | 0.85 | 500 | Widgets, cards, drag release, grid snap |
| `Firm` | 0.95 | 700 | Buttons, toggles, small controls |

Forma's current named springs are retired onto these: `settle`, `rise` and `thread` become `Soft`; `land` and `round` become `Standard`; `snapSpring` becomes `Firm`. The bouncier feel of today's Forma (damping 0.55 to 0.6) goes away on purpose.

### 2.4 Named animations

| Moment | Spec |
|---|---|
| App open | 280 ms. Scale 0.94 to 1 with a fade. The wallpaper dims slightly behind it. |
| Floating panel | 320 ms. Rises 16 dp to 0 and scales 0.97 to 1 on the `Soft` spring. |
| Control Centre | 360 ms. Follows the finger. The screen behind scales to 0.985 and blurs progressively as the panel comes down. |
| Button press | Scales to 0.97 in 90 ms; returns in 180 ms. |
| Widget placement | The widget follows the finger, snaps to the grid on the `Standard` spring, and springs back to where it came from if the spot is not valid. |
| Shared elements | Photo thumbnail to detail. Widget preview to editor. |
| Theme change | 450 ms colour crossfade across every surface. No white or black frame at any point. |

### 2.5 Depth limits

- Tilt: 2° at most, anywhere.
- Wallpaper parallax: 6 dp at most.

### 2.6 Reduced motion

When the system's "remove animations" setting is on, or the user turns on Rovian's own reduced-motion option:

- Movement and scale become short fades (`Quick`, 160 ms).
- Tilt and parallax are off.
- Rolling digits change in place.
- The generation box stops moving and shows a still gradient.
- The installer's bouncing icons sit still in a row.

### 2.7 Performance target

60 frames a second or better on the test devices, with no dropped frames during the named animations. Checked on real hardware (see the test report).

---

## 3. Colour

Colours are semantic tokens. Screens never use a raw colour.

| Token | Role |
|---|---|
| `canvas` | The base behind everything when there is no wallpaper |
| `surface` | Solid panels |
| `surfaceGlass` | The tint inside frosted glass |
| `surfaceDeep` | Dark wells: the generation box base, media viewers |
| `onSurface`, `onSurfaceMuted`, `onSurfaceFaint` | Text and icons, three steps |
| `stroke` | 1 dp hairline on glass and cards |
| `highlight` | The light top edge of glass |
| `accent`, `onAccent` | One accent for actions, selection and focus |
| `positive`, `caution`, `critical` | Status only, never decoration |
| `focus` | Focus ring, always `accent` at full strength |
| `scrim` | Dimming behind sheets and expanded widgets |

Each theme defines these in light and dark. The accent comes from the user's choice or from the wallpaper. Text on any glass surface must reach 4.5:1 against the worst case behind it, which is why glass keeps a minimum tint.

---

## 4. Materials

Each material is made of the same four parts: **fill**, **border**, **highlight** and **shadow**. Each has a version without blur for devices that cannot blur, or when battery saver turns blur off.

| Material | Blur | Fill | Border | Highlight | Shadow | Without blur |
|---|---|---|---|---|---|---|
| **Frosted** | 28 dp | `surfaceGlass` at 62% (light) / 55% (dark) | `stroke` 1 dp | 1 dp top inner line, `highlight` at 40% | Soft, 24 dp blur, 6% | `surfaceGlass` at 92% |
| **Elevated** | 20 dp | `surfaceGlass` at 78% | `stroke` 1 dp | Top inner line at 30% | Two layers: 8 dp at 8% and 32 dp at 6% | `surface` at 100% |
| **Solid** | none | `surface` | `stroke` 1 dp | none | Soft, 12 dp at 5% | same |
| **Ambient** | 40 dp | `surfaceGlass` at 30% | none | none | none | `canvas` at 70% |

Where they go: Frosted for Control Centre tiles, widgets and floating panels; Elevated for sheets, menus and the installer window; Solid for settings lists and long reading; Ambient for large backgrounds behind content, such as a story or an album header.

Glass is never placed inside glass. A widget on a Frosted page uses a lighter border instead of another layer of blur.

---

## 5. Shape and space

### 5.1 Radii

| Token | dp | Use |
|---|---|---|
| `xs` | 8 | Chips, small badges |
| `sm` | 12 | Fields, small buttons |
| `md` | 18 | Buttons, list groups |
| `lg` | 28 | Cards, widgets, tiles |
| `xl` | 36 | Sheets, panels |
| `xxl` | 44 | Full-screen surfaces, the installer window |
| `full` | 50% | Pills, avatars |

Corners are continuous (squircle-like), not plain circular arcs. Compose has no built-in continuous corner, so `RovianShapes` provides one. Nested corners follow inner radius = outer radius − padding, so curves stay parallel.

### 5.2 Space

The existing 4 dp scale stays: 4, 8, 12, 16, 20, 24, 32, 40, 48, with 64 added for screen-level gaps. Touch targets are 48 dp or more on Android.

---

## 6. Icons: the Rovian app icon family

Ten icons, one construction: Forma, Capture, Rovian App, Nude Browser, Nebula, Rovian Defender, PassGate, Wave, Mood and Rovian Portal.

**Construction**

- A rounded square on a 1024 grid with a continuous corner of 28% of the side, matching the existing Rovian design system's glass icons.
- A base gradient from a lighter top-left to a deeper bottom-right in the app's own colour.
- A simple raised glyph in the middle, about 48% of the side, white or tinted, with a soft bevel and a small shadow beneath it.
- A specular highlight across the top third: a soft white sheen, never a hard edge.
- A faint inner shadow along the bottom edge for thickness.
- A ground shadow under the icon only where the icon sits on a surface (the installer, the Rovian App), not on the home screen.

**Theme variants:** default (full colour), dark (deeper base, brighter glyph), tinted (the glyph in the theme accent on a glass base) and clear (frosted base, white glyph).

**Animation is held back.** An icon moves only at a real event: a single sheen sweep when an install finishes, a short press scale on tap. No looping animation on a home screen.

The installer prototype carries a first draft of all ten.

---

## 7. Components

### 7.1 Generation box

Shown wherever AI is making something: an image, a wallpaper, a widget, a layout.

- **Size:** exactly the size and shape the user asked for. A 16:9 wallpaper request shows a 16:9 box; a 2 × 2 widget request shows a box the size of a 2 × 2 widget in its real place on the grid. The box is a stand-in for the result, so the result lands where the box was without a jump.
- **Colour follows the theme.** The base is `surfaceDeep`. Two or three soft light fields drift slowly across it: one in the accent, the others in neighbouring hues of the accent. A dark theme gets a deep base with brighter light; a light theme gets a softer base with gentler light.
- **Motion:** the light drifts on a 6 to 9 second loop with linear easing and heavy blur. Nothing spins, and there is no progress number unless the generator gives a real one.
- **Done:** the light fades out and the result fades in over 320 ms in the same frame.
- **Failed:** the light stops, the box keeps its size, and a short reason and a "Try again" action appear inside it.
- **Reduced motion:** a still gradient in the same colours with the word "Generating".

### 7.2 Widgets

- Size classes: small (2 × 2), medium (4 × 2), large (4 × 4) and tall (2 × 4).
- **Tap to expand:** the widget grows in place to its expanded view on the `Standard` spring. The other widgets dim to 60% and blur by 8 dp. Tapping outside, or back, returns it.
- **Live numbers roll.** When a value changes, each digit that changed rolls up or down to its new value over `Standard` (240 ms) with tabular figures, so the width never shifts.
- Placement follows section 2.4.
- On other launchers (Glance), the same widget shows its compact view with no blur, no rolling and tap-to-open only.

### 7.3 Rolling digits

A text component that animates only the digits that change. Each digit slides vertically inside a clip with the `Standard` easing; digits that do not change stay still. Used by widgets, the clock, the installer's size total and the recap counters.

### 7.4 Control Centre tiles

- Sizes 1 × 1, 2 × 1 and 2 × 2.
- Edit mode is entered by a long press or an Edit button, never by accident. Tiles can be moved and resized in edit mode only.
- Sliders (brightness, volume) follow the finger directly.

### 7.5 Buttons

- Primary: `accent` fill, `onAccent` label, `md` radius, `labelLarge`.
- Secondary: Frosted fill, `onSurface` label.
- Quiet: label only.
- One primary button per screen. Labels start with a verb.
- Every button has pressed, focused, disabled and loading states. Loading keeps the button's width.

### 7.6 Photo surfaces (Capture and Frozen In Time)

- Photos run edge to edge, with frosted pills sitting on them for labels and actions.
- Albums group by trip and by date, with a map and people when the user has turned those on.
- Frozen In Time cards are full-screen stories: one idea per card, one large number at most, set in heavy tabular numerals.

---

## 8. Accessibility

- Text contrast 4.5:1 or better on every material, checked on the no-blur version too.
- Touch targets 48 dp or more.
- Every icon-only control has a spoken label.
- Reduced motion and a reduced-transparency option (which swaps every glass material for its no-blur version) are both honoured.
- Focus is visible everywhere for keyboard and switch access, especially on Windows.
