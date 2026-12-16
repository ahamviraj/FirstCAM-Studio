# FirstCAM Studio: Plan

Last updated 2026-12-16. Facts marked (R#) are sourced in [RESEARCH.md](RESEARCH.md).

## 1. Goal

Help a solo creator record a good raw video the first time, in a small room, often at night. Raw quality means less fixing in the edit.

Biggest problems to solve, in order: dark or grainy video, messy background, inconsistent look between videos.

## 2. Scope

**Version 1**

- Own Android camera app with full control over exposure, white balance, focus, frame rate and stabilization where the device allows.
- Rear camera first, front camera fully supported. Tripod or stable recording is the default.
- Room scan from 4 to 5 selfies plus live light measurement.
- Gear profiles: Beginner, Intermediate, Pro.
- Gemini planning through structured JSON.
- Remote preview over local wifi.
- Post-take check.
- Multiple projects.

**Not in version 1:** web app, teaching mode, screen capture, audio processing, editing, automatic background blur.

**Targets:** minSdk 30 (Android 11), main testing on Android 14, targetSdk 36 because Google Play requires new apps and updates to target Android 16 (API 36) from August 31, 2026 (R1).

## 3. Projects

A **project** is a whole recording set: several videos with different content that share one setup. A user can have many projects, for example "Desk tutorials, bedroom" and "Weekend vlogs, balcony".

| Level | Holds | Changes |
| --- | --- | --- |
| Project | Name, location or room data, gear profile and owned gear, look preset, output format, the latest AI plan | Rarely. Re-planned when the room or gear changes. |
| Session | One sitting: date, time of day, a quick light check result | Each time the user shoots. |
| Take | A recorded file, the settings used, its check result, a content label | Each recording. |

Rules:

- Switching projects loads that project's plan and look preset. Nothing leaks between projects.
- Selfies are not kept. The project stores only derived data: measurements, the plan and the capability report.
- At the start of each session the app runs a 5-second light check. If brightness or color temperature differs from the plan by more than a set threshold (tuned on device), it offers a quick re-plan.
- Different content inside a project (for example tutorial vs. talking head) is a label on the take. If it needs different settings, the user adds a second look preset to the same project.

## 4. Architecture

Kotlin, Jetpack Compose, one Android module split into packages first, split into Gradle modules when it hurts.

| Package | Responsibility |
| --- | --- |
| `camera` | CameraX with Camera2 interop. Capability report, locks, manual control, recording. |
| `metering` | Brightness, color temperature and face-exposure measurement from frames. |
| `ai` | Gemini client, prompt building, JSON schema, response validation and clamping. |
| `projects` | Project, session and take storage (Room database), look presets. |
| `preview` | Local web server and MJPEG stream, PIN access. |
| `check` | Post-take frame sampling and verdicts. |
| `ui` | Compose screens, overlay, theme from the brand tokens. |

**Camera control.** The app reads each camera's capabilities first. With manual sensor support it sets exposure time and sensitivity itself and runs its own metering loop, because with auto exposure off the app must pick ISO for the shutter it wants (R4). Without it, the app lets auto exposure settle, then locks exposure and white balance (R3). Auto-exposure anti-banding has no effect when exposure is manual, so with manual exposure the app chooses a shutter time that avoids flicker under 50 Hz lights, about 1/50 s (R3). Low Light Boost is offered only where supported (R2).

**Recording service.** Recording and the preview server run in a foreground service of type `camera` with the `FOREGROUND_SERVICE_CAMERA` permission. A camera foreground service cannot be started from the background, so it starts only while the app is visible (R7).

**AI.** Gemini accepts several inline images and structured JSON output together. A whole request, with images and text, must stay under 20 MB inline (R5), so selfies are resized to about 1024 px on the long edge. The app never trusts the reply: every field is validated and clamped to the capability report.

**API key.** For development the key sits in `local.properties`. A key inside a public APK can be extracted, and Google's own checklist warns that prompts in client code can be recovered by decompiling (R6). Release builds use one of: Firebase AI Logic with App Check enforced and server prompt templates, a small backend that holds the key, or a bring-your-own-key setting. Decision is needed before Phase 5.

**Preview.** MJPEG over HTTP so any browser can show it with no client code. The server always sends the newest frame and drops stale ones. H.264 is the upgrade if latency is too high (R8).

## 5. Brand

Direction: minimal and clean. One accent color, lots of space, quiet type.

**Name and voice.** FirstCAM Studio. Short, direct sentences. No hype words. Tagline: "Get a clean first take."

**Logo.** Four corner brackets (a viewfinder) around a small filled circle (the lens). Wordmark: "FirstCAM" in semibold with "Studio" in regular weight, same size.

**App icon.** Adaptive icon, 108 dp canvas. Ink background layer. Foreground: the brackets and circle in the accent color, kept inside the central 66 dp safe circle. A separate monochrome layer for themed icons.

**Color tokens (proposed, validate contrast on device)**

| Token | Hex | Use |
| --- | --- | --- |
| Ink | #0F1115 | Dark background, text on light |
| Graphite | #1C1F26 | Dark surfaces |
| Mist | #E9EAEC | Dividers, disabled |
| Paper | #F7F7F5 | Light background |
| Light | #FFC247 | The one accent: exposure, focus, highlights |
| Rec | #E5484D | Recording state only |
| Good | #2FB171 | Take check passed |

**Type.** Inter for interface text. JetBrains Mono for numeric readouts (ISO, shutter, Kelvin). Both are open source under the SIL Open Font License.

**Assets to produce** (stored under `docs/brand/` and `app/src/main/res/`)

| Asset | Size or spec |
| --- | --- |
| Logo, light and dark | SVG |
| App icon | Adaptive: 108 dp foreground, background and monochrome layers |
| Play Store icon | 512 x 512 px PNG |
| Play feature graphic | 1024 x 500 px |
| Play screenshots | At least 2 phone screenshots, plan 6 |
| README banner | 1280 x 640 px |
| Ad and banner doodles | 1080 x 1080, 1080 x 1920 (story), 1200 x 628 |

**Doodle style for ads and banners.** Single-weight line drawings on a plain Paper or Ink background, one Light-colored highlight per image. Subjects: desk lamp, tripod, window, a face inside a framing bracket, a histogram bar, a dark room next to a lit room. No gradients, no stock photos.

## 6. Phases

| Phase | Deliverable | Done when |
| --- | --- | --- |
| 1. Camera core | Capability report, lock and manual controls with fallbacks, tripod recording, basic overlay | A 1080p30 take records with locked exposure and white balance on at least two phones |
| 2. Projects, scan and AI plan | Project storage, profiles and gear questions, selfie capture, Gemini JSON plan, clamped settings applied | In a dim room the app either exposes the face cleanly under the ISO cap or asks for more light |
| 3. Wifi preview | Foreground service, server, MJPEG stream, PIN, mirrored view with histogram | A laptop shows the framing within about half a second on home wifi |
| 4. Take check | Frame sampling, keep or re-shoot verdict with reason | Known-bad test clips (dark, noisy, out of focus, cluttered) are all flagged |
| 5. Release | Key handling for public builds, brand assets, README, license, Play listing | A clean install works on a phone that never ran a debug build |

## 7. Risks

| Risk | Handling |
| --- | --- |
| Manual control differs across phones and some report it but behave badly | Capability report plus on-device test matrix, auto-lock fallback always available |
| Heat and battery drain while recording plus streaming | Low-resolution preview, preview off by default, heat warning in the overlay |
| Gemini latency, limits or cost. Limits apply per project and depend on tier (R5) | Plan once per project and per re-plan, not per frame. Cache the plan. Real-time checks stay on device |
| Public key extraction | See API key above |
| Selfies leaving the phone | Say so before the first scan, resize, delete caches, no identification of people |

## 8. Open questions

- Which phones are the first and second test devices?
- Output shape: 16:9, 9:16 or both? Which editor?
- Add a clap or flash marker to sync separate audio?
- Which release key approach: Firebase AI Logic, backend, or bring-your-own-key?
- Is automatic background blur wanted before version 1.0?
