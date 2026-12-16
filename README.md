<p align="center">
  <img src="docs/brand/banner.png" alt="FirstCAM Studio" width="100%">
</p>

# FirstCAM Studio

**Get a clean first take.**

FirstCAM Studio is an Android camera app for solo creators. It scans your room, asks what gear you own, and uses Gemini to choose camera settings that the app then locks, so the raw video you record is already good and easy to edit.

> **Status: planning.** There is no code yet. The design lives in [PLAN.md](PLAN.md). Nothing below is released.

## What it does

- **Room scan.** Take 4 to 5 selfies from your shooting seat. The app also measures brightness and color temperature from the live camera feed.
- **Gear profiles.** Beginner (no gear, window light and home lamps), Intermediate (basic gear) or Pro (advanced gear). The AI asks what you actually own and adapts.
- **AI plan.** Gemini suggests where to sit, where to put the lamp, what to clear from the background, and the camera settings. The app clamps every value to what your phone supports.
- **Locked recording.** Exposure, white balance and focus are locked before you record, so the picture does not pulse or hunt. Tripod-first.
- **Rear camera with a remote preview.** The rear camera faces away from you, so the app serves a live mirrored preview to any browser on your wifi.
- **Take check.** After each take the app flags clipped highlights, grain, focus drift and a messy background, and tells you to keep or re-shoot.
- **Projects.** A project is a whole recording set of different videos that share one setup (room, gear, look). Switch between projects and each loads its own plan.

## What it does not do (yet)

Record or monitor your computer screen, edit video, process audio, or teach camera theory. Audio is recorded separately (external mic or a second phone).

## Requirements

- Android 14 recommended, Android 11 (API 30) minimum.
- Any phone. The app reads what the camera supports and adapts. Phones with full manual control get the most precise results.
- A Gemini API key for the AI plan (see [Setup](#setup)).

## Setup

The app is not buildable yet. The planned developer setup:

1. Install Android Studio and clone this repo.
2. Create a Gemini API key in [Google AI Studio](https://aistudio.google.com/).
3. Add `GEMINI_API_KEY=...` to `local.properties`. This file is git-ignored. Never commit a key.
4. Build and run the `debug` variant on a phone.

Public releases will not ship a key inside the APK. See the key handling notes in [PLAN.md](PLAN.md) and [RESEARCH.md](RESEARCH.md).

## Privacy

Selfies are sent to Google's Gemini API to build the plan, and the app says so before the first scan. Cached copies are deleted after the plan is built. The app does not identify people and does not use analytics.

## Docs

| File | What it holds |
| --- | --- |
| [PLAN.md](PLAN.md) | Product scope, architecture, brand, phases |
| [WORKFLOW.md](WORKFLOW.md) | The shooting workflow and the development workflow |
| [ROLE.md](ROLE.md) | Rules for the dev AI, and the in-app Gemini coach persona |
| [RESEARCH.md](RESEARCH.md) | Sourced technical findings and what is still unverified |

## Contributing

Work happens through GitHub issues, branches and pull requests. Read [WORKFLOW.md](WORKFLOW.md) first.

## License

Apache License 2.0. See `LICENSE`.
