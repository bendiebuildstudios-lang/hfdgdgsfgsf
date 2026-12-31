package uk.bendiebuildstudios.partygames;
import java.util.*;
/** Select one eligible picture theme and eight different pairs. Never exposes the hidden deck to peers. */
final class MemoryThemeDeck{
    private MemoryThemeDeck(){}
    static int[] build(List<List<Integer>> pools,Random rng){
        List<List<Integer>> eligible=new ArrayList<>();
        for(List<Integer> pool:pools){List<Integer> unique=new ArrayList<>(new LinkedHashSet<>(pool));if(unique.size()>=8)eligible.add(unique);}
        if(eligible.isEmpty())throw new IllegalArgumentException("No memory theme has eight pictures");
        List<Integer> images=new ArrayList<>(eligible.get(rng.nextInt(eligible.size())));
        Collections.shuffle(images,rng);List<Integer> cards=new ArrayList<>(16);
        for(int i=0;i<8;i++){cards.add(images.get(i));cards.add(images.get(i));}
        Collections.shuffle(cards,rng);return cards.stream().mapToInt(Integer::intValue).toArray();
    }
}
