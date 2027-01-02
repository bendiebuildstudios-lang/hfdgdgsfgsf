package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Shared HG/BR editor. Basic and rules tabs keep the same unsaved draft. */
public final class HungerArsenalScreen extends Screen {
    private String selected="",status="";
    private int page;
    private boolean rules;
    private EditBox name,damage,health,shield,cooldown,knockback,range,consume,stack,effect;
    private String draftName="",draftDamage="0",draftHealth="0",draftShield="0",draftCooldown="0.5",draftKnockback="0",draftRange="6",draftConsume="1.6",draftStack="1",draftEffect="30";
    private HungerArsenal.Type type;
    private HungerArsenal.Rarity rarity;
    public HungerArsenalScreen(){super(Component.literal("Hunger Games / BR Arsenal"));}
    private HungerArsenal.Model selectedModel(){return HungerArsenal.models().stream().filter(m->m.id().equals(selected)).findFirst().orElse(null);}
    private void refresh(){clearWidgets();init();}
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0&&mx<Math.max(104,width/2-16)){int rows=Math.max(1,(height-78)/25),count=Math.max(1,(HungerArsenal.models().size()+rows-1)/rows);int n=MenuWheel.page(page,count,sy);if(n!=page){keepDraft();page=n;refresh();}return true;}return super.mouseScrolled(mx,my,sx,sy);}
    private void button(String text,int x,int y,int w,int h,Button.OnPress action){addRenderableWidget(Button.builder(Component.literal(text),action).bounds(x,y,Math.max(20,w),h).build());}
    private EditBox input(int x,int y,int w,String caption,String value){
        var result=new EditBox(font,x,y,Math.max(20,w),20,Component.literal(caption));result.setMaxLength(64);result.setValue(value);addRenderableWidget(result);return result;
    }
    private static String seconds(int ticks){return Double.toString(ticks/20.0);}
    private boolean consumable(){return type==HungerArsenal.Type.FOOD||type==HungerArsenal.Type.SHIELD||HungerArsenal.Model.powerup(type);}
    private boolean stackable(){return consumable()||type==HungerArsenal.Type.THROW||type==HungerArsenal.Type.GRENADE||type==HungerArsenal.Type.THROWABLE_SHIELD||type==HungerArsenal.Type.THROWABLE;}
    private void loadDraft(HungerArsenal.Model m){
        selected=m.id();draftName=m.name();type=m.type();rarity=m.rarity();draftDamage=""+m.damage();draftHealth=""+m.health();draftShield=""+m.shield();
        draftCooldown=seconds(m.cooldownTicks());draftKnockback=""+m.knockback();draftRange=""+m.range();draftConsume=seconds(m.consumeTicks());draftStack=""+m.stackSize();draftEffect=seconds(m.effectTicks());
    }
    private void keepDraft(){
        if(name!=null)draftName=name.getValue();
        if(damage!=null)draftDamage=damage.getValue();
        if(health!=null)draftHealth=health.getValue();
        if(shield!=null)draftShield=shield.getValue();
        if(cooldown!=null)draftCooldown=cooldown.getValue();
        if(knockback!=null)draftKnockback=knockback.getValue();
        if(range!=null)draftRange=range.getValue();
        if(consume!=null)draftConsume=consume.getValue();
        if(stack!=null)draftStack=stack.getValue();
        if(effect!=null)draftEffect=effect.getValue();
    }
    @Override protected void init(){
        name=damage=health=shield=cooldown=knockback=range=consume=stack=effect=null;
        int split=Math.max(104,width/2-16),right=split+16,rw=Math.max(70,width-right-10);
        button("CLOSE",8,8,60,20,b->onClose());
        List<HungerArsenal.Model> models=HungerArsenal.models();
        int rows=Math.max(1,(height-78)/25);
        if(page*rows>=models.size())page=0;
        for(int i=page*rows;i<Math.min(models.size(),page*rows+rows);i++){
            var model=models.get(i);int y=37+(i-page*rows)*25;
            button((model.id().equals(selected)?"▶ ":"")+model.name(),29,y,split-31,22,b->{loadDraft(model);rules=false;status="";refresh();});
        }
        button("<",8,height-35,22,20,b->{keepDraft();page=Math.max(0,page-1);refresh();});
        button(">",34,height-35,22,20,b->{keepDraft();if((page+1)*rows<models.size())page++;refresh();});
        var model=selectedModel();if(model==null)return;
        if(type==null)loadDraft(model);
        button("GRANT",width-70,8,62,20,b->{var result=PartyMinigameState.grantHungerItem(model.id());status=result.message();});
        int half=(rw-4)/2;
        button(rules?"Basic":"BASIC •",right,36,half,20,b->{keepDraft();rules=false;refresh();});
        button(rules?"RULES •":"Rules",right+half+4,36,half,20,b->{keepDraft();rules=true;refresh();});
        if(!rules){
            name=input(right,67,rw,"Name",draftName);
            button("TYPE: "+(type==HungerArsenal.Type.THROW?"FRISBEE":type.name()),right,91,rw,20,b->{keepDraft();var old=type;type=HungerArsenal.Type.values()[(type.ordinal()+1)%HungerArsenal.Type.values().length];
                if(old!=type){draftCooldown=seconds(HungerArsenal.Model.defaultCooldown(type));draftRange=""+HungerArsenal.Model.defaultRange(type);
                    if(HungerArsenal.Model.powerup(type)){draftEffect=seconds(HungerArsenal.Model.defaultEffectTicks(type));draftConsume=type==HungerArsenal.Type.JETPACK?"0":"1.6";if(type==HungerArsenal.Type.MUSHROOM)draftShield="1";}
                }
                refresh();});
            button("RARITY: "+rarity,right,115,rw,20,b->{rarity=HungerArsenal.Rarity.values()[(rarity.ordinal()+1)%HungerArsenal.Rarity.values().length];b.setMessage(Component.literal("RARITY: "+rarity));});
            if(type==HungerArsenal.Type.FOOD)health=input(right,151,rw,"Health",draftHealth);
            else if(type==HungerArsenal.Type.SHIELD||type==HungerArsenal.Type.MUSHROOM)shield=input(right,151,rw,type==HungerArsenal.Type.MUSHROOM?"Shield per second":"Shield",draftShield);
            else if(!HungerArsenal.Model.powerup(type))damage=input(right,151,rw,"Damage",draftDamage);
        }else if(consumable()){
            consume=input(right,78,rw,"Use time (seconds)",draftConsume);
            stack=input(right,115,rw,"Maximum stack",draftStack);
            if(HungerArsenal.Model.powerup(type)&&type!=HungerArsenal.Type.MINI_MUSHROOM)
                effect=input(right,152,rw,type==HungerArsenal.Type.JETPACK?"Fuel seconds":"Effect seconds",draftEffect);
        }else{
            cooldown=input(right,78,half,"Cooldown (seconds)",draftCooldown);
            knockback=input(right+half+4,78,half,"Knockback",draftKnockback);
            range=input(right,115,half,"Range (blocks)",draftRange);
            if(stackable())stack=input(right+half+4,115,half,"Maximum stack",draftStack);
        }
        int bottom=Math.max(175,height-36);
        button("SAVE",right,bottom,half,22,b->saveModel(model));
        button("DELETE",right+half+4,bottom,half,22,b->{
            if(!status.equals("Press DELETE again to confirm.")){status="Press DELETE again to confirm.";return;}
            if(HungerArsenal.delete(model.id())){selected="";type=null;status="Deleted model.";refresh();}
        });
    }
    private void saveModel(HungerArsenal.Model previous){
        keepDraft();
        try{
            String value=draftName.trim();if(value.isBlank())throw new IllegalArgumentException("Name required.");
            int d=consumable()?0:Integer.parseInt(draftDamage),h=type==HungerArsenal.Type.FOOD?Integer.parseInt(draftHealth):0,s=type==HungerArsenal.Type.SHIELD||type==HungerArsenal.Type.MUSHROOM?Integer.parseInt(draftShield):0;
            if(d<0||d>100||h<0||h>20||s<0||s>20)throw new IllegalArgumentException("Damage 0–100; health/shield 0–20.");
            int ticks=consumable()?HungerArsenal.Model.defaultCooldown(type):HungerRules.secondsToTicks(Double.parseDouble(draftCooldown));
            int use=consumable()?HungerRules.secondsToTicks(Double.parseDouble(draftConsume)):32;
            int count=stackable()?Integer.parseInt(draftStack):1;
            double kb=consumable()?0:Double.parseDouble(draftKnockback),reach=consumable()?HungerArsenal.Model.defaultRange(type):Double.parseDouble(draftRange);
            if(!Double.isFinite(kb)||kb<0||kb>3||!Double.isFinite(reach)||reach<.5||reach>64||count<1||count>64)
                throw new IllegalArgumentException("Knockback 0–3; range 0.5–64; stack 1–64.");
            int duration=HungerArsenal.Model.defaultEffectTicks(type);
            if(HungerArsenal.Model.powerup(type)&&type!=HungerArsenal.Type.MINI_MUSHROOM){
                double seconds=Double.parseDouble(draftEffect);
                if(!Double.isFinite(seconds)||seconds<1||seconds>120)throw new IllegalArgumentException("Effect / fuel duration 1–120 seconds.");
                duration=(int)Math.round(seconds*20);
            }
            var updated=new HungerArsenal.Model(previous.id(),value,previous.itemId(),previous.stack(),type,rarity,d,h,s,ticks,kb,reach,use,count,duration);
            if(HungerArsenal.update(updated)){loadDraft(updated);status="Saved for the next round.";refresh();}else status="Could not save model.";
        }catch(RuntimeException e){status=e instanceof NumberFormatException?"Enter a valid number.":e.getMessage()==null?"Check the entered values.":e.getMessage();}
    }
    private void label(GuiGraphicsExtractor g,String text,EditBox field,int x,int y,int width){if(field!=null)g.centeredText(font,Component.literal(text),x+width/2,y,0xFFDDE5F8);}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        g.fill(0,0,width,height,0xEF141A29);
        int split=Math.max(104,width/2-16),right=split+16,rw=Math.max(70,width-right-10),half=(rw-4)/2;
        g.centeredText(font,Component.literal("HG / BR ARSENAL"),width/2,15,0xFFFFD84D);
        g.fill(split+3,36,split+5,height-10,0xFF49546F);
        var list=HungerArsenal.models();int rows=Math.max(1,(height-78)/25);
        for(int i=page*rows;i<Math.min(list.size(),page*rows+rows);i++)g.item(list.get(i).preview(),8,40+(i-page*rows)*25);
        if(selectedModel()!=null){
            if(!rules){
                label(g,"Damage (0–100)",damage,right,139,rw);
                label(g,"Heal amount (0–20)",health,right,139,rw);
                label(g,type==HungerArsenal.Type.MUSHROOM?"Shield/sec (0–20)":"Shield amount (0–20)",shield,right,139,rw);
            }else{
                label(g,"Cooldown (s)",cooldown,right,66,half);
                label(g,"Knockback",knockback,right+half+4,66,half);
                label(g,"Range (blocks)",range,right,103,half);
                label(g,"Stack limit",stack,consumable()?right:right+half+4,103,consumable()?rw:half);
                label(g,"Consumption (s)",consume,right,66,rw);
                label(g,type==HungerArsenal.Type.JETPACK?"Fuel seconds":"Effect seconds",effect,right,140,rw);
                if(type==HungerArsenal.Type.MINI_MUSHROOM)g.centeredText(font,Component.literal("Mini: 20s"),right+rw/2,142,0xFFDDE5F8);
            }
        }else g.centeredText(font,Component.literal("Select a saved model"),right+rw/2,69,0xFFD0D7EE);
        if(!status.isBlank())g.centeredText(font,Component.literal(status),width/2,height-11,0xFFFFD84D);
        super.extractRenderState(g,mouseX,mouseY,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
