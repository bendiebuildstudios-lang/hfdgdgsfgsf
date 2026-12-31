package uk.bendiebuildstudios.partygames;
public final class RideLyricsSmoke {
 public static void main(String[] args){
  var cues=RideLyrics.parse("[00:03.25]Sample caption one\n[00:06.100][00:09.10]Sample caption two\n[ar:Example]");
  if(cues.size()!=3||cues.get(0).ms()!=3250||cues.get(1).ms()!=6100||cues.get(2).ms()!=9100)throw new AssertionError("timestamps");
  if(!RideLyrics.flights(cues,3250).get(0).left()||RideLyrics.flights(cues,6100).get(0).left()||!RideLyrics.flights(cues,12000).isEmpty())throw new AssertionError("alternating flights");
  System.out.println("Ride lyrics smoke passed");
 }
}