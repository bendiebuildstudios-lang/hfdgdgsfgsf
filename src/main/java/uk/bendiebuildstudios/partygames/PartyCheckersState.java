package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Casual checkers with optional first captures, kings, multi-jumps and party sync. */
public final class PartyCheckersState {
    private PartyCheckersState() {}
    private static final String START=".b.b.b.b"+"b.b.b.b."+".b.b.b.b"+"........"+"........"+"r.r.r.r."+".r.r.r.r"+"r.r.r.r.";
    private static char[] board=START.toCharArray();
    private static boolean active,multiplayer,redTurn=true;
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
    private static void reset(){resetBot();quiet=0;lastFrom=lastTo=-1;repeats.clear();repeats.put(START+"R",1);}
    private static String seat(){return PartyGamesRelayClient.players().stream().filter(p->!p.host()).map(p->p.id()).findFirst().orElse("");}
    private record Move(int from,int to,int captured) {}
    public static synchronized boolean active(){return active;}
    public static synchronized boolean multiplayer(){return multiplayer;}
    static synchronized boolean profileParticipant(){return multiplayer&&(PartyGamesRelayClient.isHost()||opponent.equals(PartyGamesRelayClient.playerId()));}
    public static synchronized String message(){return message;}
    public static synchronized boolean localRed(){return !multiplayer||PartyGamesRelayClient.isHost();}
    public static synchronized String snapshot(){return new String(board)+(redTurn?"R":"B")+":"+forcedFrom+":"+lastFrom+":"+lastTo+":"+opponent+":"+(active?"":message);}
    public static synchronized void startSolo(){reset();board=START.toCharArray();active=true;multiplayer=false;redTurn=true;forcedFrom=-1;update();}
    public static synchronized void startMultiplayer(){if(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())return;opponent=seat();if(opponent.isBlank()){message="Invite a second player first";return;}reset();board=START.toCharArray();active=true;multiplayer=true;redTurn=true;forcedFrom=-1;update();publish();}
    public static synchronized void stop(){
        resetBot();active=false;forcedFrom=-1;message="Match closed";
        if(multiplayer&&PartyGamesRelayClient.isHost())publish();
        multiplayer=false;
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
        if(multiplayer&&!PartyGamesRelayClient.isHost()){PartyGamesRelayClient.sendCheckersAction(from+":"+to);return;}
        apply(m);
        if(multiplayer)publish();
        else if(active&&!redTurn){botReadyAt=System.currentTimeMillis()+BOT_THINK_MS;message="Opponent thinking…";}
    }
    public static synchronized void tick(){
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
        quiet=m.captured()>=0||!king(board[lastFrom])?0:quiet+1;
        if(slide(m)){message="Continue jumping with the same piece";return;}
        redTurn=!redTurn;update();
        if(active&&(quiet>=80||repeats.merge(new String(board)+(redTurn?"R":"B"),1,Integer::sum)>=3)){
            active=false;message="Draw • rematch?";
        }
    }
    public static synchronized void receiveRemoteAction(String actor,String value){
        if(!active||!multiplayer||!PartyGamesRelayClient.isHost()||redTurn)return;
        if(!actor.equals(opponent)||PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)&&!p.host()))return;
        String[] a=value.split(":");if(a.length!=2)return;
        try{int from=Integer.parseInt(a[0]),to=Integer.parseInt(a[1]);Move m=movesFrom(from).stream().filter(v->v.to()==to).findFirst().orElse(null);if(m==null)return;apply(m);publish();}
        catch(NumberFormatException ignored){}
    }
    public static synchronized void applyRemoteSnapshot(String data){
        if(data==null||PartyGamesRelayClient.isHost())return;
        String[] fields=data.split(":",6);
        if(!fields[0].matches("[.rRbB]{64}[RB]"))return;
        try{
            int lock=fields.length==6?Integer.parseInt(fields[1]):-1;
            lastFrom=fields.length==6?Integer.parseInt(fields[2]):-1;
            lastTo=fields.length==6?Integer.parseInt(fields[3]):-1;
            opponent=fields.length==6?fields[4]:seat();
            board=data.substring(0,64).toCharArray();redTurn=data.charAt(64)=='R';forcedFrom=lock;active=true;multiplayer=true;update();
            if(lock>=0)message="Continue jumping with the same piece";
            if(fields.length==6&&!fields[5].isBlank()){active=false;message=fields[5];}
        }catch(NumberFormatException ignored){}
    }
    private static void publish(){PartyGamesRelayClient.publishCheckersSnapshot(snapshot());}
    private static void update(){
        if(allMoves(redTurn).isEmpty()){active=false;message=(redTurn?"Black":"Red")+" wins!";return;}
        message=(redTurn?"RED":"BLACK")+" TO MOVE"+(multiplayer?(redTurn==localRed()?" • YOUR TURN":" • OPPONENT'S TURN"):"");
    }
    public static synchronized void restart(){if(multiplayer){if(PartyGamesRelayClient.isHost())startMultiplayer();}else startSolo();}
}