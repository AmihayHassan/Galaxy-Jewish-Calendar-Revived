# Notes for AI coding agents

Read [CONTRIBUTING.md](CONTRIBUTING.md) first; it is the single source of rules. The ones agents most often miss:

- Keep the docs true in the same change: retire "wanted/for now" text you fulfil, update `README.md` and `README.he.md` together, retake changed screenshots, update tests (`./gradlew testDebugUnitTest` runs unit and Robolectric UI tests with no phone; `tools/e2e/` only for what a real screen decides).
- Plain Java and plain Android Views, Hebrew RTL, fast animations through `ui/Motion.java`, clean room (no Samsung code, icons or strings).
- Do not push to `main`, tag, release, add dependencies, or touch signing or secrets. Only the maintainer reviews and merges.
- Never invent test results; say what you ran. No secrets or personal data in commits or screenshots.
