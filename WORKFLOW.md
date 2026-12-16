# FirstCAM Studio: Workflow

Two workflows live here. **Part A** is how a creator shoots with the app. **Part B** is how the project is built.

---

## Part A: Shooting workflow (what the app guides)

### One-time setup per project

1. Create a project and name the set of videos it covers.
2. Pick a starting profile: Beginner, Intermediate or Pro.
3. Answer the AI's gear questions: lights, tripod, mic, window position.
4. Take 4 to 5 selfies from the planned shooting seat.
5. Review the AI plan: seat and lamp placement, background items to clear, camera settings.
6. Set up the room as the plan says, then run a test take.

### Every shooting session

1. Open the project. The app runs a 5-second light check and compares it to the plan.
2. If the light changed a lot, accept the quick re-plan.
3. Mount the phone on the tripod. If using the rear camera, open the preview address on a laptop and enter the PIN.
4. Check the overlay: face exposure bar, histogram, framing guide, battery, storage, heat.
5. Record. Settings stay locked for the whole take.
6. Read the take check. Keep it, or fix the named problem and re-shoot.
7. Record audio separately if not using the phone mic. Clap once at the start of each take so audio can be synced in the edit.
8. Label each take with its content so it is easy to find in the edit.

### Quality bar for a raw take

- Face exposed cleanly, no clipped highlights, no visible grain at normal viewing size.
- Steady white balance for the whole take.
- Background free of items the plan flagged.
- Focus stays on the face.
- Camera did not move.

---

## Part B: Development workflow

### Tools

- Android Studio for building, the emulator and device debugging.
- Claude Code as the dev AI inside the repo. Its rules are in [ROLE.md](ROLE.md).
- GitHub for the repo, issues, pull requests and the project board.
- Test on real phones. The emulator cannot show real camera behavior.

### Issues and the board

Every piece of work starts as a GitHub issue.

**Board columns:** Backlog, Ready, In progress, In review, Done.

**Labels**

| Group | Labels |
| --- | --- |
| Type | `feature`, `bug`, `research`, `docs`, `chore` |
| Area | `camera`, `metering`, `ai`, `projects`, `preview`, `check`, `ui`, `brand` |
| Phase | `phase-1` to `phase-5` |
| State | `blocked`, `needs-device-test` |

An issue is Ready when it has a clear goal, acceptance criteria and a phase label.

### Branches and pull requests

- `main` is always buildable. No direct commits.
- Branch names: `feature/<issue-number>-short-name`, `fix/<issue-number>-short-name`, `docs/<short-name>`.
- Keep pull requests small, one issue each, with `Closes #<number>` in the description.
- Every PR states what was tested and on which phone.

### Commits

Conventional Commits: `feat(camera): lock AWB before AE off`, `fix(preview): drop stale frames`, `docs: update PLAN phases`. Commits made by the dev AI end with a Co-Authored-By trailer.

### Definition of done

1. Builds with no new lint errors.
2. Unit tests pass for logic that does not need a camera (metering math, clamping, JSON validation, project storage).
3. For camera work: tried on at least one real phone, and on a second phone before the phase closes. The PR lists the phone model and Android version.
4. Falls back cleanly when the device lacks a capability.
5. Docs updated if behavior or scope changed.
6. No secrets, personal images or build output committed.

### Testing

| Level | What | When |
| --- | --- | --- |
| Unit | Metering math, setting clamping, schema validation, project and session storage | Every PR, in CI |
| Instrumented | Camera session setup, permissions, foreground service start | Before closing a phase, on a device |
| Manual shoot test | A short dark-room and a bright-room test with the checklist in Part A | Before each release |
| Test clips | A small set of known-bad clips (dark, noisy, out of focus, cluttered) for the take check | Phase 4 onward |

### CI (GitHub Actions)

On every PR: lint, unit tests, `assembleDebug`. On a version tag: build a release APK and attach it to a GitHub Release.

### Secrets and privacy

- `local.properties` holds `GEMINI_API_KEY` for development and is in `.gitignore`.
- Never commit keys, selfies or recorded video. Test clips in the repo must be synthetic or made by the owner with nobody else in frame.
- Release builds follow the key approach chosen in [PLAN.md](PLAN.md).

### Versioning and releases

Semantic versioning. `0.x` until the Play Store release. Release steps: update the changelog, tag, build, test on two phones, publish the GitHub Release, then upload to the Play Console internal track first.

Before any Play submission: targetSdk 36, a typed foreground service declaration, a privacy policy that covers selfies sent to Gemini, and the brand assets listed in [PLAN.md](PLAN.md).

### Working with the dev AI

1. Point it at an issue. It reads PLAN.md, ROLE.md and the issue first.
2. It asks before assuming when scope or device behavior is unclear.
3. It works on a branch and opens a small PR.
4. It says plainly what it tested and what it could not test. Camera behavior it has not run on a real phone is reported as untested.
