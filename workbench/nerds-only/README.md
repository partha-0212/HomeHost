# Nerds Only access-gate workbench

This is a self-contained Android workbench for the first slice of the future Nerds Only area. It is deliberately separate from the production HomeHost Android project so it can be reviewed, tested, changed, and later merged without repeatedly disturbing the arcade or ordinary Settings.

## Current scope

1. An ordinary-looking **Nerds Only** row at the bottom of a representative Settings screen.
2. A centered six-digit access prompt. The normal Settings screen remains visible behind a translucent dim layer.
3. The prompt says the area is reserved for developers and beta testers.
4. A successful code launches a short forward-facing warp-drive animation: a central vanishing point, star trails accelerating outward past the viewer.
5. The next screen asks the user to choose **J.A.R.V.I.S.** or **Mochi Mode**.
6. The selection is saved locally. The preview then returns to Settings and reports the selected name.

**The work intentionally stops after choosing a theme.** No device controls, messages, files, camera UI, pairing pages, diagnostics pages, theme interiors, or live HomeHost Settings integration are included yet.

## Folder layout

```text
workbench/nerds-only/
├── settings.gradle.kts
├── build.gradle.kts
├── gradle.properties
├── feature/                         # reusable Android library module
│   ├── build.gradle.kts
│   └── src/
│       ├── main/java/com/homehost/nerdsonly/
│       │   ├── NerdsOnlyAccess.java
│       │   ├── AccessCodeDialog.java
│       │   ├── PinVerifier.java
│       │   ├── PinAttemptLimiter.java
│       │   ├── WarpDriveDialog.java
│       │   ├── WarpDriveView.java
│       │   ├── ThemeChoiceDialog.java
│       │   ├── NerdsOnlyTheme.java
│       │   └── ThemePreferenceStore.java
│       └── test/java/.../PinVerifierTest.java
├── preview/                         # disposable Settings-like preview app
│   └── src/main/java/.../WorkbenchActivity.java
└── tools/setup_pin.py               # provisions a private local PIN verifier
```

The reusable feature is in `feature/`; `preview/` is only a harness for reviewing the screen flow. The workbench has its own Gradle settings and does not change `android/settings.gradle.kts`.

## Configure a private six-digit code

No default PIN is shipped. The source repository contains neither a plaintext PIN nor a usable access-code hash.

Run:

```bash
python3 workbench/nerds-only/tools/setup_pin.py
```

The script asks for a six-digit numeric PIN twice, creates a random salt, derives a PBKDF2-HMAC-SHA256 verifier with 210,000 iterations, and writes only the salt and verifier to your user-level `~/.gradle/gradle.properties`. It does not write the PIN itself. You can choose another properties-file path with `--path`.

The preview build reads these private Gradle properties:

- `nerdsOnlyPinSalt`
- `nerdsOnlyPinHash`

For CI, provide the corresponding environment variables `NERDS_ONLY_PIN_SALT` and `NERDS_ONLY_PIN_HASH` from GitHub Actions secrets. Never put the PIN, salt, or verifier in a tracked file.

Without these values, the preview fails closed: the prompt still appears, but a code cannot be accepted and the user sees that this build has not been provisioned.

## Build and test the workbench

The repo CI uses Gradle 8.11.1, JDK 17, Android SDK Platform 35 and Build Tools 35.0.0.

```bash
gradle -p workbench/nerds-only --no-daemon \
  :feature:testDebugUnitTest \
  :feature:assembleDebug \
  :preview:compileDebugJavaWithJavac
```

To install the isolated preview on a device after configuring the private PIN:

```bash
gradle -p workbench/nerds-only --no-daemon :preview:assembleDebug
```

Preview APK output:
`workbench/nerds-only/preview/build/outputs/apk/debug/preview-debug.apk`

That APK is a disposable UI harness, **not** the merged HomeHost release APK. The separate release/build workflow requested for the eventual combined project is intentionally deferred until the workbench feature is integrated and the rest of the app is ready.

## Access-code model and limitations

The PIN is never embedded in source control. The app derives a PBKDF2 verifier at build configuration time; the verifier is not a plaintext password. Five consecutive incorrect attempts trigger a 30-second local cooldown.

This is a **developer/beta convenience gate**, not strong authentication. A verifier embedded in an APK can be extracted and a six-digit space can be brute-forced by a determined attacker. Do not treat this screen as the security boundary for camera, microphone, storage, messages, file transfer, calls, or remote-device actions. Every future sensitive capability must also enforce account authorization, device-side checks, and real Android permission/service state. For wider beta or production distribution, use a server-backed tester entitlement or authenticated allowlist instead of one shared local PIN.

## Theme name

The cute option is named **Mochi Mode**. It is original to this product's existing Mochi mascot identity rather than reusing the Bubu & Dudu characters or their brand. This work only stores the user's selection; the two complete themes are later milestones.

## Integration handoff

See [INTEGRATION.md](INTEGRATION.md) for the exact later steps to add the feature library to `android/`, connect the existing Settings row, and inject private build configuration. Do not copy the preview app into the production project.
