package uk.bendiebuildstudios.partygames;

import java.nio.file.*;
import java.util.List;

public final class RideCoverMotionSmoke {
    static void check(boolean ok,String name){if(!ok)throw new AssertionError(name);}
    static void exact(double actual,double want,String name){check(Math.abs(actual-want)<1e-7,name);}
    public static void main(String[] args)throws Exception {
        var first=RideCoverMotion.stack(1,0,300,160,200,120);
        var middle=RideCoverMotion.stack(1,.5,300,160,200,120);
        var last=RideCoverMotion.stack(1,1,300,160,200,120);
        for(var s:new RideCoverMotion.Stack[]{first,middle,last}){exact(s.underneath().x(),300,"forward underneath stays fixed");exact(s.underneath().size(),200,"underlying cover stays full size");}
        exact(first.top().x(),460,"incoming starts at right");exact(first.top().size(),120,"incoming starts as neighbor");
        exact(middle.top().x(),380,"incoming overlaps center at midpoint");exact(last.top().x(),300,"next ends on top at center");exact(last.top().size(),200,"next ends at full art");
        var a=RideCoverMotion.stack(-1,0,300,160,200,120);
        var b=RideCoverMotion.stack(-1,.5,300,160,200,120);
        var c=RideCoverMotion.stack(-1,1,300,160,200,120);
        for(var s:new RideCoverMotion.Stack[]{a,b,c}){exact(s.underneath().x(),300,"previous underneath is already fixed center");check(s.underneath().selected(),"previous art selected underneath");}
        exact(a.top().x(),300,"previous peel starts at top center");exact(b.top().x(),380,"reverse top passes same midpoint");exact(c.top().x(),460,"old top peels to right");exact(c.top().size(),120,"old top returns to neighbor size");
        exact(RideCoverMotion.progress(-1),0,"negative time clamped");exact(RideCoverMotion.progress(RideCoverMotion.DURATION_NS*2),1,"finished time clamped");
        check(RideSongGroups.key("bs_1d38a","STAY","The Kid LAROI ft. Justin Bieber").equals(RideSongGroups.key("bs_29464","STAY","The Kid LAROI")),"same song with different artist metadata");
        check(RideSongGroups.key("bs_4324c","Lucid Dreams","Juice WRLD").equals(RideSongGroups.key("bs_101b0","Lucid Dreams","Juice WRLD")),"Lucid Dreams grouped");
        check(!RideSongGroups.key("unrelated","Stay","Another Artist").equals("stay"),"unrelated title not merged");
        check(RideSongGroups.key("bs_11505","Immortals","Fall Out Boy").equals(RideSongGroups.key("bs_6307","Immortals","Fall Out Boy")),"Immortals chart versions merge");
        check(!RideSongGroups.key("bs_42673","The Avengers","Alan Silvestri").equals(RideSongGroups.key("bs_592","Avengers - Infinity War Cover","Norman Duck")),"distinct Marvel recordings stay separate");
        check(RideSongGroups.key("a","Future Song","An Artist").equals(RideSongGroups.key("b","future song","an artist")),"exact metadata duplicates safely merge");
        check(!RideSongGroups.key("a","Future Song","An Artist").equals(RideSongGroups.key("b","future song","Different Artist")),"same title different artist stays separate");
        Path dir=Files.createTempDirectory("ride-variant-test");Path f=dir.resolve("variants.properties");
        try{
            var prefs=new RideSongGroups.Preferences(f);var both=List.of("bs_1d38a","bs_29464");
            check(prefs.preferred("stay","EASY",both).equals("bs_1d38a"),"stable initial default");
            check(prefs.save("stay","EASY","bs_29464",both),"save exact preferred source");
            check(!prefs.save("stay","EASY","missing",both),"invalid source not saved");
            check(prefs.save("immortals","HARD","bs_6307",List.of("bs_11505","bs_6307")),"Immortals preferred chart saved");
            String future=RideSongGroups.key("a","Future Song","An Artist");check(prefs.save(future,"EASY","b",List.of("a","b")),"generic exact song preference saved");
            var friend=RideSongGroups.key("bs_1b51","You\u0027ve Got a Friend in Me","Randy Newman");var friendPair=List.of("bs_1b51","bs_525b");
            check(prefs.preferred(friend,"HARD",friendPair).equals("bs_525b"),"preferred Toy Story recording is default Hard");
            check(prefs.save(friend,"HARD","bs_1b51",friendPair),"old user-supplied recording remains an explicit comparison choice");
            var again=new RideSongGroups.Preferences(f);check(again.preferred(friend,"HARD",friendPair).equals("bs_1b51"),"explicit Toy Story alternate persists");
            check(again.preferred("immortals","HARD",List.of("bs_11505","bs_6307")).equals("bs_6307"),"Immortals preference persists");
            check(again.preferred(future,"EASY",List.of("a","b")).equals("b"),"generic preference persists");
            check(again.preferred("stay","EASY",both).equals("bs_29464"),"saved preference persists");
            check(again.preferred("stay","NORMAL",List.of("bs_29464")).equals("bs_29464"),"unique chart picks actual available raw source");
            check(again.preferred("stay","EXPERT",both).equals("bs_1d38a"),"independent difficulty");
            check(again.preferred("stay","EASY",List.of("bs_1d38a")).equals("bs_1d38a"),"stale preference safely falls back");
        }finally{Files.deleteIfExists(f);Files.deleteIfExists(dir);}
        String path="src/main/java/uk/bendiebuildstudios/partygames/";
        String src=Files.readString(Path.of(path+"PartyRhythmRideScreen.java"));
        check(src.contains("var focus=listFocus(list);autoPreview(focus);")&&src.contains("autoPreview(focus);")&&src.contains("offerPreview(actual.id(),actual.audible(),false)")&&src.contains("previewGate.focus(id,System.nanoTime(),immediate)"),"list and both cover layouts preview focused selection without hover, with debounced playback");
        String swipe=src.substring(src.indexOf("private void swipe("),src.indexOf("private void clickSong("));
        check(swipe.contains("stopPreview()")&&swipe.contains("PartyRhythmRide.chooseSong")&&src.contains("private void moveListFocus("),"cover navigation stops previous preview and list keyboard focus is independent");
        check(src.contains("if(!stackMode)carouselArt(g,list.get(Math.floorMod(i-1,list.size())),center-step"),"Stack hides the left neighboring cover");
        String request=src.substring(src.indexOf("private void clickSong("),src.indexOf("private void tickPreview("));
        check(request.contains("previewSelection(actual.id()")&&request.contains("previewGate.focus(id,System.nanoTime(),immediate)")&&request.contains("tickPreview()"),"explicit song click starts preview request");
        check(src.contains("()->clickSong(song)")&&src.contains("()->clickSong(focus)"),"actual list and cover click handlers");
        check(src.contains("returnAfterDifficulty||lockedFilm(id)?Page.READY:Page.THEMES")&&src.contains("returnAfterDifficulty=true"),"change difficulty returns to ready");
        check(src.contains("PartyRhythmRide.watchVariant(variant.id(),compareDifficulty)")&&src.contains("PartyRhythmRide.chooseSong(id)"),"watch and play exact original source");
        check(src.contains("CHART_COLORS[k]")&&src.contains("chartVariants(song,PartyRhythmRide.Difficulty.values()[k])"),"combined list difficulty availability squares");
        check(src.contains("DISNEY SONGS")&&src.contains("!disneyOnly||items.stream().anyMatch")&&src.contains("!theme.collectionOnly()"),"dedicated Disney filter and film-only theme guard");
        String shop=Files.readString(Path.of(path+"RideShop.java"));check(shop.contains("PartyRhythmRide.disneyTheme(id)!=null||CosmeticProfile.isOwned(entitlementByChart.getOrDefault")&&shop.contains("if(PartyRhythmRide.disneyTheme(o.representative())!=null)continue")&&shop.contains("p.category()==Category.SONG&&owned(p)")&&shop.contains("p.category()!=Category.SONG&&p.baseTheme()!=null"),"free Disney play access bypasses paid ownership; paid variants use group entitlement; song unlock never equips scenery");
        String ride=Files.readString(Path.of(path+"PartyRhythmRide.java"));check(ride.contains("RideDisneyCollection.theme(song.id(),song.title(),song.artist())!=null)continue")&&ride.contains("RideSongEntitlements.build(supplied,RideShop.DEFAULT_SONG_PRICE)")&&ride.contains("RideShop.updateSongCatalog(catalogue)"),"only non-Disney supplied recordings form paid groups");
        check(shop.contains("RideWorldOffers.allowed(theme.name(),theme.collectionOnly(),CosmeticProfile::isOwned)"),"film-only scenery cannot become selected generic environment");
        String shopScreen=Files.readString(Path.of(path+"PartyRideShopScreen.java"));check(!shopScreen.contains("RideShop.disneyProducts()")&&!shopScreen.contains("button(g,\"DISNEY\"")&&src.contains("disneyOnly?\"ALL SONGS\":\"DISNEY SONGS\"")&&shop.contains("disneyProducts(){return List.of();}"),"Disney collection remains in playable browser, not a sale tab");
        check(src.contains("this::cycleFilmScenery")&&src.contains("canShowScenery(next,PartyRhythmRide.currentDimension())")&&src.contains("view!=RideScenery.MEGAPARTY||mode==RideScenery.Dimension.TWO_D||PartyRhythmRide.hasAuthoredLights")&&src.contains("RideScenery[] options={film,RideScenery.IMMERSIVE,RideScenery.MEGAPARTY,RideScenery.WORLD}")&&src.contains("selectFilmView(id,view)")&&src.contains("selectDimension(renderDimension)"),"Disney collection has free film, black tunnel, Synced Lights and blue sky choices in 2D/3D");
        check(shopScreen.contains("PartyRhythmRide.previewShopSong(product.song()")&&shopScreen.contains("RideShop.activatePack(p,displayedPackCost)")&&shop.contains("RideArtistPacks.curate(catalogue.offers())"),"locked supplied song preview and curated pack purchases remain available in paid shop");
        check(src.contains("CONTROLS • CLASSIC (2D)")&&src.contains("canAim=!twoD&&easyChartAvailable()")&&src.contains("difficulty=easy;")&&src.contains("toggleAimControl(false)")&&src.contains("pendingControls!=null")&&src.contains("PartyRhythmRide.preferredControlMode()"),"2D and no-Easy charts disable Aim; other difficulties switch to Easy");
        check(src.contains("case COVERS->coverBrowser(g,x,w,mx,my,false)")&&src.contains("case STACK->coverBrowser(g,x,w,mx,my,true)")&&src.contains("if(anim&&!stackMode)"),"independent cover-flow and stack layouts");
        check(!src.contains("renderDimension=RideScenery.Dimension.EXTREME_3D")&&src.contains("RideShop.openFrom(this,null)"),"Only 2D/3D options and shop return context");
        check(shopScreen.contains("preview(GuiGraphicsExtractor")&&shopScreen.contains("detail(GuiGraphicsExtractor")&&shopScreen.contains("previous!=null?previous:new PartyRhythmRideScreen()"),"preview-first shop cards and return to same browser");
        String audio=Files.readString(Path.of(path+"RideLyricCueAudio.java"));
        check(audio.contains("-20f,true,report")&&audio.contains("clip.loop(Clip.LOOP_CONTINUOUSLY)")&&audio.contains("sample*previewGain*fade"),"quiet looping preview without repeating decode");
        System.out.println("Ride stacked cover animation, merged chart preferences, Stack navigation preview and explicit click routes passed");
    }
}
