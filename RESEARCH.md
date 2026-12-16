# FirstCAM Studio: Research

Compiled 2026-12-16. Each finding says what the source states, then what it means for the app. Findings from official documentation are marked **Official**. A developer's blog or forum post is marked **Community** and carries less weight. Items at the end were not verified.

## R1. Google Play target API level (Official)

- New apps and app updates must target Android 16 (API 36) or higher to be submitted to Google Play, starting August 31, 2026.
- An extension request ran to November 1, 2026, which has passed.
- The page was last updated 2026-12-04. Check the status in Play Console before release.

**Implication.** targetSdk 36. minSdk 30 (Android 11) is allowed, since the rule is about target level.

Source: [Target API level requirements](https://developer.android.com/google/play/requirements/target-sdk)

## R2. CameraX 1.7.0 (Official)

- Latest stable is 1.7.0, released November 18, 2026.
- Camera2 interop is stable in 1.7.0, with `Camera2Interop.forUseCase()` and related functions.
- Video capture adds QHD (2560 x 1440) recording, codec MIME type control, and audio channel count and bitrate settings.
- Low Light Boost APIs exist (`CameraInfo#isLowLightBoostSupported`, `CameraControl#enableLowLightBoostAsync`), and Low Light Boost and Torch follow a "last setting wins" rule.
- The Camera2 `CONTROL_AE_MODE` list includes `ON_LOW_LIGHT_BOOST_BRIGHTNESS_PRIORITY`.

**Implication.** Build on CameraX with Camera2 interop for manual control. Offer Low Light Boost only where `isLowLightBoostSupported` is true. Only the first 100,000 characters of the release page were read.

Sources: [CameraX release notes](https://developer.android.com/jetpack/androidx/releases/camera?hl=en), [CaptureRequest reference](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest)

## R3. Camera2 exposure, white balance and flicker (Official)

- `CONTROL_AE_ANTIBANDING_MODE` is available on all devices, and a device may not support every option. With manual exposure on, this setting has no effect and the app must choose exposure times that avoid banding.
- `CONTROL_AE_LOCK` locks auto exposure to its latest values. It is available on all devices. Changing exposure compensation still adjusts exposure even when locked.
- `CONTROL_AWB_LOCK` is meaningful only when the white balance mode is AUTO. Some LEGACY devices cannot lock it.
- With AE mode OFF, white balance behavior is device dependent. The reference recommends setting AWB to OFF or locking AWB before turning AE off.
- Any AE ON mode overrides the app's exposure time, sensitivity and frame duration.
- `MANUAL_SENSOR` in the available capabilities means 3A algorithms can be bypassed.

**Implication.** Two control paths. Path 1 (any device): let AE settle, then lock AE and AWB. Path 2 (devices reporting `MANUAL_SENSOR`): set exposure time and ISO directly. In Path 2 the 1/50 s shutter rule for 50 Hz mains lights is the app's job, not the camera's. Lock AWB before turning AE off.

The pages for `SENSOR_SENSITIVITY` and `SENSOR_EXPOSURE_TIME` were not in the portion read, so their exact requirement wording is unverified.

Source: [CaptureRequest reference](https://developer.android.com/reference/android/hardware/camera2/CaptureRequest)

## R4. Manual exposure puts metering on the app (Community)

A CameraX developers forum question describes setting AE off with a fixed exposure time and ISO on a Pixel 3 XL. The poster found that a faster shutter makes the image dark, so ISO must be worked out per scene, and that recording dropped to about 30 fps in a high-speed session once AE was off. The thread has no replies.

**Implication.** Manual mode needs the app's own metering loop that targets face brightness. Test frame rate behavior on each device with AE off. This is one report on one phone, so treat it as a test case, not a rule.

Source: [Video capture with pro mode configuration](https://groups.google.com/a/android.com/g/camerax-developers/c/XoA75wa60No)

## R5. Gemini API: images, JSON output and limits (Official)

- Images can be sent inline as base64 or through the Files API. Inline data counts toward a 20 MB limit on the whole request, including text and system instructions.
- Supported image formats: PNG, JPEG, WEBP, HEIC, HEIF.
- Several images can go in one request.
- Structured JSON output can be combined with image input, using a JSON MIME type and a schema.
- Rate limits are counted in requests per minute, input tokens per minute and requests per day, and apply per project, not per API key. Daily quotas reset at midnight Pacific time.
- Tiers: Free, Tier 1 (billing linked), Tier 2 ($100 cumulative spend plus 3 days), Tier 3 ($1,000 plus 30 days). Exact per-model limits are shown in the AI Studio rate limit page. The docs page does not list free-tier numbers.

**Implication.** 4 to 5 selfies at about 1024 px fit comfortably in one request. Plan once per project and re-plan on demand. Keep the JSON schema strict. Look up current model names and limits in AI Studio when building.

Sources: [Image understanding](https://ai.google.dev/gemini-api/docs/image-understanding), [Rate limits](https://ai.google.dev/gemini-api/docs/rate-limits)

## R6. API keys in mobile apps (Official)

Firebase's AI Logic security checklist treats calling Gemini directly from mobile apps as workable only with layered protection:

1. Enforce Firebase App Check for all app versions (Play Integrity is a provider).
2. Restrict API keys by app (package name and SHA-1) and by allowed API.
3. Optionally require authenticated users.
4. Use server prompt templates so prompts are not in client code, where they "can be extracted using binary decompilation".
5. Enforce template-only mode once every feature uses templates.
6. Monitor usage, set per-user rate limits (default 100 requests per minute) and budget alerts.

The checklist says Firebase API keys identify a project and do not authorize access by themselves. A key created in Google AI Studio is a different thing, and this page does not cover it.

**Implication.** An AI Studio key in an APK is a risk and must not ship. For release choose Firebase AI Logic with App Check, a small backend, or bring-your-own-key. The checklist is a reason to prefer the first option for a public app. Whether Firebase AI Logic fully replaces the AI Studio key flow for this app is not verified.

Source: [Firebase AI Logic security checklist](https://firebase.google.com/docs/ai-logic/security-checklist)

## R7. Foreground services on Android 14 (Official)

- Apps targeting Android 14 must declare a foreground service type in the manifest, and the matching permission, or the service start throws an exception.
- Camera type: `android:foregroundServiceType="camera"`, permission `FOREGROUND_SERVICE_CAMERA`, constant `FOREGROUND_SERVICE_TYPE_CAMERA`. The `CAMERA` runtime permission must be granted first.
- Because `CAMERA` is a while-in-use permission, a camera foreground service generally cannot be started while the app is in the background.

**Implication.** Start recording and the preview server only from the visible app. Declare the type and permission. Add `microphone` too if the app ever records audio.

Source: [Foreground service types are required](https://developer.android.com/about/versions/14/changes/fgs-types-required)

## R8. Streaming the camera over wifi (Community)

One developer's write-up on a phone-as-camera app reports:

- MJPEG as a `multipart/x-mixed-replace` stream plays in any browser with no client code. Latency and bandwidth are worse than a video codec but acceptable on a same-room network.
- A slow viewer falls behind, so the server should always send the newest frame and drop old ones.
- H.264 through `MediaCodec` is the upgrade for lower latency or higher resolution.
- A typed foreground service is needed, and on Android 14 wrong declarations can throw exceptions, sometimes only on certain makers' phones.
- The article does not cover battery or heat.

**Implication.** Matches the plan: MJPEG first, newest-frame-only, H.264 later. Measure heat and battery ourselves.

Source: [Recording with the screen off, streaming over LAN](https://dev.to/superfunicular/recording-with-the-screen-off-streaming-over-lan-the-hard-parts-of-building-a-phone-as-camera-app-a70)

## Not verified yet

These need research or device testing before the related phase starts.

- How many phones in practice report `MANUAL_SENSOR`, and which have buggy manual modes.
- Which devices support Low Light Boost and how its video looks in a dim room.
- The right ISO cap and the brightness-change threshold for re-planning. These are tuned on device.
- Whether flicker appears at 1/50 s under common Indian LED bulbs and tube lights. Test with real lights.
- Current Gemini model names, image token costs and free-tier numbers. Read them in AI Studio when building.
- Selfie-segmentation options for background blur (a later phase).
- Google Play policy details for camera apps and for sending user images to a third-party API (privacy policy and Data safety form).
- Local-network behavior on routers with client isolation, and hotspot fallback.
- How CameraX 1.7.0 Camera2 interop interacts with video recording when exposure is manual.
