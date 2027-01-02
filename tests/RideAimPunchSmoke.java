package uk.bendiebuildstudios.partygames;

public class RideAimPunchSmoke {
    static void require(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    public static void main(String[] args){
        var chart=new RhythmEngine.Chart("aim","Aim Practice",120,4000,RhythmEngine.Difficulty.NORMAL,java.util.List.of(new RhythmEngine.Note(1000,0),new RhythmEngine.Note(1060,0),new RhythmEngine.Note(1060,1),new RhythmEngine.Note(2000,0)));
        var engine=new RhythmEngine(chart,320,145,220);
        var visible=engine.visible(1000,4500);
        var red=RideAimPunch.target(visible.get(0),1000,4500,10,2.65f,145);
        var origin=new RideAimPunch.Point(0,0,0);
        require(RideAimPunch.intersection(origin,new RideAimPunch.Point(red.center().x(),red.center().y(),red.center().z()),red)<Double.POSITIVE_INFINITY,"ray intersects cube");
        require(Double.isInfinite(RideAimPunch.intersection(origin,new RideAimPunch.Point(0,0,-1),red)),"backwards aim rejected");
        require(RideAimPunch.position(1060,0,2.65f).x()!=RideAimPunch.position(1060,1,2.65f).x()||RideAimPunch.position(1060,0,2.65f).y()!=RideAimPunch.position(1060,1,2.65f).y(),"opposite colors separated");
        var target=RideAimPunch.select(java.util.List.of(visible.get(0)),origin,new RideAimPunch.Point(red.center().x(),red.center().y(),red.center().z()),1000,4500,10,2.65f,145,320);
        require(target!=null&&target.note().ms()==1000,"visible aim exact timestamp");
        require(RideAimPunch.select(java.util.List.of(visible.get(0)),origin,new RideAimPunch.Point(red.center().x(),red.center().y(),red.center().z()),500,4500,10,2.65f,145,320)==null,"early note excluded");
        require(engine.pressNote(0,1060,1000)==RhythmEngine.Hit.PERFECT&&engine.lastHitNote().ms()==1060,"exact aim hits selected red not nearer beat");
        require(engine.pressNote(0,1000,1000)==RhythmEngine.Hit.PERFECT,"earlier note remains");
        require(engine.pressNote(1,1060,1110)==RhythmEngine.Hit.PERFECT,"other color");
        require(engine.pressNote(0,-1,1300)==RhythmEngine.Hit.WRONG&&engine.combo()==0,"empty aim wrong");
        require(engine.pressNote(0,2000,1300)==RhythmEngine.Hit.WRONG,"early exact press wrong");
        require(engine.pressNote(0,2000,2000)==RhythmEngine.Hit.PERFECT,"future note stays available");
        require(engine.hits()==4&&engine.wrong()==2,"exact judgment");
        var look=RideAimPunch.look(90,0,90);require(Math.abs(look.x())<1e-8&&look.z()>.9999,"yaw coordinate transform");
        var upcoming=new RhythmEngine(chart,320,145,220);
        long[] first=RideNoteVisual.nearest(upcoming.visible(0,4500),0,320);
        require(first[0]==1000&&first[1]==Long.MIN_VALUE,"first upcoming note highlighted well before timing window");
        require(RideNoteVisual.intensity(1000,0,4500,320,true)==1&&RideNoteVisual.intensity(1060,0,4500,320,false)<1,"upcoming sequence brightness");
        upcoming.press(0,1000);
        long[] pair=RideNoteVisual.nearest(upcoming.visible(1000,4500),1000,320);
        require(pair[0]==1060&&pair[1]==1060,"advance highlight to simultaneous pair");
        require(Math.abs(RideNoteVisual.screenScale(1000,1000,4500)-1)<1e-8,"screen position exact at judgement");
        require(RideNoteVisual.screenScale(1000,1050,4500)>1,"late note passes through hit plane");
        require(RideNoteVisual.CLASSIC_CENTER<1.2f&&RideNoteVisual.CLASSIC_SIZE<.5f,"smaller closer classic notes");
        // First visible face enters the ring at the chart timestamp at every travel/speed.
        for(float travel:new float[]{5,10,28})for(long lead:new long[]{2500,4500,9000}){
            float plane=2.65f,edge=plane+RideAimPunch.RING_HALF_DEPTH;
            require(Math.abs(RideAimPunch.frontZ(1000,1000,lead,travel,plane)-edge)<.00001,"3D contact exactly at beat");
            require(RideAimPunch.frontZ(1000,999,lead,travel,plane)>edge&&RideAimPunch.frontZ(1000,1001,lead,travel,plane)<edge,"3D face crosses only at beat");
            var targetAtBeat=RideAimPunch.target(new RhythmEngine.Visible(1000,0,0,false),1000,lead,travel,plane,145);
            require(Math.abs(targetAtBeat.center().z()-RideAimPunch.SIZE/2-edge)<.00001,"Aim visual front exact contact");
        }
        for(int[] dims:new int[][]{{160,90},{320,180},{500,300},{1920,1080},{360,640}}){
            int w=dims[0],h=dims[1];double x=Math.min(w*.45,h*.69)*RideNoteVisual.SCREEN_LANE,dy=h*78/100-h*35/100;int size=RideNoteVisual.screenSize(h),ring=(size+8)/2;
            double k=RideNoteVisual.screenContactScale(1000,1000,4500,w,h),overlap=Math.min((ring+2+size*k/2)-x*(1-k),(ring+2+size*k/2)-dy*(1-k));
            require(Math.abs(overlap)<.00001,"2D leading outline exact ring touch");
            require(RideNoteVisual.screenContactScale(1000,999,4500,w,h)<k&&RideNoteVisual.screenContactScale(1000,1001,4500,w,h)>k,"2D approach advances through contact");
        }
        require(!RideNoteVisual.beatCue(1000,999)&&RideNoteVisual.beatCue(1000,1000)&&RideNoteVisual.beatCue(1000,1090)&&!RideNoteVisual.beatCue(1000,1091),"white cue only on/after actual beat");
        var exactPairs=RideNoteVisual.pairTimes(chart.notes());
        require(exactPairs.equals(java.util.Set.of(1060L)),"Only exact simultaneous timestamps are purple");
        upcoming.press(0,1060);
        require(upcoming.visible(1060,4500).stream().anyMatch(n->n.lane()==1&&exactPairs.contains(n.ms())),"Second note stays purple after first hit");
        System.out.println("Ride aim geometry, visual guidance + exact note scoring passed");
    }
}
