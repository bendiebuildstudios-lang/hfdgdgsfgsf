package uk.bendiebuildstudios.partygames;

import java.util.*;

/** Local practice opponent: hand-authored progressive sketches, no network or external AI. */
final class SoloDrawingMatch {
    static final int ROUNDS=6;
    static final long TURN_MS=45_000, BREAK_MS=3_500, REVEAL_MS=9_000;
    record Sketch(String word,List<String> answers,List<PartyDrawingGames.Stroke> ink){}
    private final List<Sketch> rounds;
    private final Random rng;
    private final List<PartyDrawingGames.Stroke> drawing=new ArrayList<>();
    private int index,score,botScore,correct,botCorrect,attempt;
    private long started,deadline,nextGuess;
    private String stage="DRAW",message="";
    SoloDrawingMatch(long now,Random random){
        rng=random;
        var pool=new ArrayList<>(sketches());Collections.shuffle(pool,random);
        rounds=List.copyOf(pool.subList(0,ROUNDS));begin(now);
    }
    private void begin(long now){
        started=now;deadline=now+TURN_MS;stage="DRAW";drawing.clear();attempt=0;nextGuess=now+6_000;
        message=playerTurn()?"Bot is waiting for your drawing.":"Watch the bot sketch, then type your guess.";
    }
    private boolean playerTurn(){return index%2==0;}
    boolean canDraw(){return stage.equals("DRAW")&&playerTurn();}
    boolean canGuess(){return stage.equals("DRAW")&&!playerTurn();}
    String stage(){return stage;}int index(){return index;}int score(){return score;}int botScore(){return botScore;}int correct(){return correct;}
    long remaining(long now){return Math.max(0,deadline-now);}
    String message(){return message;}
    String answer(){return canGuess()?"":rounds.get(index).word();}
    String hint(long now){
        if(!canGuess())return "";
        String word=rounds.get(index).word();var b=new StringBuilder();
        boolean first=now-started>=18_000;
        for(int i=0;i<word.length();i++){
            char c=word.charAt(i);
            if(c==' ')b.append("   ");
            else b.append(first&&(i==0||word.charAt(i-1)==' ')?Character.toUpperCase(c):'_').append(' ');
        }
        return b.toString().trim();
    }
    List<PartyDrawingGames.Stroke> ink(long now){
        if(playerTurn())return List.copyOf(drawing);
        var ink=rounds.get(index).ink();
        if(!stage.equals("DRAW"))return ink;
        int count=Math.min(ink.size(),Math.max(1,(int)Math.ceil(ink.size()*Math.max(0,now-started)/((double)REVEAL_MS))));
        return ink.subList(0,count);
    }
    boolean line(PartyDrawingGames.Stroke s,long now){
        if(!canDraw()||now>=deadline||s==null||drawing.size()>=650||!PartyDrawingRules.validStroke(s.x1(),s.y1(),s.x2(),s.y2(),s.pen(),s.weight(),12))return false;
        drawing.add(s);return true;
    }
    void clear(){if(canDraw()){drawing.clear();message="Bot is waiting for your drawing.";}}
    // Scripted local practice: require a nontrivial sketch before scoring.
    private boolean hasSketch(){
        int minX=1001,minY=1001,maxX=-1,maxY=-1,segments=0;double length=0;
        for(var s:drawing){if(s.pen()==11||s.weight()==0)continue;segments++;
            minX=Math.min(minX,Math.min(s.x1(),s.x2()));maxX=Math.max(maxX,Math.max(s.x1(),s.x2()));
            minY=Math.min(minY,Math.min(s.y1(),s.y2()));maxY=Math.max(maxY,Math.max(s.y1(),s.y2()));
            length+=Math.hypot(s.x2()-s.x1(),s.y2()-s.y1());
        }
        return segments>=3&&length>=160&&Math.max(maxX-minX,maxY-minY)>=80;
    }
    private void botCorrect(long now){
        botCorrect++;botScore+=PartyDrawingRules.score(deadline-now);score+=50;
        endTurn("Bot guessed correctly! +50 drawing points.",now);
    }
    boolean done(long now){
        if(!canDraw()||now>=deadline)return false;
        if(hasSketch())botCorrect(now);else endTurn("Bot couldn't guess this sketch.",now);
        return true;
    }
    boolean guess(String raw,long now){
        if(!canGuess()||now>=deadline)return false;
        String guess=PartyDrawingRules.guessKey(raw);
        if(guess.isBlank())return false;
        if(!rounds.get(index).answers().stream().map(PartyDrawingRules::guessKey).anyMatch(guess::equals)){
            message="Not quite — keep guessing!";return false;
        }
        correct++;int earned=PartyDrawingRules.score(deadline-now);score+=earned;botScore+=50;
        endTurn("Correct! +"+earned+" points.",now);return true;
    }
    private void endTurn(String prefix,long now){stage="BREAK";deadline=now+BREAK_MS;message=prefix+" The word was: "+rounds.get(index).word();}
    boolean tick(long now){
        if(stage.equals("RESULT"))return false;
        if(stage.equals("DRAW")&&playerTurn()&&now<deadline&&now>=nextGuess){
            nextGuess=now+7_000;
            if(hasSketch()){
                if(attempt>=2&&now-started>=25_000){botCorrect(now);return true;}
                var decoys=rounds.stream().filter(s->!s.word().equals(rounds.get(index).word())).toList();
                message="Bot guesses: "+decoys.get(rng.nextInt(decoys.size())).word()+"?";attempt++;return true;
            }
            if(!message.equals("Bot needs a little more detail.")){message="Bot needs a little more detail.";return true;}
        }
        if(now<deadline)return false;
        if(stage.equals("DRAW")){
            if(playerTurn()&&hasSketch())botCorrect(now);else endTurn("Time is up.",now);
            return true;
        }
        if(index+1>=ROUNDS){stage="RESULT";deadline=0;message="Practice complete! You guessed "+correct+"/"+(ROUNDS/2)+"; bot guessed "+botCorrect+"/"+(ROUNDS/2)+".";return true;}
        index++;begin(now);return true;
    }
    /** Built-in drawing primitives use the same normalized 1000x1000 canvas and color palette. */
    private static final class Ink{
        final List<PartyDrawingGames.Stroke> list=new ArrayList<>();
        void line(int c,int w,int x,int y,int a,int b){list.add(new PartyDrawingGames.Stroke(x,y,a,b,c,w));}
        void poly(int c,int w,int...v){for(int i=2;i+1<v.length;i+=2)line(c,w,v[i-2],v[i-1],v[i],v[i+1]);}
        void rect(int c,int w,int x,int y,int a,int b){poly(c,w,x,y,a,y,a,b,x,b,x,y);}
        void oval(int c,int w,int x,int y,int rx,int ry){arc(c,w,x,y,rx,ry,0,360);}
        void arc(int c,int w,int x,int y,int rx,int ry,int start,int end){
            int n=Math.max(4,(end-start)/15);int px=0,py=0;
            for(int i=0;i<=n;i++){double r=Math.toRadians(start+(end-start)*i/(double)n);
                int nx=x+(int)Math.round(Math.cos(r)*rx),ny=y+(int)Math.round(Math.sin(r)*ry);
                if(i>0)line(c,w,px,py,nx,ny);px=nx;py=ny;
            }
        }
        void dot(int c,int w,int x,int y){line(c,w,x,y,x,y);}
        Sketch sketch(String word,String...alias){
            var answers=new ArrayList<String>();answers.add(word);answers.addAll(List.of(alias));
            return new Sketch(word,List.copyOf(answers),List.copyOf(list));
        }
    }
    static List<Sketch> sketches(){
        List<Sketch> all=new ArrayList<>();Ink a;
        // Apple: two curved lobes, brown stem, green leaf.
        a=new Ink();a.arc(1,4,405,515,140,205,80,275);a.arc(1,4,595,515,140,205,-95,100);a.poly(1,4,425,315,500,355,575,315);a.poly(1,4,380,710,440,755,500,730,560,755,620,710);a.poly(9,4,500,350,510,245,550,195);a.poly(4,3,510,285,620,200,690,205,615,275,510,285);all.add(a.sketch("apple","red apple"));
        // Snowman.
        a=new Ink();a.oval(0,3,500,700,180,195);a.oval(0,3,500,420,135,140);a.oval(0,3,500,225,105,95);a.dot(0,4,467,205);a.dot(0,4,535,205);a.poly(2,3,500,225,595,240,500,250,500,225);a.arc(0,2,500,252,45,30,0,180);a.poly(9,3,365,425,235,330,200,285);a.poly(9,3,635,425,765,330,800,285);for(int i=0;i<3;i++)a.dot(0,4,500,370+i*65);a.rect(0,3,425,100,575,155);a.line(0,4,390,160,610,160);all.add(a.sketch("snowman","snow man"));
        // Rainbow.
        a=new Ink();for(int i=0;i<7;i++)a.arc(new int[]{1,2,3,4,5,6,7}[i],4,500,740,380-i*39,530-i*47,180,360);for(int x:new int[]{145,855}){a.oval(10,2,x,755,85,50);a.oval(10,2,x-55,730,50,45);a.oval(10,2,x+45,725,55,50);}all.add(a.sketch("rainbow"));
        // Umbrella.
        a=new Ink();a.arc(6,4,500,510,330,340,180,360);a.poly(6,4,170,510,235,465,300,510,365,465,430,510,500,465,570,510,635,465,700,510,765,465,830,510);a.line(0,3,500,170,500,780);a.arc(0,3,565,780,65,70,0,180);for(int i=0;i<5;i++)a.line(5,2,180+i*165,185,145+i*165,245);all.add(a.sketch("umbrella","rain umbrella"));
        // Rocket, flame and stars.
        a=new Ink();a.poly(0,3,385,690,385,400,410,270,500,105,590,270,615,400,615,690,385,690);a.oval(6,4,500,380,70,85);a.poly(1,3,385,540,280,670,280,760,385,690);a.poly(1,3,615,540,720,670,720,760,615,690);a.poly(2,4,450,700,410,820,500,925,590,820,550,700);a.poly(3,3,475,715,500,855,525,715);for(int x:new int[]{225,765}){a.line(3,2,x-25,220,x+25,220);a.line(3,2,x,185,x,255);}all.add(a.sketch("rocket","rocket ship","spaceship","space rocket"));
        // Pizza wedge.
        a=new Ink();a.poly(9,4,240,230,760,230,500,870,240,230);a.line(9,4,230,230,770,230);a.poly(3,4,263,265,737,265,500,817,263,265);for(int[] p:new int[][]{{375,350},{615,350},{500,480},{485,620}})a.oval(1,4,p[0],p[1],45,55);all.add(a.sketch("pizza","pizza slice","slice of pizza"));
        // Ice cream cone.
        a=new Ink();a.poly(9,4,345,505,655,505,500,925,345,505);for(int i=0;i<3;i++){a.line(9,2,370+i*55,550,510+i*25,830);a.line(9,2,630-i*55,550,490-i*25,830);}a.arc(8,4,500,390,185,165,180,360);a.poly(8,4,315,390,300,460,345,505,405,480,455,515,505,485,555,515,605,480,655,505,700,460,685,390);a.dot(1,4,500,205);all.add(a.sketch("ice cream","ice cream cone","icecream"));
        // Balloon.
        a=new Ink();a.oval(1,4,500,350,210,250);a.poly(1,3,500,600,465,650,535,650,500,600);a.poly(0,2,500,650,530,710,475,780,510,850,480,920);a.arc(8,3,460,320,125,170,195,255);all.add(a.sketch("balloon","red balloon"));
        // Lighthouse.
        a=new Ink();a.poly(0,3,380,850,415,325,585,325,620,850,380,850);a.rect(0,3,385,250,615,325);a.poly(1,4,360,250,500,130,640,250);a.rect(3,3,460,270,540,320);a.rect(0,3,475,720,525,850);a.line(1,4,405,480,595,480);a.line(1,4,395,650,605,650);for(int y:new int[]{230,285,340}){a.line(3,2,620,y,880,y-70);a.line(3,2,380,y,120,y-70);}a.poly(6,3,105,870,220,840,340,875,500,850,650,880,800,850,900,870);all.add(a.sketch("lighthouse","light house"));
        // Fish.
        a=new Ink();a.oval(2,4,460,505,240,195);a.poly(2,4,700,505,865,325,865,685,700,505);a.oval(0,3,325,445,45,55);a.dot(0,4,325,445);a.arc(0,2,320,565,75,50,0,135);a.poly(2,3,410,310,500,185,600,320);a.poly(2,3,470,695,550,790,610,675);a.oval(5,2,170,290,45,55);a.oval(5,2,100,165,35,45);all.add(a.sketch("fish","goldfish"));
        // Castle.
        a=new Ink();a.rect(0,3,235,370,765,820);for(int x:new int[]{235,615}){a.rect(0,3,x,265,x+150,820);a.poly(0,3,x,265,x,190,x+40,190,x+40,235,x+75,235,x+75,190,x+115,190,x+115,235,x+150,235,x+150,265);}a.poly(0,3,400,820,400,690,425,620,500,590,575,620,600,690,600,820);a.line(9,3,500,590,500,820);a.rect(6,3,285,400,335,500);a.rect(6,3,665,400,715,500);a.poly(0,3,425,370,425,310,475,310,475,370,525,370,525,310,575,310,575,370);a.line(0,3,500,310,500,105);a.poly(1,3,500,105,625,150,500,195);all.add(a.sketch("castle","fortress"));
        // Sailboat.
        a=new Ink();a.poly(9,4,220,655,780,655,670,790,330,790,220,655);a.line(0,3,500,150,500,655);a.poly(6,3,485,190,250,620,485,620,485,190);a.poly(1,3,515,250,735,620,515,620,515,250);a.poly(5,3,90,835,230,800,360,835,500,805,640,835,770,800,910,835);all.add(a.sketch("sailboat","sail boat","boat"));
        // Cactus.
        a=new Ink();a.poly(4,4,430,790,430,250,450,180,500,145,550,180,570,250,570,790,430,790);a.poly(4,4,430,530,310,530,265,480,265,315,300,275,335,315,335,440,430,440);a.poly(4,4,570,610,690,610,735,560,735,385,700,345,665,385,665,520,570,520);for(int i=0;i<5;i++){a.line(4,2,465,280+i*95,445,260+i*95);a.line(4,2,535,310+i*90,555,290+i*90);}a.poly(9,3,350,790,650,790,625,905,375,905,350,790);all.add(a.sketch("cactus"));
        // Sunflower.
        a=new Ink();a.oval(9,4,500,345,110,130);for(int i=0;i<10;i++){double v=i*Math.PI/5;int x=500+(int)(Math.cos(v)*175),y=345+(int)(Math.sin(v)*190);a.oval(3,3,x,y,60,75);}a.line(4,4,500,475,500,900);a.poly(4,4,500,700,385,600,285,620,400,700,500,700);a.poly(4,4,500,800,615,700,730,720,620,800,500,800);all.add(a.sketch("sunflower","flower"));
        // Moon and stars.
        a=new Ink();a.arc(3,4,475,500,270,335,70,290);a.arc(3,4,650,500,245,300,105,255);for(int[] p:new int[][]{{745,185},{830,420},{735,730}}){int x=p[0],y=p[1];a.poly(3,3,x,y-45,x+15,y-15,x+55,y-15,x+25,y+10,x+35,y+50,x,y+25,x-35,y+50,x-25,y+10,x-55,y-15,x-15,y-15,x,y-45);}all.add(a.sketch("moon","crescent moon"));
        // Train.
        a=new Ink();a.rect(6,4,180,465,500,700);a.rect(1,4,500,325,785,700);a.rect(5,3,560,390,720,510);a.rect(0,3,230,335,320,465);a.rect(0,3,210,305,340,335);for(int x:new int[]{270,445,610,750})a.oval(0,4,x,735,65,75);a.poly(0,3,150,800,850,800);a.poly(10,2,275,305,255,245,300,190,265,130);all.add(a.sketch("train","steam train","locomotive"));
        return List.copyOf(all);
    }
}