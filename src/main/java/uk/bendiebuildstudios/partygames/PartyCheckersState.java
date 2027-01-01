package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Casual checkers with optional first captures, kings, multi-jumps and party sync. */
public final class PartyCheckersState {
    private PartyCheckersState() {}
    private static final String START=".b.b.b.b"+"b.b.b.b."+".b.b.b.b"+"........"+"........"+"r.r.r.r."+".r.r.r.r"+"r.r.r.r.";
    private static char[] board=START.toCharArray();
    private static boolean active,multiplayer,redTurn=true;
    private static boolean hasMatch,redVote,blackVote;
    private static String matchId="",hostId="",linkTicket="",localBoardPref="checker_board_classic",localPiecePref="checker_piece_classic";
    private static String redBoard=localBoardPref,blackBoard="checker_board_classic",redPiece=localPiecePref,blackPiece="checker_piece_classic";
    private static String redCaptures="",blackCaptures="";
    private static long revision;
    private static boolean localRematchRequested;
    public record Invitation(String playerId,String ticket,long expiresAt){}
    private static Invitation incoming,outgoing,accepted;
    private static final Set<String> usedTickets=new LinkedHashSet<>();
    private static void used(String ticket){usedTickets.add(ticket);while(usedTickets.size()>128)usedTickets.remove(usedTickets.iterator().next());}
    private static String inviteStatus="";
    private static java.util.function.BooleanSupplier otherGameBusy=()->false;
    private static final long INVITE_MS=45_000,ACCEPT_MS=20_000;
    static synchronized boolean otherGameActive(){return busy();}
    static synchronized void setBusyCheck(java.util.function.BooleanSupplier check){otherGameBusy=Objects.requireNonNull(check);}
    private static boolean busy(){return otherGameBusy.getAsBoolean();}
    private static boolean member(String id){return PartyExperienceRelay.member(id);}
    private static String peer="";
    private static String me(){return PartyExperienceRelay.selfFor(peer);}
    private static void send(String value){String[] f=value.split(":",-1);String to=f.length==3&&List.of("invite","accept","decline","cancel","busy").contains(f[0])?f[1]:peer;if(PartyExperienceRelay.directPeer(to))PartyExperienceRelay.event("checkers_action",to,"move",value);else PartyGamesRelayClient.sendCheckersAction(value);}
    private static boolean authority(){return multiplayer&&hostId.equals(me());}
    private static boolean validTicket(String s){return s!=null&&s.matches("[a-f0-9]{8}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{4}-[a-f0-9]{12}");}
    private static boolean expired(Invitation i){return i!=null&&(System.currentTimeMillis()>=i.expiresAt()||!member(i.playerId()));}
    private static void expireInvites(){
        if(expired(incoming)){used(incoming.ticket());incoming=null;inviteStatus="Invitation expired.";}
        if(expired(outgoing)){used(outgoing.ticket());outgoing=null;inviteStatus="Invitation expired.";}
        if(expired(accepted)){used(accepted.ticket());accepted=null;inviteStatus="The match did not start.";}
    }
    public static synchronized Invitation incomingInvitation(){expireInvites();return incoming;}
    public static synchronized Invitation outgoingInvitation(){expireInvites();return outgoing;}
    public static synchronized String incomingInviter(){var i=incomingInvitation();return i==null?"":i.playerId();}
    public static synchronized String outgoingTarget(){expireInvites();var i=outgoing!=null?outgoing:accepted;return i==null?"":i.playerId();}
    public static synchronized String inviteStatus(){expireInvites();return inviteStatus;}
    public static synchronized boolean canInvite(String target){
        expireInvites();return !hasMatch&&!busy()&&!SharedPartyGame.busy()&&QuickDuelState.incomingInviter().isBlank()&&QuickDuelState.outgoingTarget().isBlank()&&member(PartyExperienceRelay.selfFor(target))&&incoming==null&&outgoing==null&&accepted==null&&member(target)&&!target.equals(PartyExperienceRelay.selfFor(target));
    }
    public static synchronized boolean invite(String target){
        if(PartyExperienceRelay.unavailable(target)){inviteStatus="This player is already in an experience.";return false;}
        if(!canInvite(target)){inviteStatus="Choose an available online player first.";return false;}
        peer=target;
        outgoing=new Invitation(target,UUID.randomUUID().toString(),System.currentTimeMillis()+INVITE_MS);
        send("invite:"+target+":"+outgoing.ticket());inviteStatus="Invitation sent.";return true;
    }
    public static synchronized boolean acceptInvite(){return acceptInvitation();}
    public static synchronized boolean declineInvite(){return declineInvitation();}
    public static synchronized boolean cancelInvite(){return cancelInvitation();}
    public static synchronized boolean acceptInvitation(){
        expireInvites();if(incoming==null||hasMatch)return false;if(busy()||SharedPartyGame.busy()){inviteStatus="Finish your current game first.";return false;}
        accepted=new Invitation(incoming.playerId(),incoming.ticket(),System.currentTimeMillis()+ACCEPT_MS);incoming=null;
        send("accept:"+accepted.playerId()+":"+accepted.ticket());
        inviteStatus="Waiting for match to start…";return true;
    }
    public static synchronized boolean declineInvitation(){
        expireInvites();if(incoming==null)return false;
        send("decline:"+incoming.playerId()+":"+incoming.ticket());used(incoming.ticket());incoming=null;inviteStatus="Invitation declined.";return true;
    }
    public static synchronized boolean cancelInvitation(){
        expireInvites();Invitation i=outgoing!=null?outgoing:accepted;
        if(i==null)return false;send("cancel:"+i.playerId()+":"+i.ticket());
        used(i.ticket());outgoing=null;accepted=null;inviteStatus="Invitation cancelled.";return true;
    }
    private static boolean same(Invitation i,String actor,String ticket){return i!=null&&i.playerId().equals(actor)&&i.ticket().equals(ticket);}
    private static boolean receiveInviteAction(String actor,String value){
        String[] f=value.split(":",-1);if(f.length!=3||!List.of("invite","accept","decline","cancel","busy").contains(f[0]))return false;
        if(!f[1].equals(PartyExperienceRelay.selfFor(actor))||!validTicket(f[2]))return true;
        expireInvites();
        switch(f[0]){
            case "invite" -> {
                if(same(incoming,actor,f[2])||usedTickets.contains(f[2]))return true;
                if(busy()||SharedPartyGame.busy()||hasMatch||incoming!=null||outgoing!=null||accepted!=null||!QuickDuelState.incomingInviter().isBlank()||!QuickDuelState.outgoingTarget().isBlank()){
                    used(f[2]);send((PartyExperienceRelay.directPeer(actor)?"busy:":"decline:")+actor+":"+f[2]);return true;
                }
                peer=actor;incoming=new Invitation(actor,f[2],System.currentTimeMillis()+INVITE_MS);inviteStatus="Checkers invitation received.";
            }
            case "accept" -> {
                if(!same(outgoing,actor,f[2]))return true;
                if(hasMatch||busy()||SharedPartyGame.busy()){cancelInvitation();return true;}
                used(f[2]);outgoing=null;opponent=actor;linkTicket=f[2];
                blackBoard="checker_board_classic";blackPiece="checker_piece_classic";
                startMatch(true);inviteStatus="Invitation accepted.";publish();
            }
            case "busy","decline" -> {if(same(outgoing,actor,f[2])){used(f[2]);outgoing=null;inviteStatus=f[0].equals("busy")?"This player is already in an experience.":"Invitation declined or player unavailable.";}}
            case "cancel" -> {
                if(same(incoming,actor,f[2])){used(f[2]);incoming=null;inviteStatus="Invitation cancelled.";}
                if(same(accepted,actor,f[2])){used(f[2]);accepted=null;inviteStatus="Invitation cancelled.";}
                if(same(outgoing,actor,f[2])){used(f[2]);outgoing=null;inviteStatus="Invitation cancelled.";}
                if(hasMatch&&authority()&&opponent.equals(actor)&&linkTicket.equals(f[2]))stop();
            }
        }
        return true;
    }
    private static final Set<String> retiredMatches=new LinkedHashSet<>();
    private static final Set<String> BOARDS=Set.of("checker_board_classic","checker_board_candy","checker_board_royal");
    private static final Set<String> PIECES=Set.of("checker_piece_classic","checker_piece_gummy","checker_piece_lollipop","checker_piece_jellybean","checker_piece_star","checker_piece_heart");
    private static String boardStyle(String style){return style!=null&&BOARDS.contains(style)?style:"checker_board_classic";}
    private static String pieceStyleId(String style){return style!=null&&PIECES.contains(style)?style:"checker_piece_classic";}
    public static synchronized boolean hasMatch(){return hasMatch;}
    public static synchronized String matchId(){return matchId;}
    public static synchronized int restartVotes(){return (redVote?1:0)+(blackVote?1:0);}
    public static synchronized boolean localRestartVoted(){return localRed()?redVote:blackVote||localRematchRequested;}
    public static synchronized String localBoard(){return localBoardPref;}
    public static synchronized String opponentBoard(){return !multiplayer?"checker_board_classic":localRed()?blackBoard:redBoard;}
    public static synchronized String pieceStyle(boolean red){return red==localRed()?localPiecePref:red?redPiece:blackPiece;}
    public static synchronized String capturedPieces(boolean capturerRed){return capturerRed?redCaptures:blackCaptures;}
    public static synchronized void setLocalStyles(String board,String piece){
        String b=boardStyle(board),p=pieceStyleId(piece);
        if(b.equals(localBoardPref)&&p.equals(localPiecePref))return;
        localBoardPref=b;localPiecePref=p;
        if(localRed()){redBoard=b;redPiece=p;if(hasMatch&&multiplayer)publish();}
        else if(hasMatch&&profileParticipant()&&!matchId.isBlank())send("style:"+matchId+":"+b+":"+p);
    }
    private static void retire(String id){
        if(id.isBlank())return;retiredMatches.add(id);
        while(retiredMatches.size()>64)retiredMatches.remove(retiredMatches.iterator().next());
    }
    private static int forcedFrom=-1;
    private static String message="Red to move";
    private static String opponent="";
    private static int lastFrom=-1,lastTo=-1,quiet=0;
    private static Move pendingBotMove;
    private static long botReadyAt,botMoveStarted;
    private static final long BOT_THINK_MS=500,BOT_SLIDE_MS=330,BOT_CHAIN_MS=280;
    private static final Random BOT_RANDOM=new Random();
    record BotMotion(int from,int to,char piece,double progress){}
    static synchronized BotMotion botMotion(){
        if(pendingBotMove==null)return null;
        double t=Math.min(1,Math.max(0,(System.currentTimeMillis()-botMoveStarted)/(double)BOT_SLIDE_MS));
        return new BotMotion(pendingBotMove.from(),pendingBotMove.to(),board[pendingBotMove.from()],t*t*(3-2*t));
    }
    private static void resetBot(){pendingBotMove=null;botReadyAt=botMoveStarted=0;}
    private static final Map<String,Integer> repeats=new HashMap<>();
    static int chain(){return forcedFrom;}
    static synchronized boolean recentOpponent(int i){
        if(lastTo<0||lastTo>=64||(i!=lastFrom&&i!=lastTo))return false;
        return localRed()?isBlack(board[lastTo]):isRed(board[lastTo]);
    }
    static int count(boolean red){int n=0;for(char c:board)if(red?isRed(c):isBlack(c))n++;return n;}
    private static void reset(){resetBot();quiet=0;lastFrom=lastTo=-1;redVote=blackVote=localRematchRequested=false;redCaptures=blackCaptures="";repeats.clear();repeats.put(START+(redTurn?"R":"B"),1);}
    private static void startMatch(boolean multi){
        retire(matchId);matchId=UUID.randomUUID().toString();revision=0;
        active=true;hasMatch=true;multiplayer=multi;hostId=multi?me():"";redTurn=java.util.concurrent.ThreadLocalRandom.current().nextBoolean();forcedFrom=-1;
        reset();board=START.toCharArray();
        redBoard=localBoardPref;redPiece=localPiecePref;if(!multi){blackBoard="checker_board_classic";blackPiece="checker_piece_classic";}
        update();
        if(!multi&&!redTurn){botReadyAt=System.currentTimeMillis()+BOT_THINK_MS;message="Opponent thinking…";}
    }
    private record Move(int from,int to,int captured) {}
    public static synchronized boolean active(){return active;}
    public static synchronized boolean multiplayer(){return multiplayer;}
    static synchronized boolean canEnd(){return !multiplayer||authority();}
    static synchronized String tablePeer(){return hasMatch&&multiplayer?(localRed()?opponent:hostId):"";}
    static synchronized boolean profileParticipant(){return multiplayer&&(authority()||opponent.equals(me()));}
    public static synchronized String message(){return message;}
    public static synchronized boolean localRed(){return !multiplayer||authority();}
    public static synchronized String snapshot(){
        return "v3|"+new String(board)+(redTurn?"R":"B")+"|"+forcedFrom+"|"+lastFrom+"|"+lastTo+"|"+opponent+"|"+(active?"":message)+"|"+matchId+"|"+revision+"|"+(hasMatch?"1":"0")+"|"+(redVote?"1":"0")+"|"+(blackVote?"1":"0")+"|"+redBoard+"|"+blackBoard+"|"+redPiece+"|"+blackPiece+"|"+redCaptures+"|"+blackCaptures+"|"+hostId+"|"+linkTicket;
    }
    public static synchronized void startSolo(){
        if(hasMatch&&multiplayer){restart();return;}
        if(busy())return;
        declineInvitation();cancelInvitation();opponent="";linkTicket="";startMatch(false);
    }
    public static synchronized void startMultiplayer(){
        if(hasMatch&&multiplayer){restart();return;}
        inviteStatus="Choose an online player to invite.";message=inviteStatus;
    }
    public static synchronized void stop(){
        resetBot();active=false;hasMatch=false;forcedFrom=-1;redVote=blackVote=false;message="Match closed";
        if(multiplayer&&authority())publish();
        else if(multiplayer&&profileParticipant()&&!matchId.isBlank())send("leave:"+matchId);
        retire(matchId);multiplayer=false;
    }
    public static synchronized String pieceAt(int s){return s>=0&&s<64?Character.toString(board[s]):".";}
    public static synchronized boolean canSelect(int s){return active&&canMoveTurn()&&s>=0&&s<64&&isOwn(board[s])&&!movesFrom(s).isEmpty();}
    public static synchronized boolean canMove(int from,int to){return active&&canMoveTurn()&&movesFrom(from).stream().anyMatch(m->m.to()==to);}
    private static boolean canMoveTurn(){return active&&(!multiplayer?redTurn:redTurn?authority():opponent.equals(me()));}
    private static boolean isRed(char p){return p=='r'||p=='R';}
    private static boolean isBlack(char p){return p=='b'||p=='B';}
    private static boolean isOwn(char p){return redTurn?isRed(p):isBlack(p);}
    private static boolean king(char p){return p=='R'||p=='B';}
    private static int row(int s){return s/8;} private static int col(int s){return s%8;}
    private static boolean inside(int r,int c){return r>=0&&r<8&&c>=0&&c<8;}
    private static List<Move> allMoves(boolean red){
        List<Move> normal=new ArrayList<>(),captures=new ArrayList<>();
        for(int s=0;s<64;s++)if((forcedFrom<0||s==forcedFrom)&&(red?isRed(board[s]):isBlack(board[s])))
            for(Move m:movesFromRaw(s))(m.captured()>=0?captures:normal).add(m);
        if(forcedFrom>=0)return captures; // once a jump begins, finish that piece's chain
        captures.addAll(normal); // casual house rule: a first capture is optional
        return captures;
    }
    private static List<Move> movesFrom(int s){
        if(s<0||s>=64||(forcedFrom>=0&&s!=forcedFrom))return List.of();
        return allMoves(redTurn).stream().filter(m->m.from()==s).toList();
    }
    private static List<Move> movesFromRaw(int s){
        char p=board[s];if(p=='.')return List.of();
        boolean red=isRed(p),crowned=king(p);int[] dirs=crowned?new int[]{-1,1}:new int[]{red?-1:1};
        List<Move> out=new ArrayList<>();
        for(int dr:dirs)for(int dc:new int[]{-1,1}){
            int r=row(s)+dr,c=col(s)+dc;if(!inside(r,c))continue;int t=r*8+c;
            if(board[t]=='.')out.add(new Move(s,t,-1));
            else if((red?isBlack(board[t]):isRed(board[t]))){int rr=r+dr,cc=c+dc;if(inside(rr,cc)&&board[rr*8+cc]=='.')out.add(new Move(s,rr*8+cc,t));}
        }
        return out;
    }
    public static synchronized void move(int from,int to){
        if(!canMoveTurn())return;
        Move m=movesFrom(from).stream().filter(v->v.to()==to).findFirst().orElse(null);if(m==null)return;
        if(multiplayer&&!authority()){send("move:"+matchId+":"+from+":"+to);return;}
        apply(m);
        if(multiplayer)publish();
        else if(active&&!redTurn){botReadyAt=System.currentTimeMillis()+BOT_THINK_MS;message="Opponent thinking…";}
    }
    public static synchronized void tick(){
        expireInvites();
        if(busy()){cancelInvitation();if(hasMatch)stop();return;}
        if(hasMatch&&multiplayer&&(!member(hostId)||!member(opponent))){
            active=false;hasMatch=false;multiplayer=false;redVote=blackVote=false;retire(matchId);message="Opponent disconnected";
        }
        if(!active||multiplayer||redTurn){resetBot();return;}
        long now=System.currentTimeMillis();
        if(pendingBotMove!=null){
            if(now-botMoveStarted<BOT_SLIDE_MS)return;
            Move completed=pendingBotMove;
            pendingBotMove=null;
            apply(completed);
            if(active&&!redTurn){botReadyAt=now+BOT_CHAIN_MS;message="Opponent continues jumping…";}
            else resetBot();
            return;
        }
        if(now<botReadyAt)return;
        List<Move> options=allMoves(false);
        if(options.isEmpty()){update();resetBot();return;}
        pendingBotMove=chooseBotMove(options,BOT_RANDOM);
        botMoveStarted=System.currentTimeMillis();
        message=pendingBotMove.captured()>=0?"Opponent jumping…":"Opponent moving…";
    }
    private record RatedMove(Move move,int score){}
    /** Casual opponent: mostly sound moves, sometimes plausible oversights. The candidate list
     * already enforces legal landings and required continuation of an existing capture chain. */
    private static Move chooseBotMove(List<Move> options,Random rng){
        if(options.isEmpty())throw new IllegalArgumentException("No legal moves");
        if(options.size()==1)return options.get(0);
        List<RatedMove> ranked=options.stream().map(m->new RatedMove(m,evaluate(m,false,3,-100000,100000)))
            .sorted(Comparator.comparingInt(RatedMove::score).reversed()).toList();
        int best=ranked.get(0).score();
        List<RatedMove> good=ranked.stream().filter(m->m.score()==best).toList();
        List<RatedMove> alternatives=ranked.stream().filter(m->m.score()<best).toList();
        double roll=rng.nextDouble();
        // Usually recognize immediate wins and complete jumps well; don't make them automatic.
        double strong=best>=9000?.82:forcedFrom>=0?.70:.55;
        if(alternatives.isEmpty()||roll<strong)return good.get(rng.nextInt(good.size())).move();
        List<RatedMove> plausible=alternatives.stream().filter(m->m.score()>=best-300&&m.score()>-9000).toList();
        if(roll<.88){
            if(!plausible.isEmpty())return plausible.get(rng.nextInt(plausible.size())).move();
            // A reasonable positional mistake is preferable to overlooking a forced win every turn.
            if(best>=9000)return good.get(rng.nextInt(good.size())).move();
            var viable=alternatives.stream().filter(m->m.score()>-9000).toList();
            if(!viable.isEmpty())return viable.get(rng.nextInt(Math.min(3,viable.size()))).move();
            return good.get(rng.nextInt(good.size())).move();
        }
        // A small chance to overlook tactics, even when a jump or winning move exists.
        return alternatives.get(rng.nextInt(alternatives.size())).move();
    }
    // Search full turns, including all forced jumps, without publishing simulated positions.
    private static int evaluate(Move m,boolean red,int depth,int alpha,int beta){
        char[] old=board;int lock=forcedFrom;
        try{
            board=old.clone();
            boolean more=slide(m);
            boolean next=more?red:!red;
            var replies=allMoves(next);
            if(replies.isEmpty())return next?10000+depth:-10000-depth;
            if(depth<=1&&!more){
                int score=0;
                for(int i=0;i<64;i++)if(board[i]!='.'){
                    boolean r=isRed(board[i]);
                    int value=king(board[i])?175:100+4*(r?7-row(i):row(i));
                    score+=(r?-1:1)*(value+(col(i)>=2&&col(i)<=5?5:0));
                }
                return score;
            }
            int best=next?100000:-100000;
            for(var reply:replies){
                int v=evaluate(reply,next,more?depth:depth-1,alpha,beta);
                if(next){best=Math.min(best,v);beta=Math.min(beta,best);}
                else{best=Math.max(best,v);alpha=Math.max(alpha,best);}
                if(alpha>=beta)break;
            }
            return best;
        }finally{board=old;forcedFrom=lock;}
    }
    private static boolean slide(Move m){
        char p=board[m.from()];board[m.from()]='.';board[m.to()]=p;
        if(m.captured()>=0)board[m.captured()]='.';
        if(p=='r'&&row(m.to())==0)board[m.to()]='R';
        if(p=='b'&&row(m.to())==7)board[m.to()]='B';
        boolean more=m.captured()>=0&&board[m.to()]==p&&movesFromRaw(m.to()).stream().anyMatch(v->v.captured()>=0);
        forcedFrom=more?m.to():-1;return more;
    }
    private static void apply(Move m){
        lastFrom=m.from();lastTo=m.to();
        if(m.captured()>=0){
            char captured=board[m.captured()];if(redTurn)redCaptures+=captured;else blackCaptures+=captured;
        }
        quiet=m.captured()>=0||!king(board[lastFrom])?0:quiet+1;
        if(slide(m)){message="Continue jumping with the same piece";return;}
        redTurn=!redTurn;update();
        if(active&&(quiet>=80||repeats.merge(new String(board)+(redTurn?"R":"B"),1,Integer::sum)>=3)){
            active=false;message="Draw • rematch?";
        }
    }
    public static synchronized void receiveRemoteAction(String actor,String value){
        if(value==null||value.length()>512||actor==null||actor.equals(PartyExperienceRelay.selfFor(actor))||!member(actor)||!member(PartyExperienceRelay.selfFor(actor)))return;
        if(receiveInviteAction(actor,value))return;
        if(!hasMatch||!authority()||!actor.equals(opponent)||busy())return;
        if(value.equals("restart:"+matchId)){if(!blackVote){blackVote=true;resolveRestartVotes();}return;}
        if(value.equals("leave:"+matchId)){stop();return;}
        if(value.startsWith("style:")){
            String[] fields=value.split(":",-1);
            if(fields.length==4&&fields[1].equals(matchId)&&BOARDS.contains(fields[2])&&PIECES.contains(fields[3])
                &&(!fields[2].equals(blackBoard)||!fields[3].equals(blackPiece))){
                blackBoard=fields[2];blackPiece=fields[3];publish();
            }
            return;
        }
        if(!active||redTurn)return;
        String[] a=value.split(":");if(a.length!=4||!a[0].equals("move")||!a[1].equals(matchId))return;
        try{int from=Integer.parseInt(a[2]),to=Integer.parseInt(a[3]);Move m=movesFrom(from).stream().filter(v->v.to()==to).findFirst().orElse(null);if(m==null)return;apply(m);publish();}
        catch(NumberFormatException ignored){}
    }
    /** Accept snapshots only from the inviter whose invitation the local opponent explicitly accepted. */
    public static synchronized void applyRemoteSnapshot(String actor,String data){
        expireInvites();
        if(data==null||data.length()>1024||!member(actor)||!member(me())||actor.equals(me())||busy())return;
        String[] f=data.split("\\|",-1);
        if(f.length!=20||!f[0].equals("v3")||!f[1].matches("[.rRbB]{64}[RB]")||!validTicket(f[7])||retiredMatches.contains(f[7])
            ||!(f[9].equals("0")||f[9].equals("1"))||!(f[10].equals("0")||f[10].equals("1"))||!(f[11].equals("0")||f[11].equals("1"))
            ||!f[16].matches("[bB]{0,12}")||!f[17].matches("[rR]{0,12}")||!f[18].equals(actor)||!validTicket(f[19]))return;
        if(!f[5].equals(me()))return;
        boolean newLink=same(accepted,actor,f[19])&&!hasMatch;
        boolean existing=hasMatch&&multiplayer&&!authority()&&hostId.equals(actor)&&linkTicket.equals(f[19]);
        if(!newLink&&!existing)return;
        try{
            int lock=Integer.parseInt(f[2]),from=Integer.parseInt(f[3]),to=Integer.parseInt(f[4]);long seq=Long.parseLong(f[8]);
            if(lock< -1||lock>=64||from< -1||from>=64||to< -1||to>=64||seq<0||f[6].length()>100)return;
            boolean fresh=!f[7].equals(matchId);
            if(!fresh&&seq<=revision)return;
            if(fresh&&existing&&!localRematchRequested)return; // inviter cannot unilaterally reset an existing match
            if(fresh)retire(matchId);
            matchId=f[7];revision=seq;opponent=f[5];hostId=actor;linkTicket=f[19];used(f[19]);accepted=null;
            lastFrom=from;lastTo=to;forcedFrom=lock;board=f[1].substring(0,64).toCharArray();redTurn=f[1].charAt(64)=='R';
            hasMatch=f[9].equals("1");active=hasMatch&&f[6].isBlank();multiplayer=hasMatch;
            redVote=f[10].equals("1");blackVote=f[11].equals("1");if(fresh)localRematchRequested=false;
            redBoard=boardStyle(f[12]);blackBoard=boardStyle(f[13]);redPiece=pieceStyleId(f[14]);blackPiece=pieceStyleId(f[15]);redCaptures=f[16];blackCaptures=f[17];
            if(active){update();if(lock>=0)message="Continue jumping with the same piece";}else message=f[6];
            if(!hasMatch)retire(matchId);
            if(fresh&&hasMatch){inviteStatus="Match started.";send("style:"+matchId+":"+localBoardPref+":"+localPiecePref);}
        }catch(NumberFormatException ignored){}
    }
    private static void publish(){revision++;if(PartyExperienceRelay.directPeer(peer))PartyExperienceRelay.event("checkers_snapshot",peer,"board",snapshot());else PartyGamesRelayClient.publishCheckersSnapshot(snapshot());}
    private static void resolveRestartVotes(){
        if(redVote&&blackVote){startMatch(true);publish();}
        else publish();
    }
    private static void update(){
        if(allMoves(redTurn).isEmpty()){
            active=false;boolean redExists=false,blackExists=false;
            for(char piece:board){redExists|=isRed(piece);blackExists|=isBlack(piece);}
            // House rule: a genuinely blocked board is a draw, not an arbitrary turn-order win.
            boolean mutual=forcedFrom<0&&redExists&&blackExists&&allMoves(!redTurn).isEmpty();
            message=mutual?"Draw • both players blocked":(redTurn?"Black":"Red")+" wins!";return;
        }
        message=(redTurn?"RED":"BLACK")+" TO MOVE"+(multiplayer?(redTurn==localRed()?" • YOUR TURN":" • OPPONENT'S TURN"):"");
    }
    public static synchronized void restart(){
        if(!hasMatch||!multiplayer){startSolo();return;}
        if(!profileParticipant()||!member(me())||matchId.isBlank())return;
        if(authority()){if(!redVote){redVote=true;resolveRestartVotes();}}
        else if(!localRematchRequested){localRematchRequested=true;send("restart:"+matchId);}
    }
}