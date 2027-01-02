package uk.bendiebuildstudios.partygames;

import java.util.*;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.function.BooleanSupplier;

/** Independent client-side 1v1 board games. The inviter is the match authority,
 * not necessarily the relay party owner. Invite tickets bind every match and rematch. */
public final class QuickDuelState {
    public enum Game {CONNECT_FOUR,TIC_TAC_TOE,ROCK_PAPER_SCISSORS,MEMORY_MATCH}
    public record Invitation(Game game,String playerId,String ticket,long expiresAt){}
    private QuickDuelState(){}
    private static final Random RNG=new Random();
    static final int RPS_WIN_TARGET=3,RPS_REVEAL_MS=3200;
    private static final int[] EMPTY_CHOICES={-1,-1};
    private static Game game=Game.CONNECT_FOUR;
    private static boolean active,hasMatch,multiplayer,redVote,blackVote,rematchRequested,revealSent;
    private static String match="",authority="",opponent="",link="",status="Choose an opponent";
    private static int turn,winner=-1,round=1,first=-1,second=-1,phase;
    private static int[] board=new int[42],deck=new int[0],visible=new int[0],score=new int[2],choices=EMPTY_CHOICES.clone(),remembered=new int[0];
    private static boolean[] matched=new boolean[0],locked=new boolean[2];
    private static String[] commits={"",""},nonces={"",""};
    private static String localNonce="";
    private static int localChoice=-1;
    private static long seq,delayUntil,botAt,commitUntil;
    private static Invitation incoming,outgoing,accepted;
    private static String inviteStatus="";
    private static final Set<String> retired=new LinkedHashSet<>(),usedTickets=new LinkedHashSet<>();
    private static BooleanSupplier busyCheck=()->false;
    static synchronized void setBusyCheck(BooleanSupplier check){busyCheck=Objects.requireNonNull(check);}
    private static boolean busy(){PartyGamesRelayClient.isConnected();return busyCheck.getAsBoolean();}
    static synchronized boolean otherGameActive(){return busy();}
    private static String peer="";
    private static String me(){return PartyExperienceRelay.selfFor(peer);}
    private static void send(String action){String to=actionRecipient(action);if(PartyExperienceRelay.directPeer(to))PartyExperienceRelay.event("quick_duel_action",to,"action",action);else PartyGamesRelayClient.sendQuickDuelAction(action);}
    private static boolean member(String id){return PartyExperienceRelay.member(id);}
    private static boolean validId(String id){return id!=null&&id.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}");}
    private static void remember(Set<String> set,String id){if(!id.isBlank())set.add(id);while(set.size()>128)set.remove(set.iterator().next());}
    private static boolean authority(){return !multiplayer||authority.equals(me());}
    private static long now(){return System.currentTimeMillis();}
    private static String text(Game g){return g.name().replace('_',' ');}
    public static synchronized void openGame(Game selected){if(!hasMatch&&selected!=null){game=selected;status="Choose an opponent";}}
    public static synchronized Game game(){return game;}
    public static synchronized boolean hasMatch(){return hasMatch;}
    public static synchronized boolean active(){return active;}
    public static synchronized boolean multiplayer(){return multiplayer;}
    static synchronized boolean canEnd(){return !multiplayer||authority();}
    static synchronized String tablePeer(){return hasMatch&&multiplayer?(localSide()==0?opponent:authority):"";}
    public static synchronized String matchId(){return match;}
    public static synchronized int localSide(){return !multiplayer||authority()?0:1;}
    public static synchronized int turn(){return turn;}
    public static synchronized int winner(){return winner;}
    public static synchronized int roundNumber(){return round;}
    public static synchronized String status(){return status;}
    public static synchronized int rows(){return switch(game){case CONNECT_FOUR->6;case TIC_TAC_TOE->3;case MEMORY_MATCH->4;case ROCK_PAPER_SCISSORS->1;};}
    public static synchronized int columns(){return switch(game){case CONNECT_FOUR->7;case TIC_TAC_TOE->3;case MEMORY_MATCH->4;case ROCK_PAPER_SCISSORS->3;};}
    public static synchronized int cell(int i){return i>=0&&i<board.length?board[i]:0;}
    public static synchronized int imageAt(int i){return i>=0&&i<visible.length?visible[i]:-1;}
    public static synchronized boolean matched(int i){return i>=0&&i<matched.length&&matched[i];}
    public static synchronized int score(int side){return side>=0&&side<2?score[side]:0;}
    public static synchronized boolean locked(int side){return side>=0&&side<2&&locked[side];}
    public static synchronized int choice(int side){if(side<0||side>1)return -1;return phase==2?choices[side]:side==localSide()?localChoice:-1;}
    public static synchronized boolean canAct(){return active&&!busy()&&(game==Game.ROCK_PAPER_SCISSORS?phase==0&&!locked[localSide()]:phase==0&&turn==localSide());}
    public static synchronized int restartVotes(){return (redVote?1:0)+(blackVote?1:0);}
    public static synchronized boolean localRestartVoted(){return localSide()==0?redVote:blackVote||rematchRequested;}
    public static synchronized String playerName(int side){
        if(!multiplayer)return side==0?"You":"Bot";
        String id=side==0?authority:opponent;
        if(id.equals(me()))return "You";
        for(var p:PartyExperienceRelay.players())if(p.id().equals(id))return SharedPartyGame.memberName(p);
        return "Player";
    }
    private static void expire(){
        if(incoming!=null&&(now()>=incoming.expiresAt()||!member(incoming.playerId()))){remember(usedTickets,incoming.ticket());incoming=null;inviteStatus="Invitation expired.";}
        if(outgoing!=null&&(now()>=outgoing.expiresAt()||!member(outgoing.playerId()))){remember(usedTickets,outgoing.ticket());outgoing=null;inviteStatus="Invitation expired.";}
        if(accepted!=null&&(now()>=accepted.expiresAt()||!member(accepted.playerId()))){remember(usedTickets,accepted.ticket());accepted=null;inviteStatus="The match did not start.";}
    }
    public static synchronized Invitation incomingInvitation(){expire();return incoming;}
    public static synchronized Invitation outgoingInvitation(){expire();return outgoing!=null?outgoing:accepted;}
    public static synchronized String incomingInviter(){var i=incomingInvitation();return i==null?"":i.playerId();}
    public static synchronized String outgoingTarget(){var i=outgoingInvitation();return i==null?"":i.playerId();}
    public static synchronized Game incomingGame(){var i=incomingInvitation();return i==null?null:i.game();}
    public static synchronized String inviteStatus(){expire();return inviteStatus;}
    private static boolean same(Invitation i,String actor,String ticket,Game selected){return i!=null&&i.playerId().equals(actor)&&i.ticket().equals(ticket)&&i.game()==selected;}
    public static synchronized boolean canInvite(String id){
        expire();return !hasMatch&&!busy()&&!SharedPartyGame.busy()&&PartyCheckersState.incomingInviter().isBlank()&&PartyCheckersState.outgoingTarget().isBlank()&&incoming==null&&outgoing==null&&accepted==null&&member(PartyExperienceRelay.selfFor(id))&&member(id)&&!id.equals(PartyExperienceRelay.selfFor(id));
    }
    public static synchronized boolean invite(Game selected,String id){
        if(PartyExperienceRelay.unavailable(id)){inviteStatus="This player is already in an experience.";return false;}
        if(selected==null||!canInvite(id)){inviteStatus="Choose an available online player.";return false;}
        peer=id;
        game=selected;outgoing=new Invitation(game,id,UUID.randomUUID().toString(),now()+45_000);
        inviteStatus="Invitation sent.";sendInvite("invite",outgoing);return true;
    }
    private static void sendInvite(String action,Invitation i){send(action+":"+i.playerId()+":"+i.ticket()+":"+i.game().name());}
    public static synchronized boolean acceptInvite(){
        expire();if(incoming==null||hasMatch)return false;if(busy()||SharedPartyGame.busy()){inviteStatus="Finish the current game first.";return false;}
        accepted=new Invitation(incoming.game(),incoming.playerId(),incoming.ticket(),now()+20_000);game=accepted.game();incoming=null;
        sendInvite("accept",accepted);inviteStatus="Waiting for match to start…";return true;
    }
    public static synchronized boolean declineInvite(){expire();if(incoming==null)return false;sendInvite("decline",incoming);remember(usedTickets,incoming.ticket());incoming=null;inviteStatus="Invitation declined.";return true;}
    public static synchronized boolean cancelInvite(){expire();var i=outgoing!=null?outgoing:accepted;if(i==null)return false;sendInvite("cancel",i);remember(usedTickets,i.ticket());outgoing=null;accepted=null;inviteStatus="Invitation cancelled.";return true;}
    private static boolean invitation(String actor,String data){
        String[] f=data.split(":",-1);if(f.length!=4||!Set.of("invite","accept","decline","cancel","busy").contains(f[0]))return false;
        if(!f[1].equals(PartyExperienceRelay.selfFor(actor))||!validId(f[2]))return true;
        Game selected;try{selected=Game.valueOf(f[3]);}catch(IllegalArgumentException e){return true;}
        expire();
        switch(f[0]){
            case "invite"->{
                if(same(incoming,actor,f[2],selected)||usedTickets.contains(f[2]))return true;
                var i=new Invitation(selected,actor,f[2],now()+45_000);
                if(busy()||SharedPartyGame.busy()||hasMatch||incoming!=null||outgoing!=null||accepted!=null||!PartyCheckersState.incomingInviter().isBlank()||!PartyCheckersState.outgoingTarget().isBlank()){remember(usedTickets,f[2]);sendInvite(PartyExperienceRelay.directPeer(actor)?"busy":"decline",i);return true;}
                peer=actor;incoming=i;inviteStatus=text(selected)+" invitation received.";
            }
            case "accept"->{
                if(!same(outgoing,actor,f[2],selected))return true;
                if(hasMatch||busy()||SharedPartyGame.busy()){cancelInvite();return true;}
                remember(usedTickets,f[2]);outgoing=null;opponent=actor;authority=me();link=f[2];game=selected;
                start(true);inviteStatus="Invitation accepted.";publish();
            }
            case "busy","decline"->{if(same(outgoing,actor,f[2],selected)){remember(usedTickets,f[2]);outgoing=null;inviteStatus=f[0].equals("busy")?"This player is already in an experience.":"Invitation declined or player unavailable.";}}
            case "cancel"->{
                if(same(incoming,actor,f[2],selected)){remember(usedTickets,f[2]);incoming=null;inviteStatus="Invitation cancelled.";}
                if(same(accepted,actor,f[2],selected)){remember(usedTickets,f[2]);accepted=null;inviteStatus="Invitation cancelled.";}
                if(same(outgoing,actor,f[2],selected)){remember(usedTickets,f[2]);outgoing=null;inviteStatus="Invitation cancelled.";}
                if(hasMatch&&multiplayer&&authority()&&opponent.equals(actor)&&link.equals(f[2])&&game==selected)stop();
            }
        }
        return true;
    }
    public static synchronized void startSolo(Game selected){
        if(selected==null||busy()||hasMatch&&multiplayer||active&&game!=selected)return;
        declineInvite();cancelInvite();game=selected;authority="";opponent="";link="";start(false);
    }
    private static void start(boolean multi){
        remember(retired,match);match=UUID.randomUUID().toString();seq=0;active=hasMatch=true;multiplayer=multi;
        turn=RNG.nextInt(2);winner=-1;round=1;phase=0;delayUntil=commitUntil=0;redVote=blackVote=rematchRequested=false;
        score=new int[2];board=new int[rows()*columns()];
        deck=visible=remembered=new int[0];matched=new boolean[0];first=second=-1;
        if(game==Game.MEMORY_MATCH)prepareMemory();
        clearRps();status=game==Game.ROCK_PAPER_SCISSORS?"Choose rock, paper or scissors":turnText();
        botAt=now()+650;
    }
    private static void prepareMemory(){
        List<List<Integer>> pools=new ArrayList<>();
        for(var theme:PartyGamesImageTheme.Theme.values()){
            List<Integer> images=new ArrayList<>();
            for(int n=1;n<=theme.imageCount();n++)if(ParkItems.hasPicture(theme,n))images.add(theme.ordinal()*1000+n);
            if(images.size()>=8)pools.add(images);
        }
        if(pools.isEmpty())for(var theme:PartyGamesImageTheme.Theme.values())if(!theme.id().equals("imaginefun")&&theme.imageCount()>=8){
            List<Integer> images=new ArrayList<>();for(int n=1;n<=theme.imageCount();n++)images.add(theme.ordinal()*1000+n);pools.add(images);
        }
        deck=MemoryThemeDeck.build(pools,RNG);
        visible=new int[16];remembered=new int[16];Arrays.fill(visible,-1);Arrays.fill(remembered,-1);matched=new boolean[16];
    }
    private static String turnText(){return turn==localSide()?"Your turn":playerName(turn)+"'s turn";}
    private static void finish(int side){active=false;winner=side;phase=2;status=side<0?"Draw!":playerName(side)+" wins!";}
    public static synchronized void stop(){
        if(!hasMatch)return;active=false;hasMatch=false;status="Match closed";redVote=blackVote=false;
        if(multiplayer){if(authority())publish();else send("leave:"+match);}
        remember(retired,match);multiplayer=false;
    }
    public static synchronized void restart(){
        if(!hasMatch)return;if(!multiplayer){start(false);return;}
        if(!authority()){if(!rematchRequested){rematchRequested=true;send("restart:"+match);}return;}
        if(!redVote){redVote=true;restartIfAgreed();}
    }
    private static void restartIfAgreed(){if(redVote&&blackVote)start(true);publish();}
    public static synchronized void move(int cell){
        if(!canAct()||game==Game.ROCK_PAPER_SCISSORS)return;
        if(multiplayer&&!authority()){send("move:"+match+":"+cell);return;}
        applyMove(localSide(),cell);if(multiplayer)publish();
    }
    private static boolean applyMove(int side,int cell){
        if(!active||phase!=0||side!=turn||cell<0||cell>=board.length)return false;
        if(game==Game.MEMORY_MATCH)return flip(cell);
        if(game==Game.ROCK_PAPER_SCISSORS)return false;
        int index=cell;if(game==Game.CONNECT_FOUR){int col=cell%columns();index=-1;for(int row=rows()-1;row>=0;row--)if(board[row*columns()+col]==0){index=row*columns()+col;break;}}
        if(index<0||board[index]!=0)return false;
        board[index]=side+1;
        if(line(index,side+1,game==Game.CONNECT_FOUR?4:3)){finish(side);return true;}
        if(Arrays.stream(board).noneMatch(v->v==0)){finish(-1);return true;}
        turn=1-turn;status=turnText();botAt=now()+650;return true;
    }
    private static boolean line(int idx,int v,int required){
        int row=idx/columns(),col=idx%columns();
        for(int[] d:new int[][]{{1,0},{0,1},{1,1},{1,-1}}){
            int count=1;for(int dir:new int[]{-1,1})for(int n=1;;n++){
                int r=row+dir*n*d[0],c=col+dir*n*d[1];
                if(r<0||r>=rows()||c<0||c>=columns()||board[r*columns()+c]!=v)break;count++;
            }if(count>=required)return true;
        }return false;
    }
    private static boolean flip(int i){
        if(i>=deck.length||matched[i]||i==first||i==second)return false;
        visible[i]=deck[i];remembered[i]=deck[i];
        if(first<0){first=i;status=turnText()+" • select another card";botAt=now()+650;return true;}
        second=i;if(deck[first]==deck[second]){
            matched[first]=matched[second]=true;score[turn]++;first=second=-1;
            if(score[0]+score[1]==8){finish(score[0]==score[1]?-1:score[0]>score[1]?0:1);return true;}
            status=turnText()+" • match!";botAt=now()+700;
        }else{phase=1;delayUntil=now()+1250;status="No match";}return true;
    }
    private static void clearRps(){locked=new boolean[2];choices=EMPTY_CHOICES.clone();commits=new String[]{"",""};nonces=new String[]{"",""};localChoice=-1;localNonce="";commitUntil=0;revealSent=false;}
    private static String hash(String match,int round,int choice,String nonce){
        try{return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest((match+":"+round+":"+choice+":"+nonce).getBytes(StandardCharsets.UTF_8)));}catch(Exception impossible){throw new IllegalStateException(impossible);}
    }
    private static boolean isCommit(String s){return s!=null&&s.matches("[0-9a-f]{64}");}
    public static synchronized void choose(int choice){
        if(game!=Game.ROCK_PAPER_SCISSORS||choice<0||choice>2||!canAct())return;
        int side=localSide();localChoice=choice;localNonce=UUID.randomUUID().toString();locked[side]=true;
        commits[side]=hash(match,round,choice,localNonce);status="Choice locked";
        if(multiplayer&&!authority()){send("commit:"+match+":"+round+":"+commits[side]);return;}
        if(!multiplayer){choices[0]=localChoice;choices[1]=RNG.nextInt(3);locked[1]=true;resolveRps();return;}
        if(locked[1])commitUntil=now()+15_000;publish();
    }
    private static void resolveRps(){
        int a=choices[0],b=choices[1];if(a<0||b<0)return;
        int roundWinner=a==b?-1:(a+2)%3==b?0:1;
        if(roundWinner>=0)score[roundWinner]++;
        phase=2;delayUntil=now()+RPS_REVEAL_MS;status=roundWinner<0?"Round tied!":playerName(roundWinner)+" wins the round!";
        if(score[0]>=RPS_WIN_TARGET||score[1]>=RPS_WIN_TARGET)finish(score[0]>=RPS_WIN_TARGET?0:1);
        if(multiplayer)publish();
    }
    private static void newRpsRound(){round++;phase=0;clearRps();status="Choose rock, paper or scissors";}
    private static void botMove(){
        if(game==Game.MEMORY_MATCH){
            List<Integer> free=new ArrayList<>();for(int i=0;i<16;i++)if(!matched[i]&&i!=first)free.add(i);
            if(free.isEmpty())return;
            int selected=free.get(RNG.nextInt(free.size()));
            if(first>=0){for(int i:free)if(remembered[i]>=0&&remembered[i]==deck[first]){selected=i;break;}}
            applyMove(1,selected);return;
        }
        List<Integer> legal=new ArrayList<>();
        if(game==Game.CONNECT_FOUR){for(int i=0;i<7;i++)if(board[i]==0)legal.add(i);}
        else for(int i=0;i<board.length;i++)if(board[i]==0)legal.add(i);
        if(legal.isEmpty())return;
        // Prefer a legal immediate win, then block a human's immediate win.
        for(int side:new int[]{1,0})for(int c:legal){
            int idx=c;if(game==Game.CONNECT_FOUR){idx=-1;for(int r=rows()-1;r>=0;r--)if(board[r*7+c]==0){idx=r*7+c;break;}}
            if(idx<0)continue;board[idx]=side+1;boolean win=line(idx,side+1,game==Game.CONNECT_FOUR?4:3);board[idx]=0;
            if(win){applyMove(1,c);return;}
        }
        applyMove(1,legal.get(RNG.nextInt(legal.size())));
    }
    public static synchronized void tick(){
        expire();
        if(busy()){cancelInvite();if(hasMatch)stop();return;}
        if(hasMatch&&multiplayer&&(!member(authority)||!member(opponent))){hasMatch=active=multiplayer=false;remember(retired,match);status="Opponent disconnected";return;}
        if(!active||!authority())return;
        if(game==Game.ROCK_PAPER_SCISSORS){
            if(phase==2&&now()>=delayUntil){newRpsRound();if(multiplayer)publish();}
            else if(multiplayer&&phase==0&&locked[0]&&locked[1]&&commitUntil>0&&now()>=commitUntil){finish(0);status="Opponent did not reveal their choice";publish();}
            return;
        }
        if(game==Game.MEMORY_MATCH&&phase==1&&now()>=delayUntil){
            if(first>=0)visible[first]=-1;if(second>=0)visible[second]=-1;
            first=second=-1;phase=0;turn=1-turn;status=turnText();botAt=now()+650;if(multiplayer)publish();
        }
        if(!multiplayer&&phase==0&&turn==1&&now()>=botAt)botMove();
    }

    /** Relay data is targeted to the other participant. Invitation messages specify their recipient explicitly. */
    static synchronized String actionRecipient(String data){
        String[] f=data.split(":",-1);
        if(f.length==4&&Set.of("invite","accept","decline","cancel","busy").contains(f[0]))return f[1];
        return authority()?opponent:authority;
    }
    static synchronized String viewRecipient(){return opponent;}
    static synchronized void receiveAction(String actor,String data){
        if(data==null||data.length()>512||!member(actor)||!member(PartyExperienceRelay.selfFor(actor))||actor.equals(PartyExperienceRelay.selfFor(actor)))return;
        if(invitation(actor,data))return;
        if(!hasMatch||!multiplayer||!authority()||!actor.equals(opponent)||busy())return;
        String[] f=data.split(":",-1);
        if(f.length<2||!f[1].equals(match))return;
        try{
            switch(f[0]){
                case "leave"->{if(f.length==2)stop();}
                case "restart"->{if(f.length==2&&!blackVote){blackVote=true;restartIfAgreed();}}
                case "move"->{if(f.length==3&&applyMove(1,Integer.parseInt(f[2])))publish();}
                case "commit"->{
                    if(f.length!=4||!active||game!=Game.ROCK_PAPER_SCISSORS||phase!=0||locked[1]||Integer.parseInt(f[2])!=round||!isCommit(f[3]))return;
                    commits[1]=f[3];locked[1]=true;if(locked[0])commitUntil=now()+15_000;publish();
                }
                case "reveal"->{
                    if(f.length!=5||!active||game!=Game.ROCK_PAPER_SCISSORS||phase!=0||!locked[0]||!locked[1]||Integer.parseInt(f[2])!=round)return;
                    int c=Integer.parseInt(f[3]);if(c<0||c>2||!validId(f[4])||!hash(match,round,c,f[4]).equals(commits[1]))return;
                    choices[0]=localChoice;choices[1]=c;nonces[0]=localNonce;nonces[1]=f[4];resolveRps();
                }
                default->{}
            }
        }catch(RuntimeException ignored){}
    }
    private static String ints(int[] values){return String.join(",",Arrays.stream(values).mapToObj(Integer::toString).toList());}
    private static int[] parseInts(String s,int size){
        if(size==0&&s.isEmpty())return new int[0];String[] a=s.split(",",-1);if(a.length!=size)throw new IllegalArgumentException();
        int[] v=new int[size];for(int i=0;i<size;i++)v[i]=Integer.parseInt(a[i]);return v;
    }
    private static String bits(boolean[] a){StringBuilder out=new StringBuilder();for(boolean b:a)out.append(b?'1':'0');return out.toString();}
    private static boolean[] parseBits(String s,int size){if(s.length()!=size||!s.matches("[01]*"))throw new IllegalArgumentException();boolean[] a=new boolean[size];for(int i=0;i<size;i++)a[i]=s.charAt(i)=='1';return a;}
    private static boolean validImage(int code){
        if(code==-1)return true;
        var themes=PartyGamesImageTheme.Theme.values();int ordinal=code/1000,n=code%1000;
        return code>=0&&ordinal>=0&&ordinal<themes.length&&n>=1&&n<=themes[ordinal].imageCount();
    }
    private static String snapshot(){
        boolean disclose=game==Game.ROCK_PAPER_SCISSORS&&locked[0]&&locked[1];
        return String.join("|","v1",game.name(),match,Long.toString(seq),authority,opponent,link,active?"1":"0",hasMatch?"1":"0",
            Integer.toString(turn),Integer.toString(winner),Integer.toString(round),Integer.toString(phase),Integer.toString(first),Integer.toString(second),
            ints(score),ints(board),ints(visible),bits(matched),bits(locked),String.join(",",commits),
            disclose?Integer.toString(localChoice):"-1",disclose?localNonce:"",redVote?"1":"0",blackVote?"1":"0",ints(phase==2?choices:EMPTY_CHOICES),
            status.replace('|','/'));
    }
    private static void publish(){if(!multiplayer||!authority())return;seq++;if(PartyExperienceRelay.directPeer(peer))PartyExperienceRelay.event("quick_duel_view",peer,"view",snapshot());else PartyGamesRelayClient.publishQuickDuelView(snapshot());}
    static synchronized void receiveView(String actor,String data){
        expire();if(data==null||data.length()>2048||!member(actor)||!member(me())||actor.equals(me())||busy())return;
        String[] f=data.split("\\|",-1);
        if(f.length!=27||!f[0].equals("v1")||!validId(f[2])||retired.contains(f[2])||!f[4].equals(actor)||!f[5].equals(me())||!validId(f[6]))return;
        try{
            Game selected=Game.valueOf(f[1]);
            boolean firstView=same(accepted,actor,f[6],selected)&&!hasMatch;
            boolean existing=hasMatch&&multiplayer&&!authority()&&authority.equals(actor)&&link.equals(f[6])&&game==selected;
            if(!firstView&&!existing)return;
            boolean fresh=!match.equals(f[2]);long revision=Long.parseLong(f[3]);
            if(revision<1||!fresh&&revision<=seq||fresh&&existing&&!rematchRequested)return;
            boolean nextActive=parseBits(f[7],1)[0],nextHas=parseBits(f[8],1)[0];
            int nextTurn=Integer.parseInt(f[9]),nextWinner=Integer.parseInt(f[10]),nextRound=Integer.parseInt(f[11]),nextPhase=Integer.parseInt(f[12]),
                nextFirst=Integer.parseInt(f[13]),nextSecond=Integer.parseInt(f[14]);
            if(nextTurn<0||nextTurn>1||nextWinner< -1||nextWinner>1||nextRound<1||nextRound>10000||nextPhase<0||nextPhase>2||f[26].length()>150||nextActive&&!nextHas)return;
            int size=switch(selected){case CONNECT_FOUR->42;case TIC_TAC_TOE->9;case ROCK_PAPER_SCISSORS->3;case MEMORY_MATCH->16;};
            int memorySize=selected==Game.MEMORY_MATCH?16:0;
            int[] nextScore=parseInts(f[15],2),nextBoard=parseInts(f[16],size),nextVisible=parseInts(f[17],memorySize),nextChoices=parseInts(f[25],2);
            boolean[] nextMatched=parseBits(f[18],memorySize),nextLocked=parseBits(f[19],2);
            boolean nextRedVote=parseBits(f[23],1)[0],nextBlackVote=parseBits(f[24],1)[0];
            if(Arrays.stream(nextScore).anyMatch(v->v<0||v>8)||Arrays.stream(nextBoard).anyMatch(v->v<0||v>2)||Arrays.stream(nextVisible).anyMatch(v->!validImage(v))||Arrays.stream(nextChoices).anyMatch(v->v< -1||v>2))return;
            if(nextFirst< -1||nextFirst>=memorySize||nextSecond< -1||nextSecond>=memorySize)return;
            for(int i=0;i<memorySize;i++)if(nextMatched[i]&&nextVisible[i]<0)return;
            String[] nextCommits=f[20].split(",",-1);if(nextCommits.length!=2)return;
            for(int i=0;i<2;i++)if(nextLocked[i]&&!isCommit(nextCommits[i])&&selected==Game.ROCK_PAPER_SCISSORS)return;
            int hostChoice=Integer.parseInt(f[21]);String hostNonce=f[22];
            boolean rps=selected==Game.ROCK_PAPER_SCISSORS;
            if(rps&&Arrays.stream(nextScore).anyMatch(v->v>RPS_WIN_TARGET))return;
            if(rps&&hostChoice!=-1){
                if(fresh||nextRound!=round||localChoice<0||!hash(match,round,localChoice,localNonce).equals(nextCommits[1]))return;
                if(!nextLocked[0]||!nextLocked[1]||hostChoice<0||hostChoice>2||!validId(hostNonce)||!hash(f[2],nextRound,hostChoice,hostNonce).equals(nextCommits[0]))return;
            }
            if(rps&&nextPhase==2&&nextChoices[0]>=0&&nextChoices[1]>=0){
                if(hostChoice!=nextChoices[0]||(!fresh&&nextRound==round&&localChoice!=nextChoices[1]))return;
                int rw=nextChoices[0]==nextChoices[1]?-1:(nextChoices[0]+2)%3==nextChoices[1]?0:1;
                if(!fresh&&nextRound==round&&phase!=2&&(nextScore[0]!=score[0]+(rw==0?1:0)||nextScore[1]!=score[1]+(rw==1?1:0)))return;
                if(nextActive&&(nextScore[0]>=RPS_WIN_TARGET||nextScore[1]>=RPS_WIN_TARGET))return;
                if(!nextActive&&nextHas&&(nextWinner<0||nextScore[nextWinner]<RPS_WIN_TARGET))return;
            }
            boolean newRound=fresh||nextRound!=round;
            if(fresh){remember(retired,match);remember(usedTickets,f[6]);accepted=null;rematchRequested=false;}
            if(newRound)clearRps();
            game=selected;match=f[2];seq=revision;authority=actor;opponent=me();link=f[6];hasMatch=nextHas;multiplayer=nextHas;active=nextActive;
            turn=nextTurn;winner=nextWinner;round=nextRound;phase=nextPhase;first=nextFirst;second=nextSecond;
            score=nextScore;board=nextBoard;visible=nextVisible;matched=nextMatched;choices=nextChoices;
            locked=nextLocked;commits=nextCommits;redVote=nextRedVote;blackVote=nextBlackVote;
            if(rps&&localChoice>=0){locked[1]=true;commits[1]=hash(match,round,localChoice,localNonce);}
            if(rps&&active&&phase==0&&hostChoice>=0&&localChoice>=0&&!revealSent&&nextCommits[1].equals(hash(match,round,localChoice,localNonce))){
                revealSent=true;send("reveal:"+match+":"+round+":"+localChoice+":"+localNonce);
            }
            if(!hasMatch)remember(retired,match);
            status=!hasMatch?"Match closed":!active?(winner<0?"Draw!":playerName(winner)+" wins!"):
                rps?(phase==2?(choices[0]==choices[1]?"Round tied!":playerName((choices[0]+2)%3==choices[1]?0:1)+" wins the round!"):locked[1]?"Choice locked":"Choose rock, paper or scissors"):
                selected==Game.MEMORY_MATCH&&phase==1?"No match":turnText();
        }catch(RuntimeException ignored){}
    }
}
