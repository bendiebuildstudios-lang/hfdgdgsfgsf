package uk.bendiebuildstudios.partygames;

import java.nio.file.*;
import java.util.*;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;

/** Rhythm Ride shop. Supplied chart unlocks are local; maps, source files and free views are never sold or deleted. */
final class RideShop {
    enum Category { SABER, BLOCK, ENVIRONMENT, SOUND, SONG }
    record Product(String id,Category category,String name,String description,int price,int red,int blue,RideScenery baseTheme,String song){}
    private static final List<Product> ITEMS=List.of(
        new Product("ride_saber_classic",Category.SABER,"Classic / Custom","Your original saber model",0,0xffff355b,0xff31b8ff,null,""),
        new Product("ride_saber_crystal",Category.SABER,"Crystal Blades","Faceted luminous edges",120,0xffff779c,0xff82e9ff,null,""),
        new Product("ride_saber_royal",Category.SABER,"Royal Blades","Gold handles and bright cores",160,0xffff494a,0xff49b6ff,null,""),
        new Product("ride_saber_plasma",Category.SABER,"Plasma Blades","Dual neon bands",200,0xffff3d87,0xff25daff,null,""),
        new Product("ride_block_classic",Category.BLOCK,"Classic Blocks","Original red and blue",0,0xffff355b,0xff31b8ff,null,""),
        new Product("ride_block_candy",Category.BLOCK,"Candy Blocks","Bright pastel lanes",100,0xffff93a7,0xff9bdcff,null,""),
        new Product("ride_block_glass",Category.BLOCK,"Ice & Ruby","Deep jewel-tone targets",140,0xffe32355,0xff168fde,null,""),
        new Product("ride_block_neon",Category.BLOCK,"Neon Blocks","Vivid illuminated targets",170,0xffff2359,0xff00d7ff,null,""),
        new Product(RideBubbleTargets.ID,Category.BLOCK,"Bubble Blocks","Round translucent targets in any environment",280,0xffff668c,0xff52c9ff,null,""),
        new Product("ride_block_crystal",Category.BLOCK,"Crystal Shards","Faceted luminous crystal targets",340,0xff49e2ba,0xffa77bff,null,""),
        new Product("ride_block_citrus",Category.BLOCK,"Citrus Slices","Bright rounded citrus targets",260,0xffb7eb48,0xffff9a37,null,""),
        new Product("ride_block_star",Category.BLOCK,"Starbursts","Five-point sparkling targets",420,0xff7773f7,0xffffcc49,null,""),
        new Product("ride_block_sweets",Category.BLOCK,"Sweet Treats","Wrapped candy-shaped targets",300,0xffff80b8,0xff67ebc4,null,""),
        new Product("ride_environment_classic",Category.ENVIRONMENT,"Free Environments","Browse the included free worlds",0,0xff656883,0xff58c8dd,null,""),
        new Product("ride_environment_underwater",Category.ENVIRONMENT,"Underwater","Original underwater environment • already available",0,0xff4b9ba8,0xff77ddcf,RideScenery.UNDERWATER,""),
        new Product("ride_environment_nebula",Category.ENVIRONMENT,"Nebula UFO","Unlock UFO Abduction with a moving star field",180,0xffab72ed,0xff78efd5,RideScenery.UFO,""),
        new Product("ride_environment_laser",Category.ENVIRONMENT,"Laser Festival","Synced Lights with colored light bars",220,0xffff75ac,0xff53d7e9,RideScenery.MEGAPARTY,""),
        new Product("ride_environment_aurora",Category.ENVIRONMENT,"Aurora Snowland","Unlock Winter Wonderland with an aurora curtain",180,0xff91eac6,0xff9d8cff,RideScenery.WINTER,""),
        new Product("ride_environment_candyland",Category.ENVIRONMENT,"Candyland","Colorful candy-studded landscape",420,0xffed8ec7,0xff80dfd1,RideScenery.CANDYLAND,""),
        new Product("ride_environment_haunted",Category.ENVIRONMENT,"Haunted Mansion","Misty haunted grounds and gothic landmarks",560,0xff8e70c3,0xff76c8bb,RideScenery.HAUNTED,""),
        new Product("ride_environment_nether",Category.ENVIRONMENT,"Nether","Fiery underground journey",700,0xffdb7248,0xffd8a061,RideScenery.NETHER,""),
        new Product("ride_environment_deadpool",Category.ENVIRONMENT,"Deadpool Pack","Bye Bye Bye and Deadpool scenery • earn katanas with a zero-miss clear",5000,0xffca3449,0xff26232e,RideScenery.DEADPOOL,""),
        new Product("ride_environment_fruitninja",Category.ENVIRONMENT,"Fruit Ninja","Premium fruit-slicing ride • knives and varied fruit",2200,0xffea6c42,0xff68b64e,RideScenery.FRUITNINJA,"")
    );
    static final int DEFAULT_SONG_PRICE=100;
    private static List<Product> songs=List.of(),artistPacks=List.of();
    private static Map<String,List<Product>> packMembers=Map.of();
    private static Map<String,String> entitlementByChart=Map.of();
    private RideShop(){}
    static String key(Category c){return c.name().toLowerCase(Locale.ROOT);}
    private static final String DEADPOOL_SNAPSHOT="ride_saber_deadpool_snapshot";
    static boolean registeredDeadpool(Product p){return p!=null&&p.id().equals(DEADPOOL_SNAPSHOT);}
    private static Product deadpoolSnapshot(){
        String red=PartyRhythmRideCosmetics.deadpoolName(0),blue=PartyRhythmRideCosmetics.deadpoolName(1);
        String description=deadpoolKatanasUnlocked()?(red.equals(blue)&&!red.isBlank()?red+" • both hands":(red.isBlank()?"Default":red)+" / "+(blue.isBlank()?"Default":blue))+" • Deadpool only":"Own the Deadpool Pack, then finish Bye Bye Bye with zero misses";
        return new Product(DEADPOOL_SNAPSHOT,Category.SABER,"Deadpool • Katanas",description,0,0xffff355b,0xff31b8ff,null,"");
    }
    static List<Product> products(Category c){
        if(c==Category.SOUND)return RideHitSoundShop.products();
        if(c==Category.SONG){var rows=new ArrayList<Product>(artistPacks);rows.addAll(songs);return List.copyOf(rows);}
        List<Product> result=new ArrayList<>(ITEMS.stream().filter(p->p.category()==c).toList());
        if(c==Category.SABER){result.removeIf(p->!p.id().equals("ride_saber_classic")&&!CosmeticProfile.isOwned(p.id())&&!p.id().equals(equipped(Category.SABER)));result.addAll(RideCustomSabers.products());Product custom=deadpoolSnapshot();if(custom!=null)result.add(custom);}
        return List.copyOf(result);
    }
    /** The Disney collection is free and belongs in the play browser, never the shop. */
    static List<Product> disneyProducts(){return List.of();}
    static Product product(String id){if(DEADPOOL_SNAPSHOT.equals(id))return deadpoolSnapshot();var pack=artistPacks.stream().filter(p->p.id().equals(id)).findFirst().orElse(null);if(pack!=null)return pack;Product personal=RideCustomSabers.product(id);if(personal!=null)return personal;Product sound=RideHitSoundShop.product(id);if(sound!=null)return sound;return ITEMS.stream().filter(p->p.id().equals(id)).findFirst().orElseGet(()->songs.stream().filter(p->p.id().equals(id)).findFirst().orElse(null));}
    static void updateSongs(List<Product> entries){songs=entries.stream().filter(Objects::nonNull).filter(p->p.category()!=Category.SONG||PartyRhythmRide.disneyTheme(p.song())==null).sorted(Comparator.comparing(Product::name,String.CASE_INSENSITIVE_ORDER).thenComparing(Product::id)).toList();}
    static void updateSongCatalog(RideSongEntitlements.Catalog catalogue){
        var rows=new ArrayList<Product>();
        for(var o:catalogue.offers()){
            if(PartyRhythmRide.disneyTheme(o.representative())!=null)continue;
            var p=song(o.representative(),o.title(),o.artist(),o.price(),null);if(p==null)continue;
            String extra=o.separatelyPriced()?" • separately priced library chart":o.variants().size()>1?" • "+o.variants().size()+" chart variants included":"";
            rows.add(new Product(o.entitlement(),Category.SONG,p.name(),p.description()+extra,p.price(),p.red(),p.blue(),null,p.song()));
        }
        entitlementByChart=catalogue.entitlementByChart();
        updateSongs(rows);
        var packs=new ArrayList<Product>();var members=new LinkedHashMap<String,List<Product>>();
        for(var pack:RideArtistPacks.curate(catalogue.offers())){
            var included=new ArrayList<Product>();
            for(var offer:pack.songs())songs.stream().filter(s->s.id().equals(offer.entitlement())).findFirst().ifPresent(included::add);
            if(included.size()<2)continue;
            var names=included.stream().map(Product::name).toList();
            int price=RideArtistPacks.discountedTotal(included.stream().mapToLong(Product::price).sum());
            packs.add(new Product(pack.id(),Category.SONG,pack.artist()+" Pack",included.size()+" songs: "+String.join(" / ",names)+" • 20% off remaining titles",price,0xff9874d2,0xff72d9e6,null,""));
            members.put(pack.id(),List.copyOf(included));
        }
        artistPacks=List.copyOf(packs);packMembers=Map.copyOf(members);
    }
    static Product song(String id,String title,int price){return song(id,title,"",price,null);}
    static Product song(String id,String title,String artist,int price,RideScenery film){
        if(id==null||!id.matches("[a-z0-9_-]{1,40}")||id.equals("practice")||film!=null||price<=0||price>100000)return null;
        String description=(artist==null||artist.isBlank()?"Authorized supplied chart":artist)+" • chart unlock • local supplied audio if installed";
        return new Product("ride_song_"+id,Category.SONG,title,description,price,0xff5596c8,0xff6ecda2,film,id);
    }
    static boolean isPack(Product p){return p!=null&&packMembers.containsKey(p.id());}
    static List<Product> members(Product p){return p==null?List.of():packMembers.getOrDefault(p.id(),List.of());}
    private static Map<String,Integer> packPrices(Product p){var prices=new LinkedHashMap<String,Integer>();for(var m:members(p))prices.put(m.id(),m.price());return Map.copyOf(prices);}
    static boolean masked(Product p){if(registeredDeadpool(p))return false;return isPack(p)?members(p).stream().anyMatch(m->!owned(m)&&CosmeticProfile.rideTestMasked(m.id())):CosmeticProfile.rideTestMasked(p.id());}
    static boolean owned(Product p){if(registeredDeadpool(p))return deadpoolKatanasUnlocked();return isPack(p)?members(p).stream().allMatch(RideShop::owned):p.price()==0||CosmeticProfile.isOwned(p.id());}
    static boolean songUnlocked(String id){if(id!=null&&PartyRhythmRide.disneyTheme(id)==RideScenery.DEADPOOL)return canUseTheme(RideScenery.DEADPOOL);return "practice".equals(id)||id!=null&&(PartyRhythmRide.disneyTheme(id)!=null||CosmeticProfile.isOwned(entitlementByChart.getOrDefault(id,"ride_song_"+id)));}
    static int price(Product p){if(isPack(p)){int price=CosmeticProfile.rideSongPackPrice(packPrices(p));return price<0?Integer.MAX_VALUE:price;}return p.price()==0?0:CosmeticProfile.shopPrice(p.id(),p.price());}
    static String equipped(Category c){return CosmeticProfile.rideEquipment(key(c),"ride_"+key(c)+"_classic");}
    static Product premiumTheme(RideScenery theme){String id=theme==null?null:RideWorldOffers.productId(theme.name());return id==null?null:product(id);}
    static boolean requiresPurchase(RideScenery theme){return theme!=null&&RideWorldOffers.paid(theme.name());}
    static boolean canUseTheme(RideScenery theme){return theme!=null&&RideWorldOffers.allowed(theme.name(),theme.collectionOnly(),CosmeticProfile::isOwned);}
    static List<String> availableThemeNames(){return Arrays.stream(RideScenery.values()).filter(RideShop::canUseTheme).map(RideScenery::id).toList();}
    static boolean deadpoolKatanasUnlocked(){return CosmeticProfile.deadpoolKatanasEarned()&&canUseTheme(RideScenery.DEADPOOL);}
    static String weaponStyle(){var theme=PartyRhythmRide.currentTheme();return theme==RideScenery.DEADPOOL&&deadpoolKatanasUnlocked()?"katana":theme==RideScenery.FRUITNINJA?"fruitknife":equipped(Category.SABER);}
    static boolean customSaber(){return !weaponStyle().equals("ride_saber_classic");}
    static int saberColor(int side){if(weaponStyle().equals("katana")||weaponStyle().equals("fruitknife"))return side==0?0xffff355b:0xff31b8ff;Product p=product(equipped(Category.SABER));return p==null?(side==0?0xffff355b:0xff31b8ff):(side==0?p.red():p.blue());}
    static String blockStyle(){return equipped(Category.BLOCK);}
    static boolean bubbleBlocks(){return RideBubbleTargets.ID.equals(blockStyle());}
    static int blockColor(int side){Product p=product(blockStyle());return p==null?(side==0?0xffff355b:0xff31b8ff):(side==0?p.red():p.blue());}
    static boolean activatePack(Product p,int displayedCost){
        if(!isPack(p)||PartyRhythmRide.active()||!p.equals(product(p.id())))return false;
        if(!CosmeticProfile.buyRideSongPack(packPrices(p),displayedCost))return false;
        PartyRhythmRide.refreshSongLibrary();return true;
    }
    static boolean activate(Product p){
        if(p==null||PartyRhythmRide.active())return false;
        if(isPack(p))return activatePack(p,CosmeticProfile.plunderSecondsRemaining()>0?0:price(p));
        // Earned katanas are a challenge reward, never a free purchase or token grant.
        if(registeredDeadpool(p))return deadpoolKatanasUnlocked()&&PartyRhythmRide.selectTheme(RideScenery.DEADPOOL,RideScenery.Dimension.THREE_D);
        if(p.category()==Category.SONG&&owned(p))return true;
        // Buy or equip atomically in the same shared wallet, without changing pet equipment.
        if(!CosmeticProfile.buyRideItem(p.id(),key(p.category()),price(p)))return false;
        if(p.category()!=Category.SONG&&p.baseTheme()!=null)PartyRhythmRide.selectTheme(p.baseTheme(),p.baseTheme().premium()?RideScenery.Dimension.THREE_D:PartyRhythmRide.currentDimension());
        if(p.category()==Category.SONG||p.baseTheme()==RideScenery.DEADPOOL)PartyRhythmRide.refreshSongLibrary();
        return true;
    }
    static void open(){open(null);}
    static void openLocker(){openLockerFrom(null);}
    static void openEnvironmentsFrom(net.minecraft.client.gui.screens.Screen previous){if(PartyRhythmRide.active())return;PartyRhythmRide.refreshSongLibrary();Minecraft.getInstance().gui.setScreen(new PartyRideShopScreen(product("ride_environment_classic"),previous));}
    static void openLockerFrom(net.minecraft.client.gui.screens.Screen previous){if(PartyRhythmRide.active())return;PartyRhythmRide.refreshSongLibrary();Minecraft.getInstance().gui.setScreen(new PartyRideShopScreen(null,previous,true));}
    static void open(RideScenery theme){openFrom(null,theme);}
    static void openFrom(net.minecraft.client.gui.screens.Screen previous,RideScenery theme){if(PartyRhythmRide.active())return;PartyRhythmRide.refreshSongLibrary();Minecraft.getInstance().gui.setScreen(new PartyRideShopScreen(premiumTheme(theme),previous));}
    static void overlay(GuiGraphicsExtractor g,int w,int h,long t,RideScenery theme){
        Product p=product(equipped(Category.ENVIRONMENT));if(p==null||p.baseTheme()!=theme)return;
        int cx=w/2,hy=h*35/100;String id=p.id();
        if(id.endsWith("nebula"))for(int i=0;i<48;i++){
            int side=i%2==0?-1:1;double drift=Math.floorMod(t+i*143L,4400L)/4400.0;
            int x=cx+side*(int)(w*(.12+.39*drift)),y=(int)(h*(.12+.2*drift))+i%7;
            int s=1+(int)(drift*3);rect(g,x,y,s,s,i%2==0?p.red():p.blue());
        }else if(id.endsWith("laser"))for(int i=0;i<12;i++){
            double f=Math.floorMod(t+i*135L,1600L)/1600.0;int x=i%2==0?(int)(cx-w*(.15+.35*f)):(int)(cx+w*(.15+.35*f));
            int y=hy-(int)(h*.22*f);rect(g,x,y,2+(int)(2*f),4+(int)(h*.09*f),i%3==0?p.red():p.blue());
        }else if(id.endsWith("aurora"))for(int i=0;i<36;i++){
            int x=i*w/36,y=(int)(h*(.10+.035*Math.sin(i*.45+t/1200.0)));int c=i%2==0?0x553ee9ae:0x555c8edb;
            rect(g,x,y,Math.max(1,w/36+1),(int)(h*(.07+.02*Math.cos(i*.7+t/1500.0))),c);
        }
    }
    static void rect(GuiGraphicsExtractor g,int x,int y,int w,int h,int c){int a=Math.max(0,x),b=Math.max(0,y),d=Math.min(g.guiWidth(),x+w),e=Math.min(g.guiHeight(),y+h);if(a<d&&b<e)g.fill(a,b,d,e,c);}
}
