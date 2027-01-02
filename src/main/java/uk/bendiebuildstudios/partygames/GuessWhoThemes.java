package uk.bendiebuildstudios.partygames;

import com.google.gson.*;
import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.registries.BuiltInRegistries;

/** Local editable head packs. Built-in heads are original block-style designs; held heads keep exact components. */
final class GuessWhoThemes {
    record Head(String name,int color,int accent,int variant,String stack){}
    private static final Path FILE=FabricLoader.getInstance().getConfigDir().resolve("party-guesswho-themes.json");
    private static final LinkedHashMap<String,List<Head>> THEMES=new LinkedHashMap<>();
    private static boolean loaded;
    private static final int[] COLORS={0xd84042,0xe59538,0xf1c85a,0x449d62,0x4e82cf,0x9e65c9,0xe88ba8,0x6a5344,0x3fadaf,0xebcdab,0x54495d,0xc1c9ce};
    private static final int[] DISNEY={0x21212a,0xe85d91,0xedeee9,0xf3b237,0xc68b46,0xf0cba8,0x944528,0x6a8fcc,0x95d7ee,0xdabfa7,0xbf765e,0x5c9957,0x5b8bc6,0x8bc88a,0x4b5e9a,0xaf8845,0xd0a181,0x60536f,0xf4a343,0xd4942f,0x6c9dc4,0xc66e9a,0x714b2a,0xe0e5e9};
    private static final int[] FOOD={0xdc3942,0xead154,0xe89639,0x577938,0xdb6151,0x965535,0xedc38a,0xf1d5a0,0xb08655,0xe45e7b,0xf2e1ad,0x945aa8,0xf2d34f,0xf09d39,0x7dba68,0xc8754e,0x744e3b,0xe6aa64,0xf2ba75,0x739c4f,0xcc6754,0xded5b4,0x9c684b,0xf0ac59};
    private GuessWhoThemes(){}
    private static List<Head> defaults(String csv,int[] colors){
        String[] n=csv.split(",");var out=new ArrayList<Head>();for(int i=0;i<n.length;i++)out.add(new Head(n[i],colors[i%colors.length],COLORS[(i*5+3)%COLORS.length],i,""));return List.copyOf(out);
    }
    static void load(){
        if(loaded)return;loaded=true;
        THEMES.put("disney",defaults("Mickey,Minnie,Donald,Daisy,Goofy,Woody,Jessie,Buzz,Elsa,Anna,Ariel,Kermit,Stitch,Alien,Sully,Belle,Aladdin,Maleficent,Simba,Pooh,Baymax,Piglet,Chip,Olaf",DISNEY));
        THEMES.put("food",defaults("Apple,Banana,Orange,Avocado,Tomato,Burger,Fries,Pizza,Sushi,Donut,Cupcake,Grapes,Lemon,Carrot,Watermelon,Taco,Cookie,Toast,Pancake,Broccoli,Strawberry,Ice Cream,Chocolate,Popcorn",FOOD));
        THEMES.put("youtuber",defaults("DanTDM,Stampy,PopularMMOs,LDShadowLady,SmallishBeans,Ph1LzA,CaptainSparklez,Technoblade,Dream,GeorgeNotFound,Sapnap,BadBoyHalo,Skeppy,TommyInnit,Tubbo,Ranboo,Fundy,Grian,Mumbo Jumbo,GoodTimesWithScar,PearlescentMoon,FalseSymmetry,EthosLab,Shubble",COLORS));
        try{
            if(!Files.isRegularFile(FILE))return;var root=JsonParser.parseString(Files.readString(FILE)).getAsJsonObject();
            for(var e:root.entrySet()){if(THEMES.size()>=32&&!THEMES.containsKey(e.getKey()))continue;if(!validKey(e.getKey()))continue;
                try{THEMES.put(e.getKey(),decode(e.getValue().getAsJsonArray(),false));}catch(RuntimeException ignored){}
            }
        }catch(Exception ignored){}
    }
    private static boolean validKey(String k){return k.matches("[a-z0-9_-]{1,24}");}
    static String key(String s){return s.toLowerCase(Locale.ROOT);}
    static String clean(String s){return s==null?"":s.replaceAll("[\\p{Cntrl}§]"," ").trim();}
    static Set<String> names(){load();return Set.copyOf(THEMES.keySet());}
    static List<Head> get(String key){load();return THEMES.getOrDefault(key(key),List.of());}
    static JsonArray encode(List<Head> heads){
        var a=new JsonArray();for(var h:heads){var q=new JsonObject();q.addProperty("name",h.name());q.addProperty("color",h.color());q.addProperty("accent",h.accent());q.addProperty("variant",h.variant());q.addProperty("stack",h.stack());a.add(q);}return a;
    }
    static List<Head> decode(JsonArray a,boolean full){
        if(a==null||a.size()>24||full&&a.size()!=24)throw new IllegalArgumentException("24 heads required");
        var out=new ArrayList<Head>();var names=new HashSet<String>();int total=0;
        for(var e:a){var q=e.getAsJsonObject();String n=clean(q.get("name").getAsString()),stack=q.get("stack").getAsString();
            int color=q.get("color").getAsInt(),accent=q.get("accent").getAsInt(),variant=q.get("variant").getAsInt();total+=stack.length();
            if(n.isBlank()||n.length()>30||!names.add(key(n))||color<0||color>0xffffff||accent<0||accent>0xffffff||variant<0||variant>23||stack.length()>1600||total>24_000)throw new IllegalArgumentException("Invalid head");
            if(!stack.isBlank()){var item=HeldModel.decode(stack,"");if(!isHead(item))throw new IllegalArgumentException("Not a skull");}
            out.add(new Head(n,color,accent,variant,stack));
        }return List.copyOf(out);
    }
    private static boolean isHead(ItemStack item){
        if(item==null||item.isEmpty())return false;
        String id=BuiltInRegistries.ITEM.getKey(item.getItem()).toString();return id.endsWith("_head")||id.endsWith("_skull");
    }
    static String save(String theme,int index,String raw){
        load();theme=key(theme);String name=clean(raw);
        if(!validKey(theme)||name.isBlank()||name.length()>30)return "Use a short theme ID and head name.";
        if(!THEMES.containsKey(theme)&&THEMES.size()>=32)return "Too many themes.";
        var p=Minecraft.getInstance().player;if(p==null||!isHead(p.getMainHandItem()))return "Hold a custom player head or skull in your main hand.";
        String stack=HeldModel.encode(p.getMainHandItem());return saveModel(theme,index,name,stack);
    }
    static boolean acceptsTransfer(ItemStack stack){return isHead(stack);}
    static String transfer(String theme,int index,String name,String snapshot){
        if(!PartyGamesClient.authorizedDeveloper()||snapshot==null||!snapshot.startsWith("nbt64:")||!isHead(HeldModel.decode(snapshot,"")))return "A complete saved player head/skull and developer access are required.";
        return saveModel(theme,index,name,snapshot);
    }
    private static String saveModel(String theme,int index,String raw,String stack){
        load();theme=key(theme);String name=clean(raw);
        if(!validKey(theme)||name.isBlank()||name.length()>30)return "Use a short theme ID and head name.";
        if(!THEMES.containsKey(theme)&&THEMES.size()>=32)return "Too many themes.";
        if(stack.isBlank()||stack.length()>1600)return "Head data is too large to share in Guess Who; no head was changed.";
        var next=new ArrayList<>(get(theme));if(index<0)index=next.size();if(index<0||index>=24||index>next.size())return "Select an existing slot 1–24, or append the next slot.";
        for(int i=0;i<next.size();i++)if(i!=index&&next.get(i).name().equalsIgnoreCase(name))return "Use a unique candidate name.";
        var h=new Head(name,COLORS[index%COLORS.length],COLORS[(index+5)%COLORS.length],index,stack);
        if(index==next.size())next.add(h);else next.set(index,h);
        if(next.stream().mapToInt(v->v.stack().length()).sum()>24_000)return "Theme head data exceeds the safe relay size.";
        var old=THEMES.put(theme,List.copyOf(next));
        try{var root=new JsonObject();for(var e:THEMES.entrySet())root.add(e.getKey(),encode(e.getValue()));
            Files.createDirectories(FILE.getParent());var tmp=FILE.resolveSibling(FILE.getFileName()+".tmp");Files.writeString(tmp,root.toString());
            try{Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE);}catch(AtomicMoveNotSupportedException ex){Files.move(tmp,FILE,StandardCopyOption.REPLACE_EXISTING);}
        }catch(Exception ex){if(old==null)THEMES.remove(theme);else THEMES.put(theme,old);return "Could not save theme.";}
        return "Saved "+theme+" slot "+(index+1)+" ("+next.size()+"/24) – "+name;
    }
}
