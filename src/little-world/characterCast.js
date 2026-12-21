export const MOOD_PALETTES = {
  delighted: {
    label: 'Delighted',
    bubble: '#FFF2C6',
    border: '#DFAE47',
    accent: '#F2C45A',
    ink: '#4D3B35',
    halo: '#FFFFE1A3',
  },
  curious: {
    label: 'Curious',
    bubble: '#E4F4EE',
    border: '#79AFA0',
    accent: '#69A998',
    ink: '#344943',
    halo: '#FFD1EEE4',
  },
  playful: {
    label: 'Playful',
    bubble: '#FFE5EC',
    border: '#D8879C',
    accent: '#E78AA5',
    ink: '#523A45',
    halo: '#FFFFD5E0',
  },
  mockOffended: {
    label: 'Mock offended',
    bubble: '#FFE3DA',
    border: '#D47C70',
    accent: '#DF9383',
    ink: '#573D39',
    halo: '#FFFFC6B5',
  },
  supportive: {
    label: 'Supportive',
    bubble: '#E8EDF7',
    border: '#8B9ABC',
    accent: '#9DACCE',
    ink: '#3E465C',
    halo: '#FFD8E0F4',
  },
  concerned: {
    label: 'Concerned',
    bubble: '#E5F0F8',
    border: '#7DABC7',
    accent: '#86B4CF',
    ink: '#364A5B',
    halo: '#FFD2E8F6',
  },
  focused: {
    label: 'Focused',
    bubble: '#E9F0DF',
    border: '#8CA56D',
    accent: '#9DBA7C',
    ink: '#424A35',
    halo: '#FFDDE9CC',
  },
  calm: {
    label: 'Calm',
    bubble: '#F0EAF8',
    border: '#A08CC6',
    accent: '#B3A2D5',
    ink: '#4D435E',
    halo: '#FFE5DAF5',
  },
  sleepy: {
    label: 'Sleepy',
    bubble: '#ECECF7',
    border: '#9DA3CA',
    accent: '#B0B6DD',
    ink: '#42445D',
    halo: '#FFDFE3F6',
  },
  hungry: {
    label: 'Hungry',
    bubble: '#FFEBDD',
    border: '#D39B6D',
    accent: '#E3AD78',
    ink: '#594538',
    halo: '#FFFFE0C5',
  },
  bashful: {
    label: 'Bashful',
    bubble: '#FCE8EE',
    border: '#D695AA',
    accent: '#E8A4B6',
    ink: '#59404B',
    halo: '#FFFFD9E5',
  },
};

export const CHARACTERS = [
  {
    id: 'mochi',
    name: 'Mochi',
    role: 'Lead companion · host',
    description: 'The heart of the little world. Welcomes you, holds the crew together and sets the tone for each visit.',
    body: '#FFF7EA',
    outline: '#60405B',
    blush: '#F2A9B7',
    silhouette: 'cat',
    defaultMood: 'curious',
    voiceStatus: 'existing-kiki-selection',
    accessories: ['✦', '🧣', '🔔'],
    lines: [
      {id: 'littleworld.mochi.001', text: 'I have a tiny theory. Want to hear it?', mood: 'curious'},
      {id: 'littleworld.mochi.002', text: 'The whole little crew is glad you are here.', mood: 'delighted'},
      {id: 'littleworld.mochi.003', text: 'We can take today one small step at a time.', mood: 'calm'},
      {id: 'littleworld.mochi.004', text: 'I was not napping. I was thinking horizontally.', mood: 'playful'},
    ],
  },
  {
    id: 'pip',
    name: 'Pip',
    role: 'Scout · messenger',
    description: 'Carries invitations, spots new routes and brings news back from the edges of the world.',
    body: '#FFE36D',
    outline: '#81502B',
    blush: '#F5A58F',
    silhouette: 'chick',
    defaultMood: 'playful',
    voiceStatus: 'voice-pending',
    accessories: ['🎒', '🗺️', '🪶'],
    lines: [
      {id: 'littleworld.pip.001', text: 'I found a shortcut. It might be the scenic route.', mood: 'playful'},
      {id: 'littleworld.pip.002', text: 'The map is upside down, not me.', mood: 'mockOffended'},
      {id: 'littleworld.pip.003', text: 'A new path! I have already packed.', mood: 'delighted'},
      {id: 'littleworld.pip.004', text: 'I spotted something interesting just around the corner.', mood: 'curious'},
    ],
  },
  {
    id: 'nori',
    name: 'Nori',
    role: 'Caretaker · comfort keeper',
    description: 'Keeps the world cosy, reminds the crew to rest and makes rough moments feel manageable.',
    body: '#FFF5E9',
    outline: '#815B4B',
    blush: '#F1B0A5',
    silhouette: 'hamster',
    defaultMood: 'calm',
    voiceStatus: 'voice-pending',
    accessories: ['🧣', '🎀', '☁'],
    lines: [
      {id: 'littleworld.nori.001', text: 'No rush. We can make this a gentle little day.', mood: 'calm'},
      {id: 'littleworld.nori.002', text: 'A tricky moment does not undo all your progress.', mood: 'supportive'},
      {id: 'littleworld.nori.003', text: 'I saved the comfiest cushion for you.', mood: 'bashful'},
      {id: 'littleworld.nori.004', text: 'A tiny pause can be part of a very good plan.', mood: 'sleepy'},
    ],
  },
  {
    id: 'sunny',
    name: 'Sunny',
    role: 'Celebration spark',
    description: 'Turns small wins, milestones and good teamwork into warm little celebrations.',
    body: '#FFD85A',
    outline: '#89512E',
    blush: '#F5A18B',
    silhouette: 'blob',
    defaultMood: 'delighted',
    voiceStatus: 'voice-pending',
    accessories: ['⭐', '🌞', '🎀'],
    lines: [
      {id: 'littleworld.sunny.001', text: 'That deserves a gold star and a happy wiggle!', mood: 'delighted'},
      {id: 'littleworld.sunny.002', text: 'Small progress is still sparkle-worthy.', mood: 'delighted'},
      {id: 'littleworld.sunny.003', text: 'I brought extra sunshine. Just in case.', mood: 'playful'},
      {id: 'littleworld.sunny.004', text: 'Look at us, growing brighter together.', mood: 'bashful'},
    ],
  },
  {
    id: 'miso',
    name: 'Miso',
    role: 'Quiet planner',
    description: 'Thinks before acting, notices patterns and helps the crew stay grounded without giving away answers.',
    body: '#FFF0D8',
    outline: '#765244',
    blush: '#EFB7A9',
    silhouette: 'blob',
    defaultMood: 'focused',
    voiceStatus: 'voice-pending',
    accessories: ['👓', '📖', '🍃'],
    lines: [
      {id: 'littleworld.miso.001', text: 'I noticed a pattern. I am still checking it.', mood: 'focused'},
      {id: 'littleworld.miso.002', text: 'A patient look can reveal a lot.', mood: 'calm'},
      {id: 'littleworld.miso.003', text: 'I made a plan. It has a backup plan.', mood: 'playful'},
      {id: 'littleworld.miso.004', text: 'We can find the clue without skipping the thinking.', mood: 'curious'},
    ],
  },
  {
    id: 'berry',
    name: 'Berry',
    role: 'Playmaker · comic relief',
    description: 'Starts harmless mischief, invents tiny games and keeps the crew laughing without being unkind.',
    body: '#F58E9E',
    outline: '#7B3D43',
    blush: '#FFD0C6',
    silhouette: 'blob',
    defaultMood: 'playful',
    voiceStatus: 'voice-pending',
    accessories: ['🌼', '🎀', '💗'],
    lines: [
      {id: 'littleworld.berry.001', text: 'I have a plan. It is only a little chaotic.', mood: 'playful'},
      {id: 'littleworld.berry.002', text: 'I was being mysterious. It looked cooler in my head.', mood: 'bashful'},
      {id: 'littleworld.berry.003', text: 'The rules are friendlier when you add a tiny dance.', mood: 'delighted'},
      {id: 'littleworld.berry.004', text: 'I am absolutely innocent. Look at this face.', mood: 'mockOffended'},
    ],
  },
  {
    id: 'matcha',
    name: 'Matcha',
    role: 'Puzzle scout · clue spotter',
    description: 'Explores routes, notices clues and asks good questions without spoiling the puzzle.',
    body: '#AFC36D',
    outline: '#5B5733',
    blush: '#E5A18E',
    silhouette: 'blob',
    defaultMood: 'curious',
    voiceStatus: 'voice-pending',
    accessories: ['🧭', '🔎', '🍃'],
    lines: [
      {id: 'littleworld.matcha.001', text: 'There is a clue nearby. Let us look carefully.', mood: 'curious'},
      {id: 'littleworld.matcha.002', text: 'A good route begins with noticing the details.', mood: 'focused'},
      {id: 'littleworld.matcha.003', text: 'I will point out the pattern, not solve it for you.', mood: 'calm'},
      {id: 'littleworld.matcha.004', text: 'That little mystery deserves a closer look.', mood: 'playful'},
    ],
  },
];

export function getMoodPalette(mood) {
  return MOOD_PALETTES[mood] || MOOD_PALETTES.calm;
}

export function chooseAccessory(character, previous) {
  const options = character.accessories || ['✦'];
  if (options.length < 2) return options[0];
  const filtered = options.filter(item => item !== previous);
  const choices = filtered.length ? filtered : options;
  return choices[Math.floor(Math.random() * choices.length)];
}

export function chooseNextLine(character, previousId) {
  const options = character.lines || [];
  if (options.length < 2) return options[0] || null;
  const filtered = options.filter(line => line.id !== previousId);
  const choices = filtered.length ? filtered : options;
  return choices[Math.floor(Math.random() * choices.length)];
}
