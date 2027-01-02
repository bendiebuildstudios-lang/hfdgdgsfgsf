package uk.bendiebuildstudios.partygames;
import java.util.*;
public final class FortniteArcadeCardsSmoke {
    static void check(boolean value,String why){if(!value)throw new AssertionError(why);}
    public static void main(String[] args){
        var s=new FortniteArcadeCardsRules.Solitaire(10);var cards=new HashSet<Integer>();
        for(var col:s.columns)cards.addAll(col);cards.addAll(s.stock);check(cards.size()==52&&s.stock.size()==24,"52 unique cards, stock 24");
        for(int i=0;i<7;i++)check(s.columns.get(i).size()==i+1&&s.faceUp[i]==i,"seven correct columns");
        check(FortniteArcadeCardsRules.rank(s.columns.get(6).getLast())==13,"visible king");
        s.columns.get(0).clear();s.columns.get(1).clear();s.columns.get(1).addAll(List.of(12,37,10));s.faceUp[1]=0;
        check(s.tableau(1,0,0),"king and alternating descending valid stack");
        check(!s.tableau(0,1,1),"non-king cannot enter empty column");
        s.columns.get(3).clear();s.columns.get(3).add(0);s.faceUp[3]=0;check(s.tableauFoundation(3,0,0)&&s.foundation[0]==1,"Ace foundation");
        s.columns.get(3).add(2);check(!s.tableauFoundation(3,0,0),"foundation cannot skip rank");
        int stock=s.stock.size();check(s.draw()&&s.stock.size()==stock-1&&s.waste.size()==1,"stock draws");
        var u=new FortniteArcadeCardsRules.Uno(0,20);check(u.deck.size()+u.discard.size()+u.hands.stream().mapToInt(List::size).sum()==108,"full UNO deck");
        for(var hand:u.hands)check(hand.size()==7,"four players receive seven");
        u.discard.clear();u.discard.add(0);u.color=0;u.hands.get(0).clear();u.hands.get(0).addAll(List.of(20,1,91));
        check(u.legal(0,20)&&u.legal(0,1)&&!u.legal(0,91),"same rank/color and restricted +4");
        check(FortniteArcadeCardsRules.unoName(0,20).equals("MARIO"),"hidden rank themed across colors");
        u.hands.get(0).clear();u.hands.get(0).addAll(List.of(11,5));check(u.callUno()&&u.playerCard(0)&&u.turn==3&&u.direction==-1&&!u.unoPending,"reverse and UNO call");
        u.turn=0;u.hands.get(0).clear();u.hands.get(0).addAll(List.of(90,5));check(u.playerCard(0)&&u.wildIndex>=0&&u.choose(2)&&u.color==2,"wild chooses active color");
        var t=new FortniteArcadeCardsRules.Trumps(0,30);check(t.total()==26&&t.human.size()==13&&t.bot.size()==13,"26 split cards");
        t.human.clear();t.bot.clear();var same=new int[]{50,50,50,50,50};t.human.add(new FortniteArcadeCardsRules.TrumpCard("A",same,0));t.bot.add(new FortniteArcadeCardsRules.TrumpCard("B",same,1));t.human.add(new FortniteArcadeCardsRules.TrumpCard("C",new int[]{99,99,99,99,99},2));t.bot.add(new FortniteArcadeCardsRules.TrumpCard("D",new int[]{1,1,1,1,1},3));
        check(t.choose(0)&&t.reveal.winner()==-1,"tie");t.finishReveal();check(t.pot.size()==2&&t.chooser==0&&t.total()==4,"tie pot carried");
        check(t.choose(0)&&t.reveal.winner()==0,"higher wins");t.finishReveal();check(t.winner==0&&t.human.size()==4&&t.pot.isEmpty(),"winner collects all cards");
        check(FortniteArcadeCardsRules.trumpsDeck(1).size()==26&&FortniteArcadeCardsRules.THEMES.length==9,"all themes present");
        System.out.println("Fortnite Solitaire, themed UNO and Top Trumps smoke passed");
    }
}
