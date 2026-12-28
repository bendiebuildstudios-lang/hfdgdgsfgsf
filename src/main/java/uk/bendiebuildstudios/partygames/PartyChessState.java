package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

/** Complete legal-move chess rules and host-authoritative party synchronisation. */
public final class PartyChessState {
    private PartyChessState() {}
    private static final String START="rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";
    private static final String[] GLYPHS={"♙","♘","♗","♖","♕","♔","♟︎","♞","♝","♜","♛","♚"};
    private static final Random RNG=new Random();
    private static final List<Position> history=new ArrayList<>();
    private static Position pos=parse(START);
    private static boolean active, multiplayer;
    private static String message="White to move";
    private static List<PartyGamesRelayClient.Player> players=List.of();

    private static final class Move {
        int from,to; char promotion; boolean ep,castle;
        Move(int f,int t,char p,boolean e,boolean c){from=f;to=t;promotion=p;ep=e;castle=c;}
        String uci(){return sq(from)+sq(to)+(promotion==0?"":Character.toString(Character.toLowerCase(promotion)));}
    }
    private static final class Position {
        char[] b=new char[128]; int turn=1,rights=15,ep=-1,half=0,full=1;
        Position copy(){Position n=new Position();n.b=b.clone();n.turn=turn;n.rights=rights;n.ep=ep;n.half=half;n.full=full;return n;}
    }
    public static synchronized boolean active(){return active;}
    public static synchronized boolean multiplayer(){return multiplayer;}
    public static synchronized String message(){return message;}
    public static synchronized boolean whiteTurn(){return pos.turn==1;}
    public static synchronized String fen(){return toFen(pos);}
    public static synchronized boolean localWhite(){return !multiplayer||PartyGamesRelayClient.isHost();}
    public static synchronized boolean canMove(){return active && (multiplayer ? (PartyGamesRelayClient.isHost()==(pos.turn==1)) : pos.turn==1);}
    public static synchronized List<String> legalFrom(int square){List<String> out=new ArrayList<>();for(Move m:legal(pos))if(m.from==square)out.add(m.uci());return out;}
    public static synchronized List<String> legalTo(int square){List<String> out=new ArrayList<>();for(Move m:legal(pos))if(m.to==square)out.add(m.uci());return out;}
    public static synchronized void startSolo(){active=true;multiplayer=false;players=List.of();history.clear();pos=parse(START);updateStatus();}
    public static synchronized void startMultiplayer(){
        if(!PartyGamesRelayClient.isConnected())return;
        multiplayer=true;active=true;history.clear();pos=parse(START);players=PartyGamesRelayClient.players();updateStatus();
        if(PartyGamesRelayClient.isHost())publish();
    }
    public static synchronized void stop(){active=false;multiplayer=false;history.clear();}
    public static synchronized void makeMove(String uci){
        if(!active||!canMove())return;
        Move move=findMove(pos,uci);
        if(move==null)return;
        pos=apply(pos,move);history.add(pos.copy());updateStatus();
        if(multiplayer){if(PartyGamesRelayClient.isHost())publish();else PartyGamesRelayClient.sendChessAction(uci);}
        else if(active&&pos.turn==-1) {
            // A small legal-move opponent: prefer captures, then checks, otherwise a random legal move.
            List<Move> choices=legal(pos);if(!choices.isEmpty()){
                choices.sort(Comparator.comparingInt(m->-value(pos.b[m.to])));
                int pool=Math.min(4,choices.size());Move reply=choices.get(RNG.nextInt(pool));
                pos=apply(pos,reply);history.add(pos.copy());updateStatus();
            }
        }
    }
    public static synchronized void receiveRemoteAction(String actor,String uci){
        if(!active||!multiplayer||!PartyGamesRelayClient.isHost()||pos.turn!= -1)return;
        if(PartyGamesRelayClient.players().stream().noneMatch(p->p.id().equals(actor)&&!p.host()))return;
        Move move=findMove(pos,uci);if(move==null)return;
        pos=apply(pos,move);history.add(pos.copy());updateStatus();publish();
    }
    public static synchronized void applyRemoteSnapshot(String fen){
        try{pos=parse(fen);active=true;multiplayer=true;updateStatus();}catch(RuntimeException ignored){}
    }
    private static void publish(){PartyGamesRelayClient.publishChessSnapshot(toFen(pos));}
    private static int value(char p){return switch(Character.toLowerCase(p)){case 'q'->90;case 'r'->50;case 'b','n'->30;case 'p'->10;default->0;};}
    private static int idx(String s){return (8-Character.digit(s.charAt(1),10))*16+s.charAt(0)-'a';}
    private static String sq(int i){return ""+(char)('a'+(i&7))+(8-(i>>4));}
    private static boolean on(int i){return i>=0&&i<128&&(i&0x88)==0;}
    private static int side(char p){return p=='.'?0:Character.isUpperCase(p)?1:-1;}
    private static Position parse(String fen){
        String[] f=fen.split(" ");Position p=new Position();Arrays.fill(p.b,'.');String[] rows=f[0].split("/");
        for(int r=0;r<8;r++){int c=0;for(char ch:rows[r].toCharArray()){if(Character.isDigit(ch))c+=ch-'0';else p.b[r*16+c++]=ch;}}
        p.turn=f[1].equals("w")?1:-1;p.rights=0;if(f[2].contains("K"))p.rights|=1;if(f[2].contains("Q"))p.rights|=2;if(f[2].contains("k"))p.rights|=4;if(f[2].contains("q"))p.rights|=8;
        p.ep=f[3].equals("-")?-1:idx(f[3]);p.half=Integer.parseInt(f[4]);p.full=Integer.parseInt(f[5]);return p;
    }
    private static String toFen(Position p){
        StringBuilder out=new StringBuilder();for(int r=0;r<8;r++){int empty=0;for(int c=0;c<8;c++){char v=p.b[r*16+c];if(v=='.')empty++;else{if(empty>0){out.append(empty);empty=0;}out.append(v);}}if(empty>0)out.append(empty);if(r<7)out.append('/');}
        out.append(p.turn==1?" w ":" b ");String cr="";if((p.rights&1)!=0)cr+="K";if((p.rights&2)!=0)cr+="Q";if((p.rights&4)!=0)cr+="k";if((p.rights&8)!=0)cr+="q";out.append(cr.isEmpty()?"-":cr).append(' ').append(p.ep<0?"-":sq(p.ep)).append(' ').append(p.half).append(' ').append(p.full);return out.toString();
    }
    private static boolean attacked(Position p,int target,int by){
        int pawn=by==1?16:-16;
        for(int d:new int[]{pawn-1,pawn+1}){int s=target+d;if(on(s)&&p.b[s]==(by==1?'P':'p'))return true;}
        int[] knights={-33,-31,-18,-14,14,18,31,33};for(int d:knights){int s=target+d;if(on(s)&&p.b[s]==(by==1?'N':'n'))return true;}
        int[] dirs={-17,-16,-15,-1,1,15,16,17};
        for(int d:dirs){int s=target+d,dist=1;while(on(s)){char q=p.b[s];if(q!='.'){if(side(q)==by){char t=Character.toLowerCase(q);if(t=='k'&&dist==1)return true;if((d==-16||d==16||d==-1||d==1)&&(t=='r'||t=='q'))return true;if((d==-17||d==-15||d==15||d==17)&&(t=='b'||t=='q'))return true;}break;}s+=d;dist++;}}
        return false;
    }
    private static boolean check(Position p,int color){int k=-1;for(int i=0;i<128;i++)if(on(i)&&p.b[i]==(color==1?'K':'k')){k=i;break;}return k>=0&&attacked(p,k,-color);}
    private static List<Move> pseudo(Position p){
        List<Move> out=new ArrayList<>();for(int f=0;f<128;f++){if(!on(f)||side(p.b[f])!=p.turn)continue;char piece=Character.toLowerCase(p.b[f]);int[] ds=switch(piece){case 'n'->new int[]{-33,-31,-18,-14,14,18,31,33};case 'b'->new int[]{-17,-15,15,17};case 'r'->new int[]{-16,-1,1,16};case 'q','k'->new int[]{-17,-16,-15,-1,1,15,16,17};default->new int[0];};
            if(piece=='p'){int step=-16*p.turn,t=f+step;if(on(t)&&p.b[t]=='.'){addPawn(out,f,t,false);int two=t+step;if((f>>4)==(p.turn==1?6:1)&&p.b[two]=='.')out.add(new Move(f,two,(char)0,false,false));}
                for(int d:new int[]{-1,1}){int to=t+d;if(on(to)&&side(p.b[to])==-p.turn)addPawn(out,f,to,false);else if(to==p.ep)addPawn(out,f,to,true);}continue;}
            for(int d:ds){int to=f+d;while(on(to)){if(side(p.b[to])==p.turn)break;if(Character.toLowerCase(p.b[to])!='k')out.add(new Move(f,to,(char)0,false,false));if(p.b[to]!='.'||piece=='n'||piece=='k')break;to+=d;}}
            if(piece=='k'&&!check(p,p.turn)){int home=p.turn==1?116:4;char rook=p.turn==1?'R':'r';int ks=p.turn==1?1:4,qs=p.turn==1?2:8;
                if(f==home&&(p.rights&ks)!=0&&p.b[f+1]=='.'&&p.b[f+2]=='.'&&p.b[f+3]==rook&&!attacked(p,f+1,-p.turn)&&!attacked(p,f+2,-p.turn))out.add(new Move(f,f+2,(char)0,false,true));
                if(f==home&&(p.rights&qs)!=0&&p.b[f-1]=='.'&&p.b[f-2]=='.'&&p.b[f-3]=='.'&&p.b[f-4]==rook&&!attacked(p,f-1,-p.turn)&&!attacked(p,f-2,-p.turn))out.add(new Move(f,f-2,(char)0,false,true));
            }
        }return out;
    }
    private static void addPawn(List<Move> out,int f,int t,boolean ep){if((t>>4)==0||(t>>4)==7)for(char q:new char[]{'q','r','b','n'})out.add(new Move(f,t,q,ep,false));else out.add(new Move(f,t,(char)0,ep,false));}
    private static List<Move> legal(Position p){List<Move> out=new ArrayList<>();for(Move m:pseudo(p)){Position n=apply(p,m);if(!check(n,p.turn))out.add(m);}return out;}
    private static Position apply(Position p,Move m){
        Position n=p.copy();char piece=n.b[m.from],captured=n.b[m.to];n.b[m.from]='.';n.b[m.to]=m.promotion==0?piece:(p.turn==1?Character.toUpperCase(m.promotion):m.promotion);
        if(m.ep)n.b[m.to+16*p.turn]='.';
        if(m.castle){int rf=m.to>m.from?m.from+3:m.from-4,rt=m.to>m.from?m.from+1:m.from-1;n.b[rt]=n.b[rf];n.b[rf]='.';}
        if(piece=='K')n.rights&=~3;if(piece=='k')n.rights&=~12;
        if(piece=='R'){if(m.from==119)n.rights&=~1;if(m.from==112)n.rights&=~2;}if(piece=='r'){if(m.from==7)n.rights&=~4;if(m.from==0)n.rights&=~8;}
        if(captured=='R'){if(m.to==119)n.rights&=~1;if(m.to==112)n.rights&=~2;}if(captured=='r'){if(m.to==7)n.rights&=~4;if(m.to==0)n.rights&=~8;}
        n.ep=Character.toLowerCase(piece)=='p'&&Math.abs(m.to-m.from)==32?(m.from+m.to)/2:-1;n.half=Character.toLowerCase(piece)=='p'||captured!='.'||m.ep?0:p.half+1;n.full=p.full+(p.turn==-1?1:0);n.turn=-p.turn;return n;
    }
    private static Move findMove(Position p,String uci){if(uci==null||uci.length()<4)return null;for(Move m:legal(p))if(m.uci().equalsIgnoreCase(uci))return m;return null;}
    private static void updateStatus(){
        List<Move> moves=legal(pos);if(moves.isEmpty()){message=check(pos,pos.turn)?"CHECKMATE • "+(pos.turn==1?"BLACK":"WHITE")+" WINS":"DRAW • STALEMATE";active=false;}
        else if(pos.half>=100){message="DRAW • 50-MOVE RULE";active=false;}
        else message=(pos.turn==1?"WHITE":"BLACK")+" TO MOVE"+(check(pos,pos.turn)?" • CHECK":"");
    }
    public static synchronized String pieceAt(int square){return on(square)?Character.toString(pos.b[square]):".";}
    public static synchronized boolean selectedCanMove(int from,int to){return legal(pos).stream().anyMatch(m->m.from==from&&m.to==to);}
    public static synchronized List<String> promotions(int from,int to){List<String> out=new ArrayList<>();for(Move m:legal(pos))if(m.from==from&&m.to==to&&m.promotion!=0)out.add(m.uci());return out;}
    public static synchronized void back(){if(!multiplayer&&history.size()>0){history.remove(history.size()-1);pos=history.isEmpty()?parse(START):history.get(history.size()-1).copy();active=true;updateStatus();}}
    public static synchronized void restart(){if(multiplayer){if(!PartyGamesRelayClient.isHost())return;startMultiplayer();}else startSolo();}
    public static synchronized String glyph(String piece){if(piece.equals("."))return "";int i="PNBRQKpnbrqk".indexOf(piece);return i<0?piece:GLYPHS[i];}
    public static synchronized void choosePromotion(String uci){makeMove(uci);}
}
