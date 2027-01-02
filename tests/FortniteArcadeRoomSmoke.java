package uk.bendiebuildstudios.partygames;

import java.util.*;

public final class FortniteArcadeRoomSmoke {
    static void check(boolean ok,String label){if(!ok)throw new AssertionError(label);}
    static long advance(FortniteArcadeRoomGame g,long t,FortniteArcadeRoomGame.Phase p){for(int i=0;i<12000&&g.phase!=p&&!g.ended();i++){t+=120;g.tick(t);}check(g.phase==p,"phase "+p+" for game "+g.id+" got "+g.phase);return t;}
    static void seats(FortniteArcadeRoomGame g){check(g.seats.size()==g.aliveCount()-1,"one fewer seat than players");Set<Integer> unique=new HashSet<>();for(var s:g.seats)check(unique.add(s.cell()),"no overlapping seats");}
    static void chairs(){
        var g=new FortniteArcadeRoomGame(67,23);g.start(0);check(g.count==12&&g.shown==0,"12 contestants progressive chairs");seats(g);
        long t=advance(g,0,FortniteArcadeRoomGame.Phase.MUSIC);check(g.shown==11,"11 chairs before music");
        int c=g.cells[0];g.move(1,0);check(FortniteArcadeRoomGame.distance(c,g.cells[0])<=1,"keyboard step bounded");g.action(t);check(g.seated[0]<0,"cannot sit during music");
        t=advance(g,t,FortniteArcadeRoomGame.Phase.RACE);g.cells[0]=g.seats.get(0).cell();g.action(t);check(g.seated[0]==0&&g.owner[0]==0,"space claims near free chair");
        t=advance(g,t,FortniteArcadeRoomGame.Phase.ROUND_END);check(g.aliveCount()==11&&g.alive[0],"exactly one standing player eliminated");
        t=advance(g,t,FortniteArcadeRoomGame.Phase.PLACING);seats(g);
        // No player input: the bots continue until a single winner remains.
        t=advance(g,t,FortniteArcadeRoomGame.Phase.RESULT);check(g.aliveCount()==1,"spectator rounds converge");
    }
    static void furni(){
        var g=new FortniteArcadeRoomGame(68,44);g.start(0);check(g.count==16&&g.lobbyCount==1,"16 player lobby");
        long t=advance(g,0,FortniteArcadeRoomGame.Phase.GATE);check(g.lobbyCount==16,"gate opens at 16");
        t=advance(g,t,FortniteArcadeRoomGame.Phase.RACE);seats(g);check(g.shown==15,"15 seat positions shown");
        for(int i=1;i<g.seats.size();i++)if(g.seats.get(i).group()==g.seats.get(i-1).group())check(g.seats.get(i).cell()==g.seats.get(i-1).cell()+1,"double chair places adjacent seats");
        int target=g.seats.get(0).cell();g.clickCell(target,t);int[] before=g.cells.clone();g.tick(t+120);
        for(int i=0;i<g.count;i++)check(FortniteArcadeRoomGame.distance(before[i],g.cells[i])<=1,"same one tile step for players and bots");
        t=advance(g,t+120,FortniteArcadeRoomGame.Phase.RESULT);check(g.aliveCount()==1,"furni spectator converges");
    }
    static void dice(){
        var g=new FortniteArcadeRoomGame(69,99);g.start(0);check(g.seats.size()==12&&g.shown==12,"12 fixed seats");
        Set<Integer> rows=new HashSet<>();for(var s:g.seats)rows.add(FortniteArcadeRoomGame.y(s.cell()));check(rows.size()==4,"4 rows of 3");
        long t=advance(g,0,FortniteArcadeRoomGame.Phase.TURN);check(g.turn==0&&g.hostRoll>=1&&g.hostRoll<=6,"host rolled, player turn");
        g.action(t);t=advance(g,t,FortniteArcadeRoomGame.Phase.ROUND_END);check(g.roll>=1&&g.roll<=6,"independent die result");
        check(g.alive[0]==(g.roll!=g.hostRoll),"matching host eliminates");
        for(int i=0;i<12000&&!g.ended();i++){t+=120;if(g.phase==FortniteArcadeRoomGame.Phase.TURN&&g.turn==0)g.action(t);g.tick(t);}
        check(g.ended()&&g.aliveCount()==1,"dice keeps running after elimination until winner");
    }
    static void fridge(){
        Set<Integer> seen=new HashSet<>();
        for(int seed=0;seed<100&&seen.size()<3;seed++){
            var g=new FortniteArcadeRoomGame(70,seed);g.start(0);check(g.turn==0&&g.seats.size()==12,"fridge starts with player first");
            g.action(0);check(g.phase==FortniteArcadeRoomGame.Phase.TURN,"cannot open from chair");
            for(int i=0;i<12;i++)g.move(-1,0);for(int i=0;i<7;i++)g.move(0,1);g.action(100);check(g.phase==FortniteArcadeRoomGame.Phase.ITEM,"fridge interaction bottom left");
            g.tick(450);seen.add(g.item);
            if(g.item==1)check(!g.alive[0],"carrot eliminates");
            if(g.item==3)check(g.alive[0]&&g.seated[0]==0,"soda returns to chair");
            if(g.item==2){check(g.phase==FortniteArcadeRoomGame.Phase.CHOOSE,"ice cream asks for kick target");g.clickCell(g.cells[1],450);check(!g.alive[1]&&g.alive[0],"clicking live bot eliminates it");}
        }
        check(seen.size()==3,"all three fridge outcomes reachable");
    }
    public static void main(String[] args){chairs();furni();dice();fridge();System.out.println("Fortnite arcade rooms: chairs/furni/dice/fridge state machines passed");}
}
