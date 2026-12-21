# Mochi character cast, expressions and dialogue

This document defines the expanded companion cast used by the native game companion. The existing Mochi identity remains the lead; the supporting mascots are recurring friends with distinct jobs, not interchangeable recolours.

## Cast and roles

| Character | Visual identity | Project role | Dialogue behaviour |
|---|---|---|---|
| **Mochi** | Ivory cloud-foxling, curled plum tail, teal forehead spark, rosy cheeks | Lead companion, host and emotional anchor | Welcomes the player, bridges the crew's scenes and remains the primary character identity. The existing Kiki voice selection belongs to Mochi only. |
| **Pip** | Sunny yellow chick, feather curl and tiny satchel | Scout and messenger | Carries invitations, spots routes, announces arrivals and brings short energetic observations. |
| **Nori** | Soft cream hamster, warm ear patches and rounded paws | Caretaker and comfort keeper | Encourages breaks, responds gently to mistakes and supports the player after difficult rounds. Never guilt-trips or nags. |
| **Sunny** | Golden rounded blob with bright cheeks | Celebration spark | Reacts to milestones, wins, merges, line clears and small progress with warm celebrations. |
| **Miso** | Vanilla bean/blob, book and leaf details | Quiet planner | Notices patterns, suggests patience and gives calm observations without revealing puzzle answers. |
| **Berry** | Strawberry-pink bean/blob, bow or flower clip | Playmaker and comic relief | Adds harmless mischief, playful teasing and funny asides. Never turns mock-offence into hostility. |
| **Matcha** | Sage-green bean/blob, explorer cap or magnifier | Puzzle scout and clue spotter | Looks for routes, clues and logical patterns. Gives observations, not answers or spoilers. |

The first four blob colours in the supplied reference are treated as separate friends: Sunny (gold), Miso (vanilla), Berry (pink) and Matcha (sage). Pip and Nori are separate characters; they are not Mochi costumes.

## Emotion and colour language

The character's base colour stays recognisable. The mood is communicated through the speech bubble, the soft halo behind the avatar, cheek/expression details and a restrained accent—not by randomly recolouring the entire character.

| Emotion | Palette direction | Typical moments |
|---|---|---|
| Delighted | warm butter/gold | wins, big merges, milestones and celebrations |
| Curious | mint/teal | starts, progress, clues and new discoveries |
| Playful | strawberry/blush | snacks, speed-ups, cheeky asides and harmless mischief |
| Mock-offended | soft peach/coral | uninvited entrances only; visibly playful |
| Supportive | muted lavender/blue | loss, mine hit, reset and encouragement |
| Concerned | light sky blue | crowded boards, wall danger, high stacks and last mines |
| Focused | gentle sage | logic, pattern work and careful deductions |
| Calm | pale lavender | undo, hints and route planning |
| Sleepy | periwinkle | rest and quiet Little World moments |
| Hungry | warm peach | food and snack interactions |
| Bashful | rose-blush | compliments and affection |
| Confused | soft violet | surprising or unclear moments |
| Disappointed | blue-grey | mild setbacks; never shaming |
| Smug | muted rose-lilac | playful wins and knowingly cheeky moments |

The mapping is event-led and local. It does not call a model, network service or audio component.

## Accessories

Accessory choice is random at the moment a new line appears, but it is constrained by the character's own small pool. The immediately previous accessory is avoided where the pool allows it. This provides variation without changing the character's silhouette or role.

- Mochi: teal spark, plum scarf or bell.
- Pip: satchel, feather clip or tiny map.
- Nori: soft scarf, pajama cap or bow.
- Sunny: star clip, sun pin or bow.
- Miso: glasses, book or leaf pin.
- Berry: flower clip, bow or heart pin.
- Matcha: explorer cap, magnifier or leaf pin.

The rendering rig is native Canvas drawing with no bitmap dependency, 3D engine, downloaded art pack or per-frame image allocation. Reduced-motion behaviour and the existing companion layout remain controlled by the existing host code.

## Dialogue expansion and stable content keys

The current cold-start bank contains **280** welcome phrases and stays unchanged. That bank is already intentionally large and is separate from the contextual companion dialogue.

The contextual banks are expanded instead:

- Home comments: **50 → 100** unique lines. The home speaker remains Mochi, while references to the other characters make the world feel shared.
- Game companion: approximately **250 → approximately 500** available event variants across the six games, including invited/uninvited entrances and context-sensitive outcomes. The original Mochi text remains first in each pool; the new cast-aware variants are appended.

New home keys use \`home.mochi.NNN\`. Game keys use \`game.<game>.<event>.<context>.<NN>\`. Existing \`chooseLine(...)\` callers keep the same string-returning API. The additive \`chooseDialogue(...)\` selection returns the stable key, text and character presentation state together, so a future audio bank can bind a clip to the exact line without searching by transcript.

## Voice boundary

This change deliberately does **not** implement or alter TTS, voice generation, audio playback, the audio controller, sound-pool routing, model loading, speech recognition or audio manifests.

- Mochi retains the already-selected Kiki voice identity.
- Supporting cast members have stable speaker IDs, but their voice profiles remain \`voice-pending\`; they are not silently mapped to Kiki.
- The content selection exposes a stable line ID and emotion/character metadata. The parallel voice work can consume those identifiers independently.
- Home/game screens still use authored local text only. No microphone, live LLM or runtime TTS is introduced here.

## Acceptance checks

- Seven unique character profiles with distinct roles.
- Character selection changes with the event and game context.
- Mood palettes are distinct and harmonise with the line's event tone.
- Accessory selection is constrained to each character and avoids immediate repeats.
- Home comment bank contains about 100 unique entries.
- All six games expose expanded event pools; the original string API remains available.
- Dialogue line IDs remain available separately from spoken audio.
- No changes to the audio controller, voice model, speech recogniser or audio asset manifest.


## React Native Little World cast preview

The same seven characters are exposed in the React Native Little World entry. The flower placeholder is replaced by a selectable roster and a featured-character panel.

- Select any character to feature their identity, role and description.
- Cycle authored written thoughts; each character has four initial sample thoughts with stable \`littleworld.<speaker>.<NNN>\` IDs and mood tags.
- The mood tag drives the thought bubble/halo colours and expression treatment.
- Accessories are randomly selected from the character's own accessory pool. The shuffle action avoids an immediate repeat where alternatives exist.
- The avatar system uses React Native core Views and Text only; no separate image pack, native module or third-party animation engine was introduced.

This RN surface remains a cast preview/integration shell. It does not implement pet needs/state, the full pet-room interaction loop, conversation memory, microphone capture or live speech.

## Voice readiness

Stable identifiers are deliberately consistent in purpose, not identical between content domains: native home lines use \`home.mochi.NNN\`, native game lines use \`game.<game>.<event>.<context>.<NN>\`, and the Little World preview uses \`littleworld.<speaker>.<NNN>\`. This allows the voice work to bind audio by explicit content identity without guessing from transcript text.

Mochi keeps the existing Kiki voice identity. Supporting speakers remain \`voice-pending\`. This integration does not contain the voice catalog/player/scheduler, TTS runtime, generated audio clips, speech recogniser, microphone capture or audio manifests. The separate voice implementation remains a follow-on change.
