package uk.bendiebuildstudios.partygames;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.Set;

/** Pure Hangman rules. The authoritative word never leaves the host until the round ends. */
final class HangmanRound {
    static final int MAX_WRONG=6;
    record Word(String answer,String category){}
    record Result(boolean accepted,int points){}
    private static final List<Word> WORDS=List.of(
        new Word("CREEPER","Minecraft"),new Word("DIAMOND","Minecraft"),new Word("VILLAGER","Minecraft"),
        new Word("REDSTONE","Minecraft"),new Word("ENDERDRAGON","Minecraft"),new Word("OBSIDIAN","Minecraft"),
        new Word("PICKAXE","Minecraft"),new Word("AMETHYST","Minecraft"),new Word("TURTLE","Minecraft"),
        new Word("PANDAS","Animals"),new Word("GIRAFFE","Animals"),new Word("DOLPHIN","Animals"),
        new Word("BUTTERFLY","Animals"),new Word("ELEPHANT","Animals"),new Word("CHAMELEON","Animals"),
        new Word("PENGUIN","Animals"),new Word("OCTOPUS","Animals"),new Word("SQUIRREL","Animals"),
        new Word("PINEAPPLE","Food"),new Word("STRAWBERRY","Food"),new Word("PANCAKE","Food"),
        new Word("CUPCAKE","Food"),new Word("SPAGHETTI","Food"),new Word("AVOCADO","Food"),
        new Word("WATERMELON","Food"),new Word("POPCORN","Food"),new Word("SANDWICH","Food"),
        new Word("ASTRONAUT","Adventure"),new Word("TELESCOPE","Adventure"),new Word("MOUNTAIN","Adventure"),
        new Word("TREASURE","Adventure"),new Word("RAINBOW","Adventure"),new Word("VOLCANO","Adventure"),
        new Word("LIGHTHOUSE","Places"),new Word("LIBRARY","Places"),new Word("AQUARIUM","Places"),
        new Word("ROLLERCOASTER","Places"),new Word("PLAYGROUND","Places"),new Word("HOSPITAL","Places"),
        new Word("BICYCLE","Things"),new Word("KEYBOARD","Things"),new Word("CAMERA","Things"),
        new Word("GUITAR","Things"),new Word("UMBRELLA","Things"),new Word("BACKPACK","Things"),
        new Word("MAGNET","Things"),new Word("TELEVISION","Things"),new Word("COMPASS","Things"),
        new Word("SKATEBOARD","Things"),new Word("SNOWMAN","Things"),new Word("KANGAROO","Animals")
    );
    static Word randomWord(String previous,Random random){
        Word next;
        do{next=WORDS.get(random.nextInt(WORDS.size()));}while(next.answer().equals(previous));
        return next;
    }

    private final Word word;
    private final Set<Character> guessed=new LinkedHashSet<>();
    private final Set<String> wrongWords=new LinkedHashSet<>();
    private int wrong;
    private boolean solved;

    HangmanRound(Word word){
        if(word==null||!word.answer().matches("[A-Z]{3,16}"))throw new IllegalArgumentException("Invalid Hangman word");
        this.word=word;
    }
    int wrong(){return wrong;}
    boolean won(){return solved;}
    boolean finished(){return solved||wrong>=MAX_WRONG;}
    String category(){return word.category();}
    String answer(){return word.answer();}
    String guessedLetters(){
        StringBuilder result=new StringBuilder();
        for(char c:guessed)result.append(c);
        return result.toString();
    }
    String masked(){
        if(finished())return word.answer();
        StringBuilder result=new StringBuilder();
        for(char c:word.answer().toCharArray())result.append(guessed.contains(c)?c:'_');
        return result.toString();
    }
    Result guess(String input){
        if(finished()||input==null)return new Result(false,0);
        String guess=input.strip().toUpperCase(Locale.ROOT);
        if(!guess.matches("[A-Z]{1,16}"))return new Result(false,0);
        if(guess.length()==1){
            char c=guess.charAt(0);
            if(!guessed.add(c))return new Result(false,0);
            int hits=0;
            for(char v:word.answer().toCharArray())if(v==c)hits++;
            if(hits==0)wrong++;
            else{
                solved=word.answer().chars().allMatch(v->guessed.contains((char)v));
            }
            return new Result(true,hits+(solved?3:0));
        }
        if(guess.length()!=word.answer().length())return new Result(false,0);
        if(guess.equals(word.answer())){
            int remaining=(int)word.answer().chars().filter(c->!guessed.contains((char)c)).count();
            solved=true;
            return new Result(true,remaining+3);
        }
        if(!wrongWords.add(guess))return new Result(false,0);
        wrong++;
        return new Result(true,0);
    }
}
