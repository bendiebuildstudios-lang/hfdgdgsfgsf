package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import java.util.UUID;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

/** Client-only Hangman, with an authoritative host and a private unrevealed word. */
public final class PartyHangman {
    private PartyHangman(){}
    private static final String ACTION="hangman_action", SNAPSHOT="hangman_snapshot";
    private static final Random RANDOM=new Random();
    private static final LinkedHashSet<String> retired=new LinkedHashSet<>();
    private static HangmanRound owned;
    private static String lastWord="",round="",room="",authority="",mask="",letters="",category="",status="";
    private static int wrong,phase,revision;
    private static boolean party;
    private static final LinkedHashMap<String,Integer> scores=new LinkedHashMap<>();

    public static boolean hasMatch(){return !round.isBlank();}
    public static boolean active(){return hasMatch()&&phase==0;}
    public static boolean multiplayer(){return hasMatch()&&party;}
    /** Read-only presentation data for the virtual world set piece. */
    public static int displayWrong(){return Math.max(0,Math.min(HangmanRound.MAX_WRONG,wrong));}
    public static int displayPhase(){return phase;}
    public static boolean isAuthoritative(){return owned!=null&&(!party||PartyGamesRelayClient.isHost());}
    public static String matchId(){return round;}
    public static boolean isScreen(Screen screen){return screen instanceof HangmanScreen;}
    public static void open(){if(!WorldGameExclusivity.allowOther())return;Minecraft.getInstance().gui.setScreen(new HangmanScreen());}
    private static void retire(String id){
        if(id.isBlank())return;
        retired.add(id);while(retired.size()>64)retired.remove(retired.iterator().next());
    }
    private static boolean member(String id){return !id.isBlank()&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    private static String ownId(){return party?PartyGamesRelayClient.playerId():"solo";}
    private static boolean host(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(actor));}
    private static void clear(){
        retire(round);owned=null;round=room=authority=mask=letters=category=status="";
        wrong=phase=revision=0;party=false;scores.clear();
    }
    public static void startSolo(){
        if(multiplayer())stop();
        begin(false);
    }
    public static boolean startParty(){
        if(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesRelayClient.isHost()){
            status="Only your party host can choose the next word.";return false;
        }
        begin(true);return true;
    }
    private static void begin(boolean multi){
        clear();party=multi;
        round=UUID.randomUUID().toString();
        if(party){
            room=PartyGamesRelayClient.lobbyCode();authority=PartyGamesRelayClient.playerId();
            for(var p:PartyGamesRelayClient.players())if(!p.id().isBlank()&&scores.size()<64)scores.put(p.id(),0);
        }else scores.put("solo",0);
        var word=HangmanRound.randomWord(lastWord,RANDOM);
        lastWord=word.answer();
        owned=new HangmanRound(word);
        revision=1;refreshOwned();status="Choose a letter or solve the whole word.";
        publish();
    }
    private static void refreshOwned(){
        if(owned==null)return;
        mask=owned.masked();letters=owned.guessedLetters();category=owned.category();wrong=owned.wrong();
        phase=owned.won()?1:owned.finished()?2:0;
    }
    public static void stop(){
        if(multiplayer()){
            if(isAuthoritative()){phase=3;revision++;publish();}
            else if(PartyGamesRelayClient.hasPartyMembership()){
                JsonObject action=action("leave");
                action.addProperty("to",authority);
                PartyGamesRelayClient.sendWordGameEvent(ACTION,action);
            }
        }
        clear();
    }
    public static void restart(){
        if(!hasMatch()){startSolo();return;}
        if(!party)begin(false);
        else if(isAuthoritative())begin(true);
    }
    public static void tick(){
        if(Minecraft.getInstance().level==null){
            if(hasMatch())clear();
            return;
        }
        if(!multiplayer())return;
        if(!PartyGamesRelayClient.hasPartyMembership()||!room.equals(PartyGamesRelayClient.lobbyCode())||!host(authority)){
            clear();status="Party disconnected.";return;
        }
        if(isAuthoritative()){
            boolean changed=scores.keySet().removeIf(id->!member(id));
            if(changed){revision++;publish();}
        }
    }
    private static String cleanGuess(String value){
        return value==null?"":value.strip().toUpperCase(Locale.ROOT);
    }
    public static boolean guess(String value){
        String guess=cleanGuess(value);
        if(!active()||!scores.containsKey(ownId())||!guess.matches("[A-Z]{1,16}")||
            (guess.length()!=1&&guess.length()!=mask.length()))return false;
        if(guess.length()==1&&letters.contains(guess))return false;
        if(isAuthoritative())return applyGuess(ownId(),guess);
        JsonObject data=action("guess");data.addProperty("guess",guess);data.addProperty("to",authority);
        PartyGamesRelayClient.sendWordGameEvent(ACTION,data);
        status="Guess sent…";return true;
    }
    private static JsonObject action(String operation){
        JsonObject data=new JsonObject();
        data.addProperty("room",room);data.addProperty("round",round);data.addProperty("op",operation);
        return data;
    }
    private static boolean applyGuess(String player,String guess){
        if(!active()||owned==null||!scores.containsKey(player))return false;
        int before=wrong;
        var result=owned.guess(guess);
        if(!result.accepted())return false;
        scores.computeIfPresent(player,(id,points)->points+result.points());
        refreshOwned();
        status=phase==1?"Solved! Well played.":phase==2?"No attempts remaining.":
            wrong>before?"Not quite. Try another guess.":"Nice guess!";
        revision++;publish();return true;
    }
    private static void publish(){
        if(!party||!isAuthoritative()||!PartyGamesRelayClient.hasPartyMembership()||!room.equals(PartyGamesRelayClient.lobbyCode()))return;
        JsonObject data=new JsonObject();
        data.addProperty("room",room);data.addProperty("round",round);data.addProperty("seq",revision);
        data.addProperty("mask",mask);data.addProperty("guessed",letters);data.addProperty("category",category);
        data.addProperty("wrong",wrong);data.addProperty("phase",phase);data.addProperty("status",status);
        // Only the revealed mask is transmitted. A live round's actual word is never serialized.
        JsonArray participants=new JsonArray();
        for(var score:scores.entrySet()){
            JsonObject row=new JsonObject();
            row.addProperty("id",score.getKey());row.addProperty("score",score.getValue());
            participants.add(row);
        }
        data.add("players",participants);
        PartyGamesRelayClient.sendWordGameEvent(SNAPSHOT,data);
    }
    /** Dispatch on the Minecraft client thread after relay sender authentication. */
    public static void receive(String actor,String event,JsonObject data){
        if(data==null||!PartyGamesRelayClient.hasPartyMembership()||!member(actor))return;
        try{
            String scope=data.get("room").getAsString();
            String id=data.get("round").getAsString();
            if(!scope.equals(PartyGamesRelayClient.lobbyCode())||!id.matches("[a-f0-9-]{36}"))return;
            if(ACTION.equals(event)){
                if(!multiplayer()||!isAuthoritative()||!id.equals(round)||!scores.containsKey(actor))return;
                String op=data.get("op").getAsString();
                if(op.equals("leave")&&!actor.equals(ownId())){
                    scores.remove(actor);revision++;publish();return;
                }
                if(!op.equals("guess"))return;
                applyGuess(actor,cleanGuess(data.get("guess").getAsString()));return;
            }
            if(!SNAPSHOT.equals(event)||!host(actor)||PartyGamesRelayClient.isHost()||retired.contains(id))return;
            if(hasMatch()&&!party)return; // Do not interrupt someone's independent solo word game.
            int nextSeq=data.get("seq").getAsInt(),nextPhase=data.get("phase").getAsInt();
            if(nextSeq<1||nextPhase<0||nextPhase>3)return;
            if(id.equals(round)&&nextSeq<=revision)return;
            if(nextPhase==3){if(id.equals(round))clear();return;}
            String nextMask=data.get("mask").getAsString(),nextLetters=data.get("guessed").getAsString();
            String nextCategory=data.get("category").getAsString(),nextStatus=data.get("status").getAsString();
            int nextWrong=data.get("wrong").getAsInt();
            if(!nextMask.matches("[A-Z_]{3,16}")||!nextLetters.matches("[A-Z]{0,26}")||
                nextCategory.length()>32||nextStatus.length()>100||nextWrong<0||nextWrong>HangmanRound.MAX_WRONG)return;
            if((nextPhase==0&&(nextWrong>=HangmanRound.MAX_WRONG||!nextMask.contains("_")))||
                (nextPhase!=0&&nextMask.contains("_"))||
                (nextPhase==2&&nextWrong!=HangmanRound.MAX_WRONG))return;
            if(nextPhase==0)for(char c:nextMask.toCharArray())if(c!='_'&&nextLetters.indexOf(c)<0)return;
            JsonArray players=data.getAsJsonArray("players");
            if(players==null||players.size()>64)return;
            LinkedHashMap<String,Integer> nextScores=new LinkedHashMap<>();
            for(JsonElement entry:players){
                JsonObject row=entry.getAsJsonObject();
                String player=row.get("id").getAsString();int points=row.get("score").getAsInt();
                if(player.length()>80||points<0||points>64||nextScores.put(player,points)!=null)return;
            }
            if(!nextScores.containsKey(PartyGamesRelayClient.playerId())||!nextScores.containsKey(actor))return;
            boolean fresh=!id.equals(round);
            if(fresh)retire(round);
            owned=null;party=true;room=scope;authority=actor;round=id;
            revision=nextSeq;mask=nextMask;letters=nextLetters;category=nextCategory;wrong=nextWrong;phase=nextPhase;status=nextStatus;
            scores.clear();scores.putAll(nextScores);
            var client=Minecraft.getInstance();
            if(fresh&&!(client.gui.screen() instanceof HangmanScreen)&&client.player!=null)
                client.player.sendSystemMessage(Component.literal("§eYour party has started Hangman! Open /hangman to guess."));
        }catch(RuntimeException ignored){} // Ignore malformed or stale relay messages.
    }

    private static String playerName(String id){
        if(id.equals("solo")||id.equals(ownId()))return "You";
        for(var p:PartyGamesRelayClient.players())if(p.id().equals(id))return SharedPartyGame.memberName(p);
        return "Player";
    }
    private static String leaderboard(){
        List<Map.Entry<String,Integer>> entries=new ArrayList<>(scores.entrySet());
        entries.sort(Map.Entry.<String,Integer>comparingByValue().reversed());
        StringBuilder result=new StringBuilder();
        for(int i=0;i<entries.size()&&i<3;i++){
            if(i>0)result.append("   •   ");
            result.append(playerName(entries.get(i).getKey())).append(": ").append(entries.get(i).getValue());
        }
        return result.toString();
    }

    /** A responsive virtual game board; closing the screen alone does not end the round. */
    public static final class HangmanScreen extends Screen {
        private static final int GOLD=0xffffd84d,WHITE=0xfff7f3ff,INK=0xff111827,TEAL=0xff56e0c4,ROSE=0xffff7899;
        private EditBox wordInput;
        private String view="";
        HangmanScreen(){super(Component.literal("Hangman"));}
        private String fingerprint(){return round+"|"+revision+"|"+status+"|"+PartyGamesRelayClient.lobbyCode();}
        private boolean fullInput(){return height>=190;}
        private int cols(){return width>=275?13:9;}
        private int keyRows(){return (26+cols()-1)/cols();}
        private int keyBottom(){return height-(fullInput()?68:40);}
        private int keyHeight(){return Math.max(12,Math.min(25,(keyBottom()-65)/keyRows()));}
        private int keyTop(){return keyBottom()-keyHeight()*keyRows();}
        private int keyWidth(){return Math.max(10,Math.min(27,(width-26)/cols()));}
        private Button button(String label,int x,int y,int w,int h,Runnable click){
            Button b=Button.builder(Component.literal(label),ignored->click.run()).bounds(x,y,Math.max(1,w),Math.max(1,h)).build();
            addRenderableWidget(b);return b;
        }
        private void refresh(){
            String draft=wordInput==null?"":wordInput.getValue();
            clearWidgets();init();
            if(wordInput!=null)wordInput.setValue(draft);
        }
        @Override protected void init(){
            view=fingerprint();wordInput=null;
            int cx=width/2;
            if(!hasMatch()){
                int w=Math.min(240,width-24),y=height/2-28;
                button("PLAY SOLO",cx-w/2,y,w,25,()->{startSolo();refresh();});
                Button team=button("START PARTY HANGMAN",cx-w/2,y+30,w,25,()->{startParty();refresh();});
                team.active=PartyGamesRelayClient.hasPartyMembership()&&PartyGamesRelayClient.isHost();
                button("OPEN SHARED PARTY",cx-w/2,y+60,w,22,SharedPartyGame::open);
                return;
            }
            int cols=cols(),kw=keyWidth(),kh=keyHeight(),top=keyTop();
            for(int i=0;i<26;i++){
                char c=(char)('A'+i);String letter=String.valueOf(c);
                int row=i/cols,remaining=Math.min(cols,26-row*cols),left=cx-remaining*kw/2;
                Button key=button(letter,left+(i%cols)*kw,top+row*kh,kw-2,kh-2,()->{
                    guess(letter);refresh();
                });
                key.active=active()&&!letters.contains(letter)&&scores.containsKey(ownId());
            }
            if(fullInput()){
                int w=Math.min(300,width-20),left=cx-w/2;
                wordInput=new EditBox(font,left,height-60,w-78,20,Component.literal("Guess the full word"));
                wordInput.setMaxLength(16);wordInput.setHint(Component.literal("Guess the full word"));
                addRenderableWidget(wordInput);
                Button solve=button("GUESS WORD",left+w-73,height-60,73,20,()->{
                    String entry=wordInput.getValue();
                    if(guess(entry)){wordInput.setValue("");refresh();}
                    else{status="Use a new guess of "+mask.length()+" letters.";refresh();}
                });
                solve.active=active()&&scores.containsKey(ownId());
            }
            int w=Math.min(100,(width-24)/3),x=cx-(3*w+10)/2;
            Button next=button("NEW WORD",x,height-30,w,23,()->{restart();refresh();});
            next.active=!active()&&(!party||isAuthoritative());
            button("MINIMIZE",x+w+5,height-30,w,23,()->Minecraft.getInstance().gui.setScreen(null));
            button(party?"LEAVE":"CLOSE",x+2*(w+5),height-30,w,23,()->{
                stop();refresh();
            });
        }
        @Override public void tick(){super.tick();if(!view.equals(fingerprint()))refresh();}
        private void fit(GuiGraphicsExtractor g,String text,int center,int y,int available,int color){
            int pixels=font.width(text);float scale=Math.min(1f,Math.max(0.1f,available/(float)Math.max(1,pixels)));
            if(scale>=1){g.centeredText(font,Component.literal(text),center,y,color);return;}
            g.pose().pushMatrix();
            try{g.pose().translate(center,y);g.pose().scale(scale,scale);g.centeredText(font,Component.literal(text),0,0,color);}
            finally{g.pose().popMatrix();}
        }
        private void diagonal(GuiGraphicsExtractor g,int ax,int ay,int bx,int by,int color){
            int steps=Math.max(Math.abs(bx-ax),Math.abs(by-ay));
            for(int i=0;i<=steps;i++){
                int x=ax+(steps==0?0:(bx-ax)*i/steps),y=ay+(steps==0?0:(by-ay)*i/steps);
                g.fill(x,y,x+2,y+2,color);
            }
        }
        private void hangman(GuiGraphicsExtractor g,int x,int y,int size){
            if(size<12)return;
            g.pose().pushMatrix();
            try{
                g.pose().translate(x,y);g.pose().scale(size/64f,size/64f);
                g.fill(3,60,57,63,0xff9d7959);g.fill(11,5,15,61,0xffd4a373);
                g.fill(13,5,43,9,0xffd4a373);diagonal(g,15,19,26,8,0xffd4a373);
                g.fill(40,8,42,16,0xffb7b5b2);
                int c=phase==1?TEAL:WHITE;
                if(wrong>=1){g.fill(36,17,47,19,c);g.fill(34,19,36,26,c);g.fill(47,19,49,26,c);g.fill(36,26,47,28,c);}
                if(wrong>=2)g.fill(40,28,43,42,c);
                if(wrong>=3)diagonal(g,40,30,31,37,c);
                if(wrong>=4)diagonal(g,42,30,52,37,c);
                if(wrong>=5)diagonal(g,40,41,33,52,c);
                if(wrong>=6)diagonal(g,42,41,50,52,c);
            }finally{g.pose().popMatrix();}
        }
        @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
            g.fill(0,0,width,height,INK);
            for(int y=42;y<height;y+=20)g.fill(0,y,width,Math.min(height,y+1),0xff182238);
            g.fill(0,0,width,32,0xff203049);g.fill(0,32,width,34,GOLD);
            g.centeredText(font,Component.literal("HANGMAN"),width/2,9,GOLD);
            String subtitle=!hasMatch()?"GUESS THE SECRET WORD":(party?"PARTY ROUND • ":"SOLO PRACTICE • ")+(phase==1?"SOLVED":phase==2?"ROUND OVER":Math.max(0,HangmanRound.MAX_WRONG-wrong)+" CHANCES");
            fit(g,subtitle,width/2,22,width-12,WHITE);
            if(!hasMatch()){
                int y=height/2-53;
                fit(g,"Reveal letters before all six chances run out.",width/2,Math.max(38,y),width-16,WHITE);
                if(!status.isBlank())fit(g,status,width/2,height-16,width-16,ROSE);
                else if(!PartyGamesRelayClient.isHost())fit(g,"Your host can start a shared round.",width/2,height-16,width-16,TEAL);
            }else{
                int top=38,bottom=keyTop()-5,area=Math.max(0,bottom-top);
                g.fill(8,top,width-8,Math.max(top,bottom),0xff17273c);
                int figure=Math.min(Math.min(67,width/4),Math.max(0,area-8));
                int figureX=16,center=figure>14?(width+figure+20)/2:width/2,available=figure>14?width-figure-42:width-22;
                if(figure>14)hangman(g,figureX,top+(area-figure)/2,figure);
                int middle=top+area/2;
                if(area>=32)fit(g,category.toUpperCase(Locale.ROOT)+" • "+Math.max(0,HangmanRound.MAX_WRONG-wrong)+" LEFT",center,middle-14,available,phase==2?ROSE:GOLD);
                StringBuilder spaced=new StringBuilder();
                for(char c:mask.toCharArray()){if(!spaced.isEmpty())spaced.append(' ');spaced.append(c);}
                fit(g,spaced.toString(),center,middle,available,phase==1?TEAL:phase==2?ROSE:WHITE);
                if(area>=53)fit(g,leaderboard(),center,middle+15,available,TEAL);
                if(area>=70)fit(g,status,center,middle+28,available,WHITE);
            }
            super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
