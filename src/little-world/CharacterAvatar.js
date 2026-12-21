import React from 'react';
import {Text, View} from 'react-native';

function Ear({style, innerColor}) {
  return (
    <View style={[{
      position: 'absolute',
      width: 25,
      height: 27,
      borderRadius: 9,
      backgroundColor: '#FFF7F0',
      borderWidth: 2.5,
      borderColor: '#74564B',
      alignItems: 'center',
      justifyContent: 'center',
    }, style]}>
      <View style={{
        width: 12,
        height: 15,
        borderRadius: 8,
        backgroundColor: innerColor || '#F4D6C8',
      }}/>
    </View>
  );
}

export default function CharacterAvatar({
  character,
  mood = 'calm',
  accessory = '✦',
  size = 112,
}) {
  const isCat = character.silhouette === 'cat';
  const isChick = character.silhouette === 'chick';
  const isHamster = character.silhouette === 'hamster';
  const isBlob = character.silhouette === 'blob';
  const delighted = mood === 'delighted';
  const sleepy = mood === 'sleepy';
  const focused = mood === 'focused';
  const playful = mood === 'playful' || mood === 'mockOffended';
  const mouth = sleepy ? '⌣' : delighted ? 'ᴗ' : focused ? '﹏' : playful ? 'ω' : '‿';
  const outline = character.outline;
  const bodySize = size * 0.72;

  return (
    <View
      accessible
      accessibilityLabel={character.name + ', ' + character.role}
      style={{width: size, height: size, alignItems: 'center', justifyContent: 'center'}}
    >
      <View style={{
        position: 'absolute',
        width: size * 0.88,
        height: size * 0.88,
        borderRadius: size,
        backgroundColor: '#FFFFFF',
        opacity: 0.36,
        borderWidth: 2,
        borderColor: character.blush,
      }}/>

      {isCat && (
        <>
          <View style={{
            position: 'absolute',
            right: size * 0.08,
            bottom: size * 0.19,
            width: size * 0.3,
            height: size * 0.17,
            borderRadius: size,
            borderWidth: 6,
            borderColor: '#684A91',
            borderLeftColor: 'transparent',
            transform: [{rotate: '-18deg'}],
          }}/>
          <Ear
            innerColor="#F0D5CD"
            style={{left: size * 0.18, top: size * 0.08, transform: [{rotate: '-19deg'}]}}
          />
          <Ear
            innerColor="#F0D5CD"
            style={{right: size * 0.17, top: size * 0.05, transform: [{rotate: '18deg'}]}}
          />
        </>
      )}

      {isHamster && (
        <>
          <View style={{
            position: 'absolute',
            left: size * 0.15,
            top: size * 0.08,
            width: size * 0.25,
            height: size * 0.25,
            borderRadius: size,
            backgroundColor: character.outline,
          }}>
            <View style={{
              position: 'absolute',
              left: 6,
              top: 6,
              right: 6,
              bottom: 6,
              borderRadius: size,
              backgroundColor: '#EBC5B6',
            }}/>
          </View>
          <View style={{
            position: 'absolute',
            right: size * 0.15,
            top: size * 0.08,
            width: size * 0.25,
            height: size * 0.25,
            borderRadius: size,
            backgroundColor: character.outline,
          }}>
            <View style={{
              position: 'absolute',
              left: 6,
              top: 6,
              right: 6,
              bottom: 6,
              borderRadius: size,
              backgroundColor: '#EBC5B6',
            }}/>
          </View>
        </>
      )}

      {isChick && (
        <>
          <View style={{
            position: 'absolute',
            left: size * 0.07,
            top: size * 0.36,
            width: size * 0.28,
            height: size * 0.27,
            borderRadius: size,
            backgroundColor: character.body,
            borderWidth: 2,
            borderColor: outline,
            transform: [{rotate: '-26deg'}],
          }}/>
          <View style={{
            position: 'absolute',
            right: size * 0.07,
            top: size * 0.36,
            width: size * 0.28,
            height: size * 0.27,
            borderRadius: size,
            backgroundColor: character.body,
            borderWidth: 2,
            borderColor: outline,
            transform: [{rotate: '26deg'}],
          }}/>
          <View style={{
            position: 'absolute',
            top: size * 0.08,
            width: size * 0.18,
            height: size * 0.22,
            borderTopLeftRadius: size,
            borderTopRightRadius: size,
            backgroundColor: character.body,
            borderWidth: 2,
            borderColor: outline,
            transform: [{rotate: '12deg'}],
          }}/>
        </>
      )}

      <View style={{
        position: 'absolute',
        width: bodySize,
        height: bodySize * (isChick ? 1.02 : 1.08),
        borderRadius: isCat ? size * 0.27 : isBlob ? size * 0.36 : size * 0.43,
        borderTopLeftRadius: isCat ? size * 0.35 : isBlob ? size * 0.43 : size * 0.42,
        borderTopRightRadius: isCat ? size * 0.35 : isBlob ? size * 0.43 : size * 0.42,
        borderBottomLeftRadius: isChick ? size * 0.48 : isBlob ? size * 0.34 : size * 0.39,
        borderBottomRightRadius: isChick ? size * 0.48 : isBlob ? size * 0.34 : size * 0.39,
        backgroundColor: character.body,
        borderColor: outline,
        borderWidth: 3,
        alignItems: 'center',
        justifyContent: 'center',
        top: size * 0.16,
      }}>
        {isHamster && (
          <View style={{
            position: 'absolute',
            bottom: size * 0.13,
            width: size * 0.39,
            height: size * 0.22,
            borderRadius: size,
            backgroundColor: '#FFFDF8',
          }}/>
        )}

        <View style={{
          position: 'absolute',
          top: size * 0.29,
          width: size * 0.45,
          flexDirection: 'row',
          alignItems: 'center',
          justifyContent: 'space-between',
        }}>
          <View style={{
            width: size * 0.09,
            height: sleepy ? 3 : size * 0.12,
            borderRadius: size,
            backgroundColor: outline,
            transform: [{rotate: focused ? '-10deg' : '0deg'}],
          }}/>
          <View style={{
            width: size * 0.09,
            height: sleepy ? 3 : size * 0.12,
            borderRadius: size,
            backgroundColor: outline,
            transform: [{rotate: focused ? '10deg' : '0deg'}],
          }}/>
        </View>

        <View style={{
          position: 'absolute',
          top: size * 0.45,
          left: size * 0.12,
          width: size * 0.13,
          height: size * 0.08,
          borderRadius: size,
          backgroundColor: character.blush,
          opacity: 0.9,
        }}/>
        <View style={{
          position: 'absolute',
          top: size * 0.45,
          right: size * 0.12,
          width: size * 0.13,
          height: size * 0.08,
          borderRadius: size,
          backgroundColor: character.blush,
          opacity: 0.9,
        }}/>

        {isChick && (
          <View style={{
            position: 'absolute',
            top: size * 0.43,
            width: size * 0.13,
            height: size * 0.1,
            borderRadius: size,
            backgroundColor: '#E78D43',
          }}/>
        )}
        <Text style={{
          position: 'absolute',
          top: size * 0.48,
          color: outline,
          fontSize: size * 0.22,
          fontWeight: '800',
          lineHeight: size * 0.25,
        }}>{mouth}</Text>
      </View>

      {isChick && (
        <View style={{
          position: 'absolute',
          bottom: size * 0.04,
          flexDirection: 'row',
          gap: size * 0.18,
        }}>
          <View style={{width: size * 0.14, height: 5, borderRadius: 6, backgroundColor: '#D98C49'}}/>
          <View style={{width: size * 0.14, height: 5, borderRadius: 6, backgroundColor: '#D98C49'}}/>
        </View>
      )}

      <View style={{
        position: 'absolute',
        right: size * 0.01,
        top: size * 0.03,
        minWidth: size * 0.25,
        height: size * 0.25,
        borderRadius: size,
        backgroundColor: '#FFFEFA',
        borderWidth: 1.5,
        borderColor: character.blush,
        alignItems: 'center',
        justifyContent: 'center',
        paddingHorizontal: 2,
      }}>
        <Text style={{fontSize: size * 0.17}}>{accessory}</Text>
      </View>
    </View>
  );
}
