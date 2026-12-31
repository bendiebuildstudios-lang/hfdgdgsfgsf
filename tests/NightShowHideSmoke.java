import uk.bendiebuildstudios.partygames.NightShowHideBounds;
import java.util.Arrays;
public class NightShowHideSmoke {
    private static int cases;
    private static void check(boolean ok){cases++;if(!ok)throw new AssertionError("case "+cases);}
    private static void rejected(Runnable r){cases++;try{r.run();throw new AssertionError("case "+cases+" accepted invalid bounds");}catch(IllegalArgumentException expected){}}
    public static void main(String[] args){
        var b=NightShowHideBounds.between(18,65,31,-2,63,15);
        check(b.contains(-2,63,15));check(b.contains(18,65,31));check(!b.contains(-3,63,15));
        check(!b.contains(18,66,31));check(!b.contains(18,65,32));
        check(b.size().equals("21×3×17"));
        check(Arrays.equals(b.sectionsWithNeighbors(),new int[]{-1,3,0,1,4,2}));
        var c=NightShowHideBounds.between(-16,-16,-16,-16,-16,-16);
        check(c.size().equals("1×1×1"));check(Arrays.equals(c.sectionsWithNeighbors(),new int[]{-2,-2,-2,-1,-1,-1}));
        rejected(()->new NightShowHideBounds(5,0,0,4,0,0));
        rejected(()->NightShowHideBounds.between(0,0,0,160,0,0));
        rejected(()->NightShowHideBounds.between(0,0,0,159,159,159));
        rejected(()->NightShowHideBounds.between(0,-2049,0,0,0,0));
        rejected(()->NightShowHideBounds.between(Integer.MIN_VALUE,0,0,0,0,0));
        check(NightShowHideBounds.between(0,0,0,63,63,63).contains(63,63,63));
        System.out.println("Tower hide-area bounds: "+cases+" checks passed.");
    }
}
