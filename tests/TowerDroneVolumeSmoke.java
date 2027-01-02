package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class TowerDroneVolumeSmoke{
    record V(float x,float y,float z,float u,float v,float nx,float ny,float nz,int color){}
    static void require(boolean ok,String m){if(!ok)throw new AssertionError(m);}
    static void near(float a,float b,String m){require(Math.abs(a-b)<.001,m+" got "+a+" expected "+b);}
    static List<V> mesh(float x,float y,float z,float r,float rx,float rz,float nx,float nz,int rgb,int alpha){
        List<V> out=new ArrayList<>();TowerDroneVolume.draw(x,y,z,r,rx,rz,nx,nz,rgb,alpha,(a,b,c,u,v,d,e,f,g)->out.add(new V(a,b,c,u,v,d,e,f,g)));return out;
    }
    public static void main(String[] args){
        float radius=TowerDroneVolume.radius(.08f,1.6f,255);
        near(radius,TowerDroneColor.coreSize(Math.max(.19f,Math.min(.72f,.08f*6))*1.6f),"unchanged size");
        near(TowerDroneVolume.radius(.08f,1.6f,64),radius*(float)Math.sqrt(64/255d),"unchanged fade shrink");
        require(TowerDroneVolume.radius(.08f,1.6f,12)==0,"dark fade omitted");
        int rgb=0x3069cc,alpha=128;
        for(int degrees=0;degrees<360;degrees++){
            float nx=(float)Math.sin(Math.toRadians(degrees)),nz=(float)Math.cos(Math.toRadians(degrees)),rx=nz,rz=-nx;
            float x=12,y=-5,z=99;List<V> v=mesh(x,y,z,radius,rx,rz,nx,nz,rgb,alpha);
            require(v.size()==24,"six faces");float sx=0,sy=0,sz=0;
            for(int j=0;j<24;j++){
                V a=v.get(j);float ax=a.x-x,ay=a.y-y,az=a.z-z;
                near(Math.abs(ax*rx+az*rz),radius,"equal width");near(Math.abs(ay),radius,"equal height");near(Math.abs(ax*nx+az*nz),radius,"equal depth");
                near(a.nx*a.nx+a.ny*a.ny+a.nz*a.nz,1,"unit face normal");require((a.color>>>24)==alpha,"alpha preserved");
                if(j<4)require((a.color&0xffffff)==rgb,"front corrected colour exact");
                else require((a.color&255)>(a.color>>>8&255)&&(a.color>>>8&255)>(a.color>>>16&255),"side shade preserves hue order");
                sx+=a.x;sy+=a.y;sz+=a.z;
            }
            near(sx/24,x,"unchanged center x");near(sy/24,y,"unchanged center y");near(sz/24,z,"unchanged center z");
            for(int f=0;f<6;f++){V a=v.get(f*4),b=v.get(f*4+1),c=v.get(f*4+2);
                float ux=b.x-a.x,uy=b.y-a.y,uz=b.z-a.z,vx=c.x-a.x,vy=c.y-a.y,vz=c.z-a.z;
                float dot=(uy*vz-uz*vy)*a.nx+(uz*vx-ux*vz)*a.ny+(ux*vy-uy*vx)*a.nz;
                require(dot>0,"outward winding");
            }
        }
        int[] count={0};for(int i=0;i<500;i++)TowerDroneVolume.draw(i,0,0,radius,1,0,0,1,rgb,255,(a,b,c,u,v,d,e,f,g)->count[0]++);
        require(count[0]==12000,"bounded 500 blocks geometry");
        require(mesh(0,0,0,radius,1,0,0,1,rgb,12).isEmpty(),"no dark ghost mesh");
        System.out.println("Tower volume: 360 rotations, exact LED anchor & size, 500 cubes/12000 vertices.");
    }
}
