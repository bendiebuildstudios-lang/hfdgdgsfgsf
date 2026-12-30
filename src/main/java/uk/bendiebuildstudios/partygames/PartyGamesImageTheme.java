package uk.bendiebuildstudios.partygames;

import java.util.List;
import net.minecraft.resources.Identifier;

/** Image assets bundled with the client mod. Numbers are stable IDs within each theme. */
public final class PartyGamesImageTheme {
    public enum Theme {
        IMAGINEFUN("imaginefun","ImagineFun",java.util.stream.IntStream.rangeClosed(1,40).mapToObj(i->"item_"+i).toList()),
        FOOD("food", "Food", List.of(
            "apple",
            "avocado",
            "bacon",
            "banana",
            "broccoli",
            "burger",
            "burrito",
            "cake",
            "carrot",
            "cheese",
            "chocolate",
            "cookie",
            "corn",
            "crossiant",
            "cupcake",
            "donut",
            "dumpling",
            "egg",
            "fried_chicken",
            "fries",
            "grape",
            "hotdog",
            "icecream",
            "meatball",
            "melon",
            "muffin",
            "oramge",
            "pancakes",
            "pasta",
            "pizzaa",
            "popcorn",
            "pretzel",
            "ramen",
            "sandwich",
            "strawberry",
            "sushi",
            "waffle",
            "nacho",
            "taco",
            "toast"
        )),
        FORTNITE("fortnite", "Fortnite", List.of(
            "agent_jones",
            "battlebus",
            "battle_star_chapter_2_icon_fortnite",
            "stormki",
            "bigpot",
            "boogie_bomb_item_fortnite",
            "bush_item_fortnite",
            "chest",
            "chug_jug",
            "chug_splash_item_fortnite",
            "cozy_campfire_trap_fortnite",
            "damage_trap_trap_fortnite",
            "gliders_item_fortnite",
            "grappler",
            "icon_vbucks",
            "infinity_blade",
            "jump_pad",
            "jetpack_v4_20_item_fortnite",
            "mythic_goldfish_item_fortnite",
            "pickaxe_chapter_3_pickaxe_fortnite",
            "port_a_fort_item_fortnite",
            "reboot_van_c3s1_feature_fortnite",
            "rift_to_go",
            "self_revive_device_item_fortnite",
            "shockwave",
            "slurpjuice",
            "burger",
            "supply_drop_container_fortnite",
            "supply_llama_container_fortnite",
            "the_flowberry_fizz",
            "the_medkit",
            "tomato_head",
            "victory_crown_item_fortnite",
            "backbling",
            "emote",
            "medallion",
            "stink_grenade",
            "victory_royale",
            "zeropoint"
        )),
        MARVEL("marvel", "Marvel", List.of(
            "am",
            "bp",
            "bw",
            "ca",
            "cm",
            "dd",
            "do",
            "dp",
            "ds",
            "e",
            "gal",
            "gam",
            "gamo",
            "gg",
            "gr",
            "gro",
            "haw",
            "joh",
            "lok",
            "mag",
            "moo",
            "mr",
            "qui",
            "red",
            "roc",
            "san",
            "she",
            "sil",
            "sm",
            "sta",
            "tha",
            "tho",
            "vis",
            "wand",
            "wolv",
            "x",
            "to"
        )),
        DISNEY("disney", "Disney", List.of(
            "alien",
            "aurora",
            "baloo",
            "baymax",
            "beast",
            "dory",
            "genie",
            "hook",
            "jackjack",
            "lilo",
            "male",
            "bolt",
            "migueel",
            "moana",
            "peter_pan",
            "pumba",
            "racehorse",
            "simba",
            "slinky",
            "snow_white",
            "stitch",
            "tigger",
            "tinkerbelle",
            "winnie",
            "woody",
            "balloongrandpa",
            "beauty",
            "chefrat",
            "clownfish",
            "demigod",
            "judy",
            "longhair_princess",
            "racecar",
            "runningboi",
            "scrooge",
            "snowqueen",
            "space",
            "storybook_girl",
            "strongman",
            "tapdancingrabbit",
            "wishmaster"
        )),
        POKEMON("pokemon","Pokémon",List.of("aipom", "ash_ketchum", "bulbasaur", "charmander", "chimchar", "diglett", "ditto", "eevee", "furret", "gardevoir", "gastly", "gengar", "glaceon", "jigglypuff", "lapras", "lucario", "meowth", "mew", "mewtwo", "mimikyu", "mudkip", "munna", "nurse_joy", "pancham", "psyduck", "pikachu", "piplup", "professor_oak", "snivy", "snorlax", "spheal", "squirtle", "sylveon", "team_rocket", "togepi", "torchic", "totodile", "vulpix", "wailord", "wooper"));

        private final String id;
        private final String displayName;
        private final List<String> images;

        Theme(String id, String displayName, List<String> images) {
            this.id = id;
            this.displayName = displayName;
            this.images = images;
        }

        public String id() { return id; }
        public String displayName() { return displayName; }
        public int imageCount() { return images.size(); }
        public String imageId(int number) {
            return number < 1 || number > images.size() ? "" : images.get(number - 1);
        }
        public String imageName(int number) {
            if(number<1||number>images.size())return "Unknown picture";
            if(this==IMAGINEFUN)return ParkItems.name(number);
            String id=images.get(number-1);
            return switch (id) {
                case "space" -> "Buzz Lightyear";
                case "male" -> "Maleficent";
                case "burger" -> "Durr Burger";
                case "stormki" -> "Storm King";
                case "mythic_goldfish_item_fortnite" -> "MYTHIC GOLDFISH!";
                case "tomato_head" -> "B-O-O-O-O-O!";
                case "am" -> "Ant-Man";
                case "bp" -> "Black Panther";
                case "bw" -> "Black Widow";
                case "ca" -> "Captain America";
                case "cm" -> "Captain Marvel";
                case "dd" -> "Daredevil";
                case "do" -> "Doctor Octopus";
                case "dp" -> "Deadpool";
                case "ds" -> "Doctor Strange";
                case "e" -> "Electro";
                case "gal" -> "Galactus";
                case "gam" -> "Gambit";
                case "gamo" -> "Gamora";
                case "gg" -> "Green Goblin";
                case "gr" -> "Ghost Rider";
                case "gro" -> "Groot";
                case "haw" -> "Hawkeye";
                case "joh" -> "Johnny Storm";
                case "lok" -> "Loki";
                case "mag" -> "Magneto";
                case "moo" -> "Moon Knight";
                case "mr" -> "Mister Fantastic";
                case "qui" -> "Quicksilver";
                case "red" -> "Red Skull";
                case "roc" -> "Rocket Raccoon";
                case "san" -> "Sandman";
                case "she" -> "She-Hulk";
                case "sil" -> "Silver Surfer";
                case "sm" -> "Spider-Man";
                case "sta" -> "Star-Lord";
                case "tha" -> "Thanos";
                case "tho" -> "Thor";
                case "vis" -> "Vision";
                case "wand" -> "Scarlet Witch";
                case "wolv" -> "Wolverine";
                case "x" -> "Weapon X";
                case "to" -> "Tony Stark / Iron Man";
                case "tinkerbelle" -> "Tinker Bell";
                case "bolt" -> "Bolt";
                case "wishmaster" -> "Aladdin";
                case "migueel" -> "Miguel";
                case "peter_pan" -> "Peter Pan";
                case "chefrat" -> "Remy";
                case "clownfish" -> "Nemo";
                case "racecar" -> "Lightning McQueen";
                case "balloongrandpa" -> "Carl Fredricksen";
                case "tapdancingrabbit" -> "Thumper";
                case "beauty" -> "Belle";
                case "longhair_princess" -> "Rapunzel";
                case "pizzaa" -> "Pizza";
                case "oramge" -> "Orange";
                case "crossiant" -> "Croissant";
                case "icecream" -> "Ice Cream";
                case "fried_chicken" -> "Fried Chicken";
                default -> java.util.Arrays.stream(id.split("_"))
                    .map(part -> part.isEmpty() ? part : Character.toUpperCase(part.charAt(0)) + part.substring(1))
                    .collect(java.util.stream.Collectors.joining(" "));
            };
        }

        public Identifier textureFor(int number) {
            if (number < 1 || number > images.size()) {
                return Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, "missingno");
            }
            String assetId=images.get(number-1);
            if(id.equals("marvel")&&(assetId.equals("ca")||assetId.equals("sm")))assetId+="_updated";
            if(id.equals("disney")&&assetId.equals("bolt")&&net.minecraft.client.Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath("partygames","textures/bingo/disney/bolt.png")).isEmpty())
                return Identifier.fromNamespaceAndPath("minecraft","textures/item/bone.png");
            if(id.equals("disney")&&assetId.equals("beauty"))assetId="belle";
            else if(id.equals("disney")&&assetId.equals("tapdancingrabbit"))assetId="beauty";
            return Identifier.fromNamespaceAndPath(
                PartyGamesClient.MOD_ID,
                "textures/bingo/" + id + "/" + assetId + ".png"
            );
        }
    }

    private PartyGamesImageTheme() {}
}
