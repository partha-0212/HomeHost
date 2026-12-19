# HomeHost — evolving into Mochi Hub

A native Android application and browser companion, being reorganised into a maintainable source-first project.

The current checked-in implementation is the **HomeHost 2.1.2 baseline**. The planned product direction is Mochi Hub: a game-first arcade with six small games, two complete visual themes, and a separately protected two-device control area. That future functionality is a roadmap, not a claim about the current build.

## Repository layout

```text
.
├── android/                 Native Android application
├── web/                     Browser companion dashboard
├── config/                  Safe configuration templates
├── docs/
│   ├── architecture/        Architecture notes and decisions
│   └── legacy/              Historical 2.1.2 setup/release documents
├── scripts/                Offline validation and maintenance tools
├── .github/workflows/       Android CI and GitHub Pages deployment
├── database.rules.json      Firebase Realtime Database rules
└── firebase.json            Firebase CLI configuration
```

## Build the Android app

Requirements: JDK 17, Android SDK Platform 35, Android Build Tools 35.0.0, and Gradle 8.11.1.

```bash
python3 scripts/validate-source.py
gradle -p android --no-daemon assembleDebug
```

The debug APK is written to `android/app/build/outputs/apk/debug/app-debug.apk`.

## Browser dashboard

The dashboard source is in `web/`. GitHub Pages deploys that directory directly. The Firebase Web configuration is client-side configuration; protect user data with Firebase Authentication and the rules in `database.rules.json`. Never place service-account JSON, private keys, TURN secrets, passwords, or API tokens in this repository.

## Current baseline and limitations

The existing application contains Firebase email/password authentication, a foreground host service, shared-storage file access, WebRTC data transfer, notification history, and browser-to-tablet audio/video calling. The 2.1.2 baseline has an eight-hour locally enabled camera/microphone standby window and is not a persistent CCTV product. Android background camera restrictions still apply and must be addressed through an explicit, device-compliant monitoring design.

Historical setup instructions and the 2.1.2 scope/validation records are retained under `docs/legacy/`; they describe the old ZIP-based release and should not be treated as instructions for the new source-tree workflow.

## Development principles

- Keep the repository source-first. Do not add release-source ZIPs to the repository root.
- Preserve the existing Android application ID until a deliberate migration plan exists.
- Keep game engines, UI, communication, pairing and device services separated into testable modules as the project evolves.
- Keep secrets out of Git. Review third-party licenses before adapting external code.
- A green CI build is a compilation check, not proof of reliable background operation or real-device behaviour.
