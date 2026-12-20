# Mochi Hub audio assets

This directory separates preserved source/staging material from the files the Android app actually plays.

## Runtime audio

The public arcade uses `MochiAudioController` and the selected runtime assets below:

- **33 PlinkFX OGG effects** by Maximilian Feix, CC0 1.0: 12 shared Soft Arcade UI cues and event-specific effects for all six games. The complete upstream library is not bundled.
- **Six distinct game soundtracks**, one source/creator per game, each mapped to its own playable route.
- **One original Mochi startup puff WAV**, separate from the PlinkFX set.

See [runtime-sfx/manifest.json](runtime-sfx/manifest.json), [runtime-manifest.json](runtime-manifest.json), and [music/manifest.json](music/manifest.json) for exact asset paths, provenance, licence, hashes and technical metadata.

## Preserved source and reference libraries

`SFX-Library-CC0.zip` is the original Mochi Hub procedural collection of 70 short mono 24 kHz / 16-bit WAV assets. It includes candidate Soft Arcade, Cute Mode, J.A.R.V.I.S., loading, game and Nerds Only effects. The ZIP is a source/staging archive; it is not loaded directly by the application. The original assets are dedicated under CC0 1.0; see [LICENSE-CC0-1.0.md](LICENSE-CC0-1.0.md).

The first-pass 15 game-specific procedural WAV extracts under [games/](games/) remain preserved for reference and provenance. They are not a second runtime playback family.

## Sound identity boundaries

- **Soft Arcade:** short, restrained everyday taps, selects, toggles, navigation, confirmation and success.
- **Cute Mode:** a separate warm, rounded sound identity for the later Nerds Only theme.
- **J.A.R.V.I.S.:** a separate restrained electronic sound identity for the later Nerds Only theme.
- **Startup:** Mochi's original finite welcome accent; future J.A.R.V.I.S. boot remains distinct.
- **Nerds Only:** future pairing, camera/microphone, messaging, calls, transfers, connection and security event sounds.

The two Nerds Only theme packs are not wired into the public arcade. No theme pack is represented as complete by these arcade assets.

## Music and licensing

Six CC0 game tracks are stored individually under [music/](music/), each with its own creator/source and runtime mapping. Music does not autoplay on the arcade home screen, obeys the separate music volume setting and Android audio-focus/lifecycle handling.

All third-party runtime files are selected individually. Full third-party ZIPs/source archives are not redistributed. The [source index](SOURCES-AND-EXPANSIONS.md) and per-asset manifests record provenance and reuse terms.

## Important boundaries

- App effects use in-app SoundPool playback; Android OS notification-channel audio remains separate.
- The preserved original source archive is not automatically loaded just because its assets are present.
- CI verifies files, hashes, licences recorded in the manifests and container signatures. Physical listening, loudness balance, loop seams and target-device sound remain owner acceptance checks.
