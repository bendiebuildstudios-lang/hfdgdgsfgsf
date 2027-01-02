package uk.bendiebuildstudios.partygames;
/** Common bounded mouse-wheel paging. Positive wheel means previous page. */
final class MenuWheel {
    private MenuWheel(){}
    static int page(int current,int count,double delta){int last=Math.max(0,count-1),safe=Math.max(0,Math.min(current,last));return !Double.isFinite(delta)||delta==0?safe:Math.max(0,Math.min(last,safe+(delta>0?-1:1)));}
}
