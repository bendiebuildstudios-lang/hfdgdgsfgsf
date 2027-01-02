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
        var f=new VillainsTheatreScenic.Section(0,0,12,40,20);
        var b=new VillainsTheatreScenic.Section(0,0,0,40,22);
        var u=new VillainsTheatreScenic.Section(0,14,0,40,10);
        var l=new VillainsTheatreScenic.Layout(f,b,u,false);
        var mesh=VillainsTheatreScenic.build(l);
        var custom=VillainsTheatreScenic.build(new VillainsTheatreScenic.Layout(f,b,u,true));
        if(mesh.stream().filter(q->q.color()==0xffffe5aa).count()<73)throw new AssertionError("continuous arch lights");
        if(mesh.stream().noneMatch(q->q.color()==0xff222a37)||custom.stream().anyMatch(q->q.color()==0xff222a37))throw new AssertionError("custom mirror respected");
        // Actual top faces of each of the two stairways descend toward stage centre.
        double t=24*.016,level=24*.205,depth=12,deckX=40*.422,deckW=40*.077,deckZ=depth*.13;
        double startX=deckX-deckW,endX=40*.18,startZ=deckZ+depth*.105*.20,endZ=depth*.48;
        for(int side:new int[]{-1,1})for(int i=0;i<12;i++){
            double p=(i+.5)/12d,x=side*(startX+(endX-startX)*p),z=startZ+(endZ-startZ)*p,y=level*(1-i/12d)+t*.12;
            boolean found=mesh.stream().anyMatch(q->q.normal().y()>.99&&Math.abs(q.a().y()-y)<1e-6&&
                x>=Math.min(q.a().x(),q.c().x())-1e-6&&x<=Math.max(q.a().x(),q.c().x())+1e-6&&
                z>=Math.min(q.a().z(),q.c().z())-1e-6&&z<=Math.max(q.a().z(),q.c().z())+1e-6);
            if(!found)throw new AssertionError("missing staircase tread "+side+":"+i+" at "+x+","+y+","+z);
        }
        var cruella=VillainsTheatreScenic.buildCruella(l);
        if(cruella.size()<200||cruella.size()+mesh.size()>VillainsTheatreScenic.MAX_QUADS)throw new AssertionError("cue budget "+cruella.size()+" + "+mesh.size());
        if(cruella.stream().noneMatch(q->q.color()==0xffe2dcd3)||cruella.stream().noneMatch(q->q.color()==0xff7f4027))throw new AssertionError("distinct striped fireplace cue");
        for(var q:cruella)for(var v:new VillainsTheatreScenic.V[]{q.a(),q.b(),q.c(),q.d()})if(v.z()>depth*.20)throw new AssertionError("cue intrudes downstage");
        System.out.println("Architecture "+mesh.size()+" quads; Cruella "+cruella.size()+" quads.");
        if(!VillainsTheatreScenic.oval(.5,.5)||VillainsTheatreScenic.oval(0,0)||Math.abs(VillainsTheatreScenic.panelU(true,0)-(.5-VillainsTheatreScenic.MIRROR_U))>1e-9)throw new AssertionError("projection mask");
        System.out.println("Villains theatre "+levels+" bounded scenic meshes and mirror mask passed.");
    }
}