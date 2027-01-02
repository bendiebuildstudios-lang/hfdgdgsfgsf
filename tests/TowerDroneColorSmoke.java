package uk.bendiebuildstudios.partygames;
public final class TowerDroneColorSmoke {
    public static void main(String[] args){
        int red=TowerDroneColor.solid(0xffe4ca),blue=TowerDroneColor.solid(0x9fb7ff),white=TowerDroneColor.solid(0xffffff);
        if((red>>16&255)<(red>>8&255)||(red&255)>100)throw new AssertionError("red hue washed");
        if((blue&255)<190||(blue>>16&255)>100)throw new AssertionError("blue hue washed");
        if(white!=0xdedede||TowerDroneColor.solid(0)==0xffffff)throw new AssertionError("neutral color");
        int a=0xff0000,b=0x0000ff;
        if(TowerDroneColor.cue(a,b,0)!=a||TowerDroneColor.cue(a,b,.49)!=a||TowerDroneColor.cue(a,b,.5)!=b||TowerDroneColor.cue(a,b,1)!=b)throw new AssertionError("cue color must be reference frame color, not a blended purple");
        if(Math.abs(TowerDroneColor.coreSize(1)-.72f)>.0001f||TowerDroneColor.coreSize(1)<=.52f)throw new AssertionError("enlarged core");
        System.out.println("Tower drone source cue colors, increased core size and neutral behavior passed.");
    }
}