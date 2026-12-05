# Rovian Spatial — design foundation

Rovian Spatial is precise, restrained and calm. The screen is a composition of wallpaper, content and one
floating functional layer. It must look excellent with every effect switched off.

## Two layers

| Layer | What lives there | Material |
|---|---|---|
| Content | Wallpaper, widgets, icons, lists, text, photos | Solid: warm white, graphite, or the wallpaper itself |
| Floating | Dock shelf, quick controls, toolbars, menus, sheets | **Matted Glass**: satin, highly diffused, nearly opaque, 1 px light edge |

Text never sits on see-through glass. Matted Glass is never stacked on Matted Glass. No live blur: the
material is drawn as a tinted satin fill, so it costs nothing per frame.

## Colour

| Token | Graphite (dark) | Warm White (light) | Use |
|---|---|---|---|
| canvas | `#0E0F11` | `#EFEEEA` | wallpaper base |
| surface | `#17181B` | `#FFFFFF` | tiles, sheets, list groups |
| surface-2 | `#232428` | `#F4F3F0` | inactive controls, wells |
| ink | `#F2F2F0` | `#111113` | text, glyphs |
| ink-muted | 70 % ink | 62 % ink | secondary text |
| silver | `#8C8E94` | `#9A9A9E` | hairlines, disabled |
| accent | `#1769FF` Rovian Blue | `#1769FF` | one meaningful moment per screen |

Colour environments (Ocean Depths, Terracotta Dusk, Arctic Bloom, Aurora Blend, Sunset Drift, Ivory Taupe,
Violet Slab, Ember) are themes that bring their own wallpaper; the UI surfaces stay neutral on top.
Rovian Intelligence alone may use the iridescent edge (cream → lilac → ice blue) on its prompt field.

## Type

- UI: the system sans (SamsungOne / Roboto / Segoe UI), two weights per screen: 400 and 600.
- Display numbers (clocks, dates): a light condensed face, stacked, generous size, tabular.
- Scale: display 96 · title 28 · headline 17/600 · body 16 · callout 14 · caption 12 · label 11.
- No all-caps labels except the three-letter weekday on the date widget.

## Shape and space

- 4 pt grid; screen margin 24; icon cell 88; icon 72 (tile) or 32 glyph.
- Concentric corners: tile radius = 27 % of its size; sheet radius 36; a child inset by *p* gets radius − *p*.
- One shadow only: 0/2/10 at 6 % for tiles on light wallpapers. Dark mode uses no shadows.

## Icons

Default appearance is **Mono**: the app's own monochrome symbol (Android themed-icon layer, or its
foreground silhouette), ink on a surface tile in light themes, bare ink glyph with label in dark themes.
Original, Dark, Tinted, Glass and Spatial remain in Icon Studio.

## Home

Benchmarks: *v3 Warm White* (date widget + tile grid + tile dock) and *v3 Graphite* (stacked clock + glyph
grid with labels + Matted Glass shelf). Defaults leave the lower half of the wallpaper empty. A small
"Search" label above the dock opens search and Rovian Intelligence. Arrangements: Minimal, Classic,
Information, Spatial.

## Motion

One spring (stiffness 300, damping ratio 0.58) for things that respond to touch: press, popovers, menus,
folder open. Restrained ease (200–300 ms, ease-out in, ease-in out) for navigation and layout. Things come
into focus (opacity + 0.94→1 scale), never fly across the screen. Only transform and opacity animate.
Nothing animates while idle. Every animation is interruptible. Reduced motion → 120 ms fades.

## Components

- **Press**: compress to 0.96, spring back.
- **Menu / popover**: grows from its trigger (transform origin = trigger), lands a touch past, settles.
- **Dialog**: rises 0.92 → 1.
- **Search**: one quiet field; on typing, groups (Apps, Settings, Actions) appear with a 30 ms stagger.
- **Accordion / expanding rows**: siblings move to make room (animateContentSize), never overlap.
- **Toggles**: thumb snaps across.
- **Quick controls**: active = ink fill with inverted glyph; inactive = surface-2. Sliders are 52 pt tall.
- **Lists (settings, notifications)**: one solid group per section with hairline dividers; no card per row.
