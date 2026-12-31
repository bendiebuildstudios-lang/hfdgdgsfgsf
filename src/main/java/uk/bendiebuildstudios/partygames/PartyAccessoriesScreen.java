package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import uk.bendiebuildstudios.partygames.CosmeticProfile.HatFit;

final class PartyAccessoriesScreen extends Screen {
    private final List<String> pets=new ArrayList<>(List.of("wolf","villager","fox","mini_bee","slime","enderman",
        "parrot","turtle","axolotl","panda","toy_duck","ender_dragon","deadpool_pet"));
    private final List<String> items=new ArrayList<>(List.of("accessory_hat","accessory_scarf","accessory_wings",
        "accessory_crown","accessory_glasses","accessory_bow","accessory_backpack","accessory_halo"));
    private static final String[] LABELS={"X","Height","Depth","Size","Turn"};
    static HatFit preview;
    private int pet,item;
    private HatFit draft;
    private String status="";
    PartyAccessoriesScreen(){
        super(Component.literal("Accessories"));
        for(String id:CosmeticProfile.npcPets())if(!pets.contains(id))pets.add(id);
        items.addAll(CosmeticProfile.customHatIds());
        pet=Math.max(0,pets.indexOf(CosmeticProfile.equipped()));
        item=Math.max(0,items.indexOf(CosmeticProfile.equippedAccessory()));
        loadFit();
    }
    private String pet(){return pets.get(pet);}
    private String item(){return items.get(item);}
    private void loadFit(){
        draft=CosmeticProfile.adjustment(pet(),item());
        if(draft==null)draft=PartyPetHats.defaultFit(pet(),item());
        status="";
    }
    private double[] values(){return new double[]{draft.x(),draft.height(),draft.z(),draft.scale(),draft.rotation()};}
    private void adjust(int index,int direction){
        double[] v=values();
        double limit=index==4?180:2;
        v[index]=Math.clamp(v[index]+direction*(index==4?5:.025),index==3?.1:-limit,limit);
        draft=new HatFit(v[1],v[3],v[0],v[2],v[4]);
        status="Unsaved";
    }
    private void button(String label,int x,int y,int w,Runnable action){
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(x,y,w,18).build());
    }
    @Override protected void init(){
        int x=width/2-150,y=height/2-108;
        for(int dir:new int[]{-1,1}){
            int bx=x+(dir<0?140:278);
            button(dir<0?"<":">",bx,y+24,22,()->{pet=Math.floorMod(pet+dir,pets.size());loadFit();});
            button(dir<0?"<":">",bx,y+45,22,()->{item=Math.floorMod(item+dir,items.size());loadFit();});
            for(int i=0;i<5;i++){
                int index=i;
                button(dir<0?"-":"+",bx,y+70+i*21,22,()->adjust(index,dir));
            }
        }
        button("Back",x,y+196,86,this::onClose);
        button("Reset",x+110,y+196,86,()->{draft=PartyPetHats.defaultFit(pet(),item());status="Unsaved";});
        button("Save",x+204,y+196,96,()->status=CosmeticProfile.saveAdjustment(pet(),item(),
            draft.equals(PartyPetHats.defaultFit(pet(),item()))?null:draft)?"Saved":"Save failed");
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        int x=width/2-150,y=height/2-108;
        g.fill(x-7,y-6,x+307,y+221,0xf0122034);
        g.fill(x-7,y-6,x+307,y-4,0xff54dfc7);
        g.centeredText(font,Component.literal("ACCESSORIES"),width/2,y+5,0xff75efda);
        g.fill(x,y+24,x+133,y+185,0xff223852);
        preview=draft;
        try{PartyGamesGameScreen.drawPetPreviewAt(g,font,x+2,y+25,mx,my,1.2f,pet(),item(),"",false);}
        finally{preview=null;}
        var custom=CosmeticProfile.isCustomHat(item())?CosmeticProfile.customHat(item()):null;
        String label=custom==null?item().replace("accessory_",""):custom.name();
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(pet().replace('_',' '),110)),x+220,y+29,0xffffffff);
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(label,110)),x+220,y+50,0xffffd668);
        double[] v=values();
        for(int i=0;i<5;i++)g.centeredText(font,Component.literal(LABELS[i]+String.format(java.util.Locale.ROOT," %.3f",v[i])),x+220,y+75+i*21,0xffffffff);
        g.centeredText(font,Component.literal(status),x+220,y+180,0xffffd668);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
