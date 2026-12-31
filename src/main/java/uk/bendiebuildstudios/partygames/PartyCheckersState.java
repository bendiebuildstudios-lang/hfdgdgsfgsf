package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Casual checkers with optional first captures, kings, multi-jumps and party sync. */
public final class PartyCheckersState {
    private PartyCheckersState() {}
    private static final String START=".b.b.b.b"+"b.b.b.b."+".b.b.b.b"+"........"+"........"+"r.r.r.r."+".r.r.r.r"+"r.r.r.r.";
    private static char[] board=START.toCharArray();
    private static boolean active,multiplayer,redTurn=true;
    private static boolean hasMatch,redVote,blackVote;
    private static String matchId="",hostId="",localBoardPref="checker_board_classic",localPiecePref="checker_piece_classic";
    private static String redBoard=localBoardPref,blackBoard="checker_board_classic",redPiece=localPiecePref,blackPiece="checker_piece_classic";
    private static String redCaptures="",blackCaptures="";
    private static long revision;
    private static final Set<String> retiredMatches=new LinkedHashSet<>();
    private static final Set<String> BOARDS=Set.of("checker_board_classic","checker_board_candy","checker_board_royal");
    private static final Set<String> PIECES=Set.of("checker_piece_classic","checker_piece_gummy","checker_piece_lollipop","checker_piece_jellybean","checker_piece_star","checker_piece_heart");
    private static String boardStyle(String style){return style!=null&&BOARDS.contains(style)?style:"checker_board_classic";}
    private static String pieceStyleId(String style){return style!=null&&PIECES.contains(style)?style:"checker_piece_classic";}
    public static synchronized boolean hasMatch(){return hasMatch;}
    public static synchronized int restartVotes(){return (redVote?1:0)+(blackVote?1:0);}
    public static synchronized boolean localRestartVoted(){return localRed()?redVote:blackVote;}
    public static synchronized String localBoard(){return localBoardPref;}
    public static synchronized String opponentBoard(){return !multiplayer?"checker_board_classic":localRed()?blackBoard:redBoard;}
    public static synchronized String pieceStyle(boolean red){return red==localRed()?localPiecePref:red?redPiece:blackPiece;}
    public static synchronized String capturedPieces(boolean capturerRed){return capturerRed?redCaptures:blackCaptures;}
    public static synchronized void setLocalStyles(String board,String piece){
        String b=boardStyle(board),p=pieceStyleId(piece);
        if(b.equals(localBoardPref)&&p.equals(localPiecePref))return;
        localBoardPref=b;localPiecePref=p;
        if(localRed()){redBoard=b;redPiece=p;if(hasMatch&&multiplayer)publish();}
        else if(hasMatch&&profileParticipant()&&!matchId.isBlank())PartyGamesRelayClient.sendCheckersAction("style:"+matchId+":"+b+":"+p);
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
    private static void reset(){resetBot();quiet=0;lastFrom=lastTo=-1;redVote=blackVote=false;redCaptures=blackCaptures="";repeats.clear();repeats.put(START+(redTurn?"R":"B"),1);}
    private static void startMatch(boolean multi){
        retire(matchId);matchId=UUID.randomUUID().toString();revision=0;
        active=true;hasMatch=true;multiplayer=multi;hostId=multi?PartyGamesRelayClient.playerId():"";redTurn=java.util.concurrent.ThreadLocalRandom.current().nextBoolean();forcedFrom=-1;
        reset();board=START.toCharArray();
        redBoard=localBoardPref;redPiece=localPiecePref;if(!multi){blackBoard="checker_board_classic";blackPiece="checker_piece_classic";}
        update();
        if(!multi&&!redTurn){botReadyAt=System.currentTimeMillis()+BOT_THINK_MS;message="Opponent thinking…";}
    }
    private static String seat(){return PartyGamesRelayClient.players().stream().filter(p->!p.host()).map(p->p.id()).findFirst().orElse("");}
    private record Move(int from,int to,int captured) {}
    public static synchronized boolean active(){return active;}
    public static synchronized boolean multiplayer(){return multiplayer;}
    static synchronized boolean profileParticipant(){return multiplayer&&(PartyGamesRelayClient.isHost()||opponent.equals(PartyGamesRelayClient.playerId()));}
    public static synchronized String message(){return message;}
    public static synchronized boolean localRed(){return !multiplayer||PartyGamesRelayClient.isHost();}
    public static synchronized String snapshot(){
        return "v2|"+new String(board)+(redTurn?"R":"B")+"|"+forcedFrom+"|"+lastFrom+"|"+lastTo+"|"+opponent+"|"+(active?"":message)+"|"+matchId+"|"+revision+"|"+(hasMatch?"1":"0")+"|"+(redVote?"1":"0")+"|"+(blackVote?"1":"0")+"|"+redBoard+"|"+blackBoard+"|"+redPiece+"|"+blackPiece+"|"+redCaptures+"|"+blackCaptures;
    }
    public static synchronized void startSolo(){
        if(hasMatch&&multiplayer){restart();return;}
        opponent="";startMatch(false);
    }
    public static synchronized void startMultiplayer(){
        if(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())return;
        if(hasMatch&&multiplayer){restart();return;}
        opponent=seat();if(opponent.isBlank()){message="Invite a second player first";return;}
        blackBoard="checker_board_classic";blackPiece="checker_piece_classic";startMatch(true);publish();
    }
    public static synchronized void stop(){
        resetBot();active=false;hasMatch=false;forcedFrom=-1;redVote=blackVote=false;message="Match closed";
        if(multiplayer&&PartyGamesRelayClient.isHost())publish();
        else if(multiplayer&&profileParticipant()&&!matchId.isBlank())PartyGamesRelayClient.sendCheckersAction("leave:"+matchId);
        retire(matchId);multiplayer=false;
    }
    public static synchronized String pieceAt(int s){return s>=0&&s<64?Character.toString(board[s]):".";}
    public static synchronized boolean canSelect(int s){return active&&canMoveTurn()&&s>=0&&s<64&&isOwn(board[s])&&!movesFrom(s).isEmpty();}
    public static synchronized boolean canMove(int from,int to){return active&&canMoveTurn()&&movesFrom(from).stream().anyMatch(m->m.to()==to);}
    private static boolean canMoveTurn(){return active&&(!multiplayer?redTurn:redTurn?PartyGamesRelayClient.isHost():opponent.equals(PartyGamesRelayClient.playerId()));}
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
        if(multiplayer&&!PartyGamesRelayClient.isHost()){PartyGamesRelayClient.sendCheckersAction("move:"+matchId+":"+from+":"+to);return;}
        apply(m);
        if(multiplayer)publish();
        else if(active&&!redTurn){botReadyAt=System.currentTimeMillis()+BOT_THINK_MS;message="Opponent thinking…";}
    }
    public static synchronized void tick(){
        if(hasMatch&&multiplayer&&(!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(opponent))||PartyGamesRelayClient.players().stream().noneMatch(p->p.host()&&p.id().equals(hostId)))){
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
        pendingBotMove=options.stream().max(Comparator.comparingInt(m->evaluate(m,false,5,-100000,100000))).orElseThrow();
        botMoveStarted=System.currentTimeMillis();
        message=pendingBotMove.captured()>=0?"Opponent jumping…":"Opponent moving…";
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
        if(!hasMatch||!multiplayer||!PartyGamesRelayClient.isHost()||value==null||actor==null)return;
        if(!actor.equals(opponent)||PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)&&!p.host()))return;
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
    public static synchronized void applyRemoteSnapshot(String data){
        if(data==null||PartyGamesRelayClient.isHost())return;
        if(data.startsWith("v2|")){applyVersion2(data);return;}
        if(!matchId.isBlank())return;
        String[] fields=data.split(":",6);
        if(!fields[0].matches("[.rRbB]{64}[RB]"))return;
        try{
            int lock=fields.length==6?Integer.parseInt(fields[1]):-1;
            lastFrom=fields.length==6?Integer.parseInt(fields[2]):-1;
            lastTo=fields.length==6?Integer.parseInt(fields[3]):-1;
            opponent=fields.length==6?fields[4]:seat();
            board=data.substring(0,64).toCharArray();redTurn=data.charAt(64)=='R';forcedFrom=lock;active=true;hasMatch=true;multiplayer=true;update();
            if(lock>=0)message="Continue jumping with the same piece";
            if(fields.length==6&&!fields[5].isBlank()){active=false;message=fields[5];if(message.equals("Match closed"))hasMatch=false;}
        }catch(NumberFormatException ignored){}
    }
    private static void applyVersion2(String data){
        String[] f=data.split("\\|",-1);
        if(f.length!=18||!f[1].matches("[.rRbB]{64}[RB]")||!f[7].matches("[a-f0-9-]{36}")||retiredMatches.contains(f[7])
            ||!(f[9].equals("0")||f[9].equals("1"))||!(f[10].equals("0")||f[10].equals("1"))||!(f[11].equals("0")||f[11].equals("1"))
            ||!f[16].matches("[bB]{0,12}")||!f[17].matches("[rR]{0,12}"))return;
        if(!f[5].equals(PartyGamesRelayClient.playerId()))return; // other party members are not the selected opponent
        if(hasMatch&&!multiplayer)return; // don't interrupt an independent solo match
        try{
            int lock=Integer.parseInt(f[2]),from=Integer.parseInt(f[3]),to=Integer.parseInt(f[4]);long seq=Long.parseLong(f[8]);
            if(lock< -1||lock>=64||from< -1||from>=64||to< -1||to>=64||seq<0||f[6].length()>100)return;
            boolean fresh=!f[7].equals(matchId);
            if(!fresh&&seq<=revision)return;
            if(fresh)retire(matchId);
            matchId=f[7];revision=seq;opponent=f[5];hostId=PartyGamesRelayClient.players().stream().filter(p->p.host()).map(p->p.id()).findFirst().orElse("");
            lastFrom=from;lastTo=to;forcedFrom=lock;board=f[1].substring(0,64).toCharArray();redTurn=f[1].charAt(64)=='R';
            hasMatch=f[9].equals("1");active=hasMatch&&f[6].isBlank();multiplayer=hasMatch;
            redVote=f[10].equals("1");blackVote=f[11].equals("1");
            redBoard=boardStyle(f[12]);blackBoard=boardStyle(f[13]);redPiece=pieceStyleId(f[14]);blackPiece=pieceStyleId(f[15]);redCaptures=f[16];blackCaptures=f[17];
            if(active){update();if(lock>=0)message="Continue jumping with the same piece";}else message=f[6];
            if(!hasMatch)retire(matchId);
            if(fresh&&hasMatch)PartyGamesRelayClient.sendCheckersAction("style:"+matchId+":"+localBoardPref+":"+localPiecePref);
        }catch(NumberFormatException ignored){}
    }
    private static void publish(){revision++;PartyGamesRelayClient.publishCheckersSnapshot(snapshot());}
    private static void resolveRestartVotes(){
        if(redVote&&blackVote){startMatch(true);publish();}
        else publish();
    }
    private static void update(){
        if(allMoves(redTurn).isEmpty()){active=false;message=(redTurn?"Black":"Red")+" wins!";return;}
        message=(redTurn?"RED":"BLACK")+" TO MOVE"+(multiplayer?(redTurn==localRed()?" • YOUR TURN":" • OPPONENT'S TURN"):"");
    }
    public static synchronized void restart(){
        if(!hasMatch||!multiplayer){startSolo();return;}
        if(!profileParticipant()||!PartyGamesRelayClient.isConnected()||matchId.isBlank())return;
        if(PartyGamesRelayClient.isHost()){if(!redVote){redVote=true;resolveRestartVotes();}}
        else if(!blackVote)PartyGamesRelayClient.sendCheckersAction("restart:"+matchId);
    }
}