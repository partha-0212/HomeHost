# Mochi — Virtual Companion and Talkback Expansion

**Status:** Owner-approved product direction; documentation only. No part of this expansion is implemented by this specification update.  
**Applies to:** Mochi Hub home screen, Mochi's Little World, and all six arcade games.  
**Implementation rule:** Complete Goals 23–31 in order, one goal at a time. After each goal, test it, update the README and progress log, report the result, and wait for the owner's explicit **Go** before starting the next goal.

This document extends the existing arcade mascot, startup welcome and cross-game companion foundations. It deliberately preserves the current native Android application, six game engines, board geometry, safe companion placement, accessibility rules, audio controller and app identity.

The existing [cross-game companion specification](MOCHI-COMPANION.md) describes the original phrase-bank companion. This expansion supersedes its entry timing, character scope, home speech behaviour and dialogue presentation only where explicitly stated below. Its board-safe placement, reduced-motion, accessibility, lifecycle and game-integrity requirements remain in force.

## 1. Product vision

Mochi becomes a small, expressive virtual pet who lives on the arcade home screen, can be touched to open a dedicated pet environment, and accompanies the player into every game.

Mochi is not a general-purpose chatbot. It is a character with a narrow, consistent personality, a few needs and moods, a short memory for running jokes, contextual game reactions and optional spoken conversation.

The target feeling is affectionate, mischievous, witty and occasionally dramatic—never clingy, guilt-inducing, excessively babyish or cringe.

### Runtime boundary: React Native Little World only

- The existing application shell, home screen, game screens and all six game engines remain native Android/Java. **Only Mochi's Little World is a complete React Native feature.** Mount it from the native app as a self-contained React Native surface/module; do not migrate the rest of HomeHost.
- Little World's room, pet interactions, needs/mood UI, microphone capture, local STT, response generation, local conversation memory, Kiki TTS, settings and pet animations belong to the React Native feature. Native Android may expose narrow, documented bridges for platform permissions, model/runtime access, audio focus and lifecycle only where required.
- Keep one well-defined bridge contract for opening/closing Little World, reading/writing the small pet state, audio settings and lifecycle cancellation. No game or home component may call Little World's conversational brain.
- The React Native integration must be a production-bundled offline feature, not a WebView and not a remote hosted page. Pin compatible React Native/Android dependencies and test the native Activity hand-off, back navigation, process recreation and memory on both target devices.
- This is a deliberate exception to the native-only rule for the rest of the app. It does not authorise migrating the home screen, arcade or Nerds Only themes to React Native.

### Character identity

- Evolve the existing Mochi silhouette into a round, plush, soft-looking character with expressive eyes, tiny paws, blush and a readable tail.
- Preserve recognisable existing brand cues: asymmetrical ears, curled plum tail, dark-plum eyes/rose cheeks and the small teal forehead spark. Do not replace the established mascot with a generic unrelated cat.
- Use a lightweight 2D/2.5D layered puppet or equivalent native animation rig. Do not add a full 3D/game engine solely for the mascot.
- Build one consistent model and a reusable set of facial/body parts, expressions and motion clips. Avoid unrelated artwork for each screen.
- Core expressions include curious, delighted, smug, playful, sleepy, hungry, bashful, confused, disappointed, annoyed and mock-angry. Facial expression, pose, text and sound must agree.

### Home-screen behaviour

- Remove the old “little play break” promotional/greeting card; do not replace it with another filler card, daily challenge panel or statistics dashboard.
- Keep the six-game launcher as the main purpose of the home screen.
- Give Mochi a compact, clearly tappable character spot near the existing header. A tap opens Mochi's Little World.
- On a fresh home opening, select one short line from a curated bank of approximately 40–60 prewritten comments and pair it with a matching expression and pose.
- A shared spoken-versus-silent scheduler decides whether the selected line appears as a **thought** (text only, Mochi is thinking but not saying it aloud) or as a **spoken line** (text bubble plus a pre-generated Kiki voice clip).
- Home is never interactive voice chat: no microphone, speech recognition or generated conversation outside Little World. Home lines are all authored in advance.
- Limit home speech to at most one short spoken line per fresh home visit, and use the same cross-context cadence/repetition history as game comments so speech occurs every few eligible comments rather than on every visit.
- Avoid immediate repetition; retain a small local history of recently used line IDs and spoken line IDs.
- Add a small invitation bell beside Mochi. It is a one-game invitation control, not a persistent notification badge or another large card.

Example home tone: “Hmm. What's the plan today?”, “I was having a very important nap.”, “Something interesting better happen today.” Keep lines short and natural.

## 2. Mochi's Little World — virtual pet

Tapping Mochi opens a dedicated, warm, pastel room/play space. Mochi is the visual centre; menus and meters remain secondary.

### Direct interactions

- **Pet/rub:** detect a finger stroke over safe petting regions; Mochi leans into the touch, closes its eyes and purrs.
- **Feed:** drag an available food item toward Mochi; play a grab/eat/swallow reaction with tiny chewing sounds and an appropriate expression.
- **Tickle:** touch/rub tickle regions; Mochi wiggles, squirms, rolls or laughs.
- **Boop:** tap the nose; use a brief cross-eyed or surprised reaction.
- **Play:** provide a small collection of toys such as a ball, feather or yarn; Mochi chases, pounces and occasionally misses in a funny way.
- **Cuddle/rest:** hold or gently stroke Mochi; it relaxes, curls up and may fall asleep.

Touch handling must feel intentional: short taps, drags and long presses have distinct meanings, and touch targets must remain accessible.

### Needs and mood

Maintain a small local pet state:

- Hunger
- Energy
- Affection/comfort
- Playfulness
- Derived current mood (for example content, curious, playful, hungry, sleepy, bashful or briefly offended)

These are playful state cues, not a punishment system. Needs change gradually and are capped. There are no streak penalties, lost items, permanent affection loss, guilt-based messages or negative notifications for staying away. Returning after a long absence must be pleasant. A user can reset pet state and local interaction history.

### Pet-world audio

Use a coherent, low-fatigue sound family: soft purring, chewing/swallowing, little giggles/laughter, tiny squeaks, boops, hops and movement sounds. Source only assets with clearly verified redistribution rights; prefer CC0 or similarly permissive licences. Record exact URL, creator, licence, attribution, edits, checksum and audition result in the existing audio asset register. Do not reuse a branded Talking Tom sound or imply that a third-party clip is original.

## 3. Invitation bell and game entrances

The bell sets a one-shot invitation for the next game only. Consume and clear it when that game session starts; it must not leak into the following game.

### Invited session

- Mochi appears as soon as the game board/screen opens.
- Select an excited, curious or eager entrance and matching line.
- Never use offended, accusatory, left-out or “why didn't you call me?” dialogue in an invited session.

### Uninvited session

- Open the board with Mochi hidden.
- Wait until the player makes the first accepted, meaningful gameplay action. A route transition, tapping empty chrome, opening a menu or an invalid/no-op input does not count.
- Then Mochi rushes into its reserved companion area with a playful “I came running but I'm somehow still arriving” entrance.
- A signature animation: Mochi's legs run extremely fast while its body remains suspended and makes almost no forward progress; it then catches up, lands or skids into position.
- Its first line can be mock-offended or disappointed, such as “Oh. So we're playing without me now?” Keep the delivery funny rather than guilt-inducing.

### Entrance animation library

Create approximately 18 selectable entrance variations using the same character rig, not 18 unrelated pre-rendered videos. Examples include the slow airborne sprint, belly slide, excited bounce, suspicious peek, uncontrolled roll, dramatic flop, parachute/drop-in, tiny portal hop, backwards slide, stumble-and-recover, crawl-in, toy-pulled arrival, edge skid, two-step sprint/brake and variants of the signature slow-arrival gag.

Use weighted selection and avoid repeating the last few entrances. Invited and uninvited sessions use separate eligible animation/line pools. All motion respects Reduced Motion.

### Placement and game integrity

Retain the exact safe-placement intent in [MOCHI-COMPANION.md](MOCHI-COMPANION.md): Mochi must never cover a board cell, game control, score, preview or touch target, steal a gesture, shrink the playable board unexpectedly or run as an Android system overlay. Revalidate the actual current six-game implementation before changing it. Do not alter any game rules, randomisation, score, save format or lifecycle contract to accommodate Mochi.

The invitation state and game-session mood belong to a shared companion-session controller. Each game emits typed, confirmed events to the controller; individual games must not implement separate Mochi personalities.

## 4. Game dialogue and session mood

Create approximately 100 authored, curated gameplay lines and attach each to explicit invitation state, event and mood tags:

| Pool | Target count | Purpose |
|---|---:|---|
| Invited arrival | 20 | Excited, curious, ready to watch |
| Uninvited arrival | 20 | Mock-offended, left out, dramatic |
| General gameplay | 20 | Short observations tied to real game events |
| Invited outcomes | 20 | 10 win and 10 loss reactions; supportive/team-oriented |
| Uninvited outcomes | 20 | 10 win and 10 loss reactions; cheeky “you needed an expert” humour |
| **Total** | **100** | |

The session mood follows the game. If Mochi was invited, its tone starts positive; a loss gets a supportive “we'll do it together next time” direction. If it was not invited, it begins mock-offended; a loss may get a teasing “that's what happens when you don't bring an expert” direction. If the player wins without Mochi, Mochi should acknowledge the win rather than stay annoyed. The mood gradually softens as it becomes interested in the game.

Use confirmed events such as first valid move, merge/line clear/food/level milestone, near-completion, victory and defeat. Never infer game state from appearance or emit a reaction for an event the game engine has not confirmed.

Game reactions use only the authored, curated dialogue bank; there is no model inference or conversational generation in home or games. Every selected line appears as a text bubble. A subset is also spoken using the prewritten line's matching Kiki TTS audio. Silent thoughts are the normal mode, while spoken comments occur regularly but less often. Start with a 60% silent / 40% spoken target, then tune from device testing. Enforce no more than two consecutive silent comments during active play and normally never speak two ordinary comments consecutively; important game events may override the latter rule. Use a cooldown and recent-line history so speech feels deliberate, not spammy. Home comments are always text-only. Little World's Talkback voice is separately controlled.

## 5. Mochi Talkback — voice conversation

Talkback lives exclusively in the React Native Little World feature. The user speaks; Mochi listens, creates a short character-appropriate reply and speaks it in its own voice. This is the only environment with conversational intelligence or user speech input.

### Pipeline

1. A deliberate press-and-hold or tap-to-record microphone action captures a short utterance. No always-listening microphone or background recording.
2. Local speech-to-text (STT) converts the utterance to text.
3. A compact intent router identifies broad conversational tone (compliment, affectionate teasing, playful insult, request, greeting, apology or casual remark) and supplies Mochi's current mood and context.
4. A small local language model generates one concise, character-consistent answer and a permitted expression/mood tag.
5. A response filter checks length, repetition, tone and malformed output. If generation fails, use a tagged curated fallback line.
6. The selected Kitten TTS voice synthesises the response locally.
7. Mochi animates its mouth/body and expression in sync with the audio. The transcript and reply can be shown as small conversation bubbles.

Example: user says “You're such an idiot.” Mochi can reply “Of course. I'm your pet, after all.” A compliment can receive a smug/cute response; “you're annoying” can get a cheeky comeback. Avoid the same canned answer on every repetition.

### Speech input and privacy

- The Android host remains Java 17 with minSdk 26; Little World itself is a complete React Native feature. Its native module may call Android's explicitly on-device SpeechRecognizer path on API 31+ only when the device reports that on-device recognition is available and the requested language is supported.
- Do not silently fall back to the ordinary recognizer if it may stream audio to a server.
- When Android on-device recognition is unavailable (including API 26–30), use a bundled local Whisper.cpp Tiny English Q5_1 model as the offline fallback. Its published weight file is approximately 32.2 MB. Benchmark latency and transcription quality on both target devices.
- Initial Talkback language is English, matching the selected Kiki voice and Tiny English fallback. Keep the STT/voice interface replaceable so additional languages can be evaluated later; do not claim multilingual input until separately tested.
- Request microphone permission only when the user enables Talkback. Explain the permission. Show a clear recording indicator and a cancel action.
- Process recordings in memory where practical. Delete temporary audio after transcription by default. Never upload microphone audio, transcripts or conversation memory; no hosted speech or LLM APIs.
- Show the recognised transcript before or alongside the response and allow correction/retry when recognition is wrong.
- Provide independent controls for microphone, voice output and sound effects; Talkback can be disabled without disabling the pet or game companion.

Android reference: [SpeechRecognizer API](https://developer.android.com/reference/android/speech/SpeechRecognizer).

## 6. Selected local intelligence stack

These are the chosen starting models. Pin exact model revisions, file hashes and library versions before integrating. Download weights into app-private model storage on demand; do not commit binary model files to this public repository or inflate the normal APK.

| Role | Selection | Approximate download | Reason |
|---|---|---:|---|
| Response brain (Little World only) | SmolLM2-360M-Instruct, GGUF Q4_K_M, through llama.cpp Android/JNI native module | ~270 MB | Small instruction model for short character replies; never loaded by home/game screens |
| Conversational voice (Little World only) | Kitten TTS Mini 0.8, voice **Kiki**, through the official React Native SDK | ~83 MB | The owner selected Kiki; local ONNX inference in the isolated React Native feature |
| Offline STT fallback (Little World only) | Whisper.cpp Tiny English Q5_1 | ~32.2 MB | Local transcription when Android on-device STT is unavailable |
| Home/game voice bank | Pre-generated, compressed Kiki clips for fixed authored lines | Measure after generation; target compact OGG/Opus assets | Native home/game screens play fixed clips; no runtime LLM or TTS model there |
| Pet/game SFX | Curated CC0/permissive OGG clips | ~5–10 MB target | Purring, chewing, laughter, boops and movement |

### Response model

- Use SmolLM2-360M-Instruct from the [GGUF model repository](https://huggingface.co/unsloth/SmolLM2-360M-Instruct-GGUF), with the Q4_K_M quantisation. The model repository declares Apache-2.0. The expected quantised file is about 270 MB; verify the exact file size and SHA-256 when pinning the revision.
- Run through a pinned [llama.cpp](https://github.com/ggml-org/llama.cpp) Android/NDK JNI build and expose it only to the React Native Little World feature through a narrow native module. Do not expose, initialize or call the conversational model from home or game screens.
- The model is not a general assistant. Use a concise persona/system prompt, a small context window (start around 512–1,024 tokens), one short reply (normally 5–18 words), bounded generation time and a strict output format such as emotion tag plus line.
- Feed only relevant context: input transcript, broad intent, current pet mood, invited/uninvited game state if applicable, a few recent exchanges and a compact local running-joke memory.
- Keep deterministic intent routing and a curated fallback bank alongside the model. Reject empty, malformed, excessively long, out-of-character or repeated output.
- Track the last ~20–30 replies and a small number of harmless running-joke facts locally. Use recent response IDs and lightweight text similarity to avoid repetition; do not add an embedding model.
- Memory is local, small, inspectable/resettable and limited to Mochi interactions. Raw voice recordings are not retained. Do not build a general personal-data profile.

### Kiki voice

- Use [Kitten TTS Mini 0.8](https://huggingface.co/KittenML/kitten-tts-mini-0.8), the 80M-parameter ONNX model at approximately 79 MB, with the built-in **Kiki** voice (voice ID **expr-voice-5-f**). The model card declares Apache-2.0 and lists Kiki among the eight voices.
- Kiki is described in the Kitten voice documentation as lively and energetic. The owner selected this voice after auditioning the demo; general community comments describe the voice set as cute, but there is no objective public “cutest voice” leaderboard.
- Preserve Kiki's identity. Use restrained speed/pitch processing, expressive punctuation and coordinated character animations/sound layers; do not push pitch so high that speech becomes shrill or unintelligible.
- Kitten TTS 0.8 does not provide the newer Kitten TTS 2 emotion-tag feature. Do not pretend emotion tags are supported by Kiki 0.8. Emotion is primarily expressed through Mochi's animation, phrasing, speed and separate non-verbal effects.
- Use the official [Kitten TTS React Native SDK](https://docs.kittenml.com/sdks/react-native) first inside Little World. The current documented package is `@kittentts/react-native` 1.2.0, with React Native 0.72+ and Android API 24+ support, local ONNX inference, model asset download/cache support, and the eight 0.8 voices including Kiki. Its documentation marks the SDK as a developer preview: pin the exact package version, inspect its dependencies/licence, verify offline model loading and playback, and benchmark it on both target devices before adoption.
- Do not use the Kitten RN SDK as a reason to migrate the rest of the app. The SDK and TTS model run inside the Little World React Native feature only.
- Home/game screens remain native Android. Their prewritten lines use **pre-generated Kiki audio clips** created from the same Kitten TTS Mini 0.8 Kiki voice during asset preparation, then stored as compressed, versioned audio assets. Native screens select and play a clip; they do not load the TTS model, start the RN runtime, invoke the conversational brain or synthesise speech at runtime.
- Generate every line eligible for speech in the fixed home/game banks ahead of time. Use stable line IDs so text, expression/pose metadata and its audio clip stay paired. Compress and normalise the clips, retain their source line/model revision/hash in the asset register, and audition the whole set for consistent loudness and intelligibility.
- If the official RN SDK fails the proof-of-concept gate, first diagnose its native dependency or model-loading issue; only then evaluate a small native ONNX/phonemiser bridge for **Little World**. Do not silently change Kiki or the selected model.

### Speech recognition fallback

- Use [whisper.cpp](https://github.com/ggml-org/whisper.cpp) with the [Tiny English Q5_1 model](https://huggingface.co/ggerganov/whisper.cpp/blob/main/ggml-tiny.en-q5_1.bin) (about 32.2 MB; model file lists MIT). This is fallback only when Android's on-device recognizer is absent or unsuitable. Its native module is called only from React Native Little World.
- Never use cloud Kitten-ASR endpoints for this feature. The larger Kitten-ASR model family is unnecessary for short casual pet conversation and would add substantially more model weight.
- The home/game prewritten voice clips do not need Whisper, SmolLM or live Kitten TTS inference. They are selected locally and played as ordinary audio assets.

### Storage and memory budget

Expected optional Little World model/audio downloads: approximately 270 MB + 83 MB + 32.2 MB + 5–10 MB = roughly **390–395 MB**, before small native runtime libraries, phonemiser data and temporary cache. Plan for approximately **400–450 MB of additional installed storage** for Little World's optional intelligence pack, not a 400 MB increase to the base APK. The compressed pre-generated home/game Kiki line bank is a separate content asset pack: measure its actual size after generating the final line set, and keep it compact; it contains no model weights. Confirm all sizes after pinning artefacts.

STT, response generation and TTS must not all compete for memory unnecessarily. Load/invoke stages on worker threads, release or idle model sessions appropriately, bound context/audio buffers and benchmark peak native RSS. Choose warm-cache behaviour based on the two target devices; smooth interaction matters more than keeping every model permanently resident.

## 7. Runtime, performance and safety rules

- Target devices: Samsung Galaxy M06 5G and the original Redmi Pad. Test both; do not extrapolate from desktop CPU results.
- No model inference, speech recognition, phonemisation or audio generation on the Android main thread.
- Keep the arcade/game engine responsive. Companion inference must be cancellable when leaving Little World or a game, and must never block game input.
- Keep model downloads optional, resumable, checksum-verified and stored in app-private storage. Check free space before download, download to a temporary file, verify, then atomically promote. Offer retry/remove-model controls and a non-AI fallback.
- The initial app install must work without the optional intelligence pack. On first use, explain the download and show progress.
- No model binaries, private transcripts, recordings, generated audio caches or device-specific test data are committed to Git.
- Respect Android audio focus, game/music volume, global mute and lifecycle. Use a short, intelligible voice response and avoid overlapping sounds.
- Respect Reduced Motion, font scaling, TalkBack, touch target sizes and cancellation/back navigation.
- The pet never guilt-trips, punishes, insults the user harshly or pressures them to return. Mochi's “anger” is clearly playful and brief.
- All model/code/asset licenses and attributions are recorded before bundling. Audit the React Native/Kitten SDK, llama.cpp, Whisper.cpp, model weights, ONNX runtime, phonemiser and every sound source separately.

## 8. Spoken-versus-silent comment scheduler

The home/game companion must feel alive without narrating every thought. Every eligible home/game event selects a **prewritten** line and its matching expression/pose first. A separate shared scheduler then chooses whether Mochi keeps the line as a thought or says it aloud.

- Target roughly **35–40% spoken** and **60–65% thought-only** over a normal sequence of eligible comments. This is a rolling cadence target, not an independent coin flip for every line.
- Avoid both extremes: ordinarily do not allow more than **two consecutive thought-only comments**, and never play two ordinary spoken comments consecutively. This gives Mochi a spoken moment every few messages without making it chatter constantly.
- Use a small weighted random variation so the timing feels natural, while retaining the cadence guardrails and a short global cooldown. Important moments (invitation arrival, major milestone, victory/defeat) may override the cooldown when the voice is enabled.
- The scheduler state is shared across home and all games, stored locally, and reset safely when the user disables speech or resets Mochi. Limit home to at most one spoken comment per fresh home visit. Do not speak on rapid repeated Activity recreation or while the app is backgrounded.
- Apply a minimum gap between ordinary gameplay voice clips (initial target 12–18 seconds); if an event occurs inside the gap, show it as a silent thought rather than queueing stale speech. Re-tune only from real-device listening tests.
- **Thought-only:** show the line in a soft thought-cloud bubble with a quieter visual treatment; no audio plays. It represents what Mochi is thinking but choosing not to say.
- **Spoken:** show a speech bubble, play its matching pre-generated Kiki clip and use a small mouth/voice animation. The text remains visible and can be read with TalkBack.
- Keep a line's text, voice clip, expression, pose and mood tags bound by one stable content ID. Do not select a line with no clip and then attempt to synthesize it on a native screen.
- Native home/game screens use only this fixed, curated content bank and its compressed voice assets. They never listen to the user, invoke SmolLM2, generate dialogue or run TTS inference.
- Little World Talkback is separate: it generates conversational replies and uses live local Kitten TTS from inside the React Native feature. Its voice-output setting does not alter the home/game comment scheduler.
- If voice is muted/disabled, all comments remain visible as thought-only text. Respect audio focus, game music/effects levels, reduced motion, pause/background state and user interruption. Never queue speech after the relevant game event has passed.

## 9. Implementation sequence

Only one numbered goal is active at a time.

| Goal | Scope | Acceptance gate |
|---:|---|---|
| 23 | **Brownfield React Native/model feasibility spike.** Add a throwaway single-screen React Native surface to the existing Java Android host; prove back navigation/lifecycle, SmolLM2 via llama.cpp native module, Kitten Kiki via the official RN SDK, and Whisper Tiny fallback. Verify licences, pinned hashes, arm64 builds, cold/warm latency, peak RSS and offline operation on both target devices. Do not migrate or redesign the rest of the app. | One isolated RN screen and all selected Little World models run locally on both devices, or a documented blocker and owner-approved replacement is recorded. No network inference. |
| 24 | **Mochi character and home presence.** Finalise plush character sheet/rig, expressions, idle motions, 40–60 prewritten home comments, matching pose selection, tap-to-open Little World entry point and discreet invitation bell. Remove the old play-break card. | Character consistency, responsive home composition, no clutter, no repeated recent comments, invitation bell and Reduced Motion verified. Home speech follows the shared thought/spoken scheduler. |
| 25 | **Little World — complete React Native feature.** Build the entire pet room, direct interactions, food/toy items, needs/mood state, animations, sound effects, Talkback UI, settings and local persistence in React Native. Only narrow Android bridges for platform permissions/lifecycle/storage are allowed. | The whole Little World interaction is React Native; no embedded WebView; back/lifecycle/accessibility and persistence work; home/game screens remain native. |
| 26 | **Shared game invitation and 18 entrances.** Add the one-game bell token, invited immediate entrance, uninvited first-valid-move entrance, shared animation selection and game-session controller across all six games. | Invitation is consumed exactly once; first valid action is correctly defined per game; 18 variations exist and do not obstruct or alter any board. |
| 27 | **Prewritten dialogue, thought/spoken scheduler and Kiki clip bank.** Add 40–60 home lines, 100 tagged gameplay lines, confirmed event mapping, invited/uninvited arrival/outcome reactions, the rolling 35–40% spoken cadence, thought-only presentation and pre-generated compressed Kiki clips. No on-device LLM or live TTS on home/game screens. | Each eligible line has text/expression/pose/audio metadata; thought-only and spoken modes are balanced; no consecutive ordinary spoken lines; no more than two thoughts in succession when speech is enabled and cooldown permits; voice clips are clear, compact and correctly matched. |
| 28 | **Little World voice capture and offline STT.** Add push-to-talk, listening animation, transcript/correction UI, on-device Android recogniser selection and Whisper fallback inside the RN feature. | Airplane-mode test passes on both devices; audio is not uploaded or retained by default; no always-listening behaviour; failure/cancel/retry states work. |
| 29 | **Little World brain and running-joke memory.** Integrate SmolLM2 and the local intent router, personality prompt, response schema, short context, anti-repetition logic, curated fallback and resettable local memory inside RN only. | Compliments, teasing, playful insults, requests and casual lines get short coherent replies; repeated inputs vary; malformed/slow output falls back safely; model can be unloaded; no model access from native home/game. |
| 30 | **Little World Kiki Talkback speech output.** Integrate Kitten TTS Kiki via the pinned React Native SDK (or approved fallback), mouth animation and independent voice controls. Keep the same Kiki identity used by pre-generated home/game clips. | Kiki runs offline in Little World; speech is clear and recognisable; animation timing matches; inference never blocks UI; audio focus, mute and lifecycle tests pass. |
| 31 | **End-to-end polish and device acceptance.** Join Little World, home/game companion, invitation, speech scheduler and content banks; tune performance, model download/removal, audio, accessibility, thermal behaviour and regression suite. | Full offline and online-disabled tests pass on Galaxy M06 5G and original Redmi Pad; model storage/RSS/latency and phrase-bank size are recorded; all existing six games and app features regress cleanly. |


### Goal 25 — pet-state and progression foundation (partial; native persistence wired, acceptance pending)

The Agent #7 branch `agent-7/goal-25-pet-interactions` extends the Little World cast preview with a deterministic local pet-state model for hunger, energy, comfort and playfulness. Six direct care actions (feed, rub, tickle, boop, play and rest) update bounded values and display action-specific reactions. Mood is derived from the current state; the four needs are exposed as accessible progress indicators.

**Time progression is implemented in the pure state layer and wired to the React Native lifecycle.** Hunger increases by 1.5 points/hour, energy decreases by 1 point/hour, and playfulness decreases by 1.25 points/hour. Comfort does not decay. Values are clamped to 0–100, backward/invalid clock movement has no effect, and catch-up after background/absence is capped at eight hours. The cadence is updated while Little World is active and reconciled when the app leaves/returns to the foreground.

**Versioned state serialization and migration logic are implemented behind an injectable string key/value adapter.** Schema v1 stores all seven characters, their needs/interactions and the last progression timestamp. The adapter contract is `getItem(key)`, `setItem(key, value)`, and `removeItem(key)`, with an optional `isPersistent` capability flag. Contract tests cover schema round-trip, the early single-pet schema-0 migration, corrupt-record backup, explicit reset, invalid version markers and protection against overwriting newer-version saves.

**Native persistence integration:** Agent #2 has added the narrowly scoped `HomeHostPetStorage` React Native module on PR #46. It exposes only `getItem`, `setItem` and `removeItem` for the two approved records, stores bounded values in the app-private no-backup directory, and performs disk work away from the UI thread. Its Android package is registered in the existing RN host. Agent #7 now detects `NativeModules.HomeHostPetStorage` and selects it only when the bridge advertises `isPersistent: true` and all three methods are present. The existing schema, migration, recovery and serial-write logic remain JS-owned. When the native module is absent (for example, before PR #46 is integrated), the default remains explicitly memory-only and the UI retains that disclosure.

The JS contract suite now covers automatic native-bridge selection, persistent adapter round-trip and the no-bridge memory fallback. Agent #2's native unit tests cover key allow-listing, bounded writes and store recreation. These are code-level tests; they do not establish a successful current-head Android CI run or physical-device process-restart acceptance. PR #46 remains a separate draft integration dependency until its exact-head checks pass and it is merged into the host.

Food/toy drag gestures, the reusable full-body animation rig, pet-world sound effects, Talkback conversational UI, microphone/STT, LLM and live Kiki synthesis remain unimplemented. The established Kiki clip pipeline for native home/game comments remains separate and unchanged. Home, Settings and all six games remain native Android surfaces.

Goal 25 is **not accepted**. Remaining gates include exact-head host CI, integration of PR #46, persisted-state process-restart testing on both target devices, full gestures/animation/audio/accessibility, Android Back/lifecycle review and physical-device validation.

## 10. References and pinned implementation sources

- [React Native integration with existing Android apps](https://reactnative.dev/docs/integration-with-existing-apps/) — single-screen brownfield integration; the rest of the app can remain native.
- [Kitten TTS React Native SDK](https://docs.kittenml.com/sdks/react-native) and [package repository](https://github.com/KittenML/KittenTTS-react-native) — local ONNX synthesis on Android with Kiki; developer-preview status must be respected.
- [Kitten TTS Mini 0.8 model card and licence](https://huggingface.co/KittenML/kitten-tts-mini-0.8)
- [Kitten voice catalogue](https://docs.kittenml.com/sdks/python/models-voices)
- [Kitten on-device SDK overview and developer-preview status](https://docs.kittenml.com/sdks/overview)
- [Rust kittentts crate and Android C FFI](https://docs.rs/kittentts/0.4.1/kittentts/)
- [SmolLM2-360M-Instruct GGUF](https://huggingface.co/unsloth/SmolLM2-360M-Instruct-GGUF)
- [llama.cpp](https://github.com/ggml-org/llama.cpp)
- [Whisper.cpp](https://github.com/ggml-org/whisper.cpp)
- [Whisper Tiny English Q5_1 weights](https://huggingface.co/ggerganov/whisper.cpp/blob/main/ggml-tiny.en-q5_1.bin)
- [Android on-device SpeechRecognizer API](https://developer.android.com/reference/android/speech/SpeechRecognizer)
- [Existing Mochi cross-game companion contract](MOCHI-COMPANION.md)
- [Existing Mochi mascot and home design](ARCADE-MASCOT-AND-HOME.md)
- [Audio asset register](../audio/SOUND-ASSET-REGISTER.md)

**Documentation boundary:** This plan records the selected architecture and owner-approved experience. It does not mean the optional models have been integrated, downloaded, benchmarked or accepted on either physical device. Goal 23's RN host feasibility spike and Goal 24's home-presence foundation are already represented on `main`; Goal 25 is active only through the explicitly labelled first pet-state/action slice above. The rest of Goal 25 remains incomplete and must not be treated as accepted.
