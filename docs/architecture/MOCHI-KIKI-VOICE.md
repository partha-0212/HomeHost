# Mochi's Kiki voice bank

**Status:** Implementation in progress on \`feature/goal-28-kiki-voice-on-rn-plus-invasions\`; CI and target-device playback acceptance are pending.  
**Scope:** Existing prewritten startup, home and six-game companion lines only.  
**Selected voice:** Kitten TTS Mini 0.8 — **Kiki · Playful**, speed 1.0.

## Voice and model selection

This preserves the earlier selected voice, not Kitten TTS 2 and not Android's system TTS.

- Model: [Kitten TTS Mini 0.8](https://huggingface.co/KittenML/kitten-tts-mini-0.8), 80M parameters, approximately 79 MB, ONNX and Apache-2.0.
- Voice: \`Kiki\`, labelled **Kiki · Playful** in the official [Kitten TTS Demo](https://huggingface.co/spaces/KittenML/KittenTTS-Demo).
- Inference target: 24 kHz output, speed 1.0, English.
- The official demo currently uses the Kitten TTS 0.8.1 Python wheel for the 0.8 Mini model. The build pipeline pins that wheel, while keeping the model ID on \`KittenML/kitten-tts-mini-0.8\`.

The official Hugging Face demo website was tested using the selected \`0.8 Mini\` model and \`Kiki · Playful\` voice. Three existing Mochi lines produced audio successfully:

| Source line | Result duration |
|---|---:|
| Game entrance: “I came as fast as my little paws could carry me.” | 3.37 s |
| Home thought: “I was having a very important nap.” | 3.07 s |
| Startup welcome: “Oh hello, gorgeous, your smile has the best timing.” | 3.77 s |

These are browser-demo smoke tests, not yet Android-device playback tests.

## Existing copy included

The generator reads the current authored source directly instead of creating a second, manually maintained copy bank.

- \`MochiCompanionBrain.java\`: all game dialogue arrays, including the six games, both invitation tones and their event/outcome lines.
- \`MochiHomeContent.java\`: all 50 home comments.
- \`MochiWelcomePhrases.java\`: all 280 cold-start welcome phrases.

The game bank contains three lines with the dynamic \`{value}\` token. The generator renders variants for the 4096 game's supported powers-of-two values from 2 through 4096, so the spoken line matches the visible value instead of reading a literal placeholder.

Duplicate rendered text shares one deterministic clip. Its asset filename is the first 20 hexadecimal characters of SHA-256 over the exact UTF-8 text. The manifest records text, source-bank membership and asset filename; it is generated alongside the clips.

## Build-time preparation and APK boundary

\`scripts/build-mochi-voice-bank.py\` extracts the existing lines and runs the official Kitten TTS Python package at build time:

1. Load \`KittenML/kitten-tts-mini-0.8\`.
2. Generate each line using \`voice="Kiki"\` and \`speed=1.0\`.
3. Convert the waveform to mono Ogg/Opus at 24 kHz and 48 kbit/s.
4. Write the hashed clips and \`manifest.json\` into \`android/app/src/main/assets/mochi_voice/\`.
5. Verify that every current source line has a non-empty matching clip before the APK is assembled.

The CI workflow creates the voice bank before the Android build. The generated asset directory is ignored by Git so binary clips do not become a large, fragile source-code change. A local developer build must run the same generation script before Gradle assembly.

**The APK does not contain the 79 MB model.** It contains only the smaller rendered Ogg/Opus voice clips. The model is never loaded on the device and no speech is synthesised at runtime. Ogg assets are left uncompressed by APK packaging so Android's \`AssetManager.openFd\` and \`MediaPlayer\` can stream each clip without copying it to cache.

## Playback rules

- **Cold-start welcome:** the selected welcome is voiced after its typewriter reveal. This is the single automatic spoken line on a fresh home visit.
- **Home thought card:** remains a silent thought unless tapped. The card's “tap to hear” action plays that exact line in Kiki.
- **Games:** the entrance and major outcomes/milestones are spoken. Ordinary game dialogue uses a two-in-five cadence (40%): never two ordinary spoken lines consecutively and never more than two ordinary silent thoughts in succession.
- **Audio focus:** speech requests transient focus with ducking so game music lowers while Mochi speaks and returns after playback.
- **Volume/mute:** startup speech follows the UI-volume setting; game and tapped home speech follow game-effects volume. Master mute suppresses speech.
- **Lifecycle:** current playback is stopped when the arcade Activity pauses. A missing clip fails silently; there is no system-TTS fallback.

## Explicit exclusions

This slice does not add an LLM, generated replies, microphone permission, audio capture, speech recognition, Whisper, network speech calls, voice cloning or live on-device TTS inference. Little World's future live voice path remains a separate goal and is not activated by this implementation. Nerds Only code and screens are outside the change.

## Acceptance still required

- The voice-bank generation and verification steps must pass on GitHub Actions.
- The resulting combined RN-host + six-game APK must build and contain the expected voice assets without embedding model weights.
- Install and test startup, home tap-to-hear, cadence, major outcomes, mute/volume, audio ducking and Activity pause on Samsung Galaxy M06 5G and original Redmi Pad.
- Measure final APK and installed asset size. CI success alone does not establish audio quality, timing, latency or target-device acceptance.
