package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerPerspectiveProjectionSmoke {
    static void require(boolean b,String why){if(!b)throw new AssertionError(why);}
    public static void main(String[] args){
        var b=new TowerPerspectiveProjection.Bounds(0,0,0,3,3,3);
        var sample=(TowerPerspectiveProjection.Sampler)(x,y,z)->x==1&&y==1&&z==1?1:0;
        var v=new TowerPerspectiveProjection.Vec(0,0,0);
        var f=TowerPerspectiveProjection.trace(new TowerPerspectiveProjection.Vec(1.5,1.5,5),new TowerPerspectiveProjection.Vec(0,0,-1),b,sample);require(f!=null&&f.nz()==1,"front face");
        f=TowerPerspectiveProjection.trace(new TowerPerspectiveProjection.Vec(1.5,-2,1.5),new TowerPerspectiveProjection.Vec(0,1,0),b,sample);require(f!=null&&f.ny()==-1,"underside");
        f=TowerPerspectiveProjection.trace(new TowerPerspectiveProjection.Vec(1.5,5,1.5),new TowerPerspectiveProjection.Vec(0,-1,0),b,sample);require(f!=null&&f.ny()==1,"top face");
        f=TowerPerspectiveProjection.trace(new TowerPerspectiveProjection.Vec(-2,1.5,1.5),new TowerPerspectiveProjection.Vec(1,0,0),b,sample);require(f!=null&&f.nx()==-1,"left face");
        f=TowerPerspectiveProjection.trace(new TowerPerspectiveProjection.Vec(5,1.5,1.5),new TowerPerspectiveProjection.Vec(-1,0,0),b,sample);require(f!=null&&f.nx()==1,"right face");
        f=TowerPerspectiveProjection.trace(new TowerPerspectiveProjection.Vec(1.5,1.5,-2),new TowerPerspectiveProjection.Vec(0,0,1),b,sample);require(f!=null&&f.nz()==-1,"back face");
        require(TowerPerspectiveProjection.trace(new TowerPerspectiveProjection.Vec(1.5,1.5,5),new TowerPerspectiveProjection.Vec(0,0,-1),b,(x,y,z)->z==3?-1:sample.at(x,y,z))==null,"unknown front blocks stop without leaking behind");
        var cam=TowerPerspectiveProjection.Camera.of(v,new TowerPerspectiveProjection.Settings(180,-15,1.62,-1,-1,2,2,0d,List.of()));
        var point=cam.eye().add(cam.ray(.3,.7).mul(10));double[] uv=cam.project(point);require(Math.abs(uv[0]-.3)<1e-9&&Math.abs(uv[1]-.7)<1e-9,"ray/project roundtrip");
        List<TowerPerspectiveProjection.UV> grid=new ArrayList<>();for(int y=0;y<4;y++)for(int x=0;x<4;x++)grid.add(new TowerPerspectiveProjection.UV(x/3d,y/3d));
        var s=new TowerPerspectiveProjection.Settings(0,0,1.62,-1,-1,2,2,null,grid);var q=s.warp(.2,.8);require(Math.abs(q.u()-.2)<1e-9&&Math.abs(q.v()-.8)<1e-9,"identity UV");
        var counts=TowerPerspectiveProjection.budget(new int[]{4,4,4,4},10);int work=0;for(int n:counts)work+=n*n;require(work<=10,"subtile cap");
        require(TowerPerspectiveProjection.MAX_RAY_WORK<=8_000_000&&TowerPerspectiveProjection.MAX_RAYS<=36000,"visibility cap");
        System.out.println("Tower perspective geometry smoke passed");
    }
}
