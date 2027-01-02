package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Deterministic, bounded indexed-color canvas shared by normal, solo and revealed drawings.
 * A weight-zero point is a flood fill; it lives in the same ordered stroke stream as the pen.
 */
final class PartyDrawingCanvas {
    static final int W=240,H=144,WHITE=11;
    private final int[] pixels=new int[W*H],queue=new int[W*H];
    private List<PartyDrawingGames.Stroke> previous=List.of();
    PartyDrawingCanvas(){Arrays.fill(pixels,WHITE);}
    int at(int x,int y){return pixels[y*W+x];}
    void update(List<PartyDrawingGames.Stroke> ink){
        int limit=Math.min(650,ink.size()),start=previous.size();
        if(start>limit||!previous.equals(ink.subList(0,Math.min(start,limit)))){
            Arrays.fill(pixels,WHITE);previous=List.of();start=0;
        }
        if(start==limit)return;
        for(int i=start;i<limit;i++)apply(ink.get(i));
        previous=List.copyOf(ink.subList(0,limit));
    }
    private void apply(PartyDrawingGames.Stroke s){
        if(s==null||!PartyDrawingRules.validStroke(s.x1(),s.y1(),s.x2(),s.y2(),s.pen(),s.weight(),12))return;
        int x=s.x1()*(W-1)/1000,y=s.y1()*(H-1)/1000,x2=s.x2()*(W-1)/1000,y2=s.y2()*(H-1)/1000;
        if(s.weight()==0){fill(x,y,s.pen());return;}
        int radius=switch(s.weight()){case 1->0;case 2->1;case 3->3;default->5;};
        int dx=Math.abs(x2-x),sx=x<x2?1:-1,dy=-Math.abs(y2-y),sy=y<y2?1:-1,err=dx+dy;
        while(true){
            for(int yy=Math.max(0,y-radius);yy<=Math.min(H-1,y+radius);yy++)
                Arrays.fill(pixels,yy*W+Math.max(0,x-radius),yy*W+Math.min(W-1,x+radius)+1,s.pen());
            if(x==x2&&y==y2)break;
            int e=2*err;if(e>=dy){err+=dy;x+=sx;}if(e<=dx){err+=dx;y+=sy;}
        }
    }
    private void fill(int x,int y,int color){
        int root=y*W+x,old=pixels[root];if(old==color)return;
        int head=0,tail=1;queue[0]=root;pixels[root]=color;
        while(head<tail){
            int p=queue[head++],col=p%W,row=p/W;
            if(col>0&&pixels[p-1]==old){pixels[p-1]=color;queue[tail++]=p-1;}
            if(col<W-1&&pixels[p+1]==old){pixels[p+1]=color;queue[tail++]=p+1;}
            if(row>0&&pixels[p-W]==old){pixels[p-W]=color;queue[tail++]=p-W;}
            if(row<H-1&&pixels[p+W]==old){pixels[p+W]=color;queue[tail++]=p+W;}
        }
    }
}
