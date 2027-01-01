package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Pure, bounded pinhole projection onto cached block faces. No world writes. */
final class TowerPerspectiveProjection {
    static final int GRID=4,MAX_RAY_WORK=8_000_000,MAX_RAYS=35000;
    record Vec(double x,double y,double z){
        Vec add(Vec b){return new Vec(x+b.x,y+b.y,z+b.z);}
        Vec sub(Vec b){return new Vec(x-b.x,y-b.y,z-b.z);}
        Vec mul(double k){return new Vec(x*k,y*k,z*k);}
        double dot(Vec b){return x*b.x+y*b.y+z*b.z;}
        Vec cross(Vec b){return new Vec(y*b.z-z*b.y,z*b.x-x*b.z,x*b.y-y*b.x);}
    }
    /** Source UVs use top-left origin. The optional grid maps destination to source. */
    record UV(double u,double v){
        UV{if(!Double.isFinite(u)||!Double.isFinite(v)||u<-.5||u>1.5||v<-.5||v>1.5)throw new IllegalArgumentException("Perspective UV outside safe range");}
    }
    record Settings(double yaw,double pitch,double eyeHeight,double left,double bottom,double width,double height,Double dronePlane,List<UV> grid){
        Settings{
            if(!Double.isFinite(yaw+pitch+eyeHeight+left+bottom+width+height)||yaw< -180||yaw>180||pitch< -85||pitch>85||eyeHeight<.5||eyeHeight>3||Math.abs(left)>8||Math.abs(bottom)>8||width<.02||height<.02||width>8||height>8||Math.abs(left+width)>8||Math.abs(bottom+height)>8||(dronePlane!=null&&(!Double.isFinite(dronePlane)||Math.abs(dronePlane)>1024)))throw new IllegalArgumentException("Invalid perspective camera");
            grid=grid==null?List.of():List.copyOf(grid);
            if(!grid.isEmpty()){
                if(grid.size()!=GRID*GRID)throw new IllegalArgumentException("Perspective UV grid must contain 16 points");
                for(int y=0;y<GRID;y++)for(int x=0;x<GRID;x++){UV p=grid.get(y*GRID+x);if(x>0&&p.u()<=grid.get(y*GRID+x-1).u()||y>0&&p.v()<=grid.get((y-1)*GRID+x).v())throw new IllegalArgumentException("Perspective UV grid must remain monotonic");}
            }
        }
        UV warp(double u,double v){
            if(grid.isEmpty())return new UV(u,v);
            double x=Math.max(0,Math.min(GRID-1,u*(GRID-1))),y=Math.max(0,Math.min(GRID-1,v*(GRID-1)));
            int i=Math.min(GRID-2,(int)x),j=Math.min(GRID-2,(int)y);double a=x-i,b=y-j;
            UV p=grid.get(j*GRID+i),q=grid.get(j*GRID+i+1),r=grid.get((j+1)*GRID+i),s=grid.get((j+1)*GRID+i+1);
            return new UV((p.u()*(1-a)+q.u()*a)*(1-b)+(r.u()*(1-a)+s.u()*a)*b,(p.v()*(1-a)+q.v()*a)*(1-b)+(r.v()*(1-a)+s.v()*a)*b);
        }
    }
    record Camera(Vec eye,Vec forward,Vec right,Vec up,Settings settings){
        static Camera of(Vec feet,Settings s){
            double yaw=Math.toRadians(s.yaw()),pitch=Math.toRadians(s.pitch()),cp=Math.cos(pitch);
            Vec f=new Vec(-Math.sin(yaw)*cp,-Math.sin(pitch),Math.cos(yaw)*cp);
            Vec r=new Vec(-Math.cos(yaw),0,-Math.sin(yaw));
            return new Camera(feet.add(new Vec(0,s.eyeHeight(),0)),f,r,r.cross(f),s);
        }
        Vec ray(double u,double v){return forward.add(right.mul(settings.left()+u*settings.width())).add(up.mul(settings.bottom()+(1-v)*settings.height()));}
        /** Destination UV (unwarped). Null when behind the lens. */
        double[] project(Vec world){
            Vec d=world.sub(eye);double depth=d.dot(forward);if(depth<.01)return null;
            return new double[]{(d.dot(right)/depth-settings.left())/settings.width(),1-(d.dot(up)/depth-settings.bottom())/settings.height()};
        }
        int pixel(Vec world,int width,int height){
            double[] uv=project(world);if(uv==null||uv[0]<0||uv[0]>=1||uv[1]<0||uv[1]>=1)return -1;
            UV p=settings.warp(uv[0],uv[1]);if(p.u()<0||p.u()>=1||p.v()<0||p.v()>=1)return -1;
            return (int)(p.v()*height)*width+(int)(p.u()*width);
        }
    }
    record Bounds(int x,int y,int z,int X,int Y,int Z){
        Bounds{if(X<x||Y<y||Z<z||X-x>=256||Y-y>=256||Z-z>=256)throw new IllegalArgumentException("Perspective stage bounds out of range");}
        int steps(){return Math.min(800,X-x+Y-y+Z-z+10);}
        boolean inside(int a,int b,int c){return a>=x&&a<=X&&b>=y&&b<=Y&&c>=z&&c<=Z;}
    }
    record Face(int x,int y,int z,int nx,int ny,int nz){
        Vec center(){return new Vec(x+.5+nx*.5,y+.5+ny*.5,z+.5+nz*.5);}
        Vec uAxis(){return ny!=0?new Vec(1,0,0):new Vec(nz,0,-nx);}
        Vec vAxis(){return ny!=0?new Vec(0,0,-ny):new Vec(0,1,0);}
        Vec point(double u,double v){return center().add(uAxis().mul(u)).add(vAxis().mul(v));}
    }
    interface Sampler{int at(int x,int y,int z);}
    interface ShapeSampler{List<TowerPartialGeometry.Box> at(int x,int y,int z);}
    static Face trace(Vec origin,Vec direction,Bounds b,Sampler sampler){return traceInternal(origin,direction,b,sampler,null);}
    static Face traceShaped(Vec origin,Vec direction,Bounds b,ShapeSampler sampler){return traceInternal(origin,direction,b,null,sampler);}
    private static Face traceInternal(Vec origin,Vec direction,Bounds b,Sampler sampler,ShapeSampler shapes){
        double[] o={origin.x(),origin.y(),origin.z()},d={direction.x(),direction.y(),direction.z()},lo={b.x(),b.y(),b.z()},hi={b.X()+1d,b.Y()+1d,b.Z()+1d};
        double entry=0,exit=Double.POSITIVE_INFINITY;int entryAxis=-1;
        for(int i=0;i<3;i++){
            if(Math.abs(d[i])<1e-9){if(o[i]<lo[i]||o[i]>=hi[i])return null;continue;}
            double a=(lo[i]-o[i])/d[i],c=(hi[i]-o[i])/d[i],near=Math.min(a,c),far=Math.max(a,c);
            if(near>entry){entry=near;entryAxis=i;}exit=Math.min(exit,far);
        }
        if(exit<entry+.000001||exit<0)return null;
        double start=entry+.000001;int[] cell=new int[3],step=new int[3],normal=new int[3];double[] next=new double[3],delta=new double[3];
        for(int i=0;i<3;i++){
            cell[i]=(int)Math.floor(o[i]+d[i]*start);step[i]=d[i]>=0?1:-1;
            if(Math.abs(d[i])<1e-9){next[i]=delta[i]=Double.POSITIVE_INFINITY;}
            else{delta[i]=1/Math.abs(d[i]);next[i]=((step[i]>0?cell[i]+1:cell[i])-o[i])/d[i];}
        }
        if(entryAxis<0){entryAxis=0;if(Math.abs(d[1])>Math.abs(d[entryAxis]))entryAxis=1;if(Math.abs(d[2])>Math.abs(d[entryAxis]))entryAxis=2;}
        normal[entryAxis]=-step[entryAxis];double t=start;
        for(int i=0;i<b.steps()&&t<=exit+.00001;i++){
            if(b.inside(cell[0],cell[1],cell[2])){
                if(shapes==null){int state=sampler.at(cell[0],cell[1],cell[2]);if(state<0)return null;if(state>0)return new Face(cell[0],cell[1],cell[2],normal[0],normal[1],normal[2]);}
                else{
                    var boxes=shapes.at(cell[0],cell[1],cell[2]);if(boxes==null)return null;
                    if(boxes==TowerPartialGeometry.FULL)return new Face(cell[0],cell[1],cell[2],normal[0],normal[1],normal[2]);
                    if(!boxes.isEmpty()){var hit=TowerPartialGeometry.hit(boxes,cell[0],cell[1],cell[2],origin,direction,t,Math.min(exit,Math.min(next[0],Math.min(next[1],next[2]))));if(hit!=null)return new Face(cell[0],cell[1],cell[2],hit.nx(),hit.ny(),hit.nz());}
                }
            }
            int axis=next[0]<next[1]?(next[0]<next[2]?0:2):(next[1]<next[2]?1:2);
            t=next[axis];next[axis]+=delta[axis];cell[axis]+=step[axis];Arrays.fill(normal,0);normal[axis]=-step[axis];
        }
        return null;
    }
    static List<Face> visible(Camera camera,Bounds b,int sourceW,int sourceH,Sampler sampler){
        return visible(camera,b,sourceW,sourceH,sampler,MAX_RAY_WORK,MAX_RAYS);
    }
    static List<Face> visible(Camera camera,Bounds b,int sourceW,int sourceH,Sampler sampler,int workLimit,int rayLimit){return visibleInternal(camera,b,sourceW,sourceH,sampler,null,workLimit,rayLimit);}
    static List<Face> visibleShaped(Camera camera,Bounds b,int sourceW,int sourceH,ShapeSampler sampler,int workLimit,int rayLimit){return visibleInternal(camera,b,sourceW,sourceH,null,sampler,workLimit,rayLimit);}
    private static List<Face> visibleInternal(Camera camera,Bounds b,int sourceW,int sourceH,Sampler sampler,ShapeSampler shapes,int workLimit,int rayLimit){
        if(workLimit<1||workLimit>MAX_RAY_WORK||rayLimit<1||rayLimit>MAX_RAYS)throw new IllegalArgumentException("Invalid perspective ray budget");
        int cols=Math.min(192,Math.max(sourceW,Math.max(b.X()-b.x()+1,b.Z()-b.z()+1)*2)),rows=Math.min(192,Math.max(sourceH,(b.Y()-b.y()+1)*2));
        int budget=Math.max(1,Math.min(rayLimit,workLimit/b.steps()));
        while((long)cols*rows>budget){if(cols>=rows)cols--;else rows--;}
        var out=new LinkedHashSet<Face>();
        for(int y=0;y<rows;y++)for(int x=0;x<cols;x++){Face f=traceInternal(camera.eye(),camera.ray((x+.5)/cols,(y+.5)/rows),b,sampler,shapes);if(f!=null)out.add(f);}
        return List.copyOf(out);
    }
    static int subdivisions(Camera c,Face face,int w,int h){
        double u0=Double.POSITIVE_INFINITY,v0=u0,u1=Double.NEGATIVE_INFINITY,v1=u1;
        for(double a:new double[]{-.5,.5})for(double b:new double[]{-.5,.5}){double[] q=c.project(face.point(a,b));if(q==null)return 1;u0=Math.min(u0,q[0]);u1=Math.max(u1,q[0]);v0=Math.min(v0,q[1]);v1=Math.max(v1,q[1]);}
        return Math.max(1,Math.min(4,(int)Math.ceil(Math.max((u1-u0)*w,(v1-v0)*h))));
    }
    static int[] budget(int[] desired,int max){
        int[] n=desired.clone();int total=0;for(int x:n)total+=x*x;
        for(int level=4;level>1&&total>max;level--)for(int i=0;i<n.length&&total>max;i++)if(n[i]==level){total-=2*n[i]-1;n[i]--;}
        return n;
    }
    private TowerPerspectiveProjection(){}
}
