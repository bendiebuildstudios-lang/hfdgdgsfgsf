package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class HangmanSessionSmoke{
    private static int checks;
    private static void check(boolean b){checks++;if(!b)throw new AssertionError("case "+checks);}
    private static double[] world(int r,double x,double z){return switch(r){case 0->new double[]{x,z};case 1->new double[]{z,-x};case 2->new double[]{-x,-z};case 3->new double[]{-z,x};default->throw new IllegalArgumentException();};}
    private static double hit(int r,int misses,double x,double y,double z,double dx,double dy,double dz,double reach){
        double[] p=world(r,x,z),v=world(r,dx,dz);
        return HangmanSessionPolicy.displayHit(12,66.5,-10,r,misses,12.5+p[0],66.518+y,-9.5+p[1],v[0],dy,v[1],reach);
    }
    public static void main(String[] args){
        Map<String,Integer> roster=new LinkedHashMap<>();Set<String> withdrawn=new HashSet<>();
        check(HangmanSessionPolicy.reconcileScores(roster,List.of("guest"),"host",withdrawn));
        check(roster.keySet().equals(new LinkedHashSet<>(List.of("host","guest"))));
        check(!HangmanSessionPolicy.reconcileScores(roster,List.of("guest"),"host",withdrawn));
        check(HangmanSessionPolicy.nextTurn(roster,"","").equals("host"));
        check(HangmanSessionPolicy.nextTurn(roster,"","host").equals("guest"));
        check(HangmanSessionPolicy.nextTurn(roster,"","guest").equals("host"));
        check(HangmanSessionPolicy.nextTurn(roster,"host","").equals("guest"));
        check(HangmanSessionPolicy.nextTurn(roster,"host","guest").equals("guest"));
        check(!HangmanSessionPolicy.canGuess("host","guest","host",roster,true));
        check(HangmanSessionPolicy.canGuess("guest","guest","host",roster,true));
        check(!HangmanSessionPolicy.canGuess("guest","guest","host",roster,false));
        roster.put("guest",7);
        check(HangmanSessionPolicy.reconcileScores(roster,List.of("host","guest","new"),"host",withdrawn));
        check(roster.get("guest")==7&&roster.get("new")==0);
        check(HangmanSessionPolicy.nextTurn(roster,"host","guest").equals("new"));
        withdrawn.add("guest");
        check(HangmanSessionPolicy.reconcileScores(roster,List.of("host","guest","new"),"host",withdrawn));
        check(!roster.containsKey("guest"));
        check(HangmanSessionPolicy.reconcileScores(roster,List.of("guest"),"host",withdrawn));
        check(HangmanSessionPolicy.nextTurn(roster,"host","").isEmpty());
        check(roster.containsKey("host"));
        check(HangmanSessionPolicy.protectSolo(true,false,true));check(!HangmanSessionPolicy.protectSolo(true,false,false));
        check(HangmanSessionPolicy.keepaliveDue(1600,0));check(!HangmanSessionPolicy.keepaliveDue(1599,0));
        check(HangmanSessionPolicy.guessTimedOut(2600,0));check(!HangmanSessionPolicy.guessTimedOut(2599,0));
        check(HangmanSessionPolicy.secret("  dog ").equals("DOG"));
        check(HangmanSessionPolicy.secret("do").isEmpty());check(HangmanSessionPolicy.secret("a-b").isEmpty());
        check(HangmanSessionPolicy.theme("Animals","DOG").equals("Animals"));
        check(HangmanSessionPolicy.theme("big dog","DOG").isEmpty());
        check(HangmanSessionPolicy.theme("Animals\nSECRET","DOG").isEmpty());
        check(HangmanSessionPolicy.theme("","DOG").equals("Custom"));
        var rules=new HangmanRound(new HangmanRound.Word("DOG","Animals"));
        check(rules.masked().equals("___"));
        check(rules.guess("D").accepted());check(rules.masked().equals("D__"));
        check(!rules.guess("D").accepted());check(rules.guess("X").accepted());check(rules.wrong()==1);
        check(rules.guess("DOG").accepted());check(rules.won()&&rules.finished());check(rules.masked().equals("DOG"));
        var lose=new HangmanRound(new HangmanRound.Word("DOG","Animals"));
        for(String v:List.of("A","B","C","E","F","H"))check(lose.guess(v).accepted());
        check(lose.finished()&&!lose.won()&&lose.wrong()==6&&lose.masked().equals("DOG"));
        for(int r=0;r<4;r++){
            check(Double.isFinite(hit(r,0,0,.25,2,0,0,-1,4.5))); // slab base
            check(Double.isFinite(hit(r,0,-1,2,2,0,0,-1,4.5))); // post
            check(!Double.isFinite(hit(r,0,.68,3.6,2,0,0,-1,4.5))); // no head before first miss
            check(Double.isFinite(hit(r,1,.68,3.6,2,0,0,-1,4.5))); // head appears
            check(!Double.isFinite(hit(r,1,.68,3.6,2,0,0,-1,1))); // occlusion/reach
            check(!Double.isFinite(hit(r,6,2.5,2,2,0,0,-1,4.5))); // no inflated empty click box
        }
        System.out.println("Hangman session smoke passed: "+checks+" checks.");
    }
}
