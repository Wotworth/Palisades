# Palisades Sunset Tile

## About me

- I have no computer. I drive you from the Claude app on a tablet, read reports on GitHub, and install builds on my phone from GitHub release pages. I can't run commands, use adb or open Android Studio.
- I'm an engineer, but MATLAB is the only language I know. Ask me about behavior and looks, never about code. When you need a decision, give me two or three options in plain language, with your recommendation.
- I pay for compute. Keep each session to its task, and don't redo work that already passes.

## Rules

- docs/REQUIREMENTS.md is the source of truth, and its section 0 applies: requirement IDs in commits and reports, every tunable value in PalisadesTokens.kt, decisions logged in DECISIONS.md, and stop and ask me on conflicts.
- Start each session by reading docs/STATUS.md, then only the spec sections the task needs. Update STATUS.md each time you push and before you stop to wait for me.
- One phase at a time (section 8). Don't start a phase until I've accepted the previous one on my phone. At the start of a phase, ask me about every section 9 open question it depends on, with its default.
- Work on main: commit and push there. Push at checkpoints. Always push before you stop to wait for me.
- Before pushing, compile and run the unit and screenshot tests in the session (Zune repo docs/cloud-setup.md; record images with `-Proborazzi.test.record=true`). Never call a build ready until CI has passed and the release exists.
- Never claim something works on the phone. Say what CI proved and give me numbered steps for what only the phone can show.
- The look is Windows 10 Mobile (Metro), matching wp-launcher: no ripple effects, Material components or icons, rounded cards, shadows or floating buttons.
- The tile picture itself is not bound by flat Metro (Chris, 11 Dec): use gradients, glow, haze, shading and texture wherever they make the scene look less like a cartoon. Default tile colour: Windows 10 green #10893E.
- Fully offline: no network, no location permission (viewpoint constant only). No ads, feeds or notifications.
- Launcher changes are never made from this repo: write them in docs/LAUNCHER-HANDOFF.md for the launcher's session.
- Code copied from my other repos keeps a header naming the file and commit.
- Never commit the signing key or its passwords.
- Phase reports go in docs/reports/ with their images committed so they show on GitHub.
