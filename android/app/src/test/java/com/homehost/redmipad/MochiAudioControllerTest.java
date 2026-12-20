package com.homehost.redmipad;

import org.junit.Test;
import static org.junit.Assert.assertEquals;

public class MochiAudioControllerTest {
 @Test public void effectiveVolumeCombinesGlobalAndPerGameLevels(){
  assertEquals(56,MochiAudioController.effectivePercent(false,75,75));
  assertEquals(55,MochiAudioController.effectivePercent(false,55,100));
  assertEquals(0,MochiAudioController.effectivePercent(false,0,100));
  assertEquals(0,MochiAudioController.effectivePercent(true,100,100));
 }
 @Test public void effectiveVolumeClampsOutOfRangePreferences(){
  assertEquals(0,MochiAudioController.effectivePercent(false,-20,100));
  assertEquals(100,MochiAudioController.effectivePercent(false,180,130));
  assertEquals(25,MochiAudioController.effectivePercent(false,50,50));
 }
 @Test public void musicLookupCoversAllSixIntegratedGameSoundtracks(){
  assertEquals(R.raw.music_4096_quiet_gears,MochiAudioController.musicResourceForGame("4096"));
  assertEquals(R.raw.music_maze_moonwell_glade,MochiAudioController.musicResourceForGame("maze"));
  assertEquals(R.raw.music_tetris_peak_performance,MochiAudioController.musicResourceForGame("tetris"));
  assertEquals(R.raw.music_snake_harmony_in_the_mists,MochiAudioController.musicResourceForGame("snake"));
  assertEquals(R.raw.music_minesweeper_dark_woods,MochiAudioController.musicResourceForGame("minesweeper"));
  assertEquals(R.raw.music_sudoku_slow_stride,MochiAudioController.musicResourceForGame("sudoku"));
  assertEquals(0,MochiAudioController.musicResourceForGame("unknown"));
 }
}
