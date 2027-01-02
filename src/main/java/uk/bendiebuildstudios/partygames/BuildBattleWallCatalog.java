package uk.bendiebuildstudios.partygames;

import java.util.List;

/** Pure visual palette; wall shape and collision remain the fixed Build Battle plot. */
final class BuildBattleWallCatalog {
    static final String CLASSIC="buildbattle_wall_classic";
    record Style(String id,String name,int price,String base,String upper,String post,String trim){}
    static final List<Style> STYLES=List.of(
        new Style(CLASSIC,"Classic",0,"sandstone","green_terracotta","stripped_oak_log","oak_planks"),
        new Style("buildbattle_wall_marble","Marble Hall",300,"smooth_quartz","white_concrete","polished_diorite","calcite"),
        new Style("buildbattle_wall_cherry","Cherry Garden",350,"cherry_planks","pink_terracotta","stripped_cherry_log","pink_concrete"),
        new Style("buildbattle_wall_ice","Glacier",400,"packed_ice","blue_ice","quartz_block","smooth_quartz"),
        new Style("buildbattle_wall_castle","Castle Keep",400,"stone_bricks","mossy_stone_bricks","stripped_spruce_log","spruce_planks"),
        new Style("buildbattle_wall_candy","Candy Workshop",450,"magenta_terracotta","pink_concrete","white_concrete","purple_concrete"),
        new Style("buildbattle_wall_ocean","Ocean Temple",500,"prismarine_bricks","dark_prismarine","sea_lantern","prismarine"),
        new Style("buildbattle_wall_space","Deep Space",550,"deepslate_tiles","blackstone","polished_blackstone","amethyst_block"),
        new Style("buildbattle_wall_nether","Nether Palace",600,"polished_blackstone_bricks","crimson_planks","stripped_crimson_stem","gilded_blackstone"),
        new Style("buildbattle_wall_gold","Royal Gold",800,"chiseled_sandstone","yellow_terracotta","gold_block","smooth_quartz")
    );
    private BuildBattleWallCatalog(){}
    static Style find(String id){if(id==null)return null;for(var style:STYLES)if(style.id().equals(id))return style;return null;}
    static Style resolved(String id){var value=find(id);return value==null?STYLES.getFirst():value;}
    static String texture(String material){return switch(material){case "smooth_quartz"->"quartz_block_bottom";case "quartz_block"->"quartz_block_side";default->material;};}
}
