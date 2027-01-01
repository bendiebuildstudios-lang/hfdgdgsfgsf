package uk.bendiebuildstudios.partygames;
import java.util.*;
public class SmallWorldAudioCueSmoke {
 private static void ck(boolean x,String why){if(!x)throw new AssertionError(why);}
 public static void main(String[]args){
  long end=SmallWorldPath.REFERENCE_DURATION; Set<String> release=new HashSet<>(),classic=new HashSet<>();
  long[] starts={0,18000,40000,105000,133000,198000,210000,240000,250000,295000,325000,340000,410000,480000,530000,585000,635000,730000,780000,800000,end};
  String[] keys={"load","dispatch","greeting","north","europe","drop_a","palace","drop_b","asia","india","egypt","africa","oceania","tropical","latin","north_am","finale","lift","return","exit"};
  long total=0;for(int i=0;i<keys.length;i++){var cue=SmallWorldAudioCue.at(starts[i],end,false);ck(cue.key().equals(keys[i]),"release "+keys[i]);ck(cue.durationMs()==starts[i+1]-starts[i],"duration "+keys[i]);total+=cue.durationMs();release.add(cue.key());}
  ck(total==end,"full route sound duration");
  for(long t=0;t<=end;t+=1000){var q=SmallWorldAudioCue.at(t,end,true);classic.add(q.key());
      var theme=SmallWorldClassicPath.theme(t,end).name().toLowerCase(Locale.ROOT);
      ck(q.key().startsWith(theme)||theme.equals("drop")&&q.key().startsWith("drop_"),"classic "+theme+" vs "+q.key());
      ck(release.contains(q.key()),"classic uses shared media");}
  ck(classic.size()==16,"classic unique cues="+classic.size());
  ck(SmallWorldAudioCue.at(420000,end*2,false).key().equals("palace"),"scaled release");
  ck(SmallWorldAudioCue.at(-1,end,false).key().equals("load"),"clamp start");ck(SmallWorldAudioCue.at(end+10,end,false).key().equals("exit"),"clamp end");
  System.out.println("Small World shared audio cue smoke passed");
 }
}
