package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class TowerHulkFinaleSmoke {
    private static void need(boolean ok,String why){if(!ok)throw new AssertionError(why);}
    public static void main(String[] args){
        var a=TowerHulkFinale.anchor(-160,-60,-20,-100,38,45,-145,110,0,1,List.of(
            new TowerHulkFinale.Sample(-130.5,34,12.5),new TowerHulkFinale.Sample(-131.5,33,12.5),
            new TowerHulkFinale.Sample(-129.5,34,13.5),new TowerHulkFinale.Sample(-110.5,-30,30.5)));
        need(a.y()==35&&a.x()<-127&&a.x()>-134&&a.z()>8&&a.z()<14,"upper tower roof band, not lower wing or generic stage center");
        need(a.scale()>3&&Math.abs(Math.hypot(a.nx(),a.nz())-1)<.001,"huge model and viewer-facing anchor");
        var roof=TowerHulkFinale.anchor(-160,-60,-20,-100,38,45,-145,110,0,1,List.of(new TowerHulkFinale.Sample(-130.5,34,12.5)),true);
        need(roof.x()==-130.5&&roof.z()==12.5&&roof.y()==35,"exact surveyed roof support without front-plane offset");
        var empty=TowerHulkFinale.anchor(1,2,3,8,20,10,Double.NaN,Double.NaN,0,0,List.of());
        need(empty.y()==21&&empty.x()>=1&&empty.x()<=9&&empty.z()>=3&&empty.z()<=11&&empty.nz()==1,"bounded fallback");
        need(!TowerHulkFinale.active(-1)&&TowerHulkFinale.active(0)&&!TowerHulkFinale.active(TowerHulkFinale.DURATION_MS),"static preview/end boundaries");
        boolean roared=false;int nRoars=0;double yaw=0,dist=0,peak=0;
        var colors=new HashSet<Integer>();
        for(long age=0;age<=TowerHulkFinale.DURATION_MS;age+=25){
            var f=TowerHulkFinale.frame(age);
            if(TowerHulkFinale.roarDue(age,roared)){roared=true;nRoars++;}
            need(f.yaw()>=yaw&&f.away()>=dist,"smooth turn/jump progression");
            need(f.alpha()>=0&&f.alpha()<=1,"fade bounds");
            yaw=f.yaw();dist=f.away();peak=Math.max(peak,f.jump());
            final int[] count={0};
            TowerHulkFinale.model(f,(x,y,z,w,h,d,c)->{
                need(Double.isFinite(x+y+z+w+h+d)&&w>0&&h>0&&d>0,"model finite");
                need(x>=-2.25&&x+w<=2.25&&y>=-.05&&y+h<4.1&&z>=-1.25&&z+d<1.35,"body bounds");
                colors.add(c);count[0]++;
            });
            need(count[0]>40&&count[0]<100,"bounded humanoid model");
        }
        need(nRoars==1&&!TowerHulkFinale.roarDue(TowerHulkFinale.ROAR_MS+TowerHulkFinale.ROAR_WINDOW_MS+1,false),"single local roar and no stale replay");
        need(TowerHulkFinale.frame(1800).left()>.99&&TowerHulkFinale.frame(1800).right()==0&&TowerHulkFinale.frame(2600).right()>.99&&TowerHulkFinale.frame(3400).left()>.99&&TowerHulkFinale.frame(4200).right()>.99,"alternating chest pounds");
        need(TowerHulkFinale.frame(4800).roar()>.99&&yaw==180&&dist>9&&peak>2&&TowerHulkFinale.frame(TowerHulkFinale.DURATION_MS).jump()<0&&TowerHulkFinale.frame(TowerHulkFinale.DURATION_MS).alpha()==0,"roar, turn, high jump, descent and exit");
        need(colors.containsAll(Set.of(0xff5d993d,0xff656093,0xff293426,0xffe7e5d1)),"green skin, purple shorts, dark hair and mouth");
        long age=NightShowFrames.END_MS+TowerHulkFinale.DURATION_MS-1;
        need(NightShowFrames.reconcileStart(0,age+1234,age,true)==1234,"late synchronized finale client");
        System.out.println("Hulk finale: roof anchor, poses, bounds, chest pounds, local roar, turn, jump and sync verified.");
    }
}
