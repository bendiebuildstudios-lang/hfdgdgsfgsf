package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.fabricmc.fabric.api.client.command.v2.ClientCommands;
import net.fabricmc.fabric.api.client.command.v2.FabricClientCommandSource;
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
    private static final LinkedHashSet<String> retired=new LinkedHashSet<>(),withdrawn=new LinkedHashSet<>();
    private static String pendingGuess="",turnId="",setterId="";
    private static int turnEpoch;
    private static boolean customMode;
    private static long pendingAt,lastPublishAt,lastReceiveAt,resultAt;
    private static String celebratedRound="";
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
    public static String displayMask(){return spacedMask();}
    public static String displayCategory(){return category;}
    public static String displayTurn(){return turnCaption();}
    public static long resultAge(){return resultAt==0?Long.MAX_VALUE:Math.max(0,System.currentTimeMillis()-resultAt);}
    public static boolean isAuthoritative(){return owned!=null&&(!party||PartyGamesRelayClient.isHost());}
    public static String matchId(){return round;}
    public static boolean isScreen(Screen screen){return screen instanceof HangmanScreen||PartyHangmanHud.isCursor(screen);}
    public static void open(){if(!WorldGameExclusivity.allowOther())return;SharedPartyGame.selectForOpen("hangman");Minecraft.getInstance().gui.setScreen(new HangmanScreen());}
    public static void openWorld(){if(!WorldGameExclusivity.allowOther())return;SharedPartyGame.selectForOpen("hangman");if(PartyHangmanHud.openCursor())return;Minecraft.getInstance().gui.setScreen(new HangmanScreen(false,true));}
    private static void openCustom(){if(!WorldGameExclusivity.allowOther())return;SharedPartyGame.selectForOpen("hangman");Minecraft.getInstance().gui.setScreen(new HangmanScreen(true));}
    private static int commandFeedback(FabricClientCommandSource src,String message,boolean ok){src.sendFeedback(Component.literal((ok?"§a":"§c")+message));return ok?1:0;}
    /** Direct commands provide a reliable test/play path even when the small GUI is closed. */
    public static LiteralArgumentBuilder<FabricClientCommandSource> commands(){
        return ClientCommands.literal("hangman").executes(c->{open();return 1;})
            .then(ClientCommands.literal("solo").executes(c->{if(!WorldGameExclusivity.allowOther())return 0;startSolo();open();return 1;}))
            .then(ClientCommands.literal("party").executes(c->{if(!WorldGameExclusivity.allowOther())return 0;if(!startParty())return commandFeedback(c.getSource(),status,false);open();return 1;}))
            .then(ClientCommands.literal("guess").then(ClientCommands.argument("letters",StringArgumentType.word()).executes(c->{
                if(!WorldGameExclusivity.allowOther())return 0;
                boolean accepted=guess(StringArgumentType.getString(c,"letters"));
                return commandFeedback(c.getSource(),accepted?status:"Use an untried letter or a whole "+mask.length()+"-letter word, during an active round.",accepted);
            })))
            .then(ClientCommands.literal("custom").executes(c->{openCustom();return 1;}))
            .then(ClientCommands.literal("new").executes(c->{if(!WorldGameExclusivity.allowOther())return 0;if(active()||party&&!isAuthoritative())return commandFeedback(c.getSource(),"Finish the round, or let the host choose a new word.",false);if(customMode){openCustom();return 1;}restart();open();return 1;}))
            .then(ClientCommands.literal("status").executes(c->commandFeedback(c.getSource(),hasMatch()?category+": "+spacedMask()+" • "+Math.max(0,HangmanRound.MAX_WRONG-wrong)+" chances • "+turnCaption()+" • "+status:"No round. Use /hangman solo or /hangman party (host only).",true)))
            .then(ClientCommands.literal("end").executes(c->{if(multiplayer()&&!isAuthoritative())return PartyGameLeave.hostOnly(c.getSource());stop();return commandFeedback(c.getSource(),"Hangman ended.",true);}))
            .then(ClientCommands.literal("leave").executes(c->{stop();return commandFeedback(c.getSource(),"You left Hangman.",true);}));
    }
    private static void retire(String id){
        if(id.isBlank())return;
        retired.add(id);while(retired.size()>64)retired.remove(retired.iterator().next());
    }
    private static boolean member(String id){return !id.isBlank()&&PartyGamesRelayClient.players().stream().anyMatch(p->p.id().equals(id));}
    private static String ownId(){return party?PartyGamesRelayClient.playerId():"solo";}
    private static boolean host(String actor){return PartyGamesRelayClient.players().stream().anyMatch(p->p.host()&&p.id().equals(actor));}
    private static void clear(){
        retire(round);owned=null;round=room=authority=mask=letters=category=status="";
        wrong=phase=revision=0;party=false;scores.clear();withdrawn.clear();pendingGuess=turnId=setterId="";pendingAt=lastPublishAt=lastReceiveAt=resultAt=0;turnEpoch=0;customMode=false;
    }
    public static void startSolo(){
        if(multiplayer())stop();
        begin(false,null);
    }
    public static boolean startParty(){
        if(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesRelayClient.isHost()){
            status="Only your party host can choose the next word.";return false;
        }
        begin(true,null);return true;
    }
    private static boolean startCustom(String answer,String hint,boolean multi){
        String secret=HangmanSessionPolicy.secret(answer),theme=HangmanSessionPolicy.theme(hint,secret);
        if(secret.isBlank()||theme.isBlank()){status="Use 3–16 letters and a short theme that doesn't reveal the answer.";return false;}
        if(multi&&(!PartyGamesRelayClient.hasPartyMembership()||!PartyGamesRelayClient.isHost()||
            PartyGamesRelayClient.players().stream().noneMatch(p->!p.id().equals(PartyGamesRelayClient.playerId())&&!p.id().isBlank()))){
            status="A custom party needs a host word setter and at least one guesser.";return false;
        }
        if(multiplayer()&&!multi)stop();
        begin(multi,new HangmanRound.Word(secret,theme));return true;
    }
    private static void begin(boolean multi,HangmanRound.Word chosen){
        clear();party=multi;customMode=chosen!=null;
        round=UUID.randomUUID().toString();
        if(party){
            room=PartyGamesRelayClient.lobbyCode();authority=PartyGamesRelayClient.playerId();
            reconcileRoster();
        }else scores.put("solo",0);
        setterId=party&&customMode?authority:"";
        turnId=HangmanSessionPolicy.nextTurn(scores,setterId,"");turnEpoch=1;
        var word=chosen==null?HangmanRound.randomWord(lastWord,RANDOM):chosen;
        lastWord=word.answer();
        owned=new HangmanRound(word);
        revision=1;refreshOwned();status=customMode&&party?"Host chose a private secret word. Other players take turns.":"Choose a letter or solve the whole word.";
        PartyHangmanDisplay.roundChanged();publish();
    }
    private static void refreshOwned(){
        if(owned==null)return;
        mask=owned.masked();letters=owned.guessedLetters();category=owned.category();wrong=owned.wrong();
        phase=owned.won()?1:owned.finished()?2:0;if(phase!=0)turnId="";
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
        if(customMode)return; // Custom games reopen the private word-entry screen.
        if(!party)begin(false,null);
        else if(isAuthoritative())begin(true,null);
    }
    private static boolean reconcileRoster(){
        boolean changed=HangmanSessionPolicy.reconcileScores(scores,PartyGamesRelayClient.players().stream().map(p->p.id()).toList(),authority,withdrawn);
        if(active()&&!HangmanSessionPolicy.canGuess(turnId,turnId,setterId,scores,true)){
            String next=HangmanSessionPolicy.nextTurn(scores,setterId,turnId);
            if(!next.equals(turnId)){turnId=next;turnEpoch++;changed=true;}
        }
        return changed;
    }
    public static void tick(){
        if(Minecraft.getInstance().level==null){
            if(hasMatch())clear();
            return;
        }
        if(!multiplayer())return;
        boolean validAuthority=isAuthoritative()&&authority.equals(PartyGamesRelayClient.playerId())||host(authority);
        if(!PartyGamesRelayClient.hasPartyMembership()||!room.equals(PartyGamesRelayClient.lobbyCode())||!validAuthority){
            clear();status="Party disconnected.";return;
        }
        long now=System.currentTimeMillis();
        if(isAuthoritative()){
            // A missing initial roster/self ID cannot deadlock guessing or snapshot validation.
            if(reconcileRoster()){revision++;publish();}
            else if(HangmanSessionPolicy.keepaliveDue(now,lastPublishAt))publish();
        }else if(lastReceiveAt>0&&now-lastReceiveAt>10_000){clear();status="Lost the host connection. Ask the host to start a new word.";}
        else if(!pendingGuess.isBlank()&&HangmanSessionPolicy.guessTimedOut(now,pendingAt)){
            pendingGuess="";pendingAt=0;status="No new result yet; try another guess.";
        }
    }
    private static String cleanGuess(String value){
        return value==null?"":value.strip().toUpperCase(Locale.ROOT);
    }
    public static boolean guess(String value){
        String guess=cleanGuess(value);
        if(!canGuess(ownId())||!guess.matches("[A-Z]{1,16}")||
            (guess.length()!=1&&guess.length()!=mask.length()))return false;
        if(guess.length()==1&&letters.contains(guess))return false;
        if(isAuthoritative())return applyGuess(ownId(),guess);
        if(!pendingGuess.isBlank()){status="Waiting for your previous guess…";return false;}
        JsonObject data=action("guess");data.addProperty("guess",guess);data.addProperty("to",authority);data.addProperty("turnEpoch",turnEpoch);
        PartyGamesRelayClient.sendWordGameEvent(ACTION,data);
        pendingGuess=guess;pendingAt=System.currentTimeMillis();status="Guess sent…";return true;
    }
    private static JsonObject action(String operation){
        JsonObject data=new JsonObject();
        data.addProperty("room",room);data.addProperty("round",round);data.addProperty("op",operation);
        return data;
    }
    private static boolean applyGuess(String player,String guess){
        if(owned==null||!canGuess(player))return false;
        int before=wrong;
        var result=owned.guess(guess);
        if(!result.accepted())return false;
        scores.computeIfPresent(player,(id,points)->points+result.points());
        refreshOwned();
        if(phase==0)turnId=HangmanSessionPolicy.nextTurn(scores,setterId,player);
        turnEpoch++;
        status=phase==1?"Solved! Well played.":phase==2?"No attempts remaining.":
            wrong>before?"Not quite. Try another guess.":"Nice guess!";
        revision++;observeResult();publish();return true;
    }
    private static void observeResult(){
        if((phase!=1&&phase!=2)||round.isBlank()||round.equals(celebratedRound))return;
        celebratedRound=round;resultAt=System.currentTimeMillis();
        if(phase==1){PartyGamesAudio.playWinnerFireworks();PartyGamesAudio.playMinecraftSound("entity.firework_rocket.blast",1.05f);PartyHangmanDisplay.celebrateAtPlayer();}else PartyGamesAudio.playMinecraftSound("block.note_block.bass",.70f);
    }
    private static void publish(){
        if(!party||!isAuthoritative()||!PartyGamesRelayClient.hasPartyMembership()||!room.equals(PartyGamesRelayClient.lobbyCode()))return;
        JsonObject data=new JsonObject();
        data.addProperty("room",room);data.addProperty("round",round);data.addProperty("seq",revision);
        data.addProperty("mask",mask);data.addProperty("guessed",letters);data.addProperty("category",category);
        data.addProperty("wrong",wrong);data.addProperty("phase",phase);data.addProperty("status",status);
        data.addProperty("turn",turnId);data.addProperty("turnEpoch",turnEpoch);data.addProperty("custom",customMode);data.addProperty("setter",setterId);
        // Only the revealed mask is transmitted. A live round's actual word is never serialized.
        JsonArray participants=new JsonArray();
        for(var score:scores.entrySet()){
            JsonObject row=new JsonObject();
            row.addProperty("id",score.getKey());row.addProperty("score",score.getValue());
            participants.add(row);
        }
        data.add("players",participants);
        PartyGamesRelayClient.sendWordGameEvent(SNAPSHOT,data);lastPublishAt=System.currentTimeMillis();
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
                    withdrawn.add(actor);scores.remove(actor);reconcileRoster();revision++;publish();return;
                }
                if(!op.equals("guess")||data.get("turnEpoch").getAsInt()!=turnEpoch||!canGuess(actor))return;
                applyGuess(actor,cleanGuess(data.get("guess").getAsString()));return;
            }
            if(!SNAPSHOT.equals(event)||!host(actor)||PartyGamesRelayClient.isHost()||retired.contains(id))return;
            if(HangmanSessionPolicy.protectSolo(hasMatch(),party,active()))return; // Finished solo rounds do not block a new party round.
            int nextSeq=data.get("seq").getAsInt(),nextPhase=data.get("phase").getAsInt();
            if(nextSeq<1||nextPhase<0||nextPhase>3)return;
            if(id.equals(round)&&nextSeq<revision)return;
            if(nextPhase==3){if(id.equals(round))clear();return;}
            String nextMask=data.get("mask").getAsString(),nextLetters=data.get("guessed").getAsString();
            String nextCategory=data.get("category").getAsString(),nextStatus=data.get("status").getAsString();
            String nextTurn=data.get("turn").getAsString(),nextSetter=data.get("setter").getAsString();
            boolean nextCustom=data.get("custom").getAsBoolean();int nextEpoch=data.get("turnEpoch").getAsInt();
            if(nextEpoch<1||nextTurn.length()>80||nextSetter.length()>80||nextCustom&&!nextSetter.equals(actor)||!nextCustom&&!nextSetter.isBlank())return;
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
            if(nextPhase==0){
                boolean eligible=nextScores.keySet().stream().anyMatch(p->!p.equals(nextSetter));
                if(eligible&&!HangmanSessionPolicy.canGuess(nextTurn,nextTurn,nextSetter,nextScores,true)||!eligible&&!nextTurn.isBlank())return;
            }else if(!nextTurn.isBlank())return;
            if(id.equals(round)&&nextEpoch<turnEpoch)return;
            if(id.equals(round)&&nextSeq==revision){if(actor.equals(authority)&&nextEpoch==turnEpoch)lastReceiveAt=System.currentTimeMillis();return;}
            boolean fresh=!id.equals(round);
            if(fresh)retire(round);
            owned=null;party=true;room=scope;authority=actor;round=id;
            revision=nextSeq;mask=nextMask;letters=nextLetters;category=nextCategory;wrong=nextWrong;phase=nextPhase;status=nextStatus;
            turnId=nextTurn;setterId=nextSetter;turnEpoch=nextEpoch;customMode=nextCustom;
            scores.clear();scores.putAll(nextScores);pendingGuess="";pendingAt=0;lastReceiveAt=System.currentTimeMillis();
            if(fresh){resultAt=0;PartyHangmanDisplay.roundChanged();}observeResult();
            var client=Minecraft.getInstance();
            if(fresh&&!(client.gui.screen() instanceof HangmanScreen)&&client.player!=null)
                client.player.sendSystemMessage(Component.literal("§eYour party has started Hangman! Open /hangman to guess."));
        }catch(RuntimeException ignored){} // Ignore malformed or stale relay messages.
    }

    static String displayGuessed(){return letters;}
    static boolean localCanGuess(){return canGuess(ownId())&&pendingGuess.isBlank();}
    private static boolean canGuess(String id){return HangmanSessionPolicy.canGuess(id,turnId,setterId,scores,active());}
    private static String spacedMask(){StringBuilder out=new StringBuilder();for(char ch:mask.toCharArray()){if(!out.isEmpty())out.append(' ');out.append(ch=='_'?'–':ch);}return out.toString();}
    private static String turnCaption(){if(!active())return phase==1?"SOLVED":phase==2?"ROUND OVER":"HANGMAN";if(turnId.isBlank())return "Waiting for guessers";return turnId.equals(ownId())?"YOUR TURN":playerName(turnId)+"'s turn";}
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
        private EditBox wordInput,secretInput,themeInput;
        private String view="";
        private boolean customSetup;
        private final boolean worldView;
        HangmanScreen(){this(false,false);}
        HangmanScreen(boolean custom){this(custom,false);}
        HangmanScreen(boolean custom,boolean world){super(Component.literal("Hangman"));customSetup=custom;worldView=world;}
        private String fingerprint(){return round+"|"+revision+"|"+status+"|"+PartyGamesRelayClient.lobbyCode()+"|"+customSetup+"|"+PartyGamesRelayClient.isHost();}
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
            String draft=wordInput==null?"":wordInput.getValue(),secret=secretInput==null?"":secretInput.getValue(),hint=themeInput==null?"":themeInput.getValue();
            clearWidgets();setFocused(null);init();
            if(wordInput!=null)wordInput.setValue(draft);
            if(secretInput!=null)secretInput.setValue(secret);
            if(themeInput!=null)themeInput.setValue(hint);
        }
        @Override protected void init(){
            view=fingerprint();wordInput=secretInput=themeInput=null;
            int cx=width/2;
            if(customSetup){
                int w=Math.max(80,Math.min(260,width-24)),left=cx-w/2,y=Math.max(47,height/2-45);
                secretInput=new EditBox(font,left,y,w,20,Component.literal("Private secret word"));
                secretInput.setMaxLength(16);secretInput.setHint(Component.literal("Secret word (3–16 letters)"));addRenderableWidget(secretInput);
                themeInput=new EditBox(font,left,y+25,w,20,Component.literal("Theme hint"));
                themeInput.setMaxLength(28);themeInput.setHint(Component.literal("Theme hint (e.g. Animals)"));addRenderableWidget(themeInput);
                int bw=(w-5)/2;
                button("SOLO CUSTOM",left,y+50,bw,22,()->{if(startCustom(secretInput.getValue(),themeInput.getValue(),false)){customSetup=false;secretInput.setValue("");themeInput.setValue("");}refresh();});
                Button team=button("PARTY CUSTOM",left+bw+5,y+50,bw,22,()->{if(startCustom(secretInput.getValue(),themeInput.getValue(),true)){customSetup=false;secretInput.setValue("");themeInput.setValue("");}refresh();});
                team.active=PartyGamesRelayClient.hasPartyMembership()&&PartyGamesRelayClient.isHost();
                button("BACK",left,y+76,w,20,()->{customSetup=false;secretInput.setValue("");themeInput.setValue("");refresh();});
                return;
            }
            if(!hasMatch()){
                int w=Math.max(60,Math.min(240,width-24)),y=Math.max(58,height/2-42),step=Math.max(19,Math.min(25,(height-y-23)/4));
                button("PLAY SOLO",cx-w/2,y,w,step-3,()->{startSolo();refresh();});
                Button team=button("START PARTY HANGMAN",cx-w/2,y+step,w,step-3,()->{startParty();refresh();});
                team.active=PartyGamesRelayClient.hasPartyMembership()&&PartyGamesRelayClient.isHost();
                button("CUSTOM WORD",cx-w/2,y+step*2,w,step-3,()->{customSetup=true;status="Choose a secret word and a theme hint.";refresh();});
                button("OPEN SHARED PARTY",cx-w/2,y+step*3,w,step-3,()->SharedPartyGame.openFor("hangman"));
                return;
            }
            if(!active()){
                int w=Math.max(70,Math.min(250,width-24)),left=cx-w/2,y=height-63,bw=(w-5)/2;
                if(!party||isAuthoritative()){
                    button("RANDOM WORD",left,y,bw,24,()->{boolean shared=party;begin(shared,null);refresh();});
                    button("CUSTOM WORD",left+bw+5,y,bw,24,()->{customSetup=true;status="Choose the next private secret word.";refresh();});
                }
                button("MINIMIZE",left,height-32,bw,24,()->Minecraft.getInstance().gui.setScreen(null));
                button(party?"LEAVE":"CLOSE",left+bw+5,height-32,bw,24,()->{stop();refresh();});
                return;
            }
            int cols=cols(),kw=keyWidth(),kh=keyHeight(),top=keyTop();
            for(int i=0;i<26;i++){
                char c=(char)('A'+i);String letter=String.valueOf(c);
                int row=i/cols,remaining=Math.min(cols,26-row*cols),left=cx-remaining*kw/2;
                Button key=button(letter,left+(i%cols)*kw,top+row*kh,kw-2,kh-2,()->{
                    guess(letter);refresh();
                });
                key.active=canGuess(ownId())&&pendingGuess.isBlank()&&!letters.contains(letter);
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
                solve.active=canGuess(ownId())&&pendingGuess.isBlank();
            }
            int w=Math.min(100,(width-24)/3),x=cx-(3*w+10)/2;
            Button next=button("NEW WORD",x,height-30,w,23,()->{if(customMode){customSetup=true;status="Choose the next secret word.";refresh();}else{restart();refresh();}});
            next.active=!active()&&(!party||isAuthoritative());
            button("MINIMIZE",x+w+5,height-30,w,23,()->Minecraft.getInstance().gui.setScreen(null));
            button(party?"LEAVE":"CLOSE",x+2*(w+5),height-30,w,23,()->{
                stop();refresh();
            });
        }
        @Override public void tick(){super.tick();if(!view.equals(fingerprint()))refresh();}
        private void confetti(GuiGraphicsExtractor g,int cx,int cy){
            long age=resultAge();if(phase!=1||age>=2400)return;
            int[] colors={GOLD,TEAL,ROSE,WHITE,0xffb990ff};
            for(int b=0;b<3;b++){
                long at=age-b*220L;if(at<0)continue;int bx=cx+(b-1)*Math.min(55,width/5),by=cy-(b%2)*18;
                if(at<450){
                    int y=by+(int)(32*(1-at/450.0));
                    for(int i=0;i<5;i++)g.fill(bx-1,y+i*3,bx+2,y+i*3+2,colors[i%colors.length]);
                    continue;
                }
                double t=(at-450)/1000.0;if(t>1.5)continue;
                int alpha=(int)(255*Math.max(0,1-t/1.5));
                for(int i=0;i<24;i++){
                    double a=i*Math.PI*2/24,vel=25+(i%5)*11;
                    int x=bx+(int)(Math.cos(a)*vel*t),y=by+(int)(Math.sin(a)*vel*t+18*t*t);
                    int col=alpha<<24|(colors[(i+b)%colors.length]&0xffffff);
                    g.fill(x,y,x+2+i%2,y+2+i%2,col);
                }
            }
        }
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
            boolean worldBoard=worldView&&!customSetup&&hasMatch()&&PartyHangmanDisplay.visible();
            g.fill(0,0,width,height,worldBoard?0x35081120:INK);
            if(!worldBoard)for(int y=42;y<height;y+=20)g.fill(0,y,width,Math.min(height,y+1),0xff182238);
            g.fill(0,0,width,32,0xff203049);g.fill(0,32,width,34,GOLD);
            g.centeredText(font,Component.literal("HANGMAN"),width/2,9,GOLD);
            String subtitle=customSetup?"PRIVATE WORD SETUP":!hasMatch()?"GUESS THE SECRET WORD":(party?"PARTY • ":"SOLO • ")+turnCaption()+" • "+Math.max(0,HangmanRound.MAX_WRONG-wrong)+" LEFT";
            fit(g,subtitle,width/2,22,width-12,WHITE);
            if(customSetup){
                fit(g,"Only the word setter sees this screen.",width/2,38,width-16,TEAL);
                if(!status.isBlank())fit(g,status,width/2,Math.max(1,height-14),width-16,WHITE);
            }else if(!hasMatch()){
                int y=height/2-53;
                fit(g,"Reveal letters before all six chances run out.",width/2,Math.max(38,y),width-16,WHITE);
                if(!status.isBlank())fit(g,status,width/2,height-16,width-16,ROSE);
                else if(!PartyGamesRelayClient.isHost())fit(g,"Your host can start a shared round.",width/2,height-16,width-16,TEAL);
            }else if(!active()){
                int middle=Math.max(59,(height-62+34)/2);
                g.fill(8,39,width-8,Math.max(40,height-70),phase==1?(worldBoard?0xd0163b35:0xff163b35):(worldBoard?0xd0412733:0xff412733));
                fit(g,phase==1?(party?"TEAM SOLVED IT!":"WORD SOLVED!"):(party?"TEAM RAN OUT OF CHANCES":"OUT OF CHANCES"),width/2,Math.max(44,middle-22),width-16,phase==1?TEAL:ROSE);
                fit(g,"ANSWER: "+mask,width/2,middle,width-18,WHITE);
                fit(g,category+" • "+leaderboard(),width/2,middle+14,width-16,GOLD);
                if(party&&!isAuthoritative())fit(g,"Waiting for the host to choose the next word.",width/2,height-50,width-14,WHITE);
                confetti(g,width/2,middle-16);
            }else if(worldBoard){
                // Leave the 3D gallows and its live word hologram visible above the keyboard.
                fit(g,status,width/2,height-(fullInput()?37:38),width-14,WHITE);
            }else{
                int top=38,bottom=keyTop()-5,area=Math.max(0,bottom-top);
                g.fill(8,top,width-8,Math.max(top,bottom),0xff17273c);
                int figure=Math.min(Math.min(67,width/4),Math.max(0,area-8));
                int figureX=16,center=figure>14?(width+figure+20)/2:width/2,available=figure>14?width-figure-42:width-22;
                if(figure>14)hangman(g,figureX,top+(area-figure)/2,figure);
                int middle=top+area/2;
                if(area>=32)fit(g,category.toUpperCase(Locale.ROOT)+" • "+Math.max(0,HangmanRound.MAX_WRONG-wrong)+" LEFT",center,middle-14,available,phase==2?ROSE:GOLD);
                fit(g,spacedMask(),center,middle,available,phase==1?TEAL:phase==2?ROSE:WHITE);
                if(area>=53)fit(g,leaderboard(),center,middle+15,available,TEAL);
                if(area>=70)fit(g,status,center,middle+28,available,WHITE);
                else if(!status.isBlank())fit(g,status,width/2,height-(fullInput()?37:38),width-14,WHITE);
            }
            super.extractRenderState(g,mx,my,delta);
        }
        @Override public boolean isPauseScreen(){return false;}
    }
}
