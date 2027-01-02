package uk.bendiebuildstudios.partygames;

/** Original bounded voxel targets. Only the equipped block cosmetic changes; hit geometry, chart and controls do not. */
final class RideCreativeTargets {
    private RideCreativeTargets(){}
    record Palette(String id,int left,int right,int pair){}
    static final Palette CRYSTAL=new Palette("ride_block_crystal",0xff49e2ba,0xffa77bff,0xffffd75a);
    static final Palette CITRUS=new Palette("ride_block_citrus",0xffb7eb48,0xffff9a37,0xfff05bb9);
    static final Palette STAR=new Palette("ride_block_star",0xff7773f7,0xffffcc49,0xff43e5dc);
    static final Palette SWEETS=new Palette("ride_block_sweets",0xffff80b8,0xff67ebc4,0xffb985ff);
    static final int DEFAULT_PAIR=0xffad68f5;
    static Palette palette(String style){
        if(style==null)return null;
        return switch(style){case "ride_block_crystal"->CRYSTAL;case "ride_block_citrus"->CITRUS;case "ride_block_star"->STAR;case "ride_block_sweets"->SWEETS;default->null;};
    }
    static boolean supports(String style){return palette(style)!=null;}
    private static int distance(int a,int b){
        int r=(a>>>16&255)-(b>>>16&255),g=(a>>>8&255)-(b>>>8&255),c=(a&255)-(b&255);
        return r*r+g*g+c*c;
    }
    static int color(String style,int lane,boolean paired,int legacyLeft,int legacyRight){
        Palette p=palette(style);
        if(p!=null)return paired?p.pair():lane==0?p.left():p.right();
        if(!paired)return lane==0?legacyLeft:legacyRight;
        int[] alternatives={DEFAULT_PAIR,0xffffd75a,0xff4cf5c8,0xfff7f8ff};
        int best=DEFAULT_PAIR,score=Math.min(distance(best,legacyLeft),distance(best,legacyRight));
        if(score>=90*90)return best; // classic red+blue keeps its familiar purple
        for(int c:alternatives){int d=Math.min(distance(c,legacyLeft),distance(c,legacyRight));if(d>score){score=d;best=c;}}
        return best;
    }
    // Glyph is used as a raised solid voxel silhouette, not a flat texture. Different
    // symbols create distinct facets, wedge divisions, wrapped highlights and depth.
    private static final String[] GEM={
        "....*....","...*++...","..*++++..",".*++#+++.","*++###+++",".++###++.","..+###+..","...#+#...","....#...."};
    private static final String[] SLICE={
        "..#####..",".#+++++#.","#+++*+++#","#+++*+++#","#***#***#","#+++*+++#","#+++*+++#",".#+++++#.","..#####.."};
    private static final String[] SHINE={
        "....*....","....*....","...*+*...","***+++***",".+++++++.","..++#++..","..+#.#+..",".+#...#+.",".#.....#."};
    private static final String[] SWEET={
        "#.......#","##.....##","#+#...#+#",".##*+*##.","..#+*+#..",".##+*+##.","#+#...#+#","##.....##","#.......#"};
    private static int shade(int c,char kind){
        double f=kind=='*'?.38:kind=='#'?.25:0;int goal=kind=='*'?255:0;
        int r=c>>>16&255,g=c>>>8&255,b=c&255;
        return (c&0xff000000)|((int)(r+(goal-r)*f)<<16)|((int)(g+(goal-g)*f)<<8)|(int)(b+(goal-b)*f);
    }
    private record Patch(int x,int y,int w,int h,char kind){}
    private static java.util.List<Patch> compile(String[] rows){
        char[][] cells=new char[rows.length][];for(int y=0;y<rows.length;y++)cells[y]=rows[y].toCharArray();
        var result=new java.util.ArrayList<Patch>();
        for(int y=0;y<cells.length;y++)for(int x=0;x<cells[y].length;x++){
            char kind=cells[y][x];if(kind=='.')continue;int w=1,h=1;
            while(x+w<cells[y].length&&cells[y][x+w]==kind)w++;
            extend:while(y+h<cells.length){for(int col=x;col<x+w;col++)if(cells[y+h][col]!=kind)break extend;h++;}
            for(int row=y;row<y+h;row++)for(int col=x;col<x+w;col++)cells[row][col]='.';
            result.add(new Patch(x,y,w,h,kind));
        }
        return java.util.List.copyOf(result);
    }
    private static final java.util.Map<String,java.util.List<Patch>> PATCHES=java.util.Map.of(
        CRYSTAL.id(),compile(GEM),CITRUS.id(),compile(SLICE),STAR.id(),compile(SHINE),SWEETS.id(),compile(SWEET));
    static void draw2D(RideScenery.Paint out,String style,int cx,int cy,int size,int tint){
        var patches=style==null?null:PATCHES.get(style);if(patches==null||size<=0)return;
        int left=cx-size/2,top=cy-size/2;
        if(size<7){out.rect(left,top,size,size,tint);return;}
        for(var p:patches){
            int x0=left+p.x()*size/9,x1=left+(p.x()+p.w())*size/9;
            int y0=top+p.y()*size/9,y1=top+(p.y()+p.h())*size/9;
            if(x1>x0&&y1>y0)out.rect(x0,y0,x1-x0,y1-y0,shade(tint,p.kind()));
        }
    }
    static void draw3D(RideScenery3D.Boxes out,String style,float x,float y,float z,float w,float h,float d,int tint){
        var patches=style==null?null:PATCHES.get(style);if(patches==null||w<=0||h<=0||d<=0)return;
        for(var p:patches){
            float x0=x+p.x()*w/9,x1=x+(p.x()+p.w())*w/9;
            float y0=y+(9-p.y()-p.h())*h/9,y1=y+(9-p.y())*h/9;
            // Every visible leading face stays at the real note front. The merged
            // facets are genuine extruded geometry; immutable patches avoid per-frame work.
            out.add(x0,y0,z,x1-x0,y1-y0,d*(p.kind()=='#'?.57f:p.kind()=='*'?.70f:1f),shade(tint,p.kind()));
        }
    }
}
