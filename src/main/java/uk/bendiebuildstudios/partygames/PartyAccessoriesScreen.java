package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import uk.bendiebuildstudios.partygames.CosmeticProfile.HatFit;

/** Developer fitting studio. Drafts are independent for every pet/accessory pair. */
final class PartyAccessoriesScreen extends Screen {
    private final List<String> pets=new ArrayList<>(List.of("wolf","villager","fox","mini_bee","slime","enderman",
        "parrot","turtle","axolotl","panda","toy_duck","ender_dragon","deadpool_pet"));
    private final List<String> items=new ArrayList<>(List.of("accessory_hat","accessory_scarf","accessory_wings",
        "accessory_crown","accessory_glasses","accessory_bow","accessory_backpack","accessory_halo"));
    private record Pair(String pet,String item){}
    private final Map<Pair,HatFit> drafts=new LinkedHashMap<>();
    // PartyPetHats only uses this override during extraction of the studio preview.
    static HatFit preview;
    private final boolean hunger;
    private int pet,item;
    private String status="";
    private int x,y,panelW,panelH,previewW,controlsX,controlsW,rowY,step,buttonH,footerY;

    PartyAccessoriesScreen(){this(false);}
    PartyAccessoriesScreen(boolean hunger){this(hunger,null,null);}
    PartyAccessoriesScreen(boolean hunger,String preferredPet,String preferredItem){
        super(Component.literal(hunger?"HG / BR fitting studio":"Accessory fitting studio"));
        this.hunger=hunger;
        if(hunger){
            pets.clear();pets.add("default");
            HungerArsenal.models().stream().filter(m->m.type()==HungerArsenal.Type.GUN).forEach(m->pets.add(m.id()));
            items.clear();items.add("bullet");items.add("gun");
        }else{
            for(String id:CosmeticProfile.npcPets())if(!pets.contains(id))pets.add(id);
            for(String id:CosmeticProfile.customHatIds())if(!items.contains(id))items.add(id);
            pet=Math.max(0,pets.indexOf(CosmeticProfile.equipped()));
            item=Math.max(0,items.indexOf(CosmeticProfile.equippedAccessory()));
        }
        if(preferredPet!=null&&pets.contains(preferredPet))pet=pets.indexOf(preferredPet);
        if(preferredItem!=null&&items.contains(preferredItem))item=items.indexOf(preferredItem);
        if(hunger&&pet==0)item=0;
    }
    private Pair pair(){return new Pair(pets.get(pet),items.get(item));}
    private HatFit defaultFit(Pair p){return hunger?HungerModelFits.DEFAULT:PartyPetHats.defaultFit(p.pet(),p.item());}
    private HatFit savedFit(Pair p){
        if(hunger)return HungerModelFits.saved(p.pet(),p.item());
        HatFit saved=CosmeticProfile.adjustment(p.pet(),p.item());
        return saved==null?defaultFit(p):saved;
    }
    private HatFit draft(){Pair p=pair();return drafts.getOrDefault(p,savedFit(p));}
    private void setDraft(HatFit next){
        Pair p=pair();
        if(next.equals(savedFit(p)))drafts.remove(p);else drafts.put(p,next);
        status="";
    }
    private void select(boolean selectPet,int dir){
        if(selectPet)pet=Math.floorMod(pet+dir,pets.size());
        else item=Math.floorMod(item+dir,items.size());
        if(hunger&&pet==0)item=0;
        status="";
    }
    private void adjust(int axis,int direction){
        HatFit d=draft();
        double[] v={d.x(),d.height(),d.z(),d.scale(),d.rotation()};
        double delta=axis==4?5:.025;
        double limit=axis==4?180:2;
        v[axis]=Math.clamp(Math.round((v[axis]+direction*delta)*1000)/1000d,axis==3?.1:-limit,limit);
        setDraft(new HatFit(v[1],v[3],v[0],v[2],v[4]));
    }
    private void done(){
        boolean failed=false;
        for(var entry:new ArrayList<>(drafts.entrySet())){
            Pair p=entry.getKey();
            HatFit fit=entry.getValue();
            if(hunger?HungerModelFits.save(p.pet(),p.item(),fit):CosmeticProfile.saveAdjustment(p.pet(),p.item(),fit.equals(defaultFit(p))?null:fit))drafts.remove(p);
            else failed=true;
        }
        if(failed){status="Some fits could not be saved";return;}
        onClose();
    }

    private void button(String label,int bx,int by,int w,int h,Runnable action){
        addRenderableWidget(Button.builder(Component.literal(label),b->action.run()).bounds(bx,by,Math.max(8,w),h).build());
    }
    private int row(int index){return rowY+index*step;}
    private void two(String left,String right,int row,Runnable a,Runnable b){
        int gap=4,w=(controlsW-gap)/2;
        button(left,controlsX,row(row),w,buttonH,a);
        button(right,controlsX+w+gap,row(row),controlsW-w-gap,buttonH,b);
    }
    @Override protected void init(){
        panelW=Math.min(width-12,520);
        panelH=Math.min(height-8,292);
        x=(width-panelW)/2;y=(height-panelH)/2;
        previewW=Math.max(72,panelW*41/100);
        controlsX=x+previewW+14;controlsW=x+panelW-8-controlsX;
        rowY=y+26;
        step=Math.max(13,Math.min(27,(panelH-55)/8));
        buttonH=Math.max(10,step-3);
        footerY=y+panelH-buttonH-6;
        int selectorW=Math.min(22,Math.max(15,controlsW/7));
        for(int dir:new int[]{-1,1}){
            int bx=dir<0?controlsX:controlsX+controlsW-selectorW;
            button(dir<0?"<":">",bx,row(0),selectorW,buttonH,()->select(true,dir));
            button(dir<0?"<":">",bx,row(1),selectorW,buttonH,()->select(false,dir));
        }
        int center=controlsX+controlsW/2,upW=Math.max(42,controlsW/2);
        button("↑ Up",center-upW/2,row(2),upW,buttonH,()->adjust(1,1));
        two("← Left","Right →",3,()->adjust(0,-1),()->adjust(0,1));
        button("↓ Down",center-upW/2,row(4),upW,buttonH,()->adjust(1,-1));
        two("− Shrink","Grow +",5,()->adjust(3,-1),()->adjust(3,1));
        two("Depth −","Depth +",6,()->adjust(2,-1),()->adjust(2,1));
        two("Turn ↶","Turn ↷",7,()->adjust(4,-1),()->adjust(4,1));
        int gap=4,footerW=(panelW-16-gap*2)/3;
        button("Cancel",x+8,footerY,footerW,buttonH,this::onClose);
        button("Reset fit",x+8+footerW+gap,footerY,footerW,buttonH,()->setDraft(defaultFit(pair())));
        button("Done",x+8+(footerW+gap)*2,footerY,panelW-16-(footerW+gap)*2,buttonH,this::done);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(x,y,x+panelW,y+panelH,0xf0122034);
        g.fill(x,y,x+panelW,y+2,0xff54dfc7);
        g.centeredText(font,Component.literal(hunger?"HG / BR MODEL FITTING":"ACCESSORY FITTING STUDIO"),width/2,y+7,0xff75efda);
        int px=x+7,py=rowY,pw=previewW,ph=footerY-py-5;
        g.fill(px,py,px+pw,py+ph,0xff223852);
        g.centeredText(font,Component.literal("LIVE PREVIEW"),px+pw/2,py+4,0xff9fdfd9);
        HatFit fit=draft();
        float scale=Math.max(.1f,Math.min((pw-8)/108f,(ph-42)/134f));
        int left=px+(pw-Math.round(108*scale))/2,top=py+16;
        boolean look=mx>=px&&mx<px+pw&&my>=py&&my<py+ph-26;
        Pair p=pair();
        // Use a stable facing whilst clicking the movement controls, but allow inspection
        // from other angles by moving the pointer inside the preview.
        if(hunger){
            var model=HungerArsenal.resolve(HungerArsenal.models(),p.pet());
            var stack=p.item().equals("bullet")?HungerBulletCosmetic.savedPreview(p.pet()):model==null?net.minecraft.world.item.ItemStack.EMPTY:model.preview();
            int cx=px+pw/2,cy=py+(ph-26)/2;g.fill(cx-1,py+18,cx+1,py+ph-35,0x6068a9b9);g.fill(px+8,cy,px+pw-8,cy+1,0x6068a9b9);
            float size=Math.max(1,Math.min(pw,ph-46)*.52f)*(float)fit.scale()/(float)Math.max(.5,1+fit.z()*.2);
            var pose=g.pose();pose.pushMatrix();
            try{pose.translate(cx+(float)fit.x()*23,cy-(float)fit.height()*23);pose.rotate((float)Math.toRadians(-fit.rotation()));pose.scale(size/16f,size/16f);g.item(stack,-8,-8);}
            finally{pose.popMatrix();}
        }else{
            preview=fit;
            try{PartyGamesGameScreen.drawPetPreviewAt(g,font,left,top,look?mx:px+pw/2,look?my:py+ph/2,scale,p.pet(),p.item(),"",false);}
            finally{preview=null;}
        }
        String draftLabel=status.isBlank()?(drafts.isEmpty()?"All fits saved":drafts.size()+" unsaved fit"+(drafts.size()==1?"":"s")):status;
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(draftLabel,Math.max(1,pw-6))),px+pw/2,py+ph-12,0xffffd668);
        if(ph>=140){
            g.centeredText(font,Component.literal(String.format(java.util.Locale.ROOT,"X %.2f  Y %.2f",fit.x(),fit.height())),px+pw/2,py+ph-33,0xffc8d8ea);
            g.centeredText(font,Component.literal(String.format(java.util.Locale.ROOT,hunger?"Size %.2f / Z %.2f":"Size %.2f",fit.scale(),fit.z())),px+pw/2,py+ph-23,0xffc8d8ea);
        }
        var custom=CosmeticProfile.isCustomHat(p.item())?CosmeticProfile.customHat(p.item()):null;
        String label=custom==null?p.item().replace("accessory_","").replace('_',' '):custom.name();
        int center=controlsX+controlsW/2,nameW=Math.max(1,controlsW-50);
        var gun=hunger?HungerArsenal.resolve(HungerArsenal.models(),p.pet()):null;
        String petLabel=(pet+1)+"/"+pets.size()+" "+(hunger?(gun==null?"Default bullet":gun.name()):p.pet().replace('_',' '));
        String hatLabel=(item+1)+"/"+items.size()+" "+label;
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(petLabel,nameW)),center,row(0)+(buttonH-8)/2,0xffffffff);
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(hatLabel,nameW)),center,row(1)+(buttonH-8)/2,0xffffd668);
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
