package com.homehost.redmipad;

import org.junit.Test;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

public class MergeAudioProfileTest {
 @Test public void everyDoublingValueReceivesItsOwnRisingPitchAndIntensity() {
  float priorRate=0f, priorIntensity=0f;
  long[] values={4L,8L,16L,32L,64L,128L,256L,512L,1024L,2048L,4096L};
  for(long value:values){
   MergeAudioProfile p=MergeAudioProfile.forHighestMergedValue(value);
   assertEquals(value,p.mergedValue());
   assertTrue(p.playbackRate()>priorRate);
   assertTrue(p.intensityMultiplier()>priorIntensity);
   assertTrue(p.playbackRate()>=0.5f && p.playbackRate()<=2f);
   assertTrue(p.intensityMultiplier()>0f && p.intensityMultiplier()<=1f);
   priorRate=p.playbackRate(); priorIntensity=p.intensityMultiplier();
  }
 }
 @Test public void sampleCharacterChangesAtLargeMergeBoundary(){
  assertFalse(MergeAudioProfile.forHighestMergedValue(128L).usesLargeSample());
  assertTrue(MergeAudioProfile.forHighestMergedValue(256L).usesLargeSample());
  assertTrue(MergeAudioProfile.forHighestMergedValue(4096L).usesLargeSample());
 }
 @Test public void highValuesSaturateWithinSoundPoolLimits(){
  MergeAudioProfile p=MergeAudioProfile.forHighestMergedValue(1L<<20);
  assertEquals(1.65f,p.playbackRate(),0.0001f);
  assertEquals(1f,p.intensityMultiplier(),0.0001f);
 }
 @Test public void invalidAndNonMergeValuesDoNotCreateProfiles(){
  assertNull(MergeAudioProfile.forHighestMergedValue(0L));
  assertNull(MergeAudioProfile.forHighestMergedValue(2L));
  assertNull(MergeAudioProfile.forHighestMergedValue(6L));
  assertNull(MergeAudioProfile.forHighestMergedValue(-4L));
 }
}
