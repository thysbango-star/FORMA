# UI 27 motion review: making Rovian's animation feel alive

Date: 12 December 2026. Covers Forma and Nebula. Asked for because the animation, Nebula's especially, felt lifeless.

## What the references do

**Siri.** In iOS 18 Siri became a glowing light that wraps the screen edge, reacts to the sound of your voice, and leaves the app usable underneath. In iOS 27 it changed again: a dark Liquid Glass orb drops out of the Dynamic Island, pulses gently while it listens, shows a multicolour waveform that follows your speech in real time, shrinks into a "thinking" state, then opens into a dark translucent card for the answer.

**Apple's fluid-interface principles** (WWDC 2018, "Designing Fluid Interfaces"): respond on the same frame as the touch; let every animation be interrupted and redirected; when a finger lets go, the animation continues at the finger's speed; decide where a flick ends from where its momentum would carry it; stretch like rubber past a limit. Springs are the tool for all of this because they start from wherever things are and keep their velocity.

**Photos.** Pinching between grid sizes changes each photo's shape smoothly (square when small, its real shape when large), and only the photos at the edges cross-fade.

**Image Playground.** Its generation preview is a soft, shifting field of light rather than a spinner, which is what the generation-box reference video shows too.

## What made Rovian's motion feel lifeless

| Finding | Where | Why it reads as dead |
|---|---|---|
| Fixed-length tweens for spatial moves | Forma screen transitions; Nebula Edge open, close, orb size, side panel | A tween ignores where things are and how fast they're moving. Interrupt it and it jumps; it always takes the same time. |
| Critically damped "liquid" spring (damping 1.0) | Nebula Edge shapes and orb | Shapes stop exactly on target with no give. Liquid never does that. |
| Constant-speed loops | Nebula's edge light (46°/s), orb colour rotation, thinking breath (one sine) | The eye spots the loop at once; it looks like a screensaver, not something listening. |
| Nothing follows the finger | Forma (no drag-driven motion anywhere) | Panels play an animation after a tap instead of moving with the hand. |
| Light not tied to the voice | Nebula's edge light spun at the same speed whether you spoke or not | The assistant doesn't look like it's hearing you. |

## What changed in this update

**Forma (branch `ui27-m1`)**
- `RovianMotion.kt`: the UI 27 durations, curves and springs, plus fluid helpers: velocity hand-off, Apple's momentum projection, rubber band, and `organic()` waves for ambient motion that never visibly repeats.
- Screen transitions (Control Centre, App Library, Search, panels and sheets) are now springs, so they can be interrupted and keep their speed. Fades use the UI 27 Enter and Exit curves.
- A finger-tracked Control Centre panel (in the UI 27 lab): follows the finger 1:1, the screen behind scales to 0.985 and blurs, it stretches past the end, and a flick keeps its speed.
- Rolling digits, an expanding widget grid, the generation box and Nebula's listening orb, all in the lab.

**Nebula (branch `motion-fluid`)**
- Voice now follows iOS 27 Siri, not the iOS 18 edge glow: the live screen stays put, a dark Liquid Glass orb drops out of the camera cut-out like a bead of liquid, pulses with your voice while a multicolour waveform follows you, shrinks into a turning ring while Nebula thinks (with a running task's real progress round it), and opens into a dark frosted card sized to the answer. Tap outside or flick the card up to send it back into the cut-out. (`edge/NebulaVoice27.kt`)
- Circle to find still uses the screen edge, with the motion below.
- Shapes growing out of the edge overshoot a little and settle; anything returning to zero stays critically damped, so nothing dips past the edge.
- The screen takes a breath when Nebula is called: it shrinks a touch past 94 % and settles.
- The orb pops into being.
- The edge light flows faster when you speak louder and drifts on layered waves.
- The orb's breathing and colours drift on layered waves, with a soft liquid jiggle while you talk.

## Next, if approved

1. Make Forma's real Control Centre finger-tracked (the lab version shows how).
2. Search mode from iOS 27: swipe down on the cut-out for a floating "Search or Ask" field.
3. Photos-style pinch between grid sizes in Capture.
4. Move Nebula's other screens (notch, chat, settings) from tweens to springs, the same way as the Edge.

## Sources

- [The New Siri, iOS and iPadOS 27 review (MacStories)](https://www.macstories.net/stories/ios-and-ipados-27-review/5/)
- [New Apple Intelligence Siri looks different (9to5Mac)](https://9to5mac.com/2024/11/03/new-apple-intelligence-siri-looks-different-works-the-same/)
- [Designing Fluid Interfaces, WWDC 2018](https://developer.apple.com/videos/play/wwdc2018/803/)
- [Building Fluid Interfaces (Nathan Gitter)](https://medium.com/@nathangitter/building-fluid-interfaces-ios-swift-9732bb934bf5)
- [Photos pinch transitions in iOS 26](https://unsung.aresluna.org/they-had-the-simplest-task-in-the-world/)
