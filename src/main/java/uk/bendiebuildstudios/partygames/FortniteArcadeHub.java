package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;

/** Separate local UEFN-inspired arcade collection. Stable original MiniNN IDs. */
public final class FortniteArcadeHub extends Screen {
    private record Entry(int id,String title,String category,String hint){}
    private record Area(int x,int y,int w,int h,Runnable action){}
    private static final Entry[] ENTRIES={
        new Entry(0,"Card Club Memory","Cards","Match pairs of cards in the arcade club."),
        new Entry(1,"Snake","Action","Steer, collect food, grow."),
        new Entry(2,"Treasure Tic Tac Toe","Tabletop","Gold coins against ruby gems."),
        new Entry(3,"Word Search Solo","Puzzle","Find nine hidden themed words."),
        new Entry(4,"Deluxe Sudoku","Puzzle","Complete a 9 × 9 number puzzle."),
        new Entry(5,"Neon Ping Pong","Action","First to five points."),
        new Entry(6,"Minesweeper","Puzzle","Clear the minefield."),
        new Entry(7,"Flappy Bird","Action","Fly through the pipes."),
        new Entry(8,"Simon Says","Puzzle","Watch and repeat the color sequence."),
        new Entry(9,"Deluxe Connect Four","Tabletop","Connect four upright pieces."),
        new Entry(10,"Rock Paper Scissors","Tabletop","First to three round wins."),
        new Entry(11,"Classic Solitaire","Cards","Build the four foundations."),
        new Entry(12,"Cookie Clicker","Simulation","Click, buy upgrades and grow the bakery."),
        new Entry(13,"UNO Four Player","Cards","Three opponents and themed decks."),
        new Entry(14,"Potato Chip Bomb","Tabletop","Find the opponent's hidden bombs."),
        new Entry(15,"Hangman","Puzzle","Guess the word before running out of chances."),
        new Entry(16,"Word Search Bot Race","Puzzle","Find nine words before the bot."),
        new Entry(17,"Blockland 2D","Simulation","Build, mine and survive in a 2D world."),
        new Entry(18,"Meteor Defense","Action","Intercept incoming meteors."),
        new Entry(20,"Don't Say 21","Tabletop","Add one to three; avoid 21."),
        new Entry(21,"Classic Tic Tac Toe","Tabletop","Three in a row."),
        new Entry(22,"Number Guess","Puzzle","Find the secret number in six guesses."),
        new Entry(23,"Math Sprint","Puzzle","Answer equations before the bot."),
        new Entry(24,"Anagram Ascent","Puzzle","Unscramble words and climb."),
        new Entry(25,"Card Swipe","Action","Swipe within the moving timing zone."),
        new Entry(26,"Wordle","Puzzle","Guess the five-letter word."),
        new Entry(27,"Reaction Tap","Action","React to green, never red."),
        new Entry(28,"Constellation Memory","Puzzle","Memorize the star positions."),
        new Entry(29,"Wordle Race","Puzzle","Race to find the hidden word."),
        new Entry(30,"Pac-Man","Action","Collect pellets, avoid ghosts, power up."),
        new Entry(31,"Mario","Adventure","Platform across levels and obstacles."),
        new Entry(32,"Three Cup Shell Game","Tabletop","Track the concealed ball."),
        new Entry(33,"Mario & Friend Adventure","Adventure","Explore with a companion."),
        new Entry(34,"Quick Draw","Action","Wait for FIRE before shooting."),
        new Entry(35,"Target Sum","Puzzle","Pick two numbers to form the target."),
        new Entry(36,"Bomber Arena","Action","Bomb crates and defeat the bot."),
        new Entry(37,"Tower Stacker 2","Action","Drop buildings with parachutes."),
        new Entry(38,"Color By Number","Art","Finish and reveal mystery pictures."),
        new Entry(39,"Pou Pet Care","Simulation","Care for your pet, home and garden."),
        new Entry(40,"Talking Ben","Simulation","Talk, react, and experiment in the lab."),
        new Entry(41,"Slither Arena","Action","Grow your snake and avoid opponents."),
        new Entry(42,"Agar Arena","Action","Collect food, grow and survive."),
        new Entry(44,"Papa's Pizzeria","Simulation","Take orders, bake and serve food."),
        new Entry(45,"Fruit Slice","Action","Slice the fruit, avoid bombs."),
        new Entry(46,"Tetris","Puzzle","Rotate blocks and clear rows."),
        new Entry(47,"Color Lab","Art","Mix pigments to match a target."),
        new Entry(48,"Tower Stacker","Action","Stack floors and balance your tower."),
        new Entry(49,"Treasure Grid","Puzzle","Dig for the treasure using heat clues."),
        new Entry(50,"Marble Frog","Action","Match colored marbles on a winding path."),
        new Entry(51,"Peggle","Action","Bounce balls through the pegs."),
        new Entry(52,"Fortnite Akinator","Puzzle","Think of an item and answer questions."),
        new Entry(53,"Cut the Rope","Puzzle","Cut ropes to deliver the candy."),
        new Entry(54,"Candy Crush","Puzzle","Swap, match and clear candies."),
        new Entry(55,"Color By Number Race","Art","Race to complete a picture."),
        new Entry(56,"Realistic Color By Number","Art","Detailed mystery artworks."),
        new Entry(57,"Five Nights at Freddy's","Horror","Manage power and survive the night."),
        new Entry(58,"Bop It Extreme","Action","React to the five different commands."),
        new Entry(59,"Power Wash Simulator","Simulation","Wash dirt from different objects."),
        new Entry(60,"Checkers","Tabletop","Capture pieces and crown kings."),
        new Entry(61,"Papa's Pizzeria 2: Fast Food","Simulation","Multiple food-service stations."),
        new Entry(62,"Fazbear Drive-Thru","Horror","Make orders and survive the drive-through."),
        new Entry(63,"Beauty Makeover Salon","Simulation","Clean, groom and customize customers."),
        new Entry(64,"Papa's Invisible Pizzeria","Simulation","Remember orders and prepare food."),
        new Entry(65,"Color Tube Sort","Puzzle","Sort colors into matching tubes."),
        new Entry(66,"Top Trumps","Cards","Compare stats and collect the winning cards."),
        new Entry(67,"Musical Chairs","Tabletop","Find a seat before the music stops."),
        new Entry(68,"Falling Furni","Tabletop","Claim safe furniture as it drops."),
        new Entry(69,"Dice Elimination","Tabletop","Roll and survive elimination rounds."),
        new Entry(70,"Fridge Game","Tabletop","Open the fridge and survive the outcomes.")
    };
    private static final String[] GROUPS={"All","Action","Adventure","Puzzle","Tabletop","Cards","Art","Simulation","Horror"};
    private static final int BG=0xff0b1231,CARD=0xff182750,EDGE=0xff304e81,CYAN=0xff3fe4ff,WHITE=0xfff7faff,MUTED=0xffa7b9dd,GOLD=0xffffd96b;
    private final List<Area> areas=new ArrayList<>();
    private String query="",group="All";
    private boolean playableOnly=false;
    private int scroll;
    private EditBox search;
    private FortniteArcadeHub(){super(Component.literal("Fortnite Arcade"));}
    public static void open(){if(!WorldGameExclusivity.allowOther())return;Minecraft.getInstance().gui.setScreen(new FortniteArcadeHub());}
    private static boolean ready(int id){return switch(id){case 0,1,2,3,4,5,6,7,8,9,10,11,12,13,14,15,16,17,18,20,21,22,23,24,25,26,27,28,29,30,31,32,33,34,35,36,37,38,39,40,41,42,44,45,46,47,48,49,50,51,52,53,54,55,56,57,58,59,60,61,62,63,64,65,66,67,68,69,70->true;default->false;};}
    private static void launch(int id){FortniteArcadeAudio.play("click");switch(id){
        case 0->QuickDuelScreen.open(QuickDuelState.Game.MEMORY_MATCH);
        case 9->QuickDuelScreen.open(QuickDuelState.Game.CONNECT_FOUR);
        case 10->QuickDuelScreen.open(QuickDuelState.Game.ROCK_PAPER_SCISSORS);
        case 15->PartyHangman.open();
        case 21->QuickDuelScreen.open(QuickDuelState.Game.TIC_TAC_TOE);
        case 60->PartyCheckersScreen.open();
        case 2,8,12,14,20,22,23,25,28,58->FortniteArcadeCasualScreen.open(id);
        case 3,4,6,16,24,26,29,35,49->FortniteArcadePuzzleScreen.open(id);
        case 1,5,7,18,27,32,34,37,45,46,48->FortniteArcadeActionScreen.open(id);
        case 17,39,40,59,63->FortniteArcadeSimScreen.open(id);
        case 30,31,33,36,41,42,50,51,53,54->FortniteArcadeAdventureScreen.open(id);
        case 44,57,61,62,64->FortniteArcadeStoryScreen.open(id);
        case 38,47,55,56,65->FortniteArcadeArtScreen.open(id);
        case 11,13,66->FortniteArcadeCardsScreen.open(id);
        case 52->FortniteArcadeAkinatorScreen.open(id);
        case 67,68,69,70->FortniteArcadeRoomScreen.open(id);
        default->{}
    }}
    @Override protected void init(){int x=Math.max(5,width/2-Math.min(260,width/2-6));search=new EditBox(font,x,43,Math.max(60,width-2*x-116),19,Component.literal("Search arcade"));search.setMaxLength(80);search.setValue(query);search.setResponder(q->{query=q;scroll=0;});addRenderableWidget(search);}
    private List<Entry> filtered(){String q=query.toLowerCase(Locale.ROOT).strip();return Arrays.stream(ENTRIES).filter(e->group.equals("All")||group.equals(e.category())).filter(e->!playableOnly||ready(e.id())).filter(e->(e.title()+" "+e.hint()+" "+e.id()).toLowerCase(Locale.ROOT).contains(q)).toList();}
    private int columns(){return width>=380?2:1;}
    private int rows(){return Math.max(1,(height-112)/33);}
    private int maxScroll(){return Math.max(0,(filtered().size()+columns()-1)/columns()-rows());}
    private void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){if(w>0&&h>0)g.fill(x,y,x+w,y+h,c);}
    private void label(GuiGraphicsExtractor g,String s,int x,int y,int c,int max){g.text(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,max))),x,y,c);}
    private void center(GuiGraphicsExtractor g,String s,int x,int y,int c,int max){g.centeredText(font,Component.literal(font.plainSubstrByWidth(s,Math.max(1,max))),x,y,c);}
    private void btn(GuiGraphicsExtractor g,String title,int x,int y,int w,int h,boolean on,Runnable action){rect(g,x,y,w,h,on?CYAN:EDGE);rect(g,x+1,y+1,w-2,h-2,on?0xff205478:CARD);center(g,title,x+w/2,y+(h-8)/2,WHITE,w-5);areas.add(new Area(x,y,w,h,action));}
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        areas.clear();rect(g,0,0,width,height,BG);for(int k=0;k<16;k++)rect(g,0,k*height/16,width,(height+15)/16,((24-k)<<24)|0x00284eaf);
        rect(g,0,0,width,36,0xff111b4c);rect(g,0,35,width,2,CYAN);center(g,"FORTNITE  /  ARCADE CLUB",width/2,7,WHITE,width-14);
        long enabled=Arrays.stream(ENTRIES).filter(e->ready(e.id())).count();center(g,enabled+" playable  •  "+ENTRIES.length+" game collection",width/2,21,GOLD,width-14);
        int w=Math.min(520,width-12),x=(width-w)/2,sidebar=Math.min(96,Math.max(67,w/4)),left=x+sidebar+6,lw=w-sidebar-6;
        btn(g,playableOnly?"PLAYABLE":"ALL GAMES",x+w-108,43,108,19,playableOnly,()->{playableOnly=!playableOnly;scroll=0;});
        int gh=Math.max(9,Math.min(19,(height-101)/GROUPS.length));
        for(int j=0;j<GROUPS.length;j++){String name=GROUPS[j];btn(g,name,x,70+j*gh,sidebar,gh-1,group.equals(name),()->{group=name;scroll=0;});}
        List<Entry> list=filtered();int cols=columns(),rw=(lw-(cols-1)*4)/cols;scroll=Math.min(scroll,maxScroll());int first=scroll*cols;
        for(int k=0;k<rows()*cols&&first+k<list.size();k++){Entry e=list.get(first+k);int xx=left+(k%cols)*(rw+4),yy=70+(k/cols)*33;boolean active=ready(e.id());boolean hover=active&&QuickDuelUi.hit(mx,my,xx,yy,rw,31);
            rect(g,xx,yy,rw,31,active?(hover?0xff304d8b:CARD):0xff121e3b);rect(g,xx,yy,2,31,active?CYAN:0xff67728b);
            label(g,String.format(Locale.ROOT,"%02d",e.id()),xx+5,yy+4,active?GOLD:MUTED,19);label(g,e.title(),xx+26,yy+4,active?WHITE:MUTED,rw-31);
            label(g,active?e.hint():"PORT IN PROGRESS",xx+5,yy+16,active?MUTED:0xff8490a9,rw-10);
            if(active)areas.add(new Area(xx,yy,rw,31,()->launch(e.id())));
        }
        int y=height-40;btn(g,"▲",left,y,25,16,scroll>0,()->scroll=Math.max(0,scroll-rows()));btn(g,"▼",left+lw-25,y,25,16,scroll<maxScroll(),()->scroll=Math.min(maxScroll(),scroll+rows()));
        center(g,list.isEmpty()?"NO RESULTS":(first+1)+"–"+Math.min(list.size(),first+rows()*cols)+" / "+list.size(),left+lw/2,y+4,MUTED,lw-52);
        btn(g,"BACK TO PARTY GAMES",x,height-20,w,17,false,()->Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen()));
        super.extractRenderState(g,mx,my,delta);
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){if(sy!=0){scroll=Math.max(0,Math.min(maxScroll(),scroll+(sy>0?-1:1)));return true;}return super.mouseScrolled(mx,my,sx,sy);}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean doubleClick){if(e.button()==0)for(int i=areas.size()-1;i>=0;i--){var a=areas.get(i);if(QuickDuelUi.hit(e.x(),e.y(),a.x(),a.y(),a.w(),a.h())){FortniteArcadeAudio.play("click");a.action().run();return true;}}return super.mouseClicked(e,doubleClick);}
    @Override public boolean isPauseScreen(){return false;}
}
