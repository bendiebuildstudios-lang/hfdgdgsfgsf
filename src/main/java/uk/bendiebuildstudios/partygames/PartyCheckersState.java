package uk.bendiebuildstudios.partygames;

import java.util.*;

/** American checkers with mandatory captures, kings, multi-jumps and party sync. */
public final class PartyCheckersState {
    private PartyCheckersState() {}
    private static final String START=".b.b.b.b"+"b.b.b.b."+".b.b.b.b"+"........"+"........"+".r.r.r.r"+"r.r.r.r."+".r.r.r.r";
    private static char[] board=START.toCharArray();
    private static boolean active,multiplayer,redTurn=true;
    private static int forcedFrom=-1;
    private static String message="Red to move";
    private static final Random random=new Random();
    private record Move(int from,int to,int captured) {}
    public static synchronized boolean active(){return active;}
    public static synchronized boolean multiplayer(){return multiplayer;}
    public static synchronized String message(){return message;}
    public static synchronized boolean localRed(){return !multiplayer||PartyGamesRelayClient.isHost();}
    public static synchronized String snapshot(){return new String(board)+(redTurn?"R":"B");}
    public static synchronized void startSolo(){board=START.toCharArray();active=true;multiplayer=false;redTurn=true;forcedFrom=-1;update();}
    public static synchronized void startMultiplayer(){if(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())return;board=START.toCharArray();active=true;multiplayer=true;redTurn=true;forcedFrom=-1;update();publish();}
    public static synchronized void stop(){active=false;multiplayer=false;forcedFrom=-1;}
    public static synchronized String pieceAt(int s){return s>=0&&s<64?Character.toString(board[s]):".";}
    public static synchronized boolean canSelect(int s){return active&&canMoveTurn()&&s>=0&&s<64&&isOwn(board[s])&&!movesFrom(s).isEmpty();}
    public static synchronized boolean canMove(int from,int to){return active&&canMoveTurn()&&movesFrom(from).stream().anyMatch(m->m.to()==to);}
    private static boolean canMoveTurn(){return multiplayer?PartyGamesRelayClient.isHost()==redTurn:redTurn;}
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
        return captures.isEmpty()?normal:captures;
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
        apply(m);
        if(multiplayer){if(PartyGamesRelayClient.isHost())publish();else PartyGamesRelayClient.sendCheckersAction(from+":"+to);}
        else if(active&&!redTurn)runBot();
    }
    private static void runBot(){
        int safety=0;
        while(active&&!redTurn&&safety++<12){
            List<Move> options=allMoves(false);if(options.isEmpty()){update();return;}
            List<Move> captures=options.stream().filter(m->m.captured()>=0).toList();
            List<Move> pool=captures.isEmpty()?options:captures;
            Move chosen=pool.get(random.nextInt(pool.size()));apply(chosen);
            if(forcedFrom<0)return;
        }
    }
    private static void apply(Move m){
        char p=board[m.from()];boolean moverRed=isRed(p);
        board[m.from()]='.';board[m.to()]=p;if(m.captured()>=0)board[m.captured()]='.';
        if(p=='r'&&row(m.to())==0)board[m.to()]='R';
        if(p=='b'&&row(m.to())==7)board[m.to()]='B';
        if(m.captured()>=0&&!king(board[m.to()])){
            boolean more=movesFromRaw(m.to()).stream().anyMatch(v->v.captured()>=0);
            if(more){forcedFrom=m.to();redTurn=moverRed;message=(moverRed?"Red":"Black")+" must continue jumping";return;}
        }
        forcedFrom=-1;redTurn=!moverRed;update();
    }
    public static synchronized void receiveRemoteAction(String actor,String value){
        if(!active||!multiplayer||!PartyGamesRelayClient.isHost()||redTurn)return;
        if(PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)&&!p.host()))return;
        String[] a=value.split(":");if(a.length!=2)return;
        try{int from=Integer.parseInt(a[0]),to=Integer.parseInt(a[1]);Move m=movesFrom(from).stream().filter(v->v.to()==to).findFirst().orElse(null);if(m==null)return;apply(m);publish();}
        catch(NumberFormatException ignored){}
    }
    public static synchronized void applyRemoteSnapshot(String data){
        if(data==null||data.length()!=65)return;
        board=data.substring(0,64).toCharArray();redTurn=data.charAt(64)=='R';forcedFrom=-1;active=true;multiplayer=true;update();
    }
    private static void publish(){PartyGamesRelayClient.publishCheckersSnapshot(snapshot());}
    private static void update(){
        if(allMoves(redTurn).isEmpty()){active=false;message=(redTurn?"Black":"Red")+" wins!";return;}
        message=(redTurn?"RED":"BLACK")+" TO MOVE"+(multiplayer?(redTurn==localRed()?" • YOUR TURN":" • OPPONENT'S TURN"):"");
    }
    public static synchronized void restart(){if(multiplayer){if(PartyGamesRelayClient.isHost())startMultiplayer();}else startSolo();}
}