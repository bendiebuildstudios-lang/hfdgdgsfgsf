package uk.bendiebuildstudios.partygames;
import java.util.*;
class MemoryThemeDeckSmoke{
 public static void main(String[] args){
  List<List<Integer>> themes=new ArrayList<>();for(int t=1;t<=3;t++){List<Integer> pool=new ArrayList<>();for(int i=1;i<=30;i++)pool.add(t*1000+i);themes.add(pool);}
  Set<Integer> seenThemes=new HashSet<>();Set<String> seenDecks=new HashSet<>();for(int k=0;k<60;k++){int[] cards=MemoryThemeDeck.build(themes,new Random(k*127463L));if(cards.length!=16)throw new AssertionError("deck");int theme=cards[0]/1000;seenThemes.add(theme);Map<Integer,Integer> counts=new HashMap<>();for(int n:cards){if(n/1000!=theme)throw new AssertionError("mixed themes");counts.merge(n,1,Integer::sum);}if(counts.size()!=8||counts.values().stream().anyMatch(v->v!=2))throw new AssertionError("pairs");seenDecks.add(Arrays.toString(cards));}if(seenThemes.size()<2||seenDecks.size()<40)throw new AssertionError("variation");System.out.println("One-theme memory deck passed 60 rounds");
 }
}
