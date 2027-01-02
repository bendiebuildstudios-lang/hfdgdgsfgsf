package uk.bendiebuildstudios.partygames;
import java.util.*;

/** Pure local rules for Klondike, themed UNO and Top Trumps. */
final class FortniteArcadeCardsRules {
    private FortniteArcadeCardsRules(){}
    static int rank(int c){return c%13+1;}static int suit(int c){return c/13;}
    static boolean red(int c){return suit(c)<2;}
    static final class Solitaire{
        final ArrayList<ArrayList<Integer>> columns=new ArrayList<>();
        final int[] faceUp=new int[7],foundation=new int[4];final ArrayDeque<Integer> stock=new ArrayDeque<>();final ArrayList<Integer> waste=new ArrayList<>();
        int moves;
        Solitaire(long seed){
            var cards=new ArrayList<Integer>();for(int c=0;c<52;c++)cards.add(c);Collections.shuffle(cards,new Random(seed));
            if(rank(cards.get(27))!=13){int k=0;while(rank(cards.get(k))!=13)k++;Collections.swap(cards,k,27);}
            int index=0;for(int i=0;i<7;i++){var col=new ArrayList<Integer>();for(int j=0;j<=i;j++)col.add(cards.get(index++));columns.add(col);faceUp[i]=i;}
            while(index<52)stock.addLast(cards.get(index++));
        }
        int wasteTop(){return waste.isEmpty()?-1:waste.getLast();}
        boolean draw(){if(stock.isEmpty()){if(waste.isEmpty())return false;stock.addAll(waste);waste.clear();}else waste.add(stock.removeFirst());moves++;return true;}
        boolean legalDestination(int c,int to){var dest=columns.get(to);return dest.isEmpty()?rank(c)==13:rank(dest.getLast())==rank(c)+1&&red(dest.getLast())!=red(c);}
        boolean validStack(int from,int index){var col=columns.get(from);if(index<faceUp[from]||index<0||index>=col.size())return false;for(int i=index;i+1<col.size();i++)if(rank(col.get(i))!=rank(col.get(i+1))+1||red(col.get(i))==red(col.get(i+1)))return false;return true;}
        private void expose(int col){faceUp[col]=Math.min(faceUp[col],Math.max(0,columns.get(col).size()-1));}
        boolean tableau(int from,int index,int to){if(from==to||!validStack(from,index))return false;var src=columns.get(from);if(!legalDestination(src.get(index),to))return false;columns.get(to).addAll(new ArrayList<>(src.subList(index,src.size())));src.subList(index,src.size()).clear();expose(from);moves++;return true;}
        boolean wasteTo(int to){int c=wasteTop();if(c<0||!legalDestination(c,to))return false;columns.get(to).add(waste.removeLast());moves++;return true;}
        boolean foundationLegal(int c,int dst){return c>=0&&suit(c)==dst&&rank(c)==foundation[dst]+1;}
        boolean tableauFoundation(int from,int index,int dst){var src=columns.get(from);if(src.isEmpty()||index!=src.size()-1||index<faceUp[from]||!foundationLegal(src.getLast(),dst))return false;src.removeLast();foundation[dst]++;expose(from);moves++;return true;}
        boolean wasteFoundation(int dst){if(!foundationLegal(wasteTop(),dst))return false;waste.removeLast();foundation[dst]++;moves++;return true;}
        boolean foundationTo(int from,int to){if(foundation[from]==0)return false;int c=from*13+foundation[from]-1;if(!legalDestination(c,to))return false;foundation[from]--;columns.get(to).add(c);moves++;return true;}
        int foundationTotal(){return Arrays.stream(foundation).sum();}
        boolean won(){return foundationTotal()==52;}
    }
    static final String[] THEMES={"MARIO","MINECRAFT","FNAF","DISNEY","FOOD","ANIMALS","LOGOS","CARTOONS","HEROES"};
    static final String[][] RANK_NAMES={
        {"MARIO","LUIGI","PEACH","TOAD","YOSHI","BOWSER","GOOMBA","KOOPA","BOO","STAR"},
        {"GRASS","CREEPER","STEVE","SKELETON","ZOMBIE","DIAMOND","TNT","PIG","ENDERMAN","CRAFTING TABLE"},
        {"FREDDY","BONNIE","CHICA","FOXY","GOLDEN FREDDY","PUPPET","MANGLE","SPRINGTRAP","ROXY","MONTY"},
        {"MICKEY","MINNIE","STITCH","DONALD","GOOFY","RAPUNZEL","ELSA","SIMBA","BAYMAX","BUZZ"},
        {"PIZZA","BURGER","FRIES","TACO","DONUT","SUSHI","ICE CREAM","COOKIE","BACON","CAKE"},
        {"COW","PIG","HORSE","DOG","CAT","DUCK","BEAR","FROG","MONKEY","SHARK"},
        {"APPLE","NIKE","XBOX","PLAYSTATION","YOUTUBE","TIKTOK","GOOGLE","AMAZON","LEGO","FORTNITE"},
        {"SPONGE","PATRICK","SCOOBY","TOM","JERRY","BUGS","HOMER","BART","RICK","MORTY"},
        {"WEB HERO","SHIELD HERO","ARMORED HERO","THUNDER HERO","GREEN GIANT","BAT HERO","SUPER HERO","AMAZON WARRIOR","SPEEDSTER","CLAW HERO"}
    };
    static final String[][] ACTION_NAMES={
        {"BOO SKIP","PIPE REVERSE","DOUBLE MUSHROOM","RAINBOW STAR","POWER STAR +4"},
        {"BED SKIP","MINECART TURN","DOUBLE TNT","NETHER PORTAL","ENCHANTED +4"},
        {"POWER OUT","CAMERA FLIP","DOUBLE SCARE","STATIC","NIGHTMARE +4"},
        {"MAGIC SLEEP","MAGIC MIRROR","DOUBLE MAGIC","MAGIC CASTLE","MAGIC +4"},
        {"EMPTY PLATE","TAKEAWAY TURN","DOUBLE ORDER","BUFFET","FEAST +4"},
        {"SLEEPING SLOTH","CHAMELEON","DOUBLE PAW","ZOO","ANIMAL CHAOS +4"},
        {"OFFLINE","REFRESH","DOUBLE LINK","INTERNET","VIRAL +4"},
        {"COMMERCIAL BREAK","REWIND","DOUBLE EPISODE","CARTOON CHAOS","MARATHON +4"},
        {"FREEZE","TIME REVERSE","DOUBLE POWER","MULTIVERSE","SUPER TEAM +4"}
    };
    static int unoColor(int c){return c>=90?-1:c/20;}
    static int unoValue(int c){return c>=90?c:c%20;}
    static String unoName(int theme,int c){int v=unoValue(c);return v<10?RANK_NAMES[theme][v]:ACTION_NAMES[theme][v==90?3:v==91?4:v-10];}
    static final class Uno{
        final Random random;final int theme;final List<ArrayList<Integer>> hands=new ArrayList<>();final ArrayDeque<Integer> deck=new ArrayDeque<>();final ArrayList<Integer> discard=new ArrayList<>();
        int turn=0,direction=1,color,winner=-1,wildIndex=-1,drawnIndex=-1;boolean unoCalled,unoPending;String message="Your turn";
        Uno(int theme,long seed){this.theme=theme;random=new Random(seed);var all=new ArrayList<Integer>();for(int c=0;c<4;c++){all.add(c*20);for(int v=1;v<=12;v++){all.add(c*20+v);all.add(c*20+v);}}
            for(int i=0;i<4;i++){all.add(90);all.add(91);}Collections.shuffle(all,random);deck.addAll(all);for(int i=0;i<4;i++){hands.add(new ArrayList<>());for(int j=0;j<7;j++)drawTo(i);}
            int card=deck.removeFirst();while(unoValue(card)>=10){deck.addLast(card);card=deck.removeFirst();}discard.add(card);color=unoColor(card);
        }
        int top(){return discard.getLast();}
        int next(int p){return Math.floorMod(p+direction,4);}
        boolean legal(int owner,int card){
            if(card==90)return true;
            if(card==91){for(int c:hands.get(owner))if(unoColor(c)==color)return false;return true;}
            return unoColor(card)==color||unoValue(card)==unoValue(top());
        }
        private boolean drawTo(int owner){
            if(deck.isEmpty()&&discard.size()>1){int top=discard.removeLast();Collections.shuffle(discard,random);deck.addAll(discard);discard.clear();discard.add(top);}
            if(deck.isEmpty())return false;hands.get(owner).add(deck.removeFirst());return true;
        }
        boolean playerCard(int index){if(winner>=0||turn!=0||wildIndex>=0||index<0||index>=hands.get(0).size()||drawnIndex>=0&&drawnIndex!=index)return false;
            int c=hands.get(0).get(index);if(!legal(0,c)){message="Match the color or character.";return false;}
            if(c>=90){wildIndex=index;message="Choose a color.";return true;}
            return play(0,index,unoColor(c));
        }
        boolean choose(int picked){if(wildIndex<0||picked<0||picked>3)return false;int i=wildIndex;wildIndex=-1;return play(0,i,picked);}
        private boolean play(int owner,int index,int picked){
            if(owner!=turn||winner>=0||index<0||index>=hands.get(owner).size())return false;
            var hand=hands.get(owner);int card=hand.get(index);if(!legal(owner,card))return false;
            hand.remove(index);discard.add(card);color=picked;int v=unoValue(card);
            if(owner==0){drawnIndex=-1;if(hand.size()==1){if(!unoCalled)unoPending=true;else message="UNO!";}unoCalled=false;}
            if(hand.isEmpty()){winner=owner;message=owner==0?"YOU WIN!":"BOT "+owner+" WINS";return true;}
            if(v==11){direction=-direction;turn=next(owner);}
            else if(v==10){turn=next(next(owner));}
            else if(v==12||card==91){int victim=next(owner);int amount=card==91?4:2;for(int j=0;j<amount;j++)drawTo(victim);turn=next(victim);}
            else turn=next(owner);
            message=(owner==0?"You":"Bot "+owner)+" played "+unoName(theme,card)+(v==12||card==91?" — draw penalty":"");
            return true;
        }
        boolean callUno(){if(winner>=0)return false;int n=hands.get(0).size();if(n==2&&turn==0){unoCalled=true;message="UNO armed — play your second-last card.";return true;}if(n==1){unoPending=false;unoCalled=true;message="UNO!";return true;}return false;}
        boolean playerDraw(){if(turn!=0||winner>=0||wildIndex>=0||drawnIndex>=0)return false;unoCalled=false;if(!drawTo(0)){pass();return true;}drawnIndex=hands.get(0).size()-1;
            if(!legal(0,hands.get(0).getLast())){message="No match. Pass."; }else message="Play drawn card or pass.";return true;}
        boolean pass(){if(turn!=0||winner>=0||wildIndex>=0||drawnIndex<0&& !deck.isEmpty())return false;drawnIndex=-1;unoCalled=false;turn=next(0);message="You passed.";return true;}
        private int bestColor(List<Integer> hand){int[] n=new int[4];for(int c:hand)if(unoColor(c)>=0)n[unoColor(c)]++;int best=0;for(int i=1;i<4;i++)if(n[i]>n[best])best=i;return best;}
        boolean botTurn(){if(turn==0||winner>=0||wildIndex>=0)return false;
            if(unoPending){drawTo(0);drawTo(0);unoPending=false;message="Forgot UNO! +2 cards.";return true;}
            int owner=turn;var hand=hands.get(owner);int i=-1;
            for(int j=0;j<hand.size();j++)if(legal(owner,hand.get(j))&&(i<0||hand.get(i)>=90&&hand.get(j)<90)){i=j;}
            if(i<0&&drawTo(owner)&&legal(owner,hand.getLast()))i=hand.size()-1;
            if(i>=0){int card=hand.get(i);return play(owner,i,card>=90?bestColor(hand):unoColor(card));}
            turn=next(owner);message="Bot "+owner+" drew and passed.";return true;
        }
    }
    static final String[] MINIONS={"KEVIN","STUART","BOB","OTTO","DAVE","JERRY","CARL","PHIL","TIM","MARK","LANCE","NORBET","MEL","TOM","JORGE","KING BOB","PRISON STUART","MAID KEVIN","GUITAR STUART","DISCO MINION","FIREMAN MINION","VAMPIRE MINION","PIRATE MINION","KNIGHT MINION","BEACH MINION","SPACE MINION"};
    static final String[] CARTOONS={"SPONGE","PATRICK","SQUID","MR KRABS","TOM","JERRY","SCOOBY","SHAGGY","BUGS","DAFFY","HOMER","BART","LISA","RICK","MORTY","FINN","JAKE","GUMBALL","DARWIN","DEXTER","JOHNNY BRAVO","COURAGE","PETER","STEWIE","ROADRUNNER","WILE E"};
    record TrumpCard(String name,int[] stats,int design){}
    static String[] statNames(int theme){return new String[]{"SPEED","STRENGTH","SMARTS","CHAOS",theme==0?"BANANA":"LUCK"};}
    static List<TrumpCard> trumpsDeck(int theme){
        String[] names=theme==0?MINIONS:CARTOONS;var out=new ArrayList<TrumpCard>();Random r=new Random(7131+theme);
        for(int i=0;i<names.length;i++){
            int[] stats={25+r.nextInt(70),25+r.nextInt(70),25+r.nextInt(70),25+r.nextInt(70),25+r.nextInt(70)};
            if(theme==0){if(i==0)stats=new int[]{72,74,78,68,91};if(i==1)stats=new int[]{76,59,69,88,95};if(i==2)stats=new int[]{60,44,57,90,100};}
            else switch(names[i]){case "RICK"->stats=new int[]{59,58,100,94,40};case "PATRICK"->stats=new int[]{44,63,12,94,89};case "JERRY"->stats=new int[]{95,24,91,67,76};case "TOM"->stats=new int[]{72,84,58,82,17};case "SHAGGY"->stats=new int[]{91,40,52,61,93};default->{}}
            // Fictional game balance ratings, not claims about real characteristics.
            out.add(new TrumpCard(names[i],stats,i));
        }return List.copyOf(out);
    }
    record TrumpRound(TrumpCard player,TrumpCard bot,int stat,int winner){}
    static final class Trumps{
        final int theme;final Random random;final ArrayDeque<TrumpCard> human=new ArrayDeque<>(),bot=new ArrayDeque<>();final ArrayList<TrumpCard> pot=new ArrayList<>();int chooser=0,rounds=0,winner=-1;TrumpRound reveal;
        Trumps(int theme,long seed){this.theme=theme;random=new Random(seed);var cards=new ArrayList<>(trumpsDeck(theme));Collections.shuffle(cards,random);for(int i=0;i<cards.size();i++)(i%2==0?human:bot).addLast(cards.get(i));}
        int botStat(){var c=bot.peekFirst();if(c==null)return 0;Integer[] idx={0,1,2,3,4};Arrays.sort(idx,Comparator.comparingInt((Integer i)->c.stats[i]).reversed());int chance=random.nextInt(100);return chance<70?idx[random.nextInt(2)]:chance<90?idx[2]:idx[3+random.nextInt(2)];}
        boolean choose(int stat){if(winner>=0||reveal!=null||stat<0||stat>=5||human.isEmpty()||bot.isEmpty())return false;
            var h=human.removeFirst();var b=bot.removeFirst();pot.add(h);pot.add(b);int result=Integer.compare(h.stats[stat],b.stats[stat]);reveal=new TrumpRound(h,b,stat,result==0?-1:result>0?0:1);rounds++;return true;}
        void finishReveal(){if(reveal==null)return;int result=reveal.winner;if(result>=0){(result==0?human:bot).addAll(pot);pot.clear();chooser=result;}
            reveal=null;if(human.isEmpty()||bot.isEmpty()){if(human.isEmpty()&&bot.isEmpty()){winner=2;return;}winner=human.isEmpty()?1:0;(winner==0?human:bot).addAll(pot);pot.clear();}}
        int total(){return human.size()+bot.size()+pot.size();}
    }
}
