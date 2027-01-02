package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import java.util.*;

/** Framed arcade cabinets: restaurant stations, invisible order-memory and night survival. */
public final class FortniteArcadeStoryScreen extends Screen {
    private static final int WHITE=0xfff5f2e9,GOLD=0xffffd15d,DARK=0xff131521,GRAY=0xff363d49,RED=0xffbc3d45,GREEN=0xff398252,BLUE=0xff345795;
    private static final String[] REST={"PAPA'S PIZZERIA","SOOBWAY","MCLOVINIT"};
    private static final String[] SPECIAL={"TORTILLA","BEANS","RICE","CORN","LETTUCE","TOMATO","DRESSING","CHEESE","SAUCE","PEPPERONI","ICE","MILK","BERRY","CHOCOLATE","POPCORN","FROZEN BITES"};
    private record Click(int x,int y,int w,int h,Runnable action){}
    private final ArrayList<Click> clicks=new ArrayList<>();
    private final int id;
    private final FortniteArcadeStoryRules.Food food;
    private final FortniteArcadeStoryRules.Office office;
    private boolean menu=true;private int scareAge=-1,selectedNight=1,station,restaurant;
    private int px,py,pw,ph;private int mx,my;private int uiTick;private String feedback="";
    private FortniteArcadeStoryScreen(int id){
        super(Component.literal(title(id)));this.id=id;
        food=id==57?null:new FortniteArcadeStoryRules.Food(id,System.nanoTime());
        office=id==57?new FortniteArcadeStoryRules.Office(System.nanoTime()):null;
        restaurant=0;
    }
    public static void open(int id){Minecraft.getInstance().gui.setScreen(new FortniteArcadeStoryScreen(id));}
    private static String title(int id){return switch(id){case 44->"Papa's Pizzeria";case 57->"Five Nights at Freddy's";case 61->"Papa's Pizzeria 2: Fast Food";case 62->"Fazbear Drive-Thru";case 64->"Papa's Invisible Pizzeria";default->"Restaurant";};}
    private void begin(int r,int n){menu=false;scareAge=-1;station=0;restaurant=r;selectedNight=n;feedback="";if(office!=null)office.start(n);else food.start(r,n);FortniteArcadeAudio.play("click");}
    @Override public boolean isPauseScreen(){return false;}
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public void tick(){
        uiTick++;if(menu)return;
        if(scareAge>=0){scareAge++;return;}
        if(office!=null){
            boolean old=office.won;office.tick();if(!office.won&&!office.lost&&uiTick%160==0)FortniteArcadeAudio.play("ambience");if(office.lost){scareAge=0;FortniteArcadeAudio.play("horror");}else if(!old&&office.won)FortniteArcadeAudio.play("win");
        }else{
            boolean before=food.shiftOver;food.tick();if(food.scare){scareAge=0;FortniteArcadeAudio.play("horror");}else if(!before&&food.shiftOver)FortniteArcadeAudio.play("win");
        }
    }
    private int x(int v){return px+(int)((long)v*pw/1000);}
    private int y(int v){return py+(int)((long)v*ph/620);}
    private void box(GuiGraphicsExtractor g,int xx,int yy,int ww,int hh,int c){if(ww>0&&hh>0)g.fill(x(xx),y(yy),Math.max(x(xx)+1,x(xx+ww)),Math.max(y(yy)+1,y(yy+hh)),c);}
    private void text(GuiGraphicsExtractor g,String s,int xx,int yy,int ww,int color){
        int avail=Math.max(6,x(xx+ww)-x(xx)-3);g.text(font,Component.literal(font.plainSubstrByWidth(s,avail)),x(xx)+2,y(yy),color);
    }
    private void center(GuiGraphicsExtractor g,String s,int xx,int yy,int ww,int color){
        int avail=Math.max(6,x(xx+ww)-x(xx)-3);g.centeredText(font,Component.literal(font.plainSubstrByWidth(s,avail)),(x(xx)+x(xx+ww))/2,y(yy),color);
    }
    private void border(GuiGraphicsExtractor g,int xx,int yy,int ww,int hh,int c){box(g,xx,yy,ww,3,c);box(g,xx,yy+hh-3,ww,3,c);box(g,xx,yy,3,hh,c);box(g,xx+ww-3,yy,3,hh,c);}
    private void button(GuiGraphicsExtractor g,String label,int xx,int yy,int ww,int hh,int c,Runnable act){
        int l=x(xx),t=y(yy),w=Math.max(1,x(xx+ww)-l),h=Math.max(1,y(yy+hh)-t);
        boolean hot=mx>=l&&mx<l+w&&my>=t&&my<t+h;
        box(g,xx+2,yy+3,ww,hh,0xff0a0c10);box(g,xx,yy,ww,hh,hot?0xff728697:c);border(g,xx,yy,ww,hh,hot?GOLD:0xff92959e);
        int avail=Math.max(5,w-5);g.centeredText(font,Component.literal(font.plainSubstrByWidth(label,avail)),l+w/2,t+Math.max(1,(h-8)/2),WHITE);
        clicks.add(new Click(l,t,w,h,act));
    }
    private void touch(int xx,int yy,int ww,int hh,Runnable action){clicks.add(new Click(x(xx),y(yy),Math.max(1,x(xx+ww)-x(xx)),Math.max(1,y(yy+hh)-y(yy)),action));}
    private void disk(GuiGraphicsExtractor g,int cx,int cy,int r,int color){
        int step=Math.max(2,r/30);for(int v=-r;v<=r;v+=step){int half=(int)Math.sqrt(Math.max(0,r*r-v*v));box(g,cx-half,cy+v,2*half+1,step,color);}
    }
    private void meter(GuiGraphicsExtractor g,int xx,int yy,int ww,int hh,int amount,int max,int c){
        box(g,xx,yy,ww,hh,0xff24262e);box(g,xx+2,yy+2,(int)((ww-4)*(Math.max(0,Math.min(max,amount))/(double)Math.max(1,max))),hh-4,c);border(g,xx,yy,ww,hh,0xff79818a);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mouseX,int mouseY,float delta){
        clicks.clear();mx=mouseX;my=mouseY;
        g.fill(0,0,width,height,0xff0a0c12);
        pw=Math.max(1,width-24);ph=Math.max(1,height-22);px=(width-pw)/2;py=(height-ph)/2;
        if(scareAge>=0&&scareAge<42){scare(g);return;}
        box(g,0,0,1000,620,DARK);border(g,0,0,1000,620,0xff5b6375);
        center(g,title(id).toUpperCase(Locale.ROOT),120,13,760,GOLD);
        button(g,"BACK",12,8,105,31,GRAY,FortniteArcadeHub::open);
        if(menu){menu(g);return;}
        if(scareAge>=42){result(g,false);return;}
        if(office!=null){if(office.won){result(g,true);return;}office(g);return;}
        if(food.shiftOver){result(g,true);return;}
        food(g);
    }
    private void menu(GuiGraphicsExtractor g){
        box(g,70,73,860,385,0xff202b38);border(g,70,73,860,385,0xff657583);
        if(id==57||id==62){
            center(g,id==57?"SURVIVE UNTIL 6 AM":"SERVE CORRECT ORDERS • SURVIVE THE NIGHT",90,92,820,WHITE);
            if(id==57){officeBackground(g,false,false,0);box(g,115,110,770,167,0x30000000);}
            else driveScene(g,0);
            int count=id==62?6:5;
            for(int i=0;i<count;i++){int n=i+1;button(g,n==6?"ENDLESS":"NIGHT "+n,105+(i%3)*270,288+(i/3)*65,245,50,BLUE,()->begin(0,n));}
            center(g,id==57?"Doors • lights • cameras • limited power":"Kitchen stations • customer patience • escalating orders",90,428,820,WHITE);
        }else if(id==64){
            center(g,"ORDER MEMORY / TEXT CUSTOMER",90,103,820,WHITE);
            drawPizza(g,500,243,92,List.of("SAUCE","CHEESE","PEPPERONI:WHOLE"),-1,0);
            center(g,"Hear the order by reading the customer dialogue, then build from memory.",90,365,820,WHITE);
            center(g,"Ask again if needed. Voice/Persona is not connected in Minecraft.",90,391,820,GOLD);
            button(g,"START MEMORY SHIFT",310,475,380,55,GREEN,()->begin(0,1));
        }else{
            center(g,id==61?"FAST FOOD • THREE RESTAURANT LEVELS":"PICK YOUR RESTAURANT",90,92,820,WHITE);
            for(int i=0;i<3;i++){
                int r=i,xx=95+i*275;box(g,xx,132,255,173,0xff414b58);border(g,xx,132,255,173,GOLD);
                if(i==0)drawPizza(g,xx+128,207,54,List.of("SAUCE","CHEESE","PEPPERONI:WHOLE"),-1,0);
                else if(i==1)drawSandwich(g,xx+42,195,170,List.of("WHITE","HAM","CHEESE","LETTUCE","TOMATO"),true);
                else drawBurger(g,xx+48,171,160,List.of("BUN","PATTY","CHEESE","LETTUCE","TOP BUN"));
                button(g,(id==61?"LEVEL "+(i+1)+" • ":"")+REST[i],xx,321,255,54,GREEN,()->begin(r,1));
            }
            center(g,id==61?"Text customer, upsell, checkout and tips":"Order, cook, finish and serve before patience runs out.",90,412,820,WHITE);
        }
    }
    private void result(GuiGraphicsExtractor g,boolean won){
        box(g,145,103,710,370,0xff171e29);border(g,145,103,710,370,won?GOLD:RED);
        center(g,office!=null?(won?"6 AM • NIGHT SURVIVED":"SHIFT FAILED"):(won?"SHIFT COMPLETE":"CUSTOMER ATTACK"),165,155,670,won?GREEN:RED);
        if(office!=null){center(g,"NIGHT "+selectedNight+" • POWER "+office.powerPercent()+"%",165,218,670,WHITE);}
        else{center(g,"SERVED "+food.served+" • SCORE "+food.score+" • TIPS $"+food.tips,165,212,670,WHITE);}
        button(g,"RETRY",205,345,275,55,BLUE,()->begin(restaurant,selectedNight));
        button(g,id==61&&won&&restaurant<2?"NEXT RESTAURANT":id==62&&won&&selectedNight<5?"NEXT NIGHT":"ARCADE",520,345,275,55,GREEN,()->{
            if(id==61&&won&&restaurant<2)begin(restaurant+1,1);else if(id==62&&won&&selectedNight<5)begin(0,selectedNight+1);else FortniteArcadeHub.open();
        });
    }
    private void officeBackground(GuiGraphicsExtractor g,boolean left,boolean right,int stage){
        box(g,24,60,952,397,0xff27262c);for(int i=0;i<15;i++)box(g,24+i*64,60,32,397,0xff2f2d34);
        box(g,24,391,952,66,0xff343439);for(int i=0;i<14;i++)for(int j=0;j<2;j++)if((i+j)%2==0)box(g,24+i*68,391+j*33,68,33,0xff46454b);
        box(g,38,110,186,260,left?0xff5f6250:0xff080a0f);border(g,38,110,186,260,0xff72737a);
        box(g,776,110,186,260,right?0xff5f6250:0xff080a0f);border(g,776,110,186,260,0xff72737a);
        box(g,245,91,510,195,0xff3a3740);border(g,245,91,510,195,0xff5b5860);
        box(g,418,118,164,115,0xffab8d43);center(g,"LET'S PARTY!",418,131,164,0xff161821);
        animFace(g,481,183,31,0,false);
        box(g,310,306,380,82,0xff473729);box(g,310,301,380,12,0xff795c3e);
        disk(g,500,285,30,0xff25252d);for(int i=0;i<4;i++){double t=uiTick*.23+i*Math.PI/2;box(g,496+(int)(Math.cos(t)*15),281+(int)(Math.sin(t)*15),15,8,0xff70757e);}disk(g,500,285,6,0xffb5b6b7);
        box(g,575,280,32,25,0xff537ca7);box(g,581,278,20,5,0xffb1d2ed);
    }
    private void office(GuiGraphicsExtractor g){
        if(office.monitor){
            box(g,24,60,952,397,0xff171b20);center(g,"CAM "+(office.camera+1)+" • "+FortniteArcadeStoryRules.CAMS[office.camera],60,72,880,WHITE);
            for(int i=0;i<14;i++)box(g,38,106+i*22,922,2,((uiTick+i)%5==0?0xff8c9295:0xff394047));
            box(g,74,147,590,260,0xff30383c);border(g,74,147,590,260,0xff889397);
            for(int n=0;n<4;n++)if(office.cameraFor(n)==office.camera)animFace(g,182+n*105,263,45,n,false);
            for(int c=0;c<10;c++){int cam=c;button(g,"CAM "+(c+1),706+(c%2)*126,126+(c/2)*55,115,45,office.camera==c?GREEN:GRAY,()->{office.camera=cam;FortniteArcadeAudio.play("static");});}
        }else{
            officeBackground(g,office.leftLight,office.rightLight,office.night);
            if(office.leftLight&&office.nearSide(true))animFace(g,129,223,58,2,false);
            if(office.rightLight&&office.nearSide(false))animFace(g,865,223,58,1,false);
            if(office.leftDoor)for(int i=0;i<12;i++)box(g,40,112+i*21,182,18,0xff73767d);
            if(office.rightDoor)for(int i=0;i<12;i++)box(g,778,112+i*21,182,18,0xff73767d);
            touch(449,138,101,93,()->FortniteArcadeAudio.play("honk"));
        }
        String hour=office.hour()==0?"12 AM":office.hour()+" AM";center(g,hour+" • NIGHT "+office.night,680,14,205,WHITE);
        text(g,"POWER "+office.powerPercent()+"%   USAGE "+"|".repeat(office.usage()),35,466,470,WHITE);meter(g,35,484,285,17,office.power,10000,office.powerPercent()<20?RED:GREEN);
        button(g,office.leftDoor?"LEFT DOOR CLOSED":"LEFT DOOR",24,515,180,42,office.leftDoor?RED:GRAY,()->{if(office.power>0){office.leftDoor=!office.leftDoor;FortniteArcadeAudio.play("impact");}});
        button(g,office.leftLight?"LEFT LIGHT ON":"LEFT LIGHT",211,515,171,42,office.leftLight?GREEN:GRAY,()->{if(office.power>0)office.leftLight=!office.leftLight;});
        button(g,office.monitor?"CLOSE CAMERAS":"OPEN CAMERAS",389,515,221,42,BLUE,()->{if(office.power>0){office.monitor=!office.monitor;FortniteArcadeAudio.play("static");}});
        button(g,office.rightLight?"RIGHT LIGHT ON":"RIGHT LIGHT",617,515,171,42,office.rightLight?GREEN:GRAY,()->{if(office.power>0)office.rightLight=!office.rightLight;});
        button(g,office.rightDoor?"RIGHT DOOR CLOSED":"RIGHT DOOR",795,515,180,42,office.rightDoor?RED:GRAY,()->{if(office.power>0){office.rightDoor=!office.rightDoor;FortniteArcadeAudio.play("impact");}});
        center(g,office.power==0?"POWER OUT • WAIT…":"Check hall corners • close doors only when needed • honk the poster!",30,576,940,office.power==0?RED:WHITE);
    }
    private void animFace(GuiGraphicsExtractor g,int cx,int cy,int r,int n,boolean angry){
        int base=switch(Math.floorMod(n,9)){case 1->0xff6951ae;case 2->0xffd5b546;case 3->0xffae4540;case 4->0xffb4a348;case 5->0xffdfcdd2;case 6->0xffd7d9de;case 7->0xff737c88;case 8->0xffcd6293;default->0xff89603b;};
        int shade=0xff392c2f;
        if(n==1||n==3){box(g,cx-r*3/4,cy-r*2,r/2,r*5/4,base);box(g,cx+r/4,cy-r*2,r/2,r*5/4,base);}
        else{disk(g,cx-r*3/4,cy-r*4/5,r/2,base);disk(g,cx+r*3/4,cy-r*4/5,r/2,base);}
        box(g,cx-r,cy-r,2*r,2*r,base);box(g,cx-r*4/5,cy-r/2,r*8/5,r*5/4,shade);
        box(g,cx-r*3/5,cy-r/3,r/2,r/2,WHITE);box(g,cx+r/10,cy-r/3,r/2,r/2,WHITE);
        int pupil=angry?0xffff2525:0xff20212c;box(g,cx-r/2,cy-r/4,r/5,r/4,pupil);box(g,cx+r/4,cy-r/4,r/5,r/4,pupil);
        box(g,cx-r*3/5,cy+r/4,r*6/5,r/2,n==2?0xffd47a24:0xffb78a68);box(g,cx-r/5,cy+r/6,r*2/5,r/5,0xff111218);
        if(angry){box(g,cx-r*3/5,cy+r/2,r*6/5,r/2,0xff111218);for(int i=0;i<5;i++)box(g,cx-r*3/5+i*r/4,cy+r/2,r/6,r/5,WHITE);}
        if(n==0||n==4){box(g,cx-r/2,cy-r*3/2,r,r/2,0xff15141b);box(g,cx-r*3/5,cy-r,r*6/5,r/6,0xff15141b);}
    }
    private void scare(GuiGraphicsExtractor g){
        // Draw on the screen ROOT, before any ordinary cabinet/frame/buttons.
        g.fill(0,0,width,height,scareAge%7<2?0xff9d080c:0xff08060b);
        int oldX=px,oldY=py,oldW=pw,oldH=ph;px=0;py=0;pw=width;ph=height;
        int n=office!=null?Math.max(0,office.scareEnemy):Math.max(0,Arrays.asList(FortniteArcadeStoryRules.ANIMATRONICS).indexOf(food.order.customer()));
        int pulse=250+Math.min(110,scareAge*7);animFace(g,500+(scareAge%3-1)*35,320,pulse,n,true);
        if(scareAge%5==0)for(int i=0;i<30;i++)box(g,0,(i*47+scareAge*13)%620,1000,3,0xbfffffff);
        px=oldX;py=oldY;pw=oldW;ph=oldH;
    }
    private void driveScene(GuiGraphicsExtractor g,int n){
        // Sky, road and car first; wall and trim only around the actual opening.
        box(g,25,64,950,240,0xff0c1435);disk(g,765,104,29,0xffe9ddb0);
        for(int i=0;i<28;i++)box(g,43+(i*137)%897,73+(i*31)%106,3,3,0xffe4e8f6);
        box(g,25,218,950,86,0xff454852);for(int i=0;i<9;i++)box(g,45+i*110,273,56,4,0xffc5b556);
        int carX=530+(int)(Math.max(0,25-(uiTick%140))*4);
        box(g,carX,197,318,61,0xffa73742);box(g,carX+42,151,210,55,0xff555e6b);border(g,carX+42,151,210,55,0xff8e9199);
        animFace(g,carX+147,177,22,n,false);disk(g,carX+58,255,24,0xff181923);disk(g,carX+260,255,24,0xff181923);
        // Transparent center: no wall fill at the opening.
        box(g,25,64,245,240,0xff85494b);box(g,25,64,950,34,0xff5f333d);box(g,902,64,73,240,0xff85494b);
        box(g,270,95,632,11,0xffaa7d62);box(g,270,95,12,210,0xff81665b);box(g,891,95,11,210,0xff81665b);
        box(g,264,297,650,16,0xff8a8d98);box(g,281,302,580,14,0xffb8b2a5);
        box(g,63,141,125,117,0xff59306d);box(g,67,148,117,49,0xff754e8b);box(g,93,163,22,11,0xffe8dbed);box(g,142,163,22,11,0xffe8dbed);
        box(g,91,201,76,15,0xff241735);box(g,55,132,141,13,0xff352638);
        center(g,"NIGHT SHIFT",38,104,207,WHITE);
        box(g,590,282,263,19,0xff62646d);border(g,590,282,263,19,0xffa3a4ac);
    }
    private void food(GuiGraphicsExtractor g){
        var f=food;var o=f.order;
        center(g,"CUSTOMER "+f.customerIndex+" / "+f.limit()+"    SCORE "+f.score+"    TIPS $"+f.tips,130,41,740,WHITE);
        if(f.drive())driveScene(g,Math.max(0,Arrays.asList(FortniteArcadeStoryRules.ANIMATRONICS).indexOf(o.customer())));
        else{
            box(g,25,63,950,230,0xff714b3b);for(int i=0;i<12;i++)box(g,25+i*79,63,39,230,0xff875944);
            box(g,25,230,950,70,0xffbc9b77);box(g,25,230,950,12,0xffe5c59d);
            if(!f.memory()){int n=(f.customerIndex*83)%100;box(g,50,111,133,102,0xff435c8b);disk(g,116,115,43,0xffd4a07d);box(g,79,92,72,17,0xff503e31);box(g,91,111,8,8,0xff21212b);box(g,133,111,8,8,0xff21212b);box(g,101,140,30,5,f.patience<30?RED:0xff6f3b3b);}
            else center(g,"CUSTOMER IS SPEAKING • TEXT MODE",35,103,190,GOLD);
        }
        // Main prep area overlays only the left half of the lower counter.
        box(g,25,238,550,214,0xff534d48);border(g,25,238,550,214,0xffb7a38f);
        if(o.kitchen()==FortniteArcadeStoryRules.Kitchen.PIZZA){
            drawPizza(g,286,346,103,f.ingredients,f.cookTicks>=0?f.cookTicks:f.cookedTicks,f.cuts);
            if(f.phase==1&&f.selectedIngredient.length()>0)touch(165,240,242,210,()->{f.add(f.selectedIngredient);FortniteArcadeAudio.play("click");});
        }else if(o.kitchen()==FortniteArcadeStoryRules.Kitchen.SANDWICH)drawSandwich(g,65,316,435,f.ingredients,f.opened);
        else if(o.kitchen()==FortniteArcadeStoryRules.Kitchen.BURGER){
            drawBurger(g,58,264,228,f.ingredients);drawDrink(g,353,285,64,125,f.drinkFill,f.drinkLid);
            if(f.friesBoxed){box(g,449,365,62,66,RED);for(int i=0;i<7;i++)box(g,452+i*7,344+(i%2)*5,5,30,GOLD);}
            else box(g,449,365,62,66,0xff333840);
        }else drawBowl(g,290,350,f.ingredients,o.kitchen().name());
        text(g,o.kitchen().name()+" PREP",36,243,220,GOLD);
        if(f.cookTicks>=0||f.cookedTicks>=0){
            int t=f.cookTicks>=0?f.cookTicks:f.cookedTicks;
            String state=t>=o.cook()*20-20&&t<=o.cook()*20+20?"READY!":t>o.cook()*20+20?"OVERCOOKED":"COOKING";
            box(g,400,269,158,70,0xff252831);border(g,400,269,158,70,0xffa9a4a0);
            center(g,state+" "+(t/20)+"s",400,277,158,state.equals("READY!")?GREEN:WHITE);meter(g,412,303,134,15,t,Math.max(1,o.cook()*20+30),state.equals("READY!")?GREEN:RED);
        }
        // Order monitor and actual tray, not labels painted over the car/window.
        box(g,590,319,385,133,0xff171e29);border(g,590,319,385,133,0xffa1a1a9);
        text(g,o.customer()+" • ORDER",601,326,350,GOLD);meter(g,602,342,359,12,f.patience,100,f.patience<30?RED:GREEN);
        if(f.ticketVisible){var line=new StringBuilder();int row=0;for(String part:o.ingredients()){
            if(line.length()>0)line.append(" + ");line.append(part);
            if(line.length()>26){text(g,line.toString(),601,361+row*18,350,WHITE);line.setLength(0);row++;}
            if(row>=3)break;
        }if(row<3&&line.length()>0)text(g,line.toString(),601,361+row*18,350,WHITE);
        text(g,(o.cook()>0?"COOK "+o.cook()+"s ":"")+(o.cuts()>0?"CUT "+o.cuts()+" ":"")+(f.checkout()?"TOTAL $"+f.due():""),601,421,350,GOLD);}
        else text(g,f.asked?"ORDER HIDDEN • remember it!":"GREET CUSTOMER FIRST",601,372,350,GOLD);
        if(!f.tray.isEmpty())text(g,"TRAY: "+String.join(" + ",f.tray),600,437,275,GREEN);
        if(f.checkout()&&f.asked)button(g,f.tipRequested?"TIP ASKED":"ASK TIP",864,424,105,25,GRAY,f::askTip);
        if(f.drive()&&!f.tray.isEmpty())for(int i=0;i<Math.min(5,f.tray.size());i++)box(g,612+i*42,272,34,25,i%2==0?GOLD:GREEN);
        if(f.scarePending){box(g,590,319,385,133,0xff6b2027);center(g,f.message,600,367,360,WHITE);return;}
        // Three lines of contextual controls; each is a real station action.
        controls(g);
        center(g,f.message,20,593,960,f.patience<20?RED:WHITE);
    }
    private void controls(GuiGraphicsExtractor g){
        var f=food;var o=f.order;
        if(f.checkout()&&!f.asked){
            button(g,"GREET CUSTOMER",35,474,290,53,BLUE,()->{f.greet();FortniteArcadeAudio.play("click");});
            center(g,"Read the text order, then begin preparation.",340,495,620,WHITE);return;
        }
        button(g,f.ticketVisible?"START PREP":"PREP",25,462,136,33,GRAY,()->{f.beginPrep();station=0;});
        button(g,"REPEAT ORDER",168,462,145,33,BLUE,()->{f.repeat();FortniteArcadeAudio.play("click");});
        button(g,"COOK STATION",320,462,148,33,station==1?GREEN:GRAY,()->station=1);
        button(g,"FINISH/TRAY",475,462,148,33,station==2?GREEN:GRAY,()->station=2);
        button(g,"BUILD",630,462,114,33,station==0?GREEN:GRAY,()->{station=0;f.beginPrep();});
        button(g,"CLEAR",751,462,105,33,RED,f::clear);
        button(g,"SERVE",863,462,112,33,GREEN,()->{
            var result=f.serve();if(result!=null){FortniteArcadeAudio.play(result.grade()>=80?"good":"bad");station=0;}
            else FortniteArcadeAudio.play("click");
        });
        if(station==0){
            switch(o.kitchen()){
                case PIZZA->{String[] arr={"SAUCE","CHEESE","PEPPERONI","MUSHROOM","OLIVE","ONION","PEPPER","SAUSAGE"};for(int i=0;i<arr.length;i++){String item=arr[i];button(g,item,25+i*119,502,112,37,BLUE,()->{f.beginPrep();if(item.equals("SAUCE")||item.equals("CHEESE")){f.selectedIngredient="";f.add(item);}else{f.selectedIngredient=item;f.message="Selected "+item+". Choose zone and click pizza to place."; }FortniteArcadeAudio.play("click");});}
                    for(int i=0;i<5;i++){int zone=i;button(g,FortniteArcadeStoryRules.ZONES[i],25+i*189,545,180,32,f.zone==i?GREEN:GRAY,()->{f.zone=zone;f.message="Placement: "+FortniteArcadeStoryRules.ZONES[zone];});}}
                case SANDWICH->{String[] arr={"WHITE","ITALIAN","WHEAT","HERB","6 INCH","FOOTLONG","OPEN BREAD","HAM","TURKEY","CHEESE","LETTUCE","TOMATO","ONION","MAYO","MUSTARD"};ingredientGrid(g,arr);}
                case BURGER->{ingredientGrid(g,FortniteArcadeStoryRules.BURGER);button(g,"FRIES / DRINK",766,545,205,32,BLUE,()->station=1);}
                default->{var wanted=new LinkedHashSet<>(o.ingredients());for(String item:SPECIAL)if(wanted.size()<12)wanted.add(item);ingredientGrid(g,wanted.toArray(String[]::new));}
            }
        }else if(station==1){
            if(o.kitchen()==FortniteArcadeStoryRules.Kitchen.BURGER||o.ingredients().contains("FIZZY FAZ")){
                button(g,f.grillTicks<0?"GRILL PATTY":"GRILL "+f.grillTicks/20+"s",25,502,185,35,BLUE,f::grill);
                button(g,"TAKE PATTY",217,502,183,35,f.grillTicks>=65&&f.grillTicks<=125?GREEN:GRAY,f::takePatty);
                button(g,f.fryTicks<0?"FRY FRIES":"FRY "+f.fryTicks/20+"s",407,502,183,35,BLUE,f::fry);
                button(g,"BOX FRIES",597,502,183,35,f.fryTicks>=60&&f.fryTicks<=125?GREEN:GRAY,f::boxFries);
                button(g,"FILL CUP "+f.drinkFill+"%",787,502,188,35,BLUE,f::fill);
                button(g,"ADD LID",25,545,230,32,GREEN,f::lid);
                button(g,"BUILD BURGER",262,545,230,32,BLUE,()->station=0);
                button(g,"COOK / MICROWAVE",499,545,230,32,GRAY,f::heat);
                button(g,"TAKE OUT",736,545,239,32,GRAY,f::take);
            }else{
                button(g,o.kitchen()==FortniteArcadeStoryRules.Kitchen.SANDWICH?"START TOASTER":o.kitchen()==FortniteArcadeStoryRules.Kitchen.BLENDEE?"START BLENDER":"PUT INTO OVEN",25,502,306,60,BLUE,f::heat);
                button(g,"COOK "+o.cook()+" SECONDS",338,502,306,60,GRAY,()->{f.message="Aim for "+o.cook()+" seconds.";});
                button(g,"TAKE OUT",651,502,324,60,f.cookTicks>=o.cook()*20-20&&f.cookTicks<=o.cook()*20+20?GREEN:RED,f::take);
            }
        }else{
            int row=502;
            if(o.cuts()>0){
                int[] cuts=o.kitchen()==FortniteArcadeStoryRules.Kitchen.SANDWICH?new int[]{2,4,6}:new int[]{4,6,8};
                for(int i=0;i<3;i++){int v=cuts[i];button(g,"CUT "+v,25+i*147,row,141,34,BLUE,()->{f.cut(v);FortniteArcadeAudio.play("impact");});}
            }
            button(g,o.kitchen()==FortniteArcadeStoryRules.Kitchen.SANDWICH?"WRAP":"BOX / PACK",470,row,145,34,GREEN,f::pack);
            button(g,"OFFER EXTRA",622,row,172,34,BLUE,()->f.upsell(true));button(g,"DECLINE",801,row,174,34,GRAY,()->f.upsell(false));
            button(g,f.order.extra().isBlank()?"NO EXTRA":"PACK "+f.order.extra(),25,545,275,32,GREEN,f::extra);
            if(f.checkout()){button(g,"TOTAL -",307,545,122,32,GRAY,()->f.chosenPrice=Math.max(0,f.chosenPrice-1));center(g,"$"+f.chosenPrice,436,553,139,GOLD);button(g,"TOTAL +",582,545,122,32,GRAY,()->f.chosenPrice++);button(g,"TAKE PAYMENT",711,545,264,32,GREEN,()->{var r=f.serve();if(r!=null)FortniteArcadeAudio.play(r.grade()>=80?"good":"bad");});}
        }
    }
    private void ingredientGrid(GuiGraphicsExtractor g,String[] items){
        int n=Math.min(16,items.length);for(int i=0;i<n;i++){String item=items[i];int xi=i%8,yi=i/8;button(g,item,25+xi*119,502+yi*42,112,36,BLUE,()->{
            if(item.equals("OPEN BREAD")){food.opened=true;food.message="Bread opened.";}else food.add(item);FortniteArcadeAudio.play("click");});}
    }
    private void drawPizza(GuiGraphicsExtractor g,int cx,int cy,int r,List<String> items,int cooked,int cuts){
        int crust=cooked<0?0xffd0a76d:cooked>170?0xff865332:0xffc88341;
        disk(g,cx,cy,r+3,0xff362c21);disk(g,cx,cy,r,crust);
        if(items.contains("SAUCE"))disk(g,cx,cy,r-10,0xffc13a32);
        if(items.contains("CHEESE"))disk(g,cx,cy,r-18,0xffe9cd66);
        int index=0;for(String item:items){
            if(!item.contains(":"))continue;
            String[] bits=item.split(":");int c=switch(bits[0]){case "PEPPERONI"->0xffa72f34;case "MUSHROOM"->0xffae8972;case "OLIVE"->0xff324937;case "ONION"->0xff9f668e;case "PEPPER"->0xff3b9650;default->0xff87553e;};
            for(int k=0;k<6;k++){double t=(index*2.4+k*1.04);int dx=(int)(Math.cos(t)*(r-26)*.65),dy=(int)(Math.sin(t)*(r-26)*.65);switch(bits[1]){case "LEFT"->dx=-Math.abs(dx);case "RIGHT"->dx=Math.abs(dx);case "TOP"->dy=-Math.abs(dy);case "BOTTOM"->dy=Math.abs(dy);default->{}}
                disk(g,cx+dx,cy+dy,Math.max(4,r/12),c);
            }index++;
        }
        if(cuts>0){for(int i=0;i<cuts;i++){double t=i*Math.PI*2/cuts;for(int j=0;j<r;j+=3)box(g,cx+(int)(Math.cos(t)*j),cy+(int)(Math.sin(t)*j),3,3,0xff533f33);}}
    }
    private void drawSandwich(GuiGraphicsExtractor g,int xx,int yy,int ww,List<String> items,boolean opened){
        box(g,xx,yy+31,ww,37,0xffb7804a);box(g,xx+4,yy+28,ww-8,8,0xffe5bd7b);int offset=24;
        for(String t:items){int c=switch(t){case "HAM"->0xffd87983;case "TURKEY"->0xffddbf9d;case "CHEESE"->GOLD;case "LETTUCE"->GREEN;case "TOMATO"->RED;case "ONION"->0xffae82be;case "MAYO"->WHITE;case "MUSTARD"->0xffecbb38;default->0;};if(c==0)continue;box(g,xx+9,yy+Math.max(-26,offset),ww-18,9,c);offset-=6;}
        if(!opened){box(g,xx,yy-8,ww,36,0xffca9655);box(g,xx+13,yy-14,ww-26,8,0xffe2b777);}
    }
    private void drawBurger(GuiGraphicsExtractor g,int xx,int yy,int ww,List<String> items){
        int top=yy+118;for(String item:items){int c=switch(item){case "BUN","TOP BUN"->0xffd69b51;case "PATTY"->0xff74402e;case "CHEESE"->GOLD;case "LETTUCE"->GREEN;case "PICKLE"->0xff76a448;case "KETCHUP"->RED;default->0;};if(c==0)continue;int hh=item.contains("BUN")?19:12;top-=hh;box(g,xx,top,ww,hh,c);box(g,xx+4,top,ww-8,3,0x44ffffff);}
    }
    private void drawDrink(GuiGraphicsExtractor g,int xx,int yy,int ww,int hh,int fill,boolean lid){
        box(g,xx,yy,ww,hh,0xffc6dce5);box(g,xx+5,yy+5,ww-10,hh-10,0xff31445d);
        box(g,xx+5,yy+hh-5-(hh-10)*fill/100,ww-10,(hh-10)*fill/100,0xff6fbc93);
        if(lid){box(g,xx-3,yy-7,ww+6,10,0xffdedee2);box(g,xx+ww/2,yy-30,6,30,RED);}
    }
    private void drawBowl(GuiGraphicsExtractor g,int cx,int cy,List<String> ingredients,String name){
        disk(g,cx,cy,98,0xffb8b9bc);disk(g,cx,cy,85,0xff50575b);int i=0;
        for(String item:ingredients){int col=switch(item){case "BEANS","CHOCOLATE"->0xff956448;case "RICE","MILK","ICE"->WHITE;case "CORN","CHEESE","POPCORN"->GOLD;case "LETTUCE","DRESSING","SIDE SALAD"->GREEN;case "BERRY","TOMATO","SAUCE","PEPPERONI"->RED;default->0xffd4b680;};
            for(int j=0;j<10;j++){double a=(i*3.2+j*.9);disk(g,cx+(int)(Math.cos(a)*(20+j*5)),cy+(int)(Math.sin(a)*(20+j*5)),9,col);}i++;}
        center(g,name,cx-90,cy+84,180,WHITE);
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){
        if(e.button()==0){for(int i=clicks.size()-1;i>=0;i--){var b=clicks.get(i);if(e.x()>=b.x&&e.x()<b.x+b.w&&e.y()>=b.y&&e.y()<b.y+b.h){clicks.clear();b.action.run();return true;}}}
        return super.mouseClicked(e,doubleClick);
    }
}
