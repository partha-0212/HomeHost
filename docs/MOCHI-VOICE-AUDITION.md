# Mochi Kiki voice test

This branch keeps the voice feature deliberately small. Mochi speaks only fixed, authored lines. There is no LLM, microphone capture, speech recognition, voice cloning, or network inference in the app.

## Audition the selected voice

Open the official [Kitten TTS Hugging Face demo](https://huggingface.co/spaces/KittenML/KittenTTS-Demo).

Select:
- Model: **0.8 Mini** (not Kitten TTS 2)
- Voice: **Kiki**
- Text language: English
- Start speed: **1.0**. Compare 0.95 and 1.05 before changing the default.

Use lines from the actual dialogue bank, for example:
- “I was having a very important nap.”
- “You seem like you need a tiny victory.”
- “You may proceed, human.”
- “A thoughtful reveal. I like your careful approach.”
- “Field cleared! Your logic is absolutely sparkling.”

The official demo has per-visitor and per-network request limits. Audition a few short lines rather than submitting the entire bank. Kiki is the Mini 0.8 voice with embedding ID `expr-voice-5-f`; do not select a Kitten TTS 2 voice because it belongs to a different model family.

## Generate the app's offline clip bank

The Android app plays short pre-generated OGG clips by stable dialogue ID. Model weights stay in the developer machine's Hugging Face cache and are never copied into the APK. The app never synthesises speech at runtime.

Prerequisites:
- Python 3.12 (the pinned CI environment; use the same version locally)
- Gradle 9.4.1, Android SDK 36 / Build Tools 36.0.0 and NDK 28.2.13676358 (same as the project CI)
- FFmpeg with the `libvorbis` encoder

Install the official v0.8.1 wheel and audio writer:

```bash
python -m pip install "https://github.com/KittenML/KittenTTS/releases/download/0.8.1/kittentts-0.8.1-py3-none-any.whl" soundfile
```

Generate a small first batch:

```bash
python scripts/generate-mochi-voice-bank.py --limit 12
```

Generate or resume the full catalog after audition:

```bash
python scripts/generate-mochi-voice-bank.py
```

The export test writes the catalog to `android/app/build/generated/mochi-voice/voice-lines.json`. The generator skips clips whose text hash is unchanged, writes compact mono OGG files to `android/app/src/mochiLab/assets/mochi_voice/kiki/`, and records model, voice, IDs and text hashes in `manifest.json`.

The Mochi Cuteness Lab flavour looks up clips by stable startup, home and game dialogue IDs. The normal Standard flavour does not include the companion voice settings or audio assets. If a clip is missing, the line remains a silent thought; it does not silently fall back to Android's generic voice. Dynamic-number lines are currently excluded from speech because their rendered number can vary at runtime. Supporting characters remain visual/text-only until separate voices are selected and auditioned.

## Cadence and privacy

- Target: about 40% spoken lines and 60% thought-only lines.
- Ordinary spoken comments have at least 15 seconds between them; ordinary spoken comments do not play back-to-back.
- Important entrances and outcomes may override the random cadence, but not the cooldown.
- Home speaks no more than once during a short home visit.
- Master mute and the separate Mochi voice toggle both disable speech.
- Voice clips are local assets. The app requests no microphone permission for this lab, sends no speech text to a server, and does not retain recordings because it never records.
