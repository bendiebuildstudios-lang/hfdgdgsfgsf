package uk.bendiebuildstudios.partygames;
public final class TowerDroneColorSmoke {
    public static void main(String[] args){
        int red=TowerDroneColor.solid(0xffe4ca),blue=TowerDroneColor.solid(0x9fb7ff),white=TowerDroneColor.solid(0xffffff);
        if((red>>16&255)<(red>>8&255)||(red&255)>100)throw new AssertionError("red hue washed");
        if((blue&255)<190||(blue>>16&255)>100)throw new AssertionError("blue hue washed");
        if(white!=0xdedede||TowerDroneColor.solid(0)==0xffffff)throw new AssertionError("neutral color");
        System.out.println("Tower drone tint saturation, capped brightness and neutral behavior passed.");
    }
}