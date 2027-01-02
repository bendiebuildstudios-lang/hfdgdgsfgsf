package uk.bendiebuildstudios.partygames;

/** A soft texture-refinement target must never become a geometry exclusion in FULL mode. */
final class TowerCoverageBudget {
    private TowerCoverageBudget(){}
    static int slots(int existing,int requested,int limit,boolean full){
        if(existing<0||requested<0)throw new IllegalArgumentException("Negative coverage size");
        return full?requested:Math.max(0,limit-existing);
    }
    static int[] refinement(int[] wanted,int existing,int softTextureLimit){
        // Every discovered patch receives at least one tile, even if the atlas is full.
        int[] safe=wanted.clone();for(int i=0;i<safe.length;i++)safe[i]=Math.max(1,Math.min(4,safe[i]));
        int allowance=Math.max(safe.length,Math.max(0,softTextureLimit-existing));
        return TowerPerspectiveProjection.budget(safe,allowance);
    }
    static int total(int[] count){int sum=0;for(int n:count)sum=Math.addExact(sum,Math.multiplyExact(n,n));return sum;}
    static boolean coarse(int existing,int fine,int softTextureLimit){return (long)existing+Math.max(1,fine)>softTextureLimit;}
}
