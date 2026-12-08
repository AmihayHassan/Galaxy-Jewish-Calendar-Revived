---
version: alpha
name: Galaxy Jewish Calendar Revived
description: Dark, calm, high-contrast Hebrew (right-to-left) calendar for Android, made for weak eyesight. Plain Android Views, no UI library.
colors:
  background: "#0D0F14"
  bar: "#1C2029"
  card: "#161A22"
  divider: "#2A2E38"
  text: "#FFFFFF"
  text-secondary: "#A3A3A3"
  text-muted: "#C3C8D2"
  disabled-text: "#AAB1BE"
  accent: "#8FC1FF"
  on-accent: "#0B1B33"
  selected: "#1F4E8C"
  today: "#1B2A44"
  friday: "#14AAF9"
  saturday: "#E34C23"
  danger: "#FF8A80"
  error: "#FFB4AB"
  edge: "#3D424D"
  button-quiet: "#2A3442"
typography:
  title:
    fontFamily: sans-serif-medium
    fontSize: 20px
    fontWeight: 700
  body:
    fontFamily: sans-serif
    fontSize: 17px
  secondary:
    fontFamily: sans-serif
    fontSize: 14px
  button:
    fontFamily: sans-serif-medium
    fontSize: 16px
    fontWeight: 700
  time:
    fontFamily: sans-serif-medium
    fontSize: 20px
    fontFeature: "tnum"
rounded:
  handle: 2px
  card: 12px
  pill: 24px
  sheet: 28px
spacing:
  xs: 4px
  sm: 8px
  md: 12px
  lg: 16px
  xl: 20px
  xxl: 24px
motion:
  control:
    duration: 200ms
    timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"
  card-in:
    duration: 260ms
    timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"
  screen-out:
    duration: 200ms
    timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"
  press:
    duration: 80ms
    timingFunction: "cubic-bezier(0.4, 0, 0.2, 1)"
components:
  top-bar:
    backgroundColor: "{colors.bar}"
    textColor: "{colors.text}"
    typography: "{typography.title}"
    height: 56px
  top-bar-icon:
    size: 48px
    rounded: "{rounded.pill}"
  sheet:
    backgroundColor: "{colors.card}"
    rounded: "{rounded.sheet}"
  button-primary:
    backgroundColor: "{colors.accent}"
    textColor: "{colors.on-accent}"
    typography: "{typography.button}"
    rounded: "{rounded.pill}"
    height: 56px
  button-close:
    backgroundColor: "{colors.button-quiet}"
    textColor: "{colors.text}"
    typography: "{typography.button}"
    rounded: "{rounded.pill}"
    height: 48px
---

## Overview

A calm, dark, high-contrast calendar for people who do not see well. Nothing flashes, nothing is faint, every target is large. The app is Hebrew and always right to left; the start of a line is the right edge. It follows the system font, so the typography tokens name Android system families, not a bundled font.

The source of truth in code is `ui/Colors.java`, `ui/Motion.java`, `ui/Ui.java`, `ui/Widgets.java` and `ui/TopBar.java`. This file lists the main values and rules; when you change one, update the other in the same commit. Do not put a new colour, duration or radius in a screen: add it to those files first.

## Colors

- **background / bar / card:** three dark steps. Pages sit on `background`, the title bar of a page is `bar`, cards and sheets are `card`.
- **text** is pure white; **text-secondary** and **text-muted** are for captions. Nothing smaller than 14 sp is lighter than `text-secondary`. Past rows are only slightly dimmed (85 % opacity), never faded out.
- **accent** is the one interactive colour (selected rings, primary buttons, the "now" line). **selected** and **today** are fills behind a day.
- **friday / saturday** are the weekday blue and red. **danger** and **error** are for delete and validation only.
- State is never colour alone: switches carry a check mark, options a check, errors a sentence.

## Typography

System font. Title 20 sp bold, body 17 sp, secondary 14 sp, button 16 sp bold, times use tabular figures so columns line up. Text follows the user's font scale; layouts must still work at 130 % and above.

## Layout

Spacing steps are 4, 8, 12, 16, 20, 24 dp. Touch targets are at least 48 dp. A page body has 12 to 16 dp side padding, a card 20 dp. Every title bar is 56 dp high.

**Leave enough margin, always.** Nothing touches an edge, a line or a neighbour. Inside a card: at least 14 dp of padding on every side, and 10 to 14 dp above and below a separating line. Between a card and what is around it: 12 dp. Between groups (a date block and a card, a card and a list): 16 dp. Text next to a line or a box edge gets at least 8 dp. When unsure, give more room, not less; a design that looks tight or "broken" is fixed with space, not by shrinking text. Check every new screen at a large font size too.

## Elevation & Depth

Flat. Depth comes from the three background steps and from a dark scrim (55 % black) behind a card. No shadows on content.

## Shapes

Cards and sheets have a 28 dp rounded top and a small drag handle. Buttons are pills (fully rounded). List rows and tinted time rows use 12 dp.

## Motion & Micro-interaction

One curve for moves: ease in and out (`FAST_OUT_SLOW_IN`, cubic-bezier 0.4, 0, 0.2, 1). Never linear, never a bounce. The exceptions are things that appear (they fade in with `LINEAR_OUT_SLOW_IN`: the grid, the today button, the message bar) and a released swipe, which settles with a soft deceleration (`SETTLE`, no overshoot). Durations live in `ui/Motion.java`:

- controls (switch, option mark, the picker's segmented thumb) 200 ms, the small calendar switch on the home screen 140 ms; a card or page arriving 260 ms; leaving 200 ms; a card closing 150 ms; a button press 80 ms.
- Only what changed moves. Unchanged parts stay perfectly still (no whole-card flicker): fade an old picture out over the finished new one, or slide the part that differs.
- Direction means something: finger right = forward, the next day or item arrives from the left. A page rises from the bottom, a card rises from the bottom, both close downward.
- Lines that appear (an error message) grow and fade; they never pop.
- Every animation asks `Motion.enabled(context)` and is an instant change when the system "remove animations" setting is on. Hand-written timers must check it too.

## Voice & Content Strategy

Hebrew, short, plain words. A button says what it does ("שמירה", "מחיקה", "סגירה"). Errors say what to fix. No exclamation marks, no jargon.

## Components

- **Title bar (`TopBar`):** 56 dp. A round 48 dp button at the start (right): back arrow on a page you navigate to, X on a form or card you leave. Then the title (20 sp bold). Optional actions at the end. Pages use the filled `bar` colour, cards the same bar without the fill. Never build a title bar by hand.
- **Card (`Sheet`):** for glancing, reading or picking one value: no typing, no card on top of a card, nothing lost when dismissed. Pull down on the title or the top of the list, tap outside, the back gesture, the X, or the wide "סגירה" button at the bottom (thumb reach) all close it. Content that scrolls uses `Sheet.header()` for a fixed title.
- **Full page:** for typing, several fields, unsaved changes, a live preview or a long scroll: the event form and settings. The form rises from the bottom like a card; settings slides in. Pages are closed only by their button or back, never by a gesture that could throw typed text away; a form with changes asks first.
- **Collapsible detail card:** secondary details (the place card on the times card: coordinates and elevation) start collapsed behind one tappable row of at least 64 dp with a chevron at the end. Opening grows the height and fades the content (`Motion.reveal`) while the chevron turns 180°; the choice is kept while the app runs. TalkBack gets "מכווץ"/"מורחב", expand and collapse actions, and the details read as one block in full words.
- **Primary button:** accent pill, 56 dp, one per screen. **Quiet button:** `button-quiet` pill, 48 dp.

## Do's and Don'ts

- Do reuse `TopBar`, `Sheet`, `Widgets`, `Motion` and the tokens above.
- Do add a Robolectric test (`app/src/test/.../ui/`) for new behaviour, and check it fails when the fix is removed.
- Do keep touch targets at 48 dp and give every control a TalkBack description.
- Do leave generous margins (see Layout). Separating lines use the `edge` colour so they can be seen, never `divider` on a card.
- Don't add AppCompat, Material, Compose or another UI library.
- Don't use a colour, radius or duration that is not in those files.
- Don't animate with linear or bouncy curves, and don't animate whole unchanged areas.
- Don't put typing, or an unsaved form, inside a card.
