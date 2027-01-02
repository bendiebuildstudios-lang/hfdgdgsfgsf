package uk.bendiebuildstudios.partygames;
import java.util.*;
public class LavaFloorGeometrySmoke {
    static void ok(boolean b,String why){if(!b)throw new AssertionError(why);}
    static void tick(LavaRules.Session s,int cell,double base,double feet,boolean grounded){
        s.tick(LavaRules.x(s.width,cell)+.5,LavaRules.z(s.width,cell)+.5,cell,LavaFloorGeometry.contact(base,feet,grounded),LavaFloorGeometry.floorLevel(base,feet));
    }
    public static void main(String[] args){
        int width=9,length=15;var generated=LavaRules.generate(width,length,88);
        Set<Integer> safe=new HashSet<>(generated.safe());int unsafe=0;while(safe.contains(unsafe))unsafe++;
        for(int[] dir:new int[][]{{1,0},{-1,0},{0,1},{0,-1}}){
            int fx=dir[0],fz=dir[1];var grid=new LavaFloorGeometry.Grid(24,64,-18,fx,fz,width,length,safe);
            ok(grid.aligned(),"grid alignment");int hidden=0;
            for(int z=0;z<length;z++)for(int x=0;x<width;x++){
                int wx=(int)Math.floor(24+(x+.5)*fz+(z+.5)*fx),wz=(int)Math.floor(-18-(x+.5)*fx+(z+.5)*fz),cell=LavaRules.tile(width,x,z);
                ok(grid.bounds().contains(wx,63,wz),"all four orientations precise dirty box");
                ok(grid.cell(wx+.5,wz+.5)==cell,"inverse grid cell transform");
                ok(grid.hides(wx,63,wz)==!safe.contains(cell),"only unsafe physical floor layer");
                ok(!grid.hides(wx,62,wz)&&!grid.hides(wx,64,wz),"no above/below real blocks hidden");
                if(grid.hides(wx,63,wz))hidden++;
            }
            ok(hidden==width*length-safe.size(),"exact unsafe count");
            ok(!grid.hides(grid.bounds().minX()-1,63,grid.bounds().minZ()),"outside arena untouched");
        }
        ok(!new LavaFloorGeometry.Grid(24,64.5,-18,1,0,width,length,safe).aligned(),"non-full-block floor fallback");
        ok(LavaFloorGeometry.visualOffset(false,true)==-1&&LavaFloorGeometry.visualOffset(true,true)==0&&LavaFloorGeometry.visualOffset(false,false)==0,"visual one-block only when mask ready");
        var match=new LavaRules.Session(width,length,generated.start(),generated.finish(),safe,LavaRules.Mode.PARKOUR,true);
        tick(match,generated.start(),64,65,true);ok(match.health==20&&match.checkpoint==generated.start(),"raised start safe");
        int next=safe.stream().filter(c->c!=generated.start()&&c!=generated.finish()).findFirst().orElseThrow();
        tick(match,next,64,65,true);ok(match.health==20&&match.checkpoint==next,"raised stepping stone/checkpoint");
        for(int i=0;i<11;i++)tick(match,unsafe,64,65,true);
        ok(match.health<20,"one block above unsafe tile still lava");
        int health=match.health;
        for(int i=0;i<11;i++)tick(match,next,64,66,true);
        ok(match.health<health,"two above not allowed");
        for(int i=0;i<11;i++)tick(match,next,64,62.9,false);
        ok(match.health<health,"falling below is contact even without grounded flag");
        var solo=new LavaRules.Session(width,length,generated.start(),generated.finish(),safe,LavaRules.Mode.PARKOUR,false);
        tick(solo,unsafe,64,65,true);ok(solo.recovering,"solo fall");
        tick(solo,generated.start(),64,65,true);ok(!solo.recovering&&solo.health==20,"raised checkpoint recovers");
        tick(solo,generated.finish(),64,65,true);ok(solo.complete,"raised finish counts");
        System.out.println("LavaFloorGeometrySmoke PASS");
    }
}
