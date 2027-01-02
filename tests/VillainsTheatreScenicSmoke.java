package uk.bendiebuildstudios.partygames;
public final class VillainsTheatreScenicSmoke{
    public static void main(String[] args){
        int levels=0;
        for(double w:new double[]{2,5,15,35,80,160})for(double h:new double[]{2,10,30,70,160})for(boolean custom:new boolean[]{false,true}){
            var f=new VillainsTheatreScenic.Section(0,0,1,w,w);
            var b=new VillainsTheatreScenic.Section(0,0,0,w,h);
            var u=new VillainsTheatreScenic.Section(0,h*.55,0,w,Math.max(2,h*.42));
            var mesh=VillainsTheatreScenic.build(new VillainsTheatreScenic.Layout(f,b,u,custom));
            if(mesh.size()<2000||mesh.size()>VillainsTheatreScenic.MAX_QUADS)throw new AssertionError("mesh budget "+mesh.size());
            for(var q:mesh)for(var v:new VillainsTheatreScenic.V[]{q.a(),q.b(),q.c(),q.d(),q.normal()})if(!Double.isFinite(v.x())||!Double.isFinite(v.y())||!Double.isFinite(v.z())||Math.abs(v.x())>200||Math.abs(v.y())>300||Math.abs(v.z())>200)throw new AssertionError("bad geometry "+v);
            levels++;
        }
        if(!VillainsTheatreScenic.oval(.5,.5)||VillainsTheatreScenic.oval(0,0)||Math.abs(VillainsTheatreScenic.panelU(true,0)-(.5-VillainsTheatreScenic.MIRROR_U))>1e-9)throw new AssertionError("projection mask");
        System.out.println("Villains theatre "+levels+" bounded scenic meshes and mirror mask passed.");
    }
}