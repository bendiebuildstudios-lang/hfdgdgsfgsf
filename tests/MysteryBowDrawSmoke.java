package uk.bendiebuildstudios.partygames;
public final class MysteryBowDrawSmoke {
    private static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    public static void main(String[] args){
        var d=new MysteryBowDraw();
        d.press(false);check(!d.drawing(),"not armed");
        d.press(true);check(d.drawing()&&d.ticks()==0,"starts empty");
        for(int i=0;i<30;i++)check(!d.tick(true,true),"hold no fire");
        check(d.ticks()==20,"cap");
        check(d.cancel()&&!d.drawing(),"cancel");
        for(int i=0;i<5;i++){d.press(true);check(!d.tick(true,true)&&!d.drawing(),"blocked until release");}
        check(!d.tick(false,true),"cancelled release no shot");
        d.press(true);for(int i=0;i<4;i++)d.tick(true,true);
        check(d.tick(false,true),"healthy shot");
        check(!d.tick(false,true),"single shot only");
        d.press(true);d.tick(true,true);
        check(!d.tick(false,true),"short draw no shot");
        d.press(true);for(int i=0;i<4;i++)d.tick(true,true);
        check(!d.tick(true,false)&&!d.drawing(),"lost permission cancels");
        d.press(true);check(!d.drawing(),"lost permission hold blocks");
        check(!d.tick(false,true),"reset release no shot");
        d.press(true);check(d.drawing(),"rearm after release");
        d.reset();check(!d.drawing()&&d.ticks()==0,"reset");
        System.out.println("Mystery bow draw smoke passed.");
    }
}
