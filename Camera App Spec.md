# Shoot Coach: Android camera app spec

Dec 16, 2026 · @CAVY

Shoot Coach is an Android camera app that scans your room, learns what gear you own, and lets Gemini choose camera settings that the app locks for a clean, low-grain raw take.

## Scope

Version 1 controls the phone camera only. The computer screen is recorded separately and the app never sees it.

- **In:** room scan from 4 to 5 selfies, gear questions, AI-chosen settings, a locked-settings recording, a post-take check, and a rear-camera preview over local wifi.
- **Out for now:** teaching mode, the web app, screen capture, audio processing and editing.
- **Devices:** Android 14 first, Android 11 as the minimum. No fixed phone model, so the app reads what each camera supports and adapts.
- **Audio:** recorded separately with an external mic or a second phone. The app still supports phone, USB and wireless mics.
- **Release:** personal use first, then GitHub, then the Play Store.

## Gear profiles

The user picks a starting profile, then answers a few AI-guided questions about the lights and gear they actually own. The answers refine the profile, and the app auto-sets everything from it. The user can override any value.

| Profile | Assumed gear | What the AI optimizes for |
| --- | --- | --- |
| Beginner | No gear. Window light and ordinary home bulbs or lamps. | Placing the desk and lamp, avoiding mixed colors, keeping ISO low enough to avoid grain. |
| Intermediate | Basic gear such as a ring light, a tripod, a small LED panel. | Light placement and power, white balance matched to the lights, a clean background. |
| Pro | Advanced gear such as softboxes, key and fill lights, an external mic. | Fine exposure targets, flat or log-like looks where the phone allows, consistency between videos. |

## Shoot flow

Every session follows the same six steps, and a returning user can skip straight to step 4 with the saved plan.

1. **Profile and gear.** First launch only: pick a profile, then answer the AI's questions about lights, tripod and mic.
2. **Device check.** The app reads the camera's supported ranges (ISO, shutter, focus, white balance, frame rates, stabilization) and saves them as a capability report.
3. **Room scan.** The user takes 4 to 5 selfies from the planned seat. The app also reads brightness and color temperature from the live frame.
4. **AI plan.** Gemini returns a plan: where to sit, where to put the lamp, what to clear from the background, and the camera settings. The app clamps every setting to what the device supports.
5. **Locked recording.** Exposure, white balance and focus are locked before recording, so the picture does not pulse or hunt. The overlay shows a face-exposure bar, a histogram, a framing guide and battery, storage and heat warnings.
6. **Take check.** After each take the app samples frames and flags clipped highlights, grain, focus drift and a cluttered background, then suggests keep or re-shoot with the reason.

## Camera control

The app uses CameraX with Camera2 interop. At startup it reads each camera's hardware level and manual-sensor support, then picks the strongest control path the phone allows. Gemini only ever proposes values; the app clamps them to the saved capability report.

| Setting | Default rule | Fallback if the phone lacks manual control |
| --- | --- | --- |
| Lens | Main rear lens. Ultra-wide and telephoto lenses are weaker in low light. | Front camera with the same rules. |
| Resolution and frame rate | 1080p at 30 fps. 4K only if supported and heat and storage allow. | Highest supported mode at 30 fps. |
| Shutter | About 1/50 s, which avoids flicker from 50 Hz mains lights in India. | Auto exposure with the anti-banding mode set to 50 Hz. |
| ISO | Lowest value that still exposes the face correctly. Starting cap around 800, tuned per phone during the scan. | Exposure compensation plus exposure lock. |
| White balance | Measured from the scene, then locked. Warns when window and bulb light mix. | Auto white balance lock. |
| Focus | Autofocus on the face, then locked for the take. | Tap-to-focus plus focus lock. |
| Stabilization | Off on a tripod to avoid cropping and wobble. On for handheld. | Whatever the device offers. |

**Low-light rule.** Android 15 adds a Low Light Boost mode that can brighten video, but only on supported devices, so the app offers it as an option and cannot rely on it. The reliable fix for a dark room is more light, not higher ISO. When the scan shows the face is underexposed at the ISO cap, the app stops and tells the user where to add or move a lamp instead of recording a grainy take.

**Messy background.** Gemini flags clutter in the selfies and names what to remove or which angle to change. Automatic background blur is a later phase.

## Gemini planning

The app calls a multimodal Gemini model through Google AI Studio with an API key. It asks for structured JSON output so the reply can be parsed and validated instead of read as free text. Pick the current model name and check the free-tier limits in the AI Studio docs when building.

**Sent to the model:** 4 to 5 selfies resized to about 1024 px on the long edge, the capability report, the profile and gear answers, measured brightness and color temperature, and the 50 Hz mains setting.

**Returned by the model:** room problems, seat and lamp placement advice, background clutter to remove, and a settings proposal. The app validates every field and clamps each value to what the device supports.

```json
{
  "needs_more_light": false,
  "placement": "Face the window, lamp behind the camera on the left",
  "background": ["clear the shelf on the right", "move the cable bundle"],
  "settings": {
    "fps": 30,
    "shutter_s": 0.02,
    "iso_max": 800,
    "ev_bias": 0.3,
    "wb_kelvin": 4500,
    "stabilization": "off"
  }
}
```

**API key.** For personal use the key sits in the app's local configuration, never in the repository. A key shipped inside a public APK can be extracted, so the Play Store version should either let each user enter their own key or route calls through Firebase AI Logic with App Check enforced, or use a small backend that holds the key.

**Privacy.** Selfies leave the phone for Google's API. The app says so before the first scan and deletes its cached copies after the plan is built.

## Rear camera preview over wifi

The rear camera faces away from the screen, so the user cannot see their own framing. The app runs a small web server on the phone, and any laptop or tablet on the same wifi opens its address in a browser to see a live mirrored preview with the histogram, exposure bar and framing guide.

- **Transport:** MJPEG over HTTP first. It is simple and works in every browser. WebRTC is a later upgrade if latency is too high.
- **Preview stream:** a downscaled copy of about 720p at 15 to 24 fps, encoded on a background thread, so recording quality is untouched and heat stays low.
- **Access:** the address and a short PIN appear on the phone. The server accepts only requests with the PIN, runs only inside the app, and stops when the app closes.
- **Network:** works on any shared wifi. With no router, one device can run a hotspot and the other joins it.
- **Tripod mode:** the default for this setup. The app keeps the screen awake, disables stabilization, and warns if the phone moves during a take.

## Build phases and open questions

Phase 1 comes first because every later phase depends on reliable locked-settings recording across different phones.

| Phase | Deliverable | Done when |
| --- | --- | --- |
| 1. Camera core | Capability report, manual and lock controls with fallbacks, tripod recording, basic overlay | A 1080p30 take records with locked exposure and white balance on at least two phones |
| 2. Room scan and AI plan | Profiles and gear questions, selfie capture, Gemini JSON plan, clamped settings applied automatically | In a dim room the app either exposes the face cleanly under the ISO cap or asks for more light |
| 3. Wifi preview | On-phone server, MJPEG preview, PIN, mirrored view with histogram | A laptop shows the framing within about half a second on home wifi |
| 4. Take check | Frame sampling and keep or re-shoot verdict with a reason | Known-bad test clips (dark, noisy, out of focus) are all flagged |
| 5. Release | Key handling for public builds, README, GitHub repo, Play Store listing | A clean install works on a phone that has never run a debug build |

**Open questions**

- [ ] Which phone is the first test device, and is a second, older phone available for fallback testing?
- [ ] Output shape: 16:9 for YouTube, 9:16 for Shorts and Reels, or both?
- [ ] Which editor do you use, and do you want a clap or flash marker to sync separate audio?
- [ ] Should automatic background blur be in version 1 or wait for a later phase?
- [ ] What is the app called?
