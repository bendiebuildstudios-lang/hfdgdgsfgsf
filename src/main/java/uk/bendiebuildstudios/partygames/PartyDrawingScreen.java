package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Responsive virtual canvas. Only the active drawer can modify it; guessing uses local text input. */
public final class PartyDrawingScreen extends Screen {
    private int pen=0,weight=2;
    private int x0,y0,cw,ch,lastX,lastY;
    private boolean dragging,bucket;
    private final PartyDrawingCanvas raster=new PartyDrawingCanvas();
    private EditBox answer;
    private String fingerprint="";
    private static final int GOLD=0xffffd25c,WHITE=0xfff6f6ff,DIM=0xffaebad4;
    public PartyDrawingScreen(){super(Component.literal("Party drawing games"));}
    private static PartyDrawingGames.Game game(){return PartyDrawingGames.game();}
    private String stateKey(){
        return PartyDrawingGames.connected()+"|"+PartyDrawingGames.isHost()+"|"+PartyDrawingGames.solo()+"|"+PartyDrawingGames.hasSession()+"|"+PartyDrawingGames.stage()+"|"+PartyDrawingGames.currentStep()+"|"+
            PartyDrawingGames.canDraw()+"|"+PartyDrawingGames.canWrite()+"|"+PartyDrawingGames.submitted()+"|"+
            PartyDrawingGames.guessed()+"|"+PartyDrawingGames.readyLocal()+"|"+PartyDrawingGames.startAllowed()+"|"+
            PartyDrawingGames.revealChain()+"|"+PartyDrawingGames.revealFrame();
    }
    @Override protected void init(){
        fingerprint=stateKey();dragging=false;answer=null;int cx=width/2;
        if(!PartyDrawingGames.hasSession()){
            int w=lobbyW(),x=cx-w/2,y=lobbyY();
            String practice=game()==PartyDrawingGames.Game.GARTIC_PHONE?"SOLO CHAIN PRACTICE":"SOLO • DRAW & GUESS";
            if(!PartyDrawingGames.connected()){
                button("CREATE / JOIN SHARED PARTY",x,y,w,24,PartyDrawingGames::openParty);
                button(practice,x,y+26,w,23,PartyDrawingGames::startSolo);
            }else if(PartyDrawingGames.isHost()){
                int minimum=game()==PartyDrawingGames.Game.GARTIC_PHONE?3:2;
                int missing=Math.max(0,minimum-PartyDrawingGames.readyCount());
                String start=PartyDrawingGames.startAllowed()?"START GAME":missing>0?"WAITING FOR "+missing+" MORE READY":"WAITING FOR LOBBY";
                button(start,x,y,w,24,PartyDrawingGames::start).active=PartyDrawingGames.startAllowed();
                int half=(w-5)/2;
                button("MANAGE PARTY",x,y+26,half,23,PartyDrawingGames::openParty);
                button("RESEND INVITES",x+half+5,y+26,w-half-5,23,PartyDrawingGames::toggleReady);
                button(practice,x,y+51,w,23,PartyDrawingGames::startSolo);
            }else{
                button(PartyDrawingGames.readyLocal()?"READY ✓   (CLICK TO UNREADY)":"READY TO PLAY",x,y,w,24,PartyDrawingGames::toggleReady);
                button("PARTY DETAILS",x,y+26,w,23,PartyDrawingGames::openParty);
                button(practice,x,y+51,w,23,PartyDrawingGames::startSolo);
            }
            button("‹ MINIGAMES",cx-74,height-26,148,21,PartyGamesMenuScreen::openMinigames);
            return;
        }
        String stage=PartyDrawingGames.stage();
        boolean result=stage.equals("RESULT"),draw=PartyDrawingGames.canDraw(),write=PartyDrawingGames.canWrite(),gartic=game()==PartyDrawingGames.Game.GARTIC_PHONE;
        layout();
        int footer=height-28,bw=Math.min(104,(width-18)/3);
        button("MINIMISE",7,footer,bw,22,()->Minecraft.getInstance().gui.setScreen(null));
        button(PartyDrawingGames.solo()?"END SOLO":PartyDrawingGames.isHost()?"END GAME":"LEAVE",width-bw-7,footer,bw,22,()->{PartyDrawingGames.end();PartyGamesMenuScreen.openMinigames();});
        if(result){
            if(PartyDrawingGames.solo())button("PLAY AGAIN",cx-bw/2,footer,bw,22,PartyDrawingGames::startSolo);
            if(gartic){
                int n=Math.max(1,PartyDrawingGames.maxSteps()),c=PartyDrawingGames.revealChain(),f=PartyDrawingGames.revealFrame();
                if(PartyDrawingGames.soloTelephone()){
                    int w=Math.min(90,(width-25)/3),y=height-55;
                    button("‹ PREVIOUS",cx-w-28,y,w,21,()->PartyDrawingGames.reveal(0,f-1)).active=f>0;
                    button("NEXT ›",cx+28,y,w,21,()->PartyDrawingGames.reveal(0,f+1)).active=f<n-1;
                    return;
                }
                int w=Math.max(34,Math.min(76,(width-22)/4));
                int left=cx-(4*w+9)/2,y=height-55;
                button("‹ CHAIN",left,y,w,21,()->PartyDrawingGames.reveal(c-1,0)).active=c>0;
                button("CHAIN ›",left+w+3,y,w,21,()->PartyDrawingGames.reveal(c+1,0)).active=c<n-1;
                button("‹ STEP",left+2*(w+3),y,w,21,()->PartyDrawingGames.reveal(c,f-1)).active=f>0;
                button("STEP ›",left+3*(w+3),y,w,21,()->PartyDrawingGames.reveal(c,f+1)).active=f<n-1;
            }
            return;
        }
        if(draw){
            boolean done=gartic||PartyDrawingGames.solo();
            int count=done?5:4,sw=Math.max(22,Math.min(70,(width-18-(count-1)*3)/count)),total=count*sw+3*(count-1),left=cx-total/2;
            int y=height-55;
            button("THINNER",left,y,sw,21,()->{weight=Math.max(1,weight-1);bucket=false;refreshTools();});
            button("THICKER",left+sw+3,y,sw,21,()->{weight=Math.min(4,weight+1);bucket=false;refreshTools();});
            button(bucket?"FILL ✓":"BUCKET",left+2*(sw+3),y,sw,21,()->{bucket=!bucket;refreshTools();});
            button("CLEAR",left+3*(sw+3),y,sw,21,PartyDrawingGames::clear);
            if(done)button("DONE",left+4*(sw+3),y,sw,21,()->PartyDrawingGames.submit(""));
        }else if(write){
            int w=Math.min(width-90,340),left=cx-(w+75)/2,y=height-55;
            answer=new EditBox(font,left,y,w,21,Component.literal(stage.equals("GARTIC_PROMPT")?"A phrase to draw":"Your guess"));
            answer.setMaxLength(72);
            addRenderableWidget(answer);
            button(stage.equals("GARTIC_PROMPT")?"SUBMIT":"GUESS",left+w+5,y,70,21,()->{
                String value=answer.getValue();if(!value.isBlank()){PartyDrawingGames.submit(value);answer.setValue("");}
            });
        }
    }
    private void refreshTools(){clearWidgets();init();}
    private int lobbyW(){return Math.max(112,Math.min(320,width-24));}
    private int lobbyY(){return Math.max(52,height-111);}
    private Button button(String text,int x,int y,int w,int h,Runnable action){
        Button b=Button.builder(Component.literal(text),b0->action.run()).bounds(x,y,Math.max(1,w),h).build();
        addRenderableWidget(b);return b;
    }
    @Override public void tick(){
        super.tick();
        if(!fingerprint.equals(stateKey())){clearWidgets();init();}
    }
    private void layout(){
        int top=57,bottom=height-(PartyDrawingGames.canDraw()?91:PartyDrawingGames.stage().equals("RESULT")?62:62);
        if(!PartyDrawingGames.canDraw()&&!PartyDrawingGames.canWrite()&&!PartyDrawingGames.stage().equals("RESULT"))bottom=height-38;
        int availableH=Math.max(18,bottom-top),availableW=Math.max(30,width-22);
        cw=Math.min(availableW,availableH*5/3);ch=Math.min(availableH,cw*3/5);
        x0=(width-cw)/2;y0=top+Math.max(0,(availableH-ch)/2);
    }
    private boolean contains(double x,double y){return x>=x0&&x<x0+cw&&y>=y0&&y<y0+ch;}
    private int normX(double x){return Math.max(0,Math.min(1000,(int)Math.round((x-x0)*1000/Math.max(1,cw-1))));}
    private int normY(double y){return Math.max(0,Math.min(1000,(int)Math.round((y-y0)*1000/Math.max(1,ch-1))));}
    private int paletteSize(){return Math.max(9,Math.min(17,(width-20)/PartyDrawingGames.PALETTE.length));}
    private int paletteX(){return (width-paletteSize()*PartyDrawingGames.PALETTE.length)/2;}
    @Override public boolean mouseClicked(MouseButtonEvent event,boolean doubleClick){
        if(event.button()==0&&PartyDrawingGames.canDraw()){
            int size=paletteSize(),x=paletteX(),y=height-76;
            if(event.x()>=x&&event.x()<x+size*PartyDrawingGames.PALETTE.length&&event.y()>=y&&event.y()<y+size){pen=(int)((event.x()-x)/size);return true;}
            if(contains(event.x(),event.y())){lastX=normX(event.x());lastY=normY(event.y());dragging=!bucket;PartyDrawingGames.line(lastX,lastY,lastX,lastY,pen,bucket?0:weight);return true;}
        }
        return super.mouseClicked(event,doubleClick);
    }
    @Override public boolean mouseDragged(MouseButtonEvent event,double dx,double dy){
        if(event.button()==0&&dragging&&PartyDrawingGames.canDraw()){
            int nx=normX(event.x()),ny=normY(event.y());
            if((nx!=lastX||ny!=lastY)&&PartyDrawingGames.line(lastX,lastY,nx,ny,pen,weight)){lastX=nx;lastY=ny;}return true;
        }
        return super.mouseDragged(event,dx,dy);
    }
    @Override public boolean mouseReleased(MouseButtonEvent event){
        if(event.button()==0&&dragging){int nx=normX(event.x()),ny=normY(event.y());
            if(nx!=lastX||ny!=lastY)PartyDrawingGames.line(lastX,lastY,nx,ny,pen,weight);dragging=false;return true;}
        return super.mouseReleased(event);
    }
    private void canvas(GuiGraphicsExtractor g){
        g.fill(x0-2,y0-2,x0+cw+2,y0+ch+2,0xff9b88c5);g.fill(x0,y0,x0+cw,y0+ch,0xffffffff);
        raster.update(PartyDrawingGames.strokes());
        for(int y=0;y<PartyDrawingCanvas.H;y++){
            int top=y0+y*ch/PartyDrawingCanvas.H,bottom=y0+((y+1)*ch+PartyDrawingCanvas.H-1)/PartyDrawingCanvas.H;
            if(bottom<=top)continue;
            for(int x=0;x<PartyDrawingCanvas.W;){
                int pen=raster.at(x,y),end=x+1;
                while(end<PartyDrawingCanvas.W&&raster.at(end,y)==pen)end++;
                if(pen!=11){
                    int l=x0+x*cw/PartyDrawingCanvas.W,r=x0+(end*cw+PartyDrawingCanvas.W-1)/PartyDrawingCanvas.W;
                    if(r>l)g.fill(l,top,r,bottom,PartyDrawingGames.PALETTE[pen]);
                }
                x=end;
            }
        }
    }
    private void text(GuiGraphicsExtractor g,String value,int x,int y,int color){
        g.centeredText(font,Component.literal(font.plainSubstrByWidth(value,Math.max(1,width-12))),x,y,color);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        g.fill(0,0,width,height,0xff191426);g.fill(0,0,width,40,0xff292040);g.fill(0,38,width,40,0xff996fc3);
        text(g,game().title(),width/2,9,GOLD);
        if(!PartyDrawingGames.hasSession()){
            int minimum=game()==PartyDrawingGames.Game.GARTIC_PHONE?3:2;
            text(g,"PRIVATE SHARED PARTY  •  "+minimum+"–8 PLAYERS  •  SOLO PRACTICE",width/2,25,DIM);
            int w=lobbyW(),l=(width-w)/2,b=lobbyY()-7;
            if(b>45){
                g.fill(l-2,43,l+w+2,b,0xff8262a5);g.fill(l,45,l+w,b-2,0xff302641);
                text(g,PartyDrawingGames.connected()?"READY TO PLAY  "+PartyDrawingGames.readyCount()+" / "+minimum:"PLAY WITH FRIENDS OR PRACTICE ALONE",width/2,51,GOLD);
                if(b>72){
                    String status=PartyDrawingGames.lobbyStatus();
                    text(g,status,width/2,64,WHITE);
                    if(b>91){
                        int y=78;for(String name:PartyDrawingGames.readyNames()){
                            if(y+11>=b)break;
                            g.fill(l+9,y-2,l+w-9,y+9,0xff403452);
                            text(g,"✓ "+name,width/2,y,DIM);y+=13;
                        }
                    }
                }
            }
            super.extractRenderState(g,mx,my,delta);return;
        }
        String stage=PartyDrawingGames.stage();boolean gartic=game()==PartyDrawingGames.Game.GARTIC_PHONE;
        boolean result=stage.equals("RESULT"),draw=PartyDrawingGames.canDraw();
        layout();
        String sub=result?PartyDrawingGames.soloTelephone()?"PRACTICE CHAIN • "+(PartyDrawingGames.revealFrame()+1)+"/"+PartyDrawingGames.maxSteps():"GAME OVER":(PartyDrawingGames.solo()?"SOLO PRACTICE  •  ":"")+(gartic?"STEP ":"ROUND ")+(PartyDrawingGames.currentStep()+1)+"/"+PartyDrawingGames.maxSteps()+"    "+PartyDrawingGames.seconds()+"s LEFT";
        text(g,sub,width/2,25,WHITE);
        if(result&&!gartic){
            text(g,PartyDrawingGames.message(),width/2,48,GOLD);int y=66;
            for(String score:PartyDrawingGames.scoreLines()){
                if(y>=height-34)break;text(g,score,width/2,y,WHITE);y+=16;
            }
        }else if(result){
            text(g,(PartyDrawingGames.soloTelephone()?"YOUR PRACTICE CHAIN • ":PartyDrawingGames.revealOwner()+"'s chain • ")+PartyDrawingGames.revealAuthor(),width/2,44,GOLD);
            if(PartyDrawingGames.isRevealDrawing())canvas(g);
            else{
                g.fill(x0,y0,x0+cw,y0+ch,0xff403251);
                text(g,PartyDrawingGames.revealText(),width/2,y0+ch/2-4,WHITE);
            }
        }else if(stage.equals("GARTIC_PROMPT")){
            text(g,"Write a funny phrase for somebody else to draw.",width/2,50,GOLD);
            g.fill(x0,y0,x0+cw,y0+ch,0xff3a2c50);
            text(g,PartyDrawingGames.submitted()?"Sent! Waiting for the other players.":"Keep it short and fun.",width/2,y0+ch/2-4,WHITE);
        }else{
            if(draw)text(g,(gartic?"Draw this prompt: ":"Your secret word: ")+PartyDrawingGames.secret()+(PartyDrawingGames.solo()&&!gartic?" • "+PartyDrawingGames.message():""),width/2,46,GOLD);
            else if(stage.equals("GARTIC_GUESS"))text(g,PartyDrawingGames.soloTelephone()?"Describe the bot sketch in your own words.":"Describe this drawing in your own words.",width/2,46,GOLD);
            else if(stage.equals("BREAK"))text(g,PartyDrawingGames.message(),width/2,46,GOLD);
            else if(PartyDrawingGames.guessed())text(g,"Correct! Waiting for other players.",width/2,46,GOLD);
            else if(PartyDrawingGames.submitted())text(g,"Sent! Waiting for the other players.",width/2,46,GOLD);
            else text(g,PartyDrawingGames.solo()?"Guess the bot sketch: "+PartyDrawingGames.hint():PartyDrawingGames.drawerName()+" is drawing. Guess the word!",width/2,46,GOLD);
            canvas(g);
            if(draw){
                int size=paletteSize(),x=paletteX(),y=height-76;
                for(int i=0;i<PartyDrawingGames.PALETTE.length;i++){
                    int l=x+i*size;g.fill(l,y,l+size,y+size,i==pen?GOLD:0xff575167);
                    g.fill(l+2,y+2,l+size-2,y+size-2,PartyDrawingGames.PALETTE[i]);
                    if(i==PartyDrawingGames.PALETTE.length-1)g.centeredText(font,Component.literal("E"),l+size/2,y+Math.max(0,size/2-4),0xff111111);
                }
                text(g,(bucket?"FILL BUCKET":pen==11?"ERASER • BRUSH "+weight:"BRUSH "+weight)+"  •  "+(bucket?"CLICK A REGION":"DRAG TO DRAW"),width/2,height-89,DIM);
            }else if(stage.equals("DRAW")&&!PartyDrawingGames.message().isBlank())text(g,PartyDrawingGames.message(),width/2,height-34,DIM);
        }
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean isPauseScreen(){return false;}
}
