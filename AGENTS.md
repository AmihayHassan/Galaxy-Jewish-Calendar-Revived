# Notes for AI coding agents

Read [CONTRIBUTING.md](CONTRIBUTING.md) first; it is the single source of rules. The ones agents most often miss:

- Keep the docs true in the same change: retire "wanted/for now" text you fulfil, update `README.md` and `README.he.md` together, retake changed screenshots, update tests (`./gradlew testDebugUnitTest lintDebug` runs unit and Robolectric UI tests and lint with no phone; `tools/e2e/` only for what a real screen decides).
- Plain Java and plain Android Views, Hebrew RTL, clean room (no Samsung code, icons or strings).
- **Anything visual follows [DESIGN.md](DESIGN.md)** (colours, type, spacing and the always-leave-enough-margin rule, motion, components, and the rule for card versus full page). Reuse `TopBar`, `Sheet`, `Widgets` and `Motion`; do not add a colour, radius or duration that is not in `ui/Colors.java` / `ui/Motion.java` and DESIGN.md, and keep DESIGN.md and those files in step. Every animation is ease in and out and goes through `Motion` (instant when the system removes animations).
- Ask for today's date or the time through `Today`, not `LocalDate.now()` / `LocalTime.now()`, so tests can set the clock.
- New behaviour gets a Robolectric test (extend `AppDriver`); check it fails when the fix is removed.
- Do not push to `main`, tag, release, add dependencies, or touch signing or secrets. Only the maintainer reviews and merges.
- Never invent test results; say what you ran. No secrets or personal data in commits or screenshots.
