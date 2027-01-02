package uk.bendiebuildstudios.partygames;

import java.util.List;

/** Independent, fixed catalogue for the virtual TNT Tag appearance slot. */
final class TntTagCatalog {
    static final String CLASSIC="tnt_skin_classic";
    record Offer(String id,String name,int price,int accent,String description){}
    private static final List<Offer> OFFERS=List.of(
        new Offer(CLASSIC,"Classic TNT",0,0xffee5b49,"The original red TNT block."),
        new Offer("tnt_skin_gold","Gold Rush",150,0xffffc44f,"Solid gold bands and amber fuse."),
        new Offer("tnt_skin_arctic","Arctic",200,0xff85e5ff,"Frosted cyan with ice-blue bands."),
        new Offer("tnt_skin_toxic","Toxic Lime",225,0xff9df45d,"Hazard stripes with vivid green."),
        new Offer("tnt_skin_galaxy","Galaxy",325,0xffc1a6ff,"Midnight purple and tiny stars."),
        new Offer("tnt_skin_candy","Candy Pop",275,0xffff9ad4,"Pink candy stripe with soft mint."),
        new Offer("tnt_skin_obsidian","Obsidian",400,0xffff8b56,"Dark stone with molten-orange seams.")
    );
    private TntTagCatalog(){}
    static List<Offer> offers(){return OFFERS;}
    static Offer offer(String id){for(var offer:OFFERS)if(offer.id().equals(id))return offer;return null;}
}
