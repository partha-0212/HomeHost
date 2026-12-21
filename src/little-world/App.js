import React, {useMemo, useState} from 'react';
import {
  Pressable,
  ScrollView,
  StatusBar,
  StyleSheet,
  Text,
  View,
} from 'react-native';
import CharacterAvatar from './CharacterAvatar';
import {
  CHARACTERS,
  chooseAccessory,
  chooseNextLine,
  getMoodPalette,
} from './characterCast';
import {
  ACTIONS,
  applyPetAction,
  createPetState,
  getPetMood,
} from './petState';

export default function App() {
  const [selectedId, setSelectedId] = useState('mochi');
  const [lineIds, setLineIds] = useState(() =>
    Object.fromEntries(CHARACTERS.map(character => [character.id, character.lines[0].id])),
  );
  const [accessories, setAccessories] = useState(() =>
    Object.fromEntries(CHARACTERS.map(character => [
      character.id,
      chooseAccessory(character, null),
    ])),
  );
  const [petStates, setPetStates] = useState(() =>
    Object.fromEntries(CHARACTERS.map(character => [character.id, createPetState()])),
  );
  const [reactions, setReactions] = useState({});

  const selectedCharacter = useMemo(
    () => CHARACTERS.find(character => character.id === selectedId) || CHARACTERS[0],
    [selectedId],
  );
  const selectedLine = selectedCharacter.lines.find(
    line => line.id === lineIds[selectedId],
  ) || selectedCharacter.lines[0];
  const petState = petStates[selectedId] || createPetState();
  const activeReaction = reactions[selectedId];
  const mood = getMoodPalette(activeReaction?.mood || getPetMood(petState));

  function showNextThought() {
    const next = chooseNextLine(selectedCharacter, lineIds[selectedId]);
    if (!next) return;
    setLineIds(previous => ({...previous, [selectedId]: next.id}));
  }
  
  function performPetAction(actionId) {
    const result = applyPetAction(petState, actionId);
    if (result.accepted) {
      setPetStates(previous => ({...previous, [selectedId]: result.state}));
    }
    setReactions(previous => ({
      ...previous,
      [selectedId]: {message: result.message, mood: result.reaction},
    }));
  }

  function shuffleAccessories() {
    setAccessories(previous => {
      const next = {...previous};
      CHARACTERS.forEach(character => {
        next[character.id] = chooseAccessory(character, previous[character.id]);
      });
      return next;
    });
  }

  return (
    <View style={styles.screen}>
      <StatusBar backgroundColor="#F8F1E8" barStyle="dark-content" />
      <ScrollView
        contentContainerStyle={styles.scrollContent}
        showsVerticalScrollIndicator={false}
      >
        <View style={styles.container}>
          <View style={styles.header}>
            <View style={styles.headerCopy}>
              <Text style={styles.eyebrow}>A LITTLE PLACE TO BELONG</Text>
              <Text style={styles.title}>Mochi's Little World</Text>
              <Text style={styles.subtitle}>Seven friends. One very cosy universe.</Text>
            </View>
            <View style={styles.previewPill}>
              <View style={styles.previewDot} />
              <Text style={styles.previewText}>CAST PREVIEW</Text>
            </View>
          </View>

          <View style={[styles.heroCard, {
            backgroundColor: mood.halo,
            borderColor: mood.border,
          }]}>
            <View style={styles.heroTopline}>
              <Text style={styles.sectionEyebrow}>TODAY'S LITTLE HELLO</Text>
              <View style={[styles.moodPill, {
                backgroundColor: mood.bubble,
                borderColor: mood.border,
              }]}>
                <Text style={[styles.moodText, {color: mood.ink}]}>
                  {mood.label.toUpperCase()}
                </Text>
              </View>
            </View>

            <View style={styles.heroBody}>
              <View style={styles.heroAvatar}>
                <CharacterAvatar
                  character={selectedCharacter}
                  mood={selectedLine.mood}
                  accessory={accessories[selectedId]}
                  size={142}
                />
              </View>
              <View style={styles.heroCopy}>
                <Text style={styles.characterName}>{selectedCharacter.name}</Text>
                <Text style={[styles.characterRole, {color: mood.ink}]}>
                  {selectedCharacter.role}
                </Text>
                <Text style={styles.characterDescription}>
                  {selectedCharacter.description}
                </Text>
              </View>
            </View>

            <View style={[styles.speechBubble, {
              backgroundColor: mood.bubble,
              borderColor: mood.border,
            }]}>
              <Text style={[styles.speechText, {color: mood.ink}]}>
                {activeReaction?.message || selectedLine.text}
              </Text>
              <Text style={[styles.speechMeta, {color: mood.ink}]}>
                {selectedCharacter.name.toUpperCase()}  ·  {mood.label.toUpperCase()}
              </Text>
            </View>

            <View style={styles.actionRow}>
              <Pressable
                accessibilityRole="button"
                accessibilityLabel={'Show another thought from ' + selectedCharacter.name}
                onPress={showNextThought}
                style={({pressed}) => [
                  styles.primaryButton,
                  pressed && styles.pressed,
                ]}
              >
                <Text style={styles.primaryButtonText}>Another thought ✦</Text>
              </Pressable>
              <Pressable
                accessibilityRole="button"
                accessibilityLabel="Randomise the crew's accessories"
                onPress={shuffleAccessories}
                style={({pressed}) => [
                  styles.secondaryButton,
                  pressed && styles.pressed,
                ]}
              >
                <Text style={styles.secondaryButtonText}>Shuffle accessories</Text>
              </Pressable>
            </View>
          </View>

          <View style={styles.castHeader}>
            <View>
              <Text style={styles.sectionEyebrow}>THE LITTLE CREW</Text>
              <Text style={styles.sectionTitle}>Meet the friends</Text>
            </View>
            <Text style={styles.castCount}>07 CHARACTERS</Text>
          </View>

          <View style={styles.castGrid}>
            {CHARACTERS.map(character => {
              const line = character.lines.find(
                item => item.id === lineIds[character.id],
              ) || character.lines[0];
              const characterMood = getMoodPalette(line.mood);
              const selected = character.id === selectedId;

              return (
                <Pressable
                  key={character.id}
                  accessibilityRole="button"
                  accessibilityState={{selected}}
                  accessibilityLabel={'Select ' + character.name + ', ' + character.role}
                  onPress={() => setSelectedId(character.id)}
                  style={({pressed}) => [
                    styles.castCard,
                    {
                      borderColor: selected ? characterMood.border : '#E9DED2',
                      backgroundColor: selected ? characterMood.halo : '#FFFCF8',
                    },
                    pressed && styles.pressed,
                  ]}
                >
                  <View style={styles.castAvatar}>
                    <CharacterAvatar
                      character={character}
                      mood={line.mood}
                      accessory={accessories[character.id]}
                      size={78}
                    />
                  </View>
                  <Text style={styles.castName}>{character.name}</Text>
                  <Text style={styles.castRole}>{character.role}</Text>
                  {selected && (
                    <View style={[styles.selectedMark, {backgroundColor: characterMood.border}]}>
                      <Text style={styles.selectedMarkText}>✓</Text>
                    </View>
                  )}
                </Pressable>
              );
            })}
          </View>

          <View style={styles.voiceNote}>
            <Text style={styles.voiceTitle}>The voice work stays separate</Text>
            <Text style={styles.voiceBody}>
              These are written thoughts with matching colours and expressions.
              This preview does not start TTS or alter the parallel voice pipeline.
            </Text>
            <Text style={styles.voiceFoot}>
              Pet-state simulation, room interactions and live voice remain separate steps.
            </Text>
            <Text style={styles.voiceFoot}>
              This is the Little World integration shell, not the finished pet room.
              The arcade, Settings and all six games remain native Android screens.
            </Text>
          </View>
        </View>
      </ScrollView>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {
    flex: 1,
    backgroundColor: '#F8F1E8',
  },
  scrollContent: {
    flexGrow: 1,
    paddingHorizontal: 17,
    paddingTop: 20,
    paddingBottom: 32,
  },
  container: {
    width: '100%',
    maxWidth: 760,
    alignSelf: 'center',
  },
  header: {
    flexDirection: 'row',
    alignItems: 'flex-start',
    justifyContent: 'space-between',
    marginBottom: 18,
  },
  headerCopy: {
    flex: 1,
    paddingRight: 8,
  },
  eyebrow: {
    color: '#9B7968',
    fontSize: 10,
    fontWeight: '900',
    letterSpacing: 1.7,
    marginBottom: 7,
  },
  title: {
    color: '#4F3935',
    fontSize: 26,
    fontWeight: '900',
    letterSpacing: -0.6,
  },
  subtitle: {
    color: '#92796D',
    fontSize: 12,
    marginTop: 5,
  },
  previewPill: {
    flexDirection: 'row',
    alignItems: 'center',
    backgroundColor: '#FFFDF9',
    borderColor: '#E9DED2',
    borderWidth: 1,
    borderRadius: 18,
    paddingHorizontal: 9,
    paddingVertical: 7,
    marginTop: 2,
  },
  previewDot: {
    width: 6,
    height: 6,
    borderRadius: 5,
    backgroundColor: '#86A879',
    marginRight: 6,
  },
  previewText: {
    color: '#80695E',
    fontSize: 8,
    fontWeight: '900',
    letterSpacing: 0.5,
  },
  heroCard: {
    borderRadius: 25,
    borderWidth: 1.4,
    padding: 16,
    shadowColor: '#8D7262',
    shadowOpacity: 0.08,
    shadowRadius: 14,
    shadowOffset: {width: 0, height: 7},
    elevation: 2,
  },
  heroTopline: {
    flexDirection: 'row',
    alignItems: 'center',
    justifyContent: 'space-between',
    marginBottom: 5,
  },
  sectionEyebrow: {
    color: '#92796D',
    fontSize: 9,
    fontWeight: '900',
    letterSpacing: 1.2,
  },
  moodPill: {
    borderWidth: 1,
    borderRadius: 15,
    paddingHorizontal: 9,
    paddingVertical: 5,
  },
  moodText: {
    fontSize: 8,
    fontWeight: '900',
    letterSpacing: 0.7,
  },
  heroBody: {
    flexDirection: 'row',
    alignItems: 'center',
    flexWrap: 'wrap',
    paddingTop: 4,
    paddingBottom: 8,
  },
  heroAvatar: {
    marginRight: 10,
    marginBottom: 6,
  },
  heroCopy: {
    flex: 1,
    minWidth: 165,
    paddingVertical: 8,
  },
  characterName: {
    color: '#4F3935',
    fontSize: 24,
    fontWeight: '900',
  },
  characterRole: {
    fontSize: 11,
    fontWeight: '900',
    marginTop: 3,
    marginBottom: 7,
  },
  characterDescription: {
    color: '#715B52',
    fontSize: 12,
    lineHeight: 18,
  },
  speechBubble: {
    borderWidth: 1.2,
    borderRadius: 17,
    paddingHorizontal: 14,
    paddingVertical: 12,
    marginTop: 1,
  },
  speechText: {
    fontSize: 14,
    fontWeight: '700',
    lineHeight: 21,
  },
  speechMeta: {
    fontSize: 8,
    fontWeight: '900',
    letterSpacing: 0.8,
    opacity: 0.72,
    marginTop: 8,
  },
  actionRow: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    marginTop: 12,
  },
  primaryButton: {
    backgroundColor: '#674B5D',
    borderRadius: 15,
    paddingHorizontal: 14,
    paddingVertical: 11,
    marginRight: 8,
    marginBottom: 7,
  },
  primaryButtonText: {
    color: '#FFF9F4',
    fontSize: 11,
    fontWeight: '900',
  },
  secondaryButton: {
    borderWidth: 1,
    borderColor: '#D7C8BA',
    backgroundColor: '#FFFDF9',
    borderRadius: 15,
    paddingHorizontal: 12,
    paddingVertical: 11,
    marginBottom: 7,
  },
  secondaryButtonText: {
    color: '#68564F',
    fontSize: 11,
    fontWeight: '800',
  },
  pressed: {
    opacity: 0.78,
    transform: [{scale: 0.985}],
  },
  castHeader: {
    flexDirection: 'row',
    alignItems: 'flex-end',
    justifyContent: 'space-between',
    marginTop: 23,
    marginBottom: 11,
  },
  sectionTitle: {
    color: '#4F3935',
    fontSize: 20,
    fontWeight: '900',
    marginTop: 4,
  },
  castCount: {
    color: '#A68C7E',
    fontSize: 8,
    fontWeight: '900',
    letterSpacing: 0.8,
    marginBottom: 3,
  },
  castGrid: {
    flexDirection: 'row',
    flexWrap: 'wrap',
    justifyContent: 'space-between',
  },
  castCard: {
    width: '48.5%',
    minHeight: 145,
    borderWidth: 1.2,
    borderRadius: 19,
    padding: 9,
    marginBottom: 10,
    alignItems: 'center',
  },
  castAvatar: {
    height: 84,
    alignItems: 'center',
    justifyContent: 'center',
  },
  castName: {
    color: '#4F3935',
    fontSize: 13,
    fontWeight: '900',
    marginTop: 4,
  },
  castRole: {
    color: '#8F786B',
    fontSize: 9,
    textAlign: 'center',
    marginTop: 3,
    lineHeight: 13,
  },
  selectedMark: {
    position: 'absolute',
    top: 7,
    right: 7,
    width: 19,
    height: 19,
    borderRadius: 10,
    alignItems: 'center',
    justifyContent: 'center',
  },
  selectedMarkText: {
    color: '#FFFFFF',
    fontSize: 11,
    fontWeight: '900',
  },
  voiceNote: {
    marginTop: 12,
    borderTopWidth: 1,
    borderTopColor: '#E7DCCF',
    paddingTop: 15,
  },
  voiceTitle: {
    color: '#6F5661',
    fontSize: 12,
    fontWeight: '900',
  },
  voiceBody: {
    color: '#89756B',
    fontSize: 10,
    lineHeight: 16,
    marginTop: 5,
  },
  voiceFoot: {
    color: '#A28E83',
    fontSize: 9,
    lineHeight: 14,
    marginTop: 5,
  },
});
