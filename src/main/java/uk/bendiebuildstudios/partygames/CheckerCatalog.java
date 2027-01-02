package uk.bendiebuildstudios.partygames;

import java.util.*;
/** Shared catalogue across shop, locker, full board, popout, tabletop renderer and peer validation. */
final class CheckerCatalog {
    enum Kind{PIECES,BOARDS,PACKS}
    record Offer(String id,String name,int price,Kind kind){}
    record Board(Offer offer,int light,int dark){}
    record Piece(Offer offer,int art){}
    record Pack(Offer offer,List<String> boards,List<String> pieces){
        List<String> contents(){var ids=new ArrayList<String>(boards);ids.addAll(pieces);return List.copyOf(ids);}
    }
    private static Board board(String id,String name,int price,int light,int dark){return new Board(new Offer("checker_board_"+id,name+" Board",price,Kind.BOARDS),light,dark);}
    private static Piece piece(String id,String name,int price,int art){return new Piece(new Offer("checker_piece_"+id,name+" Pieces",price,Kind.PIECES),art);}
    private static Pack pack(String id,String name,int price,List<String> boards,List<String> pieces){return new Pack(new Offer("checker_pack_"+id,name+" Pack",price,Kind.PACKS),boards.stream().map(s->"checker_board_"+s).toList(),pieces.stream().map(s->"checker_piece_"+s).toList());}
    static final List<Board> BOARDS=List.of(
        board("classic","Classic",0,0xffece9e2,0xff28282b),
        board("candy","Candy",150,0xffffc6e6,0xff4a6bd9),
        board("royal","Royal",150,0xffe8d18c,0xff263c72),
        board("nebula","Nebula",200,0xffd6c8ff,0xff35305c),
        board("lunar","Lunar",160,0xffdce3ea,0xff414a62),
        board("gilded","Gilded",210,0xffffdb8a,0xff5b2038),
        board("marble","Marble",180,0xffe2f0e9,0xff32685f),
        board("forest","Enchanted Forest",170,0xffc4d595,0xff34513a),
        board("bloom","Cherry Blossom",180,0xffffd5e6,0xff783866),
        board("glacier","Glacier",180,0xffc8efff,0xff325c9b),
        board("ember","Ember",190,0xffffcb91,0xff793d32),
        board("neon","Neon",210,0xffa5f2cb,0xff242a52),
        board("pixel","Pixel Arcade",160,0xffffe7a7,0xff674b9b));
    static final List<Piece> PIECES=List.of(
        piece("classic","Classic",0,-1),
        piece("gummy","Gummy",80,0),
        piece("lollipop","Lollipop",80,1),
        piece("jellybean","Jellybean",80,2),
        piece("star","Star",100,3),
        piece("heart","Heart",100,4),
        piece("moon","Moon",120,5),
        piece("planet","Planet",140,6),
        piece("crown","Crown",150,7),
        piece("gem","Crystal Gem",140,8),
        piece("mushroom","Mushroom",120,9),
        piece("flower","Flower",130,10),
        piece("snowflake","Snowflake",140,11),
        piece("flame","Flame",140,12),
        piece("lightning","Lightning",130,13),
        piece("shield","Shield",150,14));
    static final List<Pack> PACKS=List.of(
        pack("candy","Candy",250,List.of("candy"),List.of("gummy","lollipop","jellybean")),
        pack("cosmic","Cosmic",490,List.of("nebula","lunar"),List.of("moon","planet")),
        pack("treasure","Treasure",535,List.of("gilded","marble"),List.of("crown","gem")),
        pack("woodland","Woodland",480,List.of("forest","bloom"),List.of("mushroom","flower")),
        pack("frostfire","Frostfire",515,List.of("glacier","ember"),List.of("snowflake","flame")),
        pack("arcade","Arcade",510,List.of("neon","pixel"),List.of("lightning","shield")));
    static List<Offer> offers(Kind kind){return switch(kind){case BOARDS->BOARDS.stream().map(Board::offer).toList();case PIECES->PIECES.stream().map(Piece::offer).toList();case PACKS->PACKS.stream().map(Pack::offer).toList();};}
    static Offer offer(String id){for(Kind kind:Kind.values())for(Offer o:offers(kind))if(o.id().equals(id))return o;return null;}
    static Pack pack(String id){for(Pack p:PACKS)if(p.offer().id().equals(id))return p;return null;}
    static boolean validBoard(String id){return BOARDS.stream().anyMatch(b->b.offer().id().equals(id));}
    static boolean validPiece(String id){return PIECES.stream().anyMatch(p->p.offer().id().equals(id));}
    static int boardColor(String id,boolean light){for(Board b:BOARDS)if(b.offer().id().equals(id))return light?b.light():b.dark();return light?BOARDS.getFirst().light():BOARDS.getFirst().dark();}
    static int art(String id){for(Piece p:PIECES)if(p.offer().id().equals(id))return p.art();return -1;}
    static boolean newArt(int art){return art>=5;}
    static int artColumn(int art){return newArt(art)?art-5:art;}
    static int artCell(int art){return newArt(art)?32:96;}
    static int artColumns(int art){return newArt(art)?10:5;}
    static float u0(int art){int s=artCell(art);return (artColumn(art)*s+.5f)/(artColumns(art)*s);}
    static float u1(int art){int s=artCell(art);return ((artColumn(art)+1)*s-.5f)/(artColumns(art)*s);}
    static float v0(int art,boolean red){int s=artCell(art);return ((red?0:s)+.5f)/(2*s);}
    static float v1(int art,boolean red){int s=artCell(art);return ((red?s:s*2)-.5f)/(2*s);}
    private CheckerCatalog(){}
}
