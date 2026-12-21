/**
 * Root entry for the isolated Little World React Native surface.
 * The native Mochi Hub application and its six games remain Java Activities.
 */
import {AppRegistry} from 'react-native';
import LittleWorldPreview from './src/little-world/App';

AppRegistry.registerComponent('MochiLittleWorld', () => LittleWorldPreview);
