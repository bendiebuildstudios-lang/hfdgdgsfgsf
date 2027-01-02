package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Responsive square preview cards, with separate action and count areas. */
final class VoteCardLayout {
    static final int PAGE_SIZE=3;
    record Card(int x,int y,int w,int h,int imageX,int imageY,int imageSize,int titleY,int buttonY,int buttonH,int countY){}
    private VoteCardLayout(){}
    static List<Card> cards(int left,int width,int top,int bottom,int count){
        if(count<1||width<30||bottom-top<65)return List.of();count=Math.min(PAGE_SIZE,count);
        int gap=Math.max(4,Math.min(12,width/40)),space=width-(count-1)*gap,art=Math.max(8,Math.min(170,Math.min(space/count-12,bottom-top-58)));
        int w=art+12,h=art+57,total=count*w+(count-1)*gap;if(total>width)return List.of();int x=left+(width-total)/2,y=top+Math.max(0,(bottom-top-h)/2);
        List<Card> cards=new ArrayList<>();for(int i=0;i<count;i++){int xx=x+i*(w+gap);cards.add(new Card(xx,y,w,h,xx+6,y+5,art,y+art+10,y+art+23,18,y+art+46));}return List.copyOf(cards);
    }
    record Fit(int x,int y,int w,int h){}
    static Fit contain(int x,int y,int side,int imageW,int imageH){
        if(side<=0||imageW<=0||imageH<=0)return new Fit(x,y,0,0);double scale=Math.min(side/(double)imageW,side/(double)imageH);int w=Math.max(1,Math.min(side,(int)Math.round(imageW*scale))),h=Math.max(1,Math.min(side,(int)Math.round(imageH*scale)));return new Fit(x+(side-w)/2,y+(side-h)/2,w,h);
    }
}
