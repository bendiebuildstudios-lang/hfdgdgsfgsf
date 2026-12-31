package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Shared stage geometry for drawing, labels, and hit testing. Coordinates are GUI pixels. */
final class PartyLobbyLayout {
    record Slot(int index,int x,int floor,int radiusX,int radiusY,int modelSize,boolean rear) {
        int feet(){return floor;}
        int avatarTop(){return floor-Math.round(modelSize*1.82f);}
        int nameY(){return avatarTop()-12;}
        int petX(){return x+Math.round(radiusX*.64f);}
        int petSize(){return Math.max(7,Math.min(Math.round(modelSize*.78f),radiusX));}
        boolean petHit(double mx,double my){int size=petSize();return Math.abs(mx-petX())<=size*.64f+3&&my>=floor-size*1.5f-5&&my<=floor+5;}
    }
    static List<Slot> slots(int width,int height,int members){
        int frontFloor=Math.max(80,height-54),stageTop=61;
        boolean rear=members>4;
        int rearFloor=stageTop+Math.max(25,Math.round((frontFloor-stageTop)*.45f));
        int inset=overflowInset(width,members),available=width-inset;
        int step=Math.max(24,(available-20)/4),center=inset+available/2;
        int[] centers={center-step/2,center-3*step/2,center+step/2,center+3*step/2};
        int frontSpace=frontFloor-(rear?rearFloor+10:stageTop)-13;
        int fs=Math.max(7,Math.min(Math.round(step*.40f),Math.round(frontSpace*.46f)));
        int fr=Math.max(12,Math.min(70,Math.round(step*.40f)));
        List<Slot> list=new ArrayList<>();
        if(rear){
            int rs=Math.max(6,Math.min(Math.round(step*.28f),Math.round((rearFloor-stageTop-13)*.46f)));
            int rr=Math.max(10,Math.min(49,Math.round(fr*.71f)));
            for(int i=0;i<4;i++){
                int x=centers[i]+Math.round(step*.06f);
                list.add(new Slot(i+4,x,rearFloor,rr,Math.max(3,rr/6),rs,true));
            }
        }
        for(int i=0;i<4;i++)list.add(new Slot(i,centers[i],frontFloor,fr,Math.max(4,fr/5),fs,false));
        return List.copyOf(list);
    }
    static int overflowInset(int width,int members){return members>8?Math.min(136,Math.max(64,width/5)):0;}
    private PartyLobbyLayout(){}
}
