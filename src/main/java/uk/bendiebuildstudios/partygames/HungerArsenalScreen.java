package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Inspect every registered held model, name it, and tune its match rules. */
public final class HungerArsenalScreen extends Screen {
    private String selected="",status="";
    private int page;
    private EditBox name,damage,health,shield;
    private HungerArsenal.Type type;
    private HungerArsenal.Rarity rarity;
    public HungerArsenalScreen(){super(Component.literal("Hunger Games / BR Arsenal"));}
    private HungerArsenal.Model selectedModel(){return HungerArsenal.models().stream().filter(m->m.id().equals(selected)).findFirst().orElse(null);}
    private void refresh(){clearWidgets();init();}
    private void button(String text,int x,int y,int w,int h,Button.OnPress action){addRenderableWidget(Button.builder(Component.literal(text),action).bounds(x,y,w,h).build());}
    private EditBox input(int x,int y,int w,String caption,String value){
        var result=new EditBox(font,x,y,w,20,Component.literal(caption));result.setValue(value);result.setMaxLength(64);addRenderableWidget(result);return result;
    }
    @Override protected void init(){
        int split=Math.max(128,width/2-16),right=split+20,rw=Math.max(75,width-right-14);
        button("CLOSE",10,9,64,20,b->onClose());
        List<HungerArsenal.Model> models=HungerArsenal.models();
        int rows=Math.max(1,(height-91)/28);
        if(page*rows>=models.size())page=0;
        for(int i=page*rows;i<Math.min(models.size(),page*rows+rows);i++){
            var model=models.get(i);int y=40+(i-page*rows)*28;
            button((model.id().equals(selected)?"▶ ":"")+model.name(),34,y,split-36,23,b->{selected=model.id();status="";refresh();});
        }
        button("<",10,height-36,24,20,b->{page=Math.max(0,page-1);refresh();});
        button(">",38,height-36,24,20,b->{if((page+1)*rows<models.size())page++;refresh();});
        var model=selectedModel();if(model==null)return;
        name=input(right,82,rw,"Name",model.name());
        type=model.type();rarity=model.rarity();
        button("TYPE: "+type,right,108,rw,20,b->{type=HungerArsenal.Type.values()[(type.ordinal()+1)%HungerArsenal.Type.values().length];b.setMessage(Component.literal("TYPE: "+type));updateFields();});
        button("RARITY: "+rarity,right,132,rw,20,b->{rarity=HungerArsenal.Rarity.values()[(rarity.ordinal()+1)%HungerArsenal.Rarity.values().length];b.setMessage(Component.literal("RARITY: "+rarity));});
        int third=Math.max(20,(rw-8)/3);
        damage=input(right,174,third,"Damage",Integer.toString(model.damage()));
        health=input(right+third+4,174,third,"Health",Integer.toString(model.health()));
        shield=input(right+2*(third+4),174,third,"Shield",Integer.toString(model.shield()));
        updateFields();
        button("SAVE",right,205,rw/2-3,22,b->saveModel(model));
        button("DELETE",right+rw/2+3,205,rw/2-3,22,b->{
            // A second press confirms deletion, to protect the player's model catalog.
            if(!status.equals("Press DELETE again to confirm.")){status="Press DELETE again to confirm.";return;}
            if(HungerArsenal.delete(model.id())){selected="";status="Deleted model.";refresh();}
        });
    }
    private void updateFields(){
        damage.visible=type!=HungerArsenal.Type.FOOD&&type!=HungerArsenal.Type.SHIELD;
        health.visible=type==HungerArsenal.Type.FOOD;
        shield.visible=type==HungerArsenal.Type.SHIELD;
    }
    private void saveModel(HungerArsenal.Model previous){
        try{
            String value=name.getValue().trim();if(value.isBlank())throw new IllegalArgumentException();
            int d=damage.visible?Integer.parseInt(damage.getValue()):0,h=health.visible?Integer.parseInt(health.getValue()):0,s=shield.visible?Integer.parseInt(shield.getValue()):0;
            if(d<0||d>100||h<0||h>20||s<0||s>20)throw new IllegalArgumentException();
            var updated=new HungerArsenal.Model(previous.id(),value,previous.itemId(),previous.stack(),type,rarity,d,h,s);
            status=HungerArsenal.update(updated)?"Saved.":"Could not save model.";refresh();
        }catch(RuntimeException e){status="Damage 0–100; health/shield 0–20; name required.";}
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        g.fill(0,0,width,height,0xEF141A29);
        int split=Math.max(128,width/2-16),right=split+20,rw=Math.max(75,width-right-14);
        g.centeredText(font,Component.literal("HG / BR ARSENAL"),width/2,16,0xFFFFD84D);
        g.fill(split+6,38,split+8,height-10,0xFF49546F);
        var list=HungerArsenal.models();int rows=Math.max(1,(height-91)/28);
        for(int i=page*rows;i<Math.min(list.size(),page*rows+rows);i++)
            g.item(list.get(i).preview(),12,43+(i-page*rows)*28);
        var model=selectedModel();
        if(model!=null){
            g.pose().pushMatrix();g.pose().translate(right+rw/2-16,40);g.pose().scale(2f,2f);g.item(model.preview(),0,0);g.pose().popMatrix();
            int third=Math.max(20,(rw-8)/3);
            if(damage.visible)g.centeredText(font,Component.literal("DAMAGE"),right+third/2,160,0xFFFFFFFF);
            if(health.visible)g.centeredText(font,Component.literal("HEALTH"),right+third+4+third/2,160,0xFFFFFFFF);
            if(shield.visible)g.centeredText(font,Component.literal("SHIELD"),right+2*(third+4)+third/2,160,0xFFFFFFFF);
        }else g.centeredText(font,Component.literal("Hold an item and use /hgmap createmodel <name>"),right+rw/2,55,0xFFD0D7EE);
        if(!status.isBlank())g.centeredText(font,Component.literal(status),width/2,height-13,0xFFFFD84D);
        super.extractRenderState(g,mouseX,mouseY,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
