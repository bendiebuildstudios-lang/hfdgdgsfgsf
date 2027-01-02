package uk.bendiebuildstudios.partygames;

import java.util.*;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.network.chat.Component;
import org.lwjgl.glfw.GLFW;

/** Nine playable puzzles from the original Fortnite arcade, with local bot-race variants. */
final class FortniteArcadePuzzleScreen extends Screen {
    private static final int WHITE=0xfff3f6ff,DARK=0xff10172a,PANEL=0xff253450,BLUE=0xff526cf0,
        GREEN=0xff3fb875,GOLD=0xfff9c742,RED=0xffd7494e;
    private static final int[] WORD_COLORS={0xffe6a333,0xff71cda4,0xff72b8eb,0xffdca5eb,0xffffb2a0,0xffe9d584,0xff90b9e5,0xffb9d080,0xffd7b4af};
    private final int id;
    private final Random rng=new Random();
    private record Action(int x,int y,int w,int h,Runnable run){}
    private final List<Action> actions=new ArrayList<>();
    private long started,endedAt,nextBot;
    private boolean finished,won,themeMenu,showHint;
    private String status="";
    private int theme,themePage,selected=-1,score,botScore,anagramRound,answerIndex,guessRow,digs,treasure,flash=-1;
    private long flashUntil;
    private char[] letters;
    private String[] words;
    private boolean[] found,botFound,locked,mines,shown,flags;
    private int[][] wordCells;
    private int[] solution,board,anagramOrder,treasureCells,wordKey;
    private String scramble,guess="";
    private String[] guesses;
    private int[][] guessColors;
    private final int[] target={0};
    private int[] numbers;
    private int botGuesses,botSolveAt;
    private FortniteArcadePuzzleScreen(int id){super(Component.literal(titleFor(id)));this.id=id;reset(true);}
    static void open(int id){if(!Set.of(3,4,6,16,24,26,29,35,49).contains(id))return;Minecraft.getInstance().gui.setScreen(new FortniteArcadePuzzleScreen(id));}
    private static String titleFor(int id){return switch(id){case 3->"WORD SEARCH";case 4->"DELUXE SUDOKU";case 6->"MINESWEEPER";case 16->"WORD SEARCH BOT RACE";case 24->"ANAGRAM ASCENT";case 26->"WORDLE";case 29->"WORDLE RACE • BOT PRACTICE";case 35->"TARGET SUM";case 49->"TREASURE GRID";default->"ARCADE PUZZLE";};}
    private void cue(String cue){FortniteArcadeAudio.play(cue);}
    private void reset(boolean initial){
        started=System.currentTimeMillis();endedAt=0;finished=won=false;status="";selected=-1;score=botScore=0;flash=-1;flashUntil=0;showHint=false;
        switch(id){
            case 3,16->{if(initial){themeMenu=true;themePage=0;}else startSearch(theme);}
            case 4->{solution=FortniteArcadePuzzleRules.sudokuSolution(rng);board=FortniteArcadePuzzleRules.sudokuClues(rng.nextInt(4),solution);locked=new boolean[81];for(int i=0;i<81;i++)locked[i]=board[i]!=0;status="Select a blank cell, then choose 1–9.";}
            case 6->{mines=FortniteArcadePuzzleRules.mines(rng);shown=new boolean[64];flags=new boolean[64];status="Left click reveals • right click flags.";}
            case 24->{anagramOrder=FortniteArcadePuzzleRules.shuffled(100,rng);anagramRound=0;nextAnagram();}
            case 26,29->{answerIndex=rng.nextInt(FortniteArcadePuzzleRules.ANSWERS.length);guesses=new String[6];guessColors=new int[6][5];wordKey=new int[26];Arrays.fill(wordKey,-1);guess="";guessRow=0;botGuesses=0;botSolveAt=3+rng.nextInt(4);nextBot=started+12000+rng.nextInt(5000);status="Guess the five-letter word in six tries.";}
            case 35->{nextSum();status="Choose two different tokens that add to the target.";}
            case 49->{treasure=rng.nextInt(25);digs=6;treasureCells=new int[25];Arrays.fill(treasureCells,-1);status="Follow the heat clues to find the hidden treasure.";}
        }
    }
    private void startSearch(int t){
        theme=t;themeMenu=false;finished=won=false;started=System.currentTimeMillis();endedAt=0;selected=-1;score=botScore=0;
        words=FortniteArcadePuzzleRules.WORDS[t];letters=FortniteArcadePuzzleRules.wordSearch(t,rng);found=new boolean[9];botFound=new boolean[9];wordCells=new int[9][];
        nextBot=started+9000+rng.nextInt(7001);status="Click the first and last letter of a word.";
    }
    private void nextAnagram(){scramble=FortniteArcadePuzzleRules.scramble(anagramOrder[anagramRound],rng);status="Choose the word with these letters.";}
    private void nextSum(){numbers=FortniteArcadePuzzleRules.targetNumbers(rng,target);selected=-1;}
    private void end(boolean success,String message){finished=true;won=success;endedAt=System.currentTimeMillis();status=message;cue(success?"win":"bad");}
    private long elapsed(){return Math.max(0,((finished?endedAt:System.currentTimeMillis())-started)/1000);}
    @Override public void tick(){
        super.tick();if(finished||themeMenu)return;long now=System.currentTimeMillis();
        if(id==16&&now>=nextBot){nextBot=now+9000+rng.nextInt(7001);if(rng.nextInt(100)<72){int[] order=FortniteArcadePuzzleRules.shuffled(9,rng);for(int i:order)if(!botFound[i]){botFound[i]=true;botScore++;break;}if(botScore==9)end(false,"Bot finished first. Try again!");}}
        if(id==29&&now>=nextBot){nextBot=now+12000+rng.nextInt(5000);botGuesses++;if(botGuesses>=botSolveAt)end(false,"Bot solved first! Answer: "+FortniteArcadePuzzleRules.ANSWERS[answerIndex]);}
    }
    private void wordClick(int cell){
        if(finished)return;
        if(selected==-1){selected=cell;cue("click");return;}
        int[] line=FortniteArcadePuzzleRules.line(selected,cell,12);selected=-1;
        int hit=FortniteArcadePuzzleRules.find(words,found,FortniteArcadePuzzleRules.letters(letters,line));
        if(hit<0){status="Not a listed word. Try again!";cue("bad");return;}
        found[hit]=true;wordCells[hit]=line;score++;status="Found "+words[hit]+"!";cue("good");
        if(score==9)end(true,"All nine words found!");
    }
    private void sudokuDigit(int n){
        if(finished||selected<0||locked[selected])return;
        if(n==0){board[selected]=0;cue("click");return;}
        if(solution[selected]!=n){flash=selected;flashUntil=System.currentTimeMillis()+300;status="That number does not fit here.";cue("bad");return;}
        board[selected]=n;status="Correct!";cue("good");if(FortniteArcadePuzzleRules.validSudoku(board))end(true,"Sudoku solved!");
    }
    private void mineClick(int i){
        if(finished)return;
        int r=FortniteArcadePuzzleRules.reveal(mines,shown,flags,i);
        if(r<0){end(false,"A mine exploded!");return;}
        if(r>0){score+=r;cue("good");if(score==56)end(true,"All safe squares cleared!");}
    }
    private void anagramClick(int i){
        if(finished)return;int p=anagramOrder[anagramRound];
        if(i!=FortniteArcadePuzzleRules.CORRECT[p]){flash=i;flashUntil=Long.MAX_VALUE;end(false,"Fell at level "+(anagramRound+1)+" — answer: "+FortniteArcadePuzzleRules.CHOICES[p][FortniteArcadePuzzleRules.CORRECT[p]]);return;}
        anagramRound++;cue("good");
        if(anagramRound==10)end(true,"Summit reached — Anagram Master!");
        else nextAnagram();
    }
    private void wordleLetter(char c){if(finished||guess.length()>=5)return;guess+=c;cue("click");}
    private void wordleBack(){if(!finished&&!guess.isEmpty()){guess=guess.substring(0,guess.length()-1);cue("click");}}
    private void wordleSubmit(){
        if(finished)return;if(guess.length()!=5){status="Not enough letters.";cue("bad");return;}
        String ans=FortniteArcadePuzzleRules.ANSWERS[answerIndex];int[] eval=FortniteArcadePuzzleRules.evaluate(guess,ans);
        guesses[guessRow]=guess;guessColors[guessRow]=eval;
        for(int i=0;i<5;i++){int k=guess.charAt(i)-'A';wordKey[k]=Math.max(wordKey[k],eval[i]);}
        guessRow++;guess="";cue("click");
        if(guesses[guessRow-1].equals(ans))end(true,id==29?"You beat the bot! Answer: "+ans:"You got it! Answer: "+ans);
        else if(guessRow==6)end(false,"Out of guesses — answer: "+ans);
        else status="Green: correct spot • Gold: wrong spot • Gray: absent";
    }
    private void sumClick(int i){
        if(finished)return;if(selected<0){selected=i;cue("click");return;}if(i==selected){selected=-1;return;}
        int a=numbers[selected],b=numbers[i];selected=-1;
        if(a+b==target[0]){score++;cue("good");if(score==5)end(true,"Five rounds complete!");else{nextSum();status=a+" + "+b+" = "+(a+b)+" — correct!";}}
        else {status=a+" + "+b+" = "+(a+b)+". Try again!";cue("bad");}
    }
    private void treasureClick(int i){
        if(finished||treasureCells[i]>=0)return;digs--;
        if(i==treasure){treasureCells[i]=4;end(true,"Treasure found!");return;}
        int heat=FortniteArcadePuzzleRules.heat(FortniteArcadePuzzleRules.distance(i,treasure));treasureCells[i]=heat;
        if(digs==0){treasureCells[treasure]=4;end(false,"Out of digs — treasure revealed.");}
        else{status=switch(heat){case 3->"Burning hot!";case 2->"Hot";case 1->"Warm";default->"Cold";};cue("click");}
    }
    private void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int color){if(w>0&&h>0)g.fill(x,y,x+w,y+h,color);}
    private void label(GuiGraphicsExtractor g,String text,int x,int y,int color){g.centeredText(font,Component.literal(text),x,y,color);}
    private void button(GuiGraphicsExtractor g,String text,int x,int y,int w,int h,int color,boolean enabled,Runnable action){
        rect(g,x,y,w,h,enabled?color:0xff414958);rect(g,x,y,w,1,enabled?0xffa0b5f8:0xff777f8c);
        label(g,font.plainSubstrByWidth(text,Math.max(4,w-4)),x+w/2,y+(h-8)/2,WHITE);
        if(enabled)actions.add(new Action(x,y,w,h,action));
    }
    private void tile(GuiGraphicsExtractor g,String text,int x,int y,int size,int bg,int fg,Runnable action){
        rect(g,x,y,size,size,bg);
        label(g,text,x+size/2,y+(size-8)/2,fg);
        if(action!=null)actions.add(new Action(x,y,size,size,action));
    }
    private int boardSize(int n,int reserve){return Math.max(8,Math.min(29,Math.min((width-20)/n,(height-reserve)/n)));}
    private int gridTop(int n,int cell,int reserve){return Math.max(48,(height-reserve-n*cell)/2+38);}
    private void top(GuiGraphicsExtractor g){
        rect(g,0,0,width,height,DARK);rect(g,0,0,width,36,0xff18233e);rect(g,0,34,width,2,BLUE);
        label(g,titleFor(id),width/2,6,WHITE);label(g,"ARCADE GAME "+id+"   •   "+elapsed()+"s",width/2,20,0xffc6d5f8);
    }
    @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
        actions.clear();top(g);
        switch(id){
            case 3,16->drawSearch(g);
            case 4->drawSudoku(g);
            case 6->drawMine(g);
            case 24->drawAnagram(g);
            case 26,29->drawWordle(g);
            case 35->drawSum(g);
            case 49->drawTreasure(g);
        }
        int cw=Math.min(92,(width-22)/3),y=height-20,x=(width-cw*3-10)/2;
        button(g,"ARCADE",x,y,cw,16,PANEL,true,FortniteArcadeHub::open);
        button(g,themeMenu?"RANDOM":"RESTART",x+cw+5,y,cw,16,PANEL,true,()->{cue("click");if(themeMenu)startSearch(rng.nextInt(100));else reset(false);});
        if(id==3||id==16)button(g,"THEMES",x+2*(cw+5),y,cw,16,PANEL,true,()->{themeMenu=true;finished=false;status="";});
        else button(g,"NEW GAME",x+2*(cw+5),y,cw,16,PANEL,true,()->reset(false));
        if(!themeMenu){String text=font.plainSubstrByWidth(status,width-12);label(g,text,width/2,height-33,finished?(won?GREEN:RED):WHITE);}
        super.extractRenderState(g,mx,my,delta);
    }
    private void drawSearch(GuiGraphicsExtractor g){
        if(themeMenu){
            label(g,"Choose a theme • 100 puzzles",width/2,42,WHITE);int w=Math.min(164,(width-32)/2),x=(width-2*w-6)/2,h=Math.max(11,Math.min(26,(height-110)/5));
            for(int i=0;i<10;i++){int t=themePage*10+i;button(g,FortniteArcadePuzzleRules.THEMES[t],x+(i%2)*(w+6),56+i/2*(h+2),w,h,BLUE,true,()->startSearch(t));}
            button(g,"<",width/2-100,height-47,34,18,PANEL,themePage>0,()->themePage--);label(g,(themePage+1)+"/10",width/2,height-43,WHITE);button(g,">",width/2+66,height-47,34,18,PANEL,themePage<9,()->themePage++);return;
        }
        label(g,FortniteArcadePuzzleRules.THEMES[theme]+" • YOU "+score+"/9"+(id==16?" • BOT "+botScore+"/9":""),width/2,40,WHITE);
        boolean narrow=width<320;int c=Math.max(8,Math.min(24,Math.min((width-(narrow?18:108))/12,(height-(narrow?126:90))/12)));
        int size=c*12,x=narrow?(width-size)/2:Math.max(5,(width-size-94)/2),y=52;
        rect(g,x-4,y-4,size+8,size+8,0xfff8f3e6);rect(g,x,y,size,size,0xfffefcf7);
        for(int i=0;i<144;i++){
            int cell=i,bg=0xfffefcf7;for(int j=0;j<9;j++)if(found[j])for(int z:wordCells[j])if(z==i)bg=WORD_COLORS[j];
            if(selected==i)bg=GOLD;
            tile(g,String.valueOf(letters[i]),x+i%12*c,y+i/12*c,c,bg,0xff172135,finished?null:()->wordClick(cell));
        }
        for(int i=0;i<9;i++){
            int tx=narrow?width/2-80+(i%3)*80:x+size+48,ty=narrow?y+size+7+(i/3)*11:y+5+i*14;
            label(g,(found[i]?"✓ ":"")+words[i],tx,ty,found[i]?GREEN:WHITE);
        }
    }
    private void drawSudoku(GuiGraphicsExtractor g){
        int c=boardSize(9,105),size=c*9,x=(width-size)/2,y=48;
        rect(g,x-3,y-3,size+6,size+6,0xff152235);
        for(int i=0;i<81;i++){
            int cell=i,block=i/27*3+(i%9)/3,bg=switch(block){case 0,4,8->0xfff5f5ef;case 1,5,6->0xffa9d7f7;default->0xffffefaa;};
            if(i==selected||i==flash&&System.currentTimeMillis()<flashUntil)bg=0xffffb9cc;
            tile(g,board[i]==0?"":String.valueOf(board[i]),x+i%9*c,y+i/9*c,c,bg,locked[i]?0xff172135:0xff174eb9,finished||locked[i]?null:()->{selected=cell;cue("click");});
        }
        for(int i=0;i<=9;i++){int line=i%3==0?2:1;rect(g,x+i*c,y,line,size,0xff34455a);rect(g,x,y+i*c,size,line,0xff34455a);}
        int w=Math.min(24,(width-20)/10),kx=(width-10*w)/2,ky=y+size+7;
        for(int i=0;i<10;i++){int n=i==9?0:i+1;button(g,n==0?"X":String.valueOf(n),kx+i*w,ky,w-1,18,WORD_COLORS[i%9],!finished&&selected>=0,()->sudokuDigit(n));}
    }
    private void drawMine(GuiGraphicsExtractor g){
        int c=boardSize(8,90),size=c*8,x=(width-size)/2,y=54;
        label(g,"MINES 08     SAFE "+score+"/56",width/2,40,WHITE);rect(g,x-3,y-3,size+6,size+6,0xff535864);
        for(int i=0;i<64;i++){
            int cell=i,px=x+i%8*c,py=y+i/8*c;boolean reveal=shown[i]||finished&&mines[i];
            int n=FortniteArcadePuzzleRules.mineCount(mines,i),bg=reveal?0xffe1e3e6:0xff9299a5;
            String t=reveal?(mines[i]?"●":n==0?"":String.valueOf(n)):flags[i]?"⚑":"";
            int fg=mines[i]&&finished?0xff931c24:flags[i]?0xffe32b44:n==1?0xff285fd8:n==2?0xff237b34:n==3?0xffb92832:0xff6d3a99;
            tile(g,t,px+1,py+1,c-2,bg,fg,finished?null:()->mineClick(cell));
            if(!reveal){rect(g,px+1,py+1,c-2,2,0xffedf1f5);rect(g,px+1,py+1,2,c-2,0xffcfd1d5);}
        }
    }
    private void drawAnagram(GuiGraphicsExtractor g){
        int left=Math.max(65,Math.min(132,width/3)),x=10,y=52,h=Math.max(48,height-94);
        rect(g,x,y,left,h,0xff337cbd);rect(g,x+left-22,y+7,12,12,GOLD);
        for(int i=0;i<10;i++){int step=Math.max(5,(h-8)/10),sw=22+i*Math.max(2,(left-28)/10);rect(g,x+4,y+h-5-(i+1)*step,Math.min(sw,left-8),Math.max(3,step-2),i<anagramRound?GREEN:i==anagramRound?GOLD:0xff36506f);}
        label(g,"LEVEL "+Math.min(10,anagramRound+1)+"/10",x+left/2,y+4,WHITE);
        int rx=x+left+10,rw=width-rx-10;rect(g,rx,y,rw,Math.max(22,h/3),0xfffbfbef);
        label(g,scramble,rx+rw/2,y+Math.max(6,h/6-4),0xff152135);
        if(anagramRound<10){int p=anagramOrder[anagramRound],bw=(rw-4)/2,bh=Math.max(13,(h-h/3-9)/2);for(int i=0;i<4;i++){int index=i;button(g,FortniteArcadePuzzleRules.CHOICES[p][i],rx+i%2*(bw+4),y+h/3+6+i/2*(bh+3),bw,bh,flash==i?RED:BLUE,!finished,()->anagramClick(index));}}
        else label(g,"SUMMIT REACHED!",rx+rw/2,y+h/2,WHITE);
    }
    private int wordleColor(int n){return n==2?0xff387c54:n==1?0xffb49b45:n==0?0xff565c64:0xff303c55;}
    private void drawWordle(GuiGraphicsExtractor g){
        int c=Math.max(11,Math.min(26,Math.min((height-152)/6,(width-40)/5))),size=5*c,x=(width-size)/2,y=50;
        label(g,"GUESS "+Math.min(6,guessRow+1)+"/6"+(id==29?" • BOT "+botGuesses+"/6":""),width/2,39,WHITE);
        for(int r=0;r<6;r++)for(int k=0;k<5;k++){String row=guesses[r]!=null?guesses[r]:(r==guessRow?guess:"");int state=guesses[r]!=null?guessColors[r][k]:-1;tile(g,k<row.length()?String.valueOf(row.charAt(k)):"",x+k*c+1,y+r*c+1,c-2,wordleColor(state),WHITE,null);}
        String[] keyboard={"QWERTYUIOP","ASDFGHJKL","ZXCVBNM"};int key=Math.max(11,Math.min(23,(width-20)/10)),ky=y+6*c+4;
        for(int r=0;r<3;r++){int kx=(width-key*keyboard[r].length())/2;for(int i=0;i<keyboard[r].length();i++){char ch=keyboard[r].charAt(i);button(g,String.valueOf(ch),kx+i*key,ky+r*13,key-1,12,wordleColor(wordKey[ch-'A']),!finished,()->wordleLetter(ch));}}
        int w=Math.min(70,(width-14)/3),bx=(width-3*w-4)/2,by=ky+40;
        button(g,"ENTER",bx,by,w,13,BLUE,!finished,this::wordleSubmit);button(g,"DELETE",bx+w+2,by,w,13,PANEL,!finished,this::wordleBack);button(g,showHint?"HINT SHOWN":"THEME",bx+2*(w+2),by,w,13,PANEL,!showHint&&!finished,()->{showHint=true;status="Theme: "+FortniteArcadePuzzleRules.theme(answerIndex);});
    }
    private void drawSum(GuiGraphicsExtractor g){
        int cx=width/2,h=Math.max(20,Math.min(46,(height-116)/3)),w=Math.max(27,Math.min(72,(width-22)/4)),y=50;
        rect(g,cx-60,y,120,h,0xffa26f2e);rect(g,cx-57,y+3,114,h-6,GOLD);label(g,"TARGET "+target[0],cx,y+(h-8)/2,0xff172135);
        label(g,"SCORE "+score+"/5"+(selected>=0?" • "+numbers[selected]+" + ?":""),cx,y+h+5,WHITE);
        int x=(width-4*w)/2,by=y+h+19;
        for(int i=0;i<8;i++){int j=i,bg=i%3==0?0xffbf3650:i%3==1?0xff3975ba:0xff8c51b8;button(g,String.valueOf(numbers[i]),x+i%4*w,by+i/4*h,w-3,h-3,selected==i?0xffc7952e:bg,!finished,()->sumClick(j));}
    }
    private void drawTreasure(GuiGraphicsExtractor g){
        int c=boardSize(5,96),size=c*5,x=(width-size)/2,y=54;
        label(g,digs+" DIGS LEFT",width/2,40,WHITE);rect(g,x-5,y-5,size+10,size+10,0xff94653d);
        int[] colors={0xff8ed1ed,0xffddc340,0xffe58d3b,0xffc84b46,0xffffd24b};
        for(int i=0;i<25;i++){int j=i,d=treasureCells[i];tile(g,d<0?"?":d==4?"★":"X",x+i%5*c+1,y+i/5*c+1,c-2,d<0?0xffd9b887:colors[d],0xff4b3424,finished||d>=0?null:()->treasureClick(j));}
    }
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){
        if(id==6&&e.button()==1&&!finished){int c=boardSize(8,90),size=c*8,x=(width-size)/2,y=54;if(e.x()>=x&&e.x()<x+size&&e.y()>=y&&e.y()<y+size){int i=(int)((e.y()-y)/c)*8+(int)((e.x()-x)/c);if(!shown[i]){flags[i]=!flags[i];cue("click");}return true;}}
        if(e.button()==0)for(int i=actions.size()-1;i>=0;i--){var a=actions.get(i);if(e.x()>=a.x()&&e.x()<a.x()+a.w()&&e.y()>=a.y()&&e.y()<a.y()+a.h()){a.run().run();return true;}}
        return super.mouseClicked(e,dbl);
    }
    @Override public boolean keyPressed(KeyEvent e){
        int k=e.key();if(id==26||id==29){if(k>=GLFW.GLFW_KEY_A&&k<=GLFW.GLFW_KEY_Z){wordleLetter((char)('A'+k-GLFW.GLFW_KEY_A));return true;}if(k==GLFW.GLFW_KEY_ENTER||k==GLFW.GLFW_KEY_KP_ENTER){wordleSubmit();return true;}if(k==GLFW.GLFW_KEY_BACKSPACE){wordleBack();return true;}}
        if(id==4){if(k>=GLFW.GLFW_KEY_1&&k<=GLFW.GLFW_KEY_9){sudokuDigit(k-GLFW.GLFW_KEY_0);return true;}if(k==GLFW.GLFW_KEY_0||k==GLFW.GLFW_KEY_DELETE||k==GLFW.GLFW_KEY_BACKSPACE){sudokuDigit(0);return true;}}
        return super.keyPressed(e);
    }
    @Override public void onClose(){FortniteArcadeHub.open();}
    @Override public boolean isPauseScreen(){return false;}
}
