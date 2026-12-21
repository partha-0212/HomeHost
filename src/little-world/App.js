import React from 'react';
import {
  StatusBar,
  StyleSheet,
  Text,
  View,
} from 'react-native';

const palette = {
  background: '#FAF4F0',
  surface: '#FFFFFF',
  ink: '#302936',
  muted: '#625A67',
  plum: '#684A91',
  rose: '#B84770',
  teal: '#277A72',
  border: '#DED0DC',
  lavender: '#E9DFF4',
  blush: '#F5E3EA',
};

export default function LittleWorldPreview() {
  return (
    <View style={styles.screen}>
      <StatusBar backgroundColor={palette.background} barStyle="dark-content" />
      <View style={styles.content}>
        <View style={styles.topLine}>
          <Text style={styles.brand}>MOCHI HUB</Text>
          <View style={styles.previewPill}>
            <Text style={styles.previewPillText}>PREVIEW</Text>
          </View>
        </View>

        <View style={styles.hero}>
          <View style={styles.mascotHalo}>
            <View style={styles.mascotCore}>
              <Text style={styles.mascotMark}>✿</Text>
            </View>
            <View style={styles.sparkleOne} />
            <View style={styles.sparkleTwo} />
          </View>

          <Text style={styles.eyebrow}>A LITTLE PLACE OF OUR OWN</Text>
          <Text style={styles.title}>Mochi's Little World</Text>
          <Text style={styles.subtitle}>
            A cozy corner for tiny adventures, soft moments and a very curious companion.
          </Text>
        </View>

        <View style={styles.infoCard}>
          <Text style={styles.cardEyebrow}>BROWNFIELD INTEGRATION CHECK</Text>
          <Text style={styles.cardTitle}>The Little World doorway is here.</Text>
          <Text style={styles.cardBody}>
            This preview is hosted by React Native inside the existing native Mochi Hub app.
            The arcade, Settings and all six games remain native Android screens.
          </Text>
          <View style={styles.divider} />
          <Text style={styles.cardFoot}>
            This is an integration shell, not the finished pet room. Interactions, pet state,
            offline conversation and voice are deliberately not loaded in this step.
          </Text>
        </View>

        <View style={styles.backHint}>
          <View style={styles.backDot} />
          <Text style={styles.backText}>Use Android Back to return to the arcade.</Text>
        </View>
      </View>
    </View>
  );
}

const styles = StyleSheet.create({
  screen: {flex: 1, backgroundColor: palette.background},
  content: {
    flex: 1, width: '100%', maxWidth: 640, alignSelf: 'center',
    paddingHorizontal: 26, paddingTop: 18, paddingBottom: 28,
    justifyContent: 'space-between',
  },
  topLine: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between',
  },
  brand: {
    color: palette.muted, fontSize: 11, fontWeight: '800', letterSpacing: 2.2,
  },
  previewPill: {
    borderRadius: 30, backgroundColor: palette.lavender,
    paddingHorizontal: 13, paddingVertical: 7,
  },
  previewPillText: {
    color: palette.plum, fontSize: 10, fontWeight: '800', letterSpacing: 1.2,
  },
  hero: {alignItems: 'center', paddingTop: 16, paddingBottom: 18},
  mascotHalo: {
    width: 154, height: 154, borderRadius: 77, backgroundColor: palette.blush,
    alignItems: 'center', justifyContent: 'center', marginBottom: 26, position: 'relative',
  },
  mascotCore: {
    width: 112, height: 112, borderRadius: 56, backgroundColor: palette.surface,
    borderWidth: 1, borderColor: palette.border, alignItems: 'center', justifyContent: 'center',
  },
  mascotMark: {
    color: palette.rose, fontSize: 58, lineHeight: 68, fontWeight: '500',
  },
  sparkleOne: {
    position: 'absolute', width: 13, height: 13, borderRadius: 7,
    backgroundColor: '#D8B66B', top: 13, right: 21,
  },
  sparkleTwo: {
    position: 'absolute', width: 8, height: 8, borderRadius: 4,
    backgroundColor: palette.teal, bottom: 23, left: 13,
  },
  eyebrow: {
    color: palette.rose, fontSize: 10, fontWeight: '800',
    letterSpacing: 2, textAlign: 'center', marginBottom: 10,
  },
  title: {
    color: palette.ink, fontSize: 30, fontWeight: '800',
    letterSpacing: -0.9, textAlign: 'center',
  },
  subtitle: {
    color: palette.muted, fontSize: 15, lineHeight: 23,
    textAlign: 'center', maxWidth: 390, marginTop: 12,
  },
  infoCard: {
    backgroundColor: palette.surface, borderWidth: 1, borderColor: palette.border,
    borderRadius: 22, padding: 20,
  },
  cardEyebrow: {
    color: palette.teal, fontSize: 9, fontWeight: '800',
    letterSpacing: 1.5, marginBottom: 9,
  },
  cardTitle: {color: palette.ink, fontSize: 18, fontWeight: '800', lineHeight: 24},
  cardBody: {color: palette.muted, fontSize: 13, lineHeight: 20, marginTop: 8},
  divider: {height: 1, backgroundColor: palette.border, marginVertical: 15},
  cardFoot: {color: palette.muted, fontSize: 12, lineHeight: 18},
  backHint: {
    flexDirection: 'row', alignItems: 'center', justifyContent: 'center', paddingTop: 14,
  },
  backDot: {
    width: 7, height: 7, borderRadius: 4, backgroundColor: palette.rose, marginRight: 9,
  },
  backText: {color: palette.muted, fontSize: 12, fontWeight: '600'},
});
