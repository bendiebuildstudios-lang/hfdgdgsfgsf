package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;

/** American checkers rules with a local bot and host-authoritative party play. */
public final class PartyCheckersState {
    private PartyCheckersState(){}
    private static final String START="........................bbbbbbbb........rrrrrrrr........................";
    private static char[] board=START.toCharArray();
    private static boolean active,multiplayer,redTurn=true;
    private static String message="Red to move";
    private static final Random random=new Random();
    private record Move(int from,int to,int captured){}
    public static synchronized boolean active(){return active;}
    public static synchronized boolean multiplayer(){return multiplayer;}
    public static synchronized String message(){return message;}
    public static synchronized boolean localRed(){return !multiplayer||PartyGamesRelayClient.isHost();}
    public static synchronized String snapshot(){return new String(board)+(redTurn?"R":"B");}
    public static synchronized void startSolo(){board=START.toCharArray();active=true;multiplayer=false;redTurn=true;message="Your turn • Red";update();}
    public static synchronized void startMultiplayer(){if(!PartyGamesRelayClient.isConnected()||!PartyGamesRelayClient.isHost())return;board=START.toCharArray();active=true;multiplayer=true;redTurn=true;message="Red to move";publish();}
    public static synchronized void stop(){active=false;multiplayer=false;}
    public static synchronized String pieceAt(int s){return s>=0&&s<64?Character.toString(board[s]):".";}
    public static synchronized boolean canSelect(int s){return active&&canMove()&&isOwn(board[s])&&!movesFrom(s).isEmpty();}
    public static synchronized boolean canMove(int from,int to){return active&&canMove()&&movesFrom(from).stream().anyMatch(m->m.to==to);}
    private static boolean canMove(){return multiplayer?PartyGamesRelayClient.isHost()==redTurn:redTurn;}
    private static boolean isOwn(char p){return p!='.'&&(Character.isUpperCase(p)==redTurn);}
    private static int row(int s){return s/8;} private static int col(int s){return s%8;}
    private static boolean inside(int r,int c){return r>=0&&r<8&&c>=0&&c<8;}
    private static List<Move> allMoves(boolean red){
        List<Move> result=new ArrayList<>(),captures=new ArrayList<>();
        for(int s=0;s<64;s++)if(board[s]!='.'&&(Character.isUpperCase(board[s])==red)){
            List<Move> ms=movesFromRaw(s);for(Move m:ms)(m.captured>=0?captures:result).add(m);
        }
        return captures.isEmpty()?result:captures;
    }
    private static List<Move> movesFrom(int s){
        if(s<0||s>=64)return List.of();
        List<Move> all=allMoves(redTurn);return all.stream().filter(m->m.from==s).toList();
    }
    private static List<Move> movesFromRaw(int s){
        char p=board[s];if(p=='.')return List.of();boolean red=Character.isUpperCase(p),king=Character.isUpperCase(p)&&p=='R'||p=='B';
        // Red moves upward; black moves downward. Kings move both ways.
        int[] dirs=king?new int[]{-1,1}:new int[]{red?-1:1};
        List<Move> out=new ArrayList<>();
        for(int dr:dirs)for(int dc:new int[]{-1,1}){
            int r=row(s)+dr,c=col(s)+dc;if(!inside(r,c))continue;int t=r*8+c;
            if(board[t]=='.')out.add(new Move(s,t,-1));
            else if(Character.isUpperCase(board[t])!=red){int rr=r+dr,cc=c+dc;if(inside(rr,cc)&&board[rr*8+cc]=='.')out.add(new Move(s,rr*8+cc,t));}
        }
        return out;
    }
    public static synchronized void move(int from,int to){
        if(!canMove())return;Move m=movesFrom(from).stream().filter(v->v.to==to).findFirst().orElse(null);if(m==null)return;
        apply(m);if(multiplayer){if(PartyGamesRelayClient.isHost())publish();else PartyGamesRelayClient.sendCheckersAction(from+":"+to);}
        else if(active&&!redTurn){List<Move> bot=allMoves(false);if(!bot.isEmpty()){bot.sort(Comparator.comparingInt(v->v.captured>=0?0:1));apply(bot.get(random.nextInt(Math.min(4,bot.size()))));}}
    }
    private static void apply(Move m){
        char p=board[m.from];board[m.from]='.';board[m.to]=p;if(m.captured>=0)board[m.captured]='.';
        int r=row(m.to);if(p=='r'&&r==0)board[m.to]='R';if(p=='b'&&r==7)board[m.to]='B';
        redTurn=!redTurn;update();
        if(active&&m.captured>=0&&!isKing(board[m.to])&&!movesFromRaw(m.to).isEmpty()){
            boolean more=movesFromRaw(m.to).stream().anyMatch(v->v.captured>=0);
            if(more){redTurn=!redTurn;message=(Character.isUpperCase(board[m.to])?"Red":"Black")+" must continue jumping";return;}
        }
    }
    private static boolean isKing(char p){return p=='R'||p=='B';}
    public static synchronized void receiveRemoteAction(String actor,String value){
        if(!active||!multiplayer||!PartyGamesRelayClient.isHost()||redTurn)return;
        if(PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)&&!p.host()))return;
        String[] a=value.split(":");if(a.length!=2)return;try{int from=Integer.parseInt(a[0]),to=Integer.parseInt(a[1]);Move m=movesFrom(from).stream().filter(v->v.to==to).findFirst().orElse(null);if(m==null)return;apply(m);publish();}catch(NumberFormatException ignored){}
    }
    public static synchronized void applyRemoteSnapshot(String data){
        if(data==null||data.length()!=65)return;board=data.substring(0,64).toCharArray();redTurn=data.charAt(64)=='R';active=true;multiplayer=true;update();
    }
    private static void publish(){PartyGamesRelayClient.publishCheckersSnapshot(snapshot());}
    private static void update(){
        List<Move> moves=allMoves(redTurn);if(moves.isEmpty()){active=false;message=(redTurn?"Black":"Red")+" wins!";return;}
        message=(redTurn?"RED":"BLACK")+" TO MOVE"+(multiplayer?(redTurn==localRed()?" • YOUR TURN":" • OPPONENT'S TURN"):"");
    }
    public static synchronized void restart(){if(multiplayer){if(PartyGamesRelayClient.isHost())startMultiplayer();}else startSolo();}
}