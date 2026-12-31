package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.List;

/** A decorative 5×7 parade-light sign. Coordinates are artwork only, not real drone flight instructions. */
final class PartyParadeSkyText {
    record Pixel(int column,int row,int letter){}
    record Arrival(double progress,boolean arrived){}
    private static final String WORD="DISNEYLAND";
    private static final List<Pixel> PIXELS=make();
    private PartyParadeSkyText(){}
    private static String[] glyph(char c){return switch(c){
        case 'D'->new String[]{"11110","10001","10001","10001","10001","10001","11110"};
        case 'I'->new String[]{"11111","00100","00100","00100","00100","00100","11111"};
        case 'S'->new String[]{"01111","10000","10000","01110","00001","00001","11110"};
        case 'N'->new String[]{"10001","11001","11001","10101","10011","10011","10001"};
        case 'E'->new String[]{"11111","10000","10000","11110","10000","10000","11111"};
        case 'Y'->new String[]{"10001","10001","01010","00100","00100","00100","00100"};
        case 'L'->new String[]{"10000","10000","10000","10000","10000","10000","11111"};
        case 'A'->new String[]{"01110","10001","10001","11111","10001","10001","10001"};
        default->throw new IllegalArgumentException("Unknown sign glyph");
    };}
    private static List<Pixel> make(){
        var points=new ArrayList<Pixel>();
        for(int letter=0;letter<WORD.length();letter++){
            String[] g=glyph(WORD.charAt(letter));
            // Serpentine ordering sweeps through one letter at a time.
            for(int row=0;row<7;row++)for(int k=0;k<5;k++){
                int col=(row&1)==0?k:4-k;
                if(g[row].charAt(col)=='1')points.add(new Pixel(letter*6+col,6-row,letter));
            }
        }
        return List.copyOf(points);
    }
    static List<Pixel> pixels(){return PIXELS;}
    static int width(){return WORD.length()*6-1;}
    static Arrival arrival(int index,double show){
        if(index<0||index>=PIXELS.size())throw new IllegalArgumentException("Unknown artwork point");
        if(!Double.isFinite(show))return null;
        double start=.18+.36*index/(PIXELS.size()-1d);
        if(show<start)return null;
        double raw=Math.max(0,Math.min(1,(show-start)/.15));
        return new Arrival(raw*raw*(3-2*raw),raw>=1);
    }
}
