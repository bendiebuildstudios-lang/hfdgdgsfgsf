package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.PlayerFaceExtractor;
import net.minecraft.client.resources.DefaultPlayerSkin;
import net.minecraft.world.entity.player.PlayerSkin;
import com.mojang.authlib.GameProfile;
import java.util.UUID;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public final class PartyGamesMenuScreen extends Screen {
    private enum Page { HOME, PROFILE, MODES, MINIGAMES, SHOP, PARTY, CODE, REDEEM, TUTORIAL, INVENTORY, COMING_SOON, BATTLE_PASS, CRATE_ROOM }
    private enum ShopCategory { PETS, PET_PACKS, ACCESSORIES, SOUND_PACKS, PET_SOUND_PACKS, SCRIBBLE_SOUNDS, BINGO_CALLS, STAMP_COLOURS, CARD_COLOURS, PARTICLE_EFFECTS, CRATES, CRATE_ANIMATIONS }
    private enum InventoryCategory { PETS, PACKS, ACCESSORIES, SOUND_PACKS, STAMP_COLOURS, CARD_COLOURS, PARTICLE_EFFECTS, CRATES, CRATE_ANIMATIONS }
    private ShopCategory shopCategory = ShopCategory.PETS;
    private String selectedShopId = "";
    private String selectedShopName = "";
    private int selectedShopPrice;
    private int shopPage = 0, inventoryPage=0;
    private int battlePassPage = 0, selectedPassTier=1, selectedPassSlot=0;
    private boolean passColourPicker;
    private String crateRoomId="crate_companion",crateReveal="",crateStatus="",crateRevealAnimation="animation_chest";
    private final java.util.Map<String,net.minecraft.world.item.ItemStack> crateRevealIcons=new java.util.HashMap<>();
    private boolean itemPreviewWarning;
    private java.util.List<String> crateRollPool=java.util.List.of();
    private long crateRevealStart;
    private static final String[] CRATES={"crate_companion","crate_rare","crate_mythic"};
    private static final String[] CRATE_ANIMATIONS={"animation_chest","animation_roll","animation_comet","animation_portal","animation_rain","animation_vault"};
    private static final String[] ANIMATION_NAMES={"Chest Shake","Reward Roll","Comet","Portal","Starfall","Vault"};
    private static final int[] ANIMATION_PRICES={0,450,550,650,750,900};
    private final MenuIcons menuIcons=new MenuIcons();
    private record MenuIconSlot(String id,int x,int y,int size){}
    private final java.util.List<MenuIconSlot> menuIconSlots=new java.util.ArrayList<>();
    private int comingSoonPage = 0;
    private int minigamePage = 0;
    private String minigameQuery="";
    private EditBox minigameSearch;
    private boolean tabletopGamesView;
    private boolean shopPopupOpen;
    private String selectedCratePreview = "";
    private InventoryCategory inventoryCategory = InventoryCategory.PETS;
    private static int secretHeadClicks;
    private boolean secretModesOpen;
    private EditBox inviteCodeInput;
    private String redeemCodeValue = "";
    private String redeemStatus = "Enter a five-digit code to claim a reward.";
    private boolean redeemPending;
    private static final Map<String, PlayerSkin> PARTY_SKINS = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_SKINS = ConcurrentHashMap.newKeySet();
    private Page page = Page.HOME;

    private static final String[] BATTLE_PASS_REWARDS = {
        "250 BINGOLD",
        "GREEN STAMP",
        "MIDNIGHT CARD",
        "FIREWORK TRAIL",
        "MINI TOP HAT",
        "350 BINGOLD",
        "ROSE STAMP",
        "OCEAN CARD",
        "PAWPRINT PARTICLES",
        "PET SCARF",
        "450 BINGOLD",
        "BLUE STAMP",
        "GOLD STAMP",
        "MINI BEE PET",
        "WOLF SOUND",
        "500 BINGOLD",
        "PINK STAMP",
        "ROSE CARD",
        "SPARKLE PARTICLES",
        "PET GLASSES",
        "600 BINGOLD",
        "GOLD STAMP FX",
        "OCEAN CARD BACK",
        "TOY DUCK PET",
        "PARTY SOUND",
        "650 BINGOLD",
        "BLUE STAMP FX",
        "MIDNIGHT CARD FRAME",
        "PET BOW",
        "HEART PARTICLES",
        "750 BINGOLD",
        "ROYAL CROWN",
        "AXOLOTL PET",
        "DRAGON SOUND",
        "WING ACCESSORY",
        "850 BINGOLD",
        "GOLD CARD FRAME",
        "FOX PET",
        "ROBOT SOUND",
        "CROWN ACCESSORY",
        "1000 BINGOLD",
        "RAINBOW STAMP",
        "PANDA PET",
        "STAR PARTICLES",
        "PET BACKPACK",
        "1250 BINGOLD",
        "DIAMOND STAMP",
        "TURTLE PET",
        "MYTHIC CRATE",
        "HALO ACCESSORY",
        "1500 BINGOLD",
        "GALAXY CARD",
        "PARROT PET",
        "AURORA PARTICLES",
        "ENDER DRAGON PET",
        "2000 BINGOLD",
        "LEGENDARY CRATE",
        "EXCLUSIVE PARTY EFFECT",
        "DEADPOOL MASK",
        "DEADPOOL COMPANION"
    };
    private static final int NAV_WIDTH = 174;
    private static final Identifier HERO_IMAGE = Identifier.fromNamespaceAndPath("partygames", "textures/bingo/fortnite/stormki.png");
    private static final Identifier DISNEY_IMAGE = Identifier.fromNamespaceAndPath("partygames", "textures/bingo/disney/stitch.png");
    private static final Identifier MARVEL_IMAGE = Identifier.fromNamespaceAndPath("partygames", "textures/bingo/marvel/dp.png");

    public PartyGamesMenuScreen() {
        super(Component.literal("Bingo"));
    }

    void catalogueChanged(){if(page==Page.SHOP||page==Page.BATTLE_PASS||page==Page.INVENTORY){shopPopupOpen=false;rebuildWidgets();}}
    static void openMinigames(){var screen=new PartyGamesMenuScreen();screen.page=Page.MINIGAMES;screen.minigamePage=0;Minecraft.getInstance().gui.setScreen(screen);}
    static void openTabletopGames(){var screen=new PartyGamesMenuScreen();screen.page=Page.MINIGAMES;screen.tabletopGamesView=true;screen.minigamePage=0;Minecraft.getInstance().gui.setScreen(screen);}
    static void openSeatedParty(){var screen=new PartyGamesMenuScreen();screen.page=Page.PARTY;Minecraft.getInstance().gui.setScreen(screen);}
    static void openJoinParty(){var screen=new PartyGamesMenuScreen();screen.page=Page.CODE;Minecraft.getInstance().gui.setScreen(screen);}
    static void startBingoMode(PartyGamesGameState.Mode mode){new PartyGamesMenuScreen().start(mode);}
    static void startPartyMode(PartyMinigameState.Game game){startMinigameNow(game);}
    private void editPet(){
        var parent=this;
        Minecraft.getInstance().gui.setScreen(new Screen(Component.literal("Pet settings")){
            private String message="";
            @Override protected void init(){
                int x=width/2-140;
                var name=new EditBox(font,x,41,177,20,Component.literal("New pet name"));
                name.setMaxLength(24);name.setHint(Component.literal("New pet name"));
                addRenderableWidget(name);
                addRenderableWidget(Button.builder(Component.literal("Use name tag"),b->{
                    message=CosmeticProfile.rename(name.getValue().trim())?"Pet renamed.":"Enter a name and make sure you have a name tag.";
                    name.setValue("");
                }).bounds(x+182,41,98,20).build());
                for(int i=0;i<10;i++){
                    int dye=i;
                    String label=rewardName("wolf_dye_"+i).replace(" COLLAR DYE","");
                    var choice=Button.builder(Component.literal(label),b->{message=CosmeticProfile.dye(dye)?"Wolf collar updated.":"Unlock this dye in the pass.";})
                        .bounds(x+i%5*56,83+23*(i/5),54,20).build();
                    choice.active=CosmeticProfile.isOwned("wolf_dye_"+i);addRenderableWidget(choice);
                }
                addRenderableWidget(Button.builder(Component.literal("Inventory layout  "+layout),b->{layout=layout%3+1;rebuildWidgets();}).bounds(x,height-30,164,20).build());
                addRenderableWidget(Button.builder(Component.literal("Back"),b->onClose()).bounds(x+174,height-30,106,20).build());
            }
            @Override public void extractRenderState(GuiGraphicsExtractor g,int mx,int my,float delta){
                g.fill(0,0,width,height,INK);
                g.centeredText(font,Component.literal(CosmeticProfile.petName(CosmeticProfile.equipped())+"  •  Name tags  "+CosmeticProfile.tags()),width/2,19,GOLD);
                g.centeredText(font,Component.literal("WOLF COLLAR"),width/2,69,WHITE);
                g.centeredText(font,Component.literal(message),width/2,134,GOLD);
                super.extractRenderState(g,mx,my,delta);
            }
            @Override public void onClose(){Minecraft.getInstance().gui.setScreen(parent);}
        });
    }

    @Override public void tick(){super.tick();if(page==Page.PARTY&&!SharedPartyGame.bingoLobby())SharedPartyGame.open();}
    private void show(Page next) {
        if(next==Page.PARTY&&!SharedPartyGame.bingoLobby()){SharedPartyGame.open();return;}
        if(next==Page.MINIGAMES&&page!=Page.MINIGAMES){minigameQuery="";minigamePage=0;}
        page = next;
        this.clearWidgets();
        this.init();
    }

    private int contentLeft() { return page == Page.SHOP ? 18 : NAV_WIDTH + 28; }
    private int contentWidth() { return Math.max(220, this.width - contentLeft() - (page == Page.SHOP ? 18 : 28)); }

    @Override
    protected void init() {
        menuIconSlots.clear();minigameSearch=null;
        if(page==Page.MINIGAMES){
            int sw=Math.min(158,Math.max(65,width*43/100));minigameSearch=new EditBox(font,width-sw-10,43,sw,20,Component.literal("Search games"));
            minigameSearch.setMaxLength(60);minigameSearch.setHint(Component.literal("Search games…"));minigameSearch.setValue(minigameQuery);
            minigameSearch.setResponder(value->{minigameQuery=value;minigamePage=0;wheelChange=null;zones.clear();});addRenderableWidget(minigameSearch);return;
        }
        if(page==Page.CODE){
            inviteCodeInput=new EditBox(font,width/2-84,height/2-18,168,22,Component.literal("Invite code"));
            inviteCodeInput.setMaxLength(6);
            addRenderableWidget(inviteCodeInput);
            addPrimaryButton("JOIN",b->{
                String code=inviteCodeInput.getValue().trim();
                if(!code.isEmpty()){PartyGamesRelayClient.joinLobby(code,Minecraft.getInstance().getUser().getName());go(Page.PARTY);}
            },width/2-84,height/2+12,80,22);
            addSecondaryButton("BACK",b->go(Page.PARTY),width/2+4,height/2+12,80,22);return;
        }
        if(modern()||page==Page.BATTLE_PASS)return;
        int navX = 22;
        int navY = Math.max(42, this.height / 2 - 158);
        int navW = NAV_WIDTH - 42;

        if (page != Page.SHOP) {
            addMenuIconButton("home","HOME",b -> {
                secretModesOpen = false;
                show(Page.HOME);
            },navX,navY+10,navW,28);
            addNavButton("PARTY", Page.PARTY, navX, navY + 58, navW);
            addNavButton("COMING SOON", Page.COMING_SOON, navX, navY + 96, navW);
            addNavButton("LOCKER", Page.INVENTORY, navX, navY + 136, navW);
            addNavButton("SHOP", Page.SHOP, navX, navY + 174, navW);
            addNavButton("REDEEM CODE", Page.REDEEM, navX, navY + 212, navW);
        }

        int x = contentLeft();
        int w = contentWidth();
        int centre = x + w / 2;
        int top = 112;
        int gap = 12;
        int half = (w - gap) / 2;

        switch (page) {
            case HOME -> {
                int passW = Math.min(210, w - 48);
                addPrimaryButton("✦  BATTLE PASS  ✦", button -> show(Page.BATTLE_PASS),
                    x + (w - passW) / 2, Math.min(this.height - 62, 390), passW, 34);
            }
            case PROFILE -> { }
            case BATTLE_PASS, CRATE_ROOM -> { }
            case MINIGAMES -> {
                addSecondaryButton("← BACK", b -> show(Page.MODES), x + 12, 52, 80, 24);
                int buttonW=(w-62)/2, buttonH=Math.max(18,Math.min(32,(height-130)/3-8));
                int sx=x+24, sy=100, step=buttonH+8;
                if(minigamePage==0){
                    addMenuIconButton("british","BRITISH BINGO",b->start(PartyGamesGameState.Mode.BRITISH_90),sx,sy,buttonW,buttonH);
                    addMenuIconButton("american","AMERICAN BINGO",b->start(PartyGamesGameState.Mode.AMERICAN_75),sx+buttonW+14,sy,buttonW,buttonH);
                    addMenuIconButton("arcade","ARCADE BINGO",b->start(PartyGamesGameState.Mode.ARCADE_4X4),sx,sy+step,buttonW,buttonH);
                    addMenuIconButton("image","IMAGE BINGO",b->PartyGamesImageVoteScreen.openHostVote(),sx+buttonW+14,sy+step,buttonW,buttonH);
                }else{
                    addMenuIconButton("hungergames","HUNGER GAMES / BR",b->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HUNGER_GAMES),sx,sy,buttonW,buttonH);
                    addMenuIconButton("amongus","AMONG US",b->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.AMONG_US),sx+buttonW+14,sy,buttonW,buttonH);
                    addMenuIconButton("hidenseek","HIDE AND SEEK",b->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HIDE_AND_SEEK),sx,sy+step,buttonW,buttonH);
                    addMenuIconButton("hotpotato","HOT POTATO",b->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HOT_POTATO),sx+buttonW+14,sy+step,buttonW,buttonH);
                    addMenuIconButton("checkers","CHECKERS",b->PartyCheckersScreen.open(),sx,sy+2*step,buttonW,buttonH);
                }
            }
            case MODES -> {
                int compactGap = 8;
                int cardY = Math.max(140, Math.min(174, this.height / 7 + 24));
                int buttonH = this.height < 760 ? 20 : 22;
                int rowStep = buttonH + compactGap;
                addMenuIconButton("british","BRITISH BINGO  •  90 BALL", b -> start(PartyGamesGameState.Mode.BRITISH_90),
                    x + 12, cardY, half, buttonH);
                addMenuIconButton("american","AMERICAN BINGO  •  75 BALL", b -> start(PartyGamesGameState.Mode.AMERICAN_75),
                    x + half + gap, cardY, half, buttonH);
                addMenuIconButton("image","IMAGE GAME • THEME VOTE", b -> PartyGamesImageVoteScreen.openHostVote(),
                    x + 12, cardY + rowStep, half, buttonH);
                addMenuIconButton("arcade","ARCADE BINGO  •  4 × 4", b -> start(PartyGamesGameState.Mode.ARCADE_4X4),
                    x + half + gap, cardY + rowStep, half, buttonH);
                int miniY = cardY + rowStep * 2 + 12;
                addMenuIconButton("minigames","PARTY MINIGAMES  •  BROWSE GAME PAGES  ↓",
                    b -> { minigamePage = 1; show(Page.MINIGAMES); },
                    x + 12, miniY, w - 24, Math.max(28, buttonH + 8));
            }
            case TUTORIAL -> {
                addPrimaryButton("START BINGO TUTORIAL", b ->
                    Minecraft.getInstance().gui.setScreen(new PartyGamesTutorialScreen(
                        PartyGamesGameState.Mode.BRITISH_90, null)), x + 12, top + 82, w - 24, 36);
                addSecondaryButton("ONE LINE", b -> PartyGamesAudio.playTutorialStep(1), x + 12, top + 132, half, 32);
                addSecondaryButton("A PATTERN", b -> PartyGamesAudio.playTutorialStep(2), x + half + gap, top + 132, half, 32);
                addPrimaryButton("FULL HOUSE", b -> PartyGamesAudio.playTutorialStep(3), centre - 95, top + 180, 190, 32);
            }
            case SHOP -> {
                if(!shopPopupOpen)addSecondaryButton("HOME", b -> { shopPopupOpen = false; secretModesOpen = false; show(Page.HOME); }, x + 48, 10, 72, 22);
                int catW = (w - 36) / 3;
                if (!shopPopupOpen) {
                    addSecondaryButton("PETS", b -> setShopCategory(ShopCategory.PETS), x + 12, 34, catW, 22);
                    addSecondaryButton("PET PACKS", b -> setShopCategory(ShopCategory.PET_PACKS), x + 18 + catW, 34, catW, 22);
                    addSecondaryButton("ACCESSORIES", b -> setShopCategory(ShopCategory.ACCESSORIES), x + 24 + catW * 2, 34, catW, 22);
                    addSecondaryButton("SOUND EFFECTS", b -> setShopCategory(ShopCategory.SOUND_PACKS), x + 12, 60, catW, 22);
                    addSecondaryButton("STAMP COLOURS", b -> setShopCategory(ShopCategory.STAMP_COLOURS), x + 18 + catW, 60, catW, 22);
                    addSecondaryButton("CARD COLOURS", b -> setShopCategory(ShopCategory.CARD_COLOURS), x + 24 + catW * 2, 60, catW, 22);
                    addSecondaryButton("PARTICLE FX", b -> setShopCategory(ShopCategory.PARTICLE_EFFECTS), x + 12, 86, catW, 22);
                    addSecondaryButton("CRATES", b -> setShopCategory(ShopCategory.CRATES), x + 18 + catW, 86, catW, 22);
                    addSecondaryButton("ANIMATIONS", b -> setShopCategory(ShopCategory.CRATE_ANIMATIONS), x + 24 + catW*2, 86, catW, 22);
                }
                if (!shopPopupOpen && (shopCategory == ShopCategory.SOUND_PACKS
                    || shopCategory == ShopCategory.PET_SOUND_PACKS
                    || shopCategory == ShopCategory.SCRIBBLE_SOUNDS
                    || shopCategory == ShopCategory.BINGO_CALLS)) {
                    addSecondaryButton("PET SOUNDS", b -> setShopCategory(ShopCategory.PET_SOUND_PACKS), x + 12, 112, catW, 22);
                    addSecondaryButton("SCRIBBLE", b -> setShopCategory(ShopCategory.SCRIBBLE_SOUNDS), x + 18 + catW, 112, catW, 22);
                    addSecondaryButton("BINGO CALLS", b -> setShopCategory(ShopCategory.BINGO_CALLS), x + 24 + catW * 2, 112, catW, 22);
                }
                int itemY = (shopCategory == ShopCategory.SOUND_PACKS || shopCategory == ShopCategory.PET_SOUND_PACKS || shopCategory == ShopCategory.SCRIBBLE_SOUNDS || shopCategory == ShopCategory.BINGO_CALLS) ? 156 : 132;
                int row = 0;
                String[][] items = switch (shopCategory) {
                    case PETS -> new String[][] {
                        {"wolf", "WOLF", "3500"}, {"toy_duck", "TOY DUCK", "4000"},
                        {"mini_bee", "MINI BEE", "4500"}, {"villager", "VILLAGER", "8500"},
                        {"enderman", "ENDERMAN", "12000"}, {"ender_dragon", "ENDER DRAGON", "35000"},
                        {"slime", "SLIME", "6500"}, {"fox", "FOX", "7500"}, {"axolotl", "AXOLOTL", "9000"},
                        {"panda", "PANDA", "10500"}, {"turtle", "TURTLE", "8000"}, {"parrot", "PARROT", "9500"}
                    };
                    case PET_PACKS -> new String[][] {
                        {"pet_pack_starter", "STARTER PET PACK", "12000"},
                        {"pet_pack_mythic", "MYTHIC PET PACK", "50000"}
                    };
                    case ACCESSORIES -> new String[][] {
                        {"accessory_hat", "MINI TOP HAT", "2500"}, {"accessory_scarf", "PET SCARF", "3500"},
                        {"accessory_wings", "PET WINGS", "9000"}, {"accessory_crown", "ROYAL CROWN", "11000"},
                        {"accessory_glasses", "PET GLASSES", "3000"}, {"accessory_bow", "PET BOW", "2800"},
                        {"accessory_backpack", "PET BACKPACK", "5000"}, {"accessory_halo", "PET HALO", "8500"}
                    };
                    case SOUND_PACKS, SCRIBBLE_SOUNDS, BINGO_CALLS -> new String[0][0];
                    case PET_SOUND_PACKS -> new String[][] {
                        
                        {"sound_wolf", "WOLF SOUND PACK", "0"},
                        {"sound_dragon", "DRAGON SOUND PACK", "0"},
                        {"sound_party", "PARTY SOUND PACK", "0"},
                        {"sound_robot", "ROBOT SOUND PACK", "0"}
                    };
                    case STAMP_COLOURS -> new String[][] {
                        {"stamp_green", "CLASSIC GREEN", "1000"}, {"stamp_red", "RUBY RED", "1500"},
                        {"stamp_blue", "OCEAN BLUE", "1500"}, {"stamp_pink", "CANDY PINK", "2000"},
                        {"stamp_gold", "GOLD", "3500"}, {"stamp_purple", "ROYAL PURPLE", "2200"}, {"stamp_cyan", "CYAN", "2200"}, {"stamp_rainbow", "RAINBOW", "5000"}
                    };
                    case CARD_COLOURS -> new String[][] {
                        {"card_midnight", "MIDNIGHT", "0"}, {"card_ocean", "OCEAN", "1800"},
                        {"card_rose", "ROSE", "1800"}, {"card_gold", "GOLD", "1800"}, {"card_forest", "FOREST", "1800"}, {"card_lavender", "LAVENDER", "1800"}
                    };
                    case PARTICLE_EFFECTS -> new String[][] {
                        {"particle_hearts", "CLASSIC HEARTS", "0"}, {"particle_sparkles", "MAGIC SPARKLES", "1200"},
                        {"particle_stars", "STAR BURST", "1800"}, {"particle_notes", "MUSIC NOTES", "1800"},
                        {"particle_fireflies", "FIREFLIES", "2400"}
                    };
                    case CRATE_ANIMATIONS -> new String[][] {
                        {"animation_roll","REWARD ROLL","450"},{"animation_open","CHEST OPEN","650"},{"animation_comet","COMET","550"},
                        {"animation_portal","PORTAL","650"},{"animation_rain","STARFALL","750"},{"animation_vault","VAULT","900"}
                    };
                    case CRATES -> new String[][] {
                        {"crate_companion", "COMPANION CRATE", "2500"},
                        {"crate_rare", "RARE PET CRATE", "6500"},
                        {"crate_mythic", "MYTHIC PET CRATE", "15000"},
                        {"crate_key", "CRATE KEY", "750"}
                    };
                };
                if (shopCategory == ShopCategory.ACCESSORIES) {
                    var expanded=new java.util.ArrayList<String[]>(java.util.Arrays.asList(items));
                    for(var hat:CosmeticProfile.customHats())if("shop".equals(hat.availability()))expanded.add(new String[]{hat.id(),hat.name(),Integer.toString(hat.price())});
                    items=expanded.toArray(new String[0][]);
                }
                if (!shopPopupOpen) {
                    java.util.List<String[]> available = new java.util.ArrayList<>();
                    for (String[] item : items) if (item[0].startsWith("crate_") || !CosmeticProfile.isOwned(item[0])) available.add(item);
                    int pages = Math.max(1, (available.size() + 9) / 10);
                    shopPage = Math.max(0, Math.min(shopPage, pages - 1));
                    for (int index = shopPage * 10; index < Math.min(available.size(), shopPage * 10 + 10); index++) {
                        String[] item = available.get(index);
                        int local = index - shopPage * 10;
                        int col = local / 5;
                        int line = local % 5;
                        int itemWidth = Math.max(104, (half * 3) / 4);
                        int itemX = x + 6 + col * (half + gap) + (half - itemWidth) / 2;
                        addShopItem(itemX, itemY + line * 28, itemWidth, item[0], item[1], Integer.parseInt(item[2]));
                    }
                    int pageY = Math.min(this.height - 38, itemY + 142);
                    Button prev = Button.builder(Component.literal("◀"), b -> { shopPage = Math.max(0, shopPage - 1); show(Page.SHOP); })
                        .bounds(centre - 30, pageY, 24, 22).build();
                    prev.active = shopPage > 0;
                    addRenderableWidget(prev);
                    Button next = Button.builder(Component.literal("▶"), b -> { shopPage = Math.min(pages - 1, shopPage + 1); show(Page.SHOP); })
                        .bounds(centre + 6, pageY, 24, 22).build();
                    next.active = shopPage < pages - 1;
                    addRenderableWidget(next);
                }
            }
            case INVENTORY -> {
                int tabW = (w - 36) / 3;
                addSecondaryButton("PETS", b -> setInventoryCategory(InventoryCategory.PETS), x + 12, 48, tabW, 22);
                addSecondaryButton("PACKS", b -> setInventoryCategory(InventoryCategory.PACKS), x + 18 + tabW, 48, tabW, 22);
                addSecondaryButton("ACCESSORIES", b -> setInventoryCategory(InventoryCategory.ACCESSORIES), x + 24 + tabW * 2, 48, tabW, 22);
                addSecondaryButton("SOUND EFFECTS", b -> setInventoryCategory(InventoryCategory.SOUND_PACKS), x + 12, 74, tabW, 22);
                addSecondaryButton("STAMP COLOURS", b -> setInventoryCategory(InventoryCategory.STAMP_COLOURS), x + 18 + tabW, 74, tabW, 22);
                addSecondaryButton("CARD COLOURS", b -> setInventoryCategory(InventoryCategory.CARD_COLOURS), x + 24 + tabW * 2, 74, tabW, 22);
                addSecondaryButton("PARTICLE FX", b -> setInventoryCategory(InventoryCategory.PARTICLE_EFFECTS), x + 12, 100, tabW, 22);
                addSecondaryButton("CRATES", b -> {crateStatus="";show(Page.CRATE_ROOM);}, x + 18 + tabW, 100, tabW, 22);
                addSecondaryButton("CRATE ANIMATIONS",b->setInventoryCategory(InventoryCategory.CRATE_ANIMATIONS),x+24+tabW*2,100,tabW,22);
                String[][] items = switch (inventoryCategory) {
                    case PETS -> new String[][] {
                        {"wolf", "WOLF"}, {"toy_duck", "TOY DUCK"}, {"mini_bee", "MINI BEE"},
                        {"villager", "VILLAGER"}, {"enderman", "ENDERMAN"}, {"ender_dragon", "ENDER DRAGON"},
                        {"slime", "SLIME"}, {"fox", "FOX"}, {"axolotl", "AXOLOTL"}, {"panda", "PANDA"},
                        {"turtle", "TURTLE"}, {"parrot", "PARROT"}, {"crown", "CROWN"}, {"paw_trail", "PAW TRAIL"},
                        {"deadpool_pet", "DEADPOOL PET"}
                    };
                    case PACKS -> new String[][] {
                        {"pet_pack_starter", "STARTER PET PACK"}, {"pet_pack_mythic", "MYTHIC PET PACK"}
                    };
                    case ACCESSORIES -> new String[][] {
                        {"accessory_hat", "MINI TOP HAT"}, {"accessory_scarf", "PET SCARF"},
                        {"accessory_wings", "PET WINGS"}, {"accessory_crown", "ROYAL CROWN"},
                        {"accessory_glasses", "PET GLASSES"}, {"accessory_bow", "PET BOW"},
                        {"accessory_backpack", "PET BACKPACK"}, {"accessory_halo", "PET HALO"}
                    };
                    case SOUND_PACKS -> new String[][] {
                        {"sound_default", "DEFAULT PET SOUNDS"},
                        {"sound_wolf", "WOLF SOUND PACK"},
                        {"sound_dragon", "DRAGON SOUND PACK"}
                    };
                    case STAMP_COLOURS -> new String[][] {
                        {"stamp_green", "CLASSIC GREEN"}, {"stamp_red", "RUBY RED"},
                        {"stamp_blue", "OCEAN BLUE"}, {"stamp_pink", "CANDY PINK"}, {"stamp_gold", "GOLD"}
                    };
                    case CARD_COLOURS -> new String[][] {
                        {"card_midnight", "MIDNIGHT"}, {"card_ocean", "OCEAN"},
                        {"card_rose", "ROSE"}, {"card_gold", "GOLD"}
                    };
                    case PARTICLE_EFFECTS -> new String[][] {
                        {"particle_hearts", "CLASSIC HEARTS"}, {"particle_sparkles", "MAGIC SPARKLES"},
                        {"particle_stars", "STAR BURST"}, {"particle_notes", "MUSIC NOTES"}, {"particle_fireflies", "FIREFLIES"}
                    };
                    case CRATE_ANIMATIONS -> new String[][]{
                        {"animation_chest","CHEST SHAKE"},{"animation_roll","REWARD ROLL"},{"animation_comet","COMET"},
                        {"animation_portal","PORTAL"},{"animation_rain","STARFALL"},{"animation_vault","VAULT"}
                    };
                    case CRATES -> new String[0][0];
                };
                if (inventoryCategory == InventoryCategory.ACCESSORIES) {
                    var expanded=new java.util.ArrayList<String[]>(java.util.Arrays.asList(items));
                    for(var hat:CosmeticProfile.customHats())expanded.add(new String[]{hat.id(),hat.name()});
                    items=expanded.toArray(new String[0][]);
                }
                if(inventoryCategory==InventoryCategory.PETS){
                    java.util.ArrayList<String[]> extended=new java.util.ArrayList<>(java.util.Arrays.asList(items));
                    for(String pet:CosmeticProfile.npcPets())if(extended.stream().noneMatch(row->row[0].equals(pet)))extended.add(new String[]{pet,pet.replace('_',' ').toUpperCase(java.util.Locale.ROOT)});
                    items=extended.toArray(new String[0][]);
                }
                var ownedItems=java.util.Arrays.stream(items).filter(item->CosmeticProfile.isOwned(item[0])).toList();
                int perPage=Math.max(2,Math.min(12,2*Math.max(1,(height-176)/26)));
                int invPages=Math.max(1,(ownedItems.size()+perPage-1)/perPage);
                inventoryPage=Math.max(0,Math.min(invPages-1,inventoryPage));
                int count=0;
                for(int i=inventoryPage*perPage;i<Math.min(ownedItems.size(),(inventoryPage+1)*perPage);i++){
                    String[] item=ownedItems.get(i);
                    int col = count % 2;
                    int line = count / 2;
                    int itemWidth = Math.max(112, (half * 3) / 4);
                    int itemX = x + 6 + col * (half + gap) + (half - itemWidth) / 2;
                    addSecondaryButton(shopItemLabel(item[0], item[1], 0), b -> {
                        CosmeticProfile.buyOrEquip(item[0], 0);
                        show(Page.INVENTORY);
                    }, itemX, 138 + line * 26, itemWidth, 20);
                    count++;
                }
                if(invPages>1){
                    int py=height-29;
                    addSecondaryButton("◀",b->{inventoryPage=Math.max(0,inventoryPage-1);show(Page.INVENTORY);},centre-60,py,28,20);
                    addSecondaryButton((inventoryPage+1)+"/"+invPages,b->{},centre-27,py,54,20);
                    addSecondaryButton("▶",b->{inventoryPage=Math.min(invPages-1,inventoryPage+1);show(Page.INVENTORY);},centre+32,py,28,20);
                }
                if (inventoryCategory == InventoryCategory.CRATES) {
                    int line = 0;
                    for (String crateId : new String[]{"crate_companion", "crate_rare", "crate_mythic"}) {
                        int ownedCrates = CosmeticProfile.crateCount(crateId);
                        if (ownedCrates <= 0) continue;
                        String crateName = crateId.equals("crate_companion") ? "COMPANION"
                            : crateId.equals("crate_rare") ? "RARE" : "MYTHIC";
                        int itemWidth = Math.max(112, (half * 3) / 4);
                        int itemX = x + 6 + (half - itemWidth) / 2;
                        addSecondaryButton("PREVIEW / OPEN " + crateName + " ×" + ownedCrates, b -> {
                            selectedCratePreview = crateId;
                            show(Page.INVENTORY);
                        }, itemX, 138 + line * 26, itemWidth, 20);
                        line++;
                    }
                    addSecondaryButton("CRATE KEYS ×" + CosmeticProfile.crateKeyCount(), b -> {
                        shopCategory = ShopCategory.CRATES;
                        show(Page.SHOP);
                    }, x + 6, 138 + line * 26, Math.max(112, (half * 3) / 4), 20);
                }
            }
            case COMING_SOON -> {
                addSecondaryButton("▲", b -> { comingSoonPage = Math.max(0, comingSoonPage - 1); show(Page.COMING_SOON); },
                    x + w - 94, 82, 36, 22);
                addSecondaryButton("▼", b -> { comingSoonPage = Math.min(1, comingSoonPage + 1); show(Page.COMING_SOON); },
                    x + w - 52, 82, 36, 22);
            }
            case PARTY -> {
                int actionGap = 10;
                int actionY = this.height - 52;
                if(PartyGamesClient.authorizedDeveloper())addSecondaryButton("SEND GIFT", b->Minecraft.getInstance().gui.setScreen(new PartyGiftScreen(this)),x+12,actionY-28,Math.min(130,w-24),23);
                if (!PartyGamesRelayClient.isConnected()) {
                    int actionW = Math.min(190, (w - 44) / 2);
                    int actionX = x + (w - (actionW * 2 + actionGap)) / 2;
                    addPrimaryButton("CREATE PRIVATE PARTY", b ->
                        PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName()),
                        actionX, actionY, actionW, 30);
                    addSecondaryButton("JOIN WITH CODE", b -> show(Page.CODE),
                        actionX + actionW + actionGap, actionY, actionW, 30);
                } else {
                    int actionW = Math.min(150, (w - 48) / 3);
                    int actionX = x + (w - (actionW * 3 + actionGap * 2)) / 2;
                    addSecondaryButton("LEAVE PARTY", b -> PartyGamesRelayClient.leave(), actionX, actionY, actionW, 26);
                    addSecondaryButton("JOIN PARTY", b -> show(Page.CODE), actionX + actionW + actionGap, actionY, actionW, 26);
                    addSecondaryButton("COPY INVITE CODE", b -> {
                        String code = PartyGamesRelayClient.lobbyCode();
                        if (!code.isBlank()) Minecraft.getInstance().keyboardHandler.setClipboard(code);
                    }, actionX + (actionW + actionGap) * 2, actionY, actionW, 26);
                }
            }
            case REDEEM -> {
                int keyW = 48;
                int keyH = 28;
                int keyGap = 8;
                int startX = centre - (keyW * 3 + keyGap * 2) / 2;
                int startY = top + 28;
                for (int digit = 1; digit <= 9; digit++) {
                    final int value = digit;
                    int col = (digit - 1) % 3;
                    int row = (digit - 1) / 3;
                    addSecondaryButton(Integer.toString(digit), b -> appendRedeemDigit(value),
                        startX + col * (keyW + keyGap), startY + row * (keyH + 7), keyW, keyH);
                }
                addSecondaryButton("CLEAR", b -> {
                    redeemCodeValue = "";
                    redeemStatus = "Code cleared.";
                    show(Page.REDEEM);
                }, startX, startY + 3 * (keyH + 7), keyW, keyH);
                addSecondaryButton("0", b -> appendRedeemDigit(0),
                    startX + keyW + keyGap, startY + 3 * (keyH + 7), keyW, keyH);
                addSecondaryButton("⌫", b -> {
                    if (!redeemCodeValue.isEmpty())
                        redeemCodeValue = redeemCodeValue.substring(0, redeemCodeValue.length() - 1);
                    redeemStatus = "Enter a five-digit code to claim a reward.";
                    show(Page.REDEEM);
                }, startX + 2 * (keyW + keyGap), startY + 3 * (keyH + 7), keyW, keyH);
                addPrimaryButton(redeemPending ? "CHECKING..." : "REDEEM",
                    b -> submitRedeemCode(), centre - 82, startY + 4 * (keyH + 7) + 2, 164, 28);
            }
            case CODE -> {
                inviteCodeInput = new EditBox(this.font, x + 24, top + 78, 180, 28, Component.literal("Invite code"));
                inviteCodeInput.setMaxLength(6);
                addRenderableWidget(inviteCodeInput);
                addPrimaryButton("JOIN", b -> PartyGamesRelayClient.joinLobby(inviteCodeInput.getValue(), Minecraft.getInstance().getUser().getName()),
                    x + 220, top + 78, 100, 28);
                addSecondaryButton("BACK TO PARTY", b -> show(Page.PARTY), x + 12, this.height - 76, 160, 32);
            }        }

        if (page == Page.SHOP && shopPopupOpen && !selectedShopId.isEmpty()) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(70, (this.height - 184) / 2);
            addPrimaryButton(!selectedShopId.startsWith("crate_")&&CosmeticProfile.isOwned(selectedShopId) ? "EQUIP" : "BUY", b -> {
                boolean success = selectedShopId.equals("crate_key")
                    ? CosmeticProfile.buyCrateKey(selectedShopPrice)
                    : selectedShopId.startsWith("crate_")
                        ? CosmeticProfile.buyCrate(selectedShopId, selectedShopPrice)
                        : CosmeticProfile.buyOrEquip(selectedShopId, selectedShopPrice);
                if (!success && Minecraft.getInstance().player != null)
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal("§cNot enough Bingold or unlock requirement not met."));
                else shopPopupOpen = false;
                show(Page.SHOP);
            }, modalX + 18, modalY + 136, (modalW - 46) / 2, 28);
            addSecondaryButton("CANCEL", b -> { shopPopupOpen = false; show(Page.SHOP); },
                modalX + 28 + (modalW - 46) / 2, modalY + 136, (modalW - 46) / 2, 28);
        }
        if (page == Page.INVENTORY && !selectedCratePreview.isEmpty()) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(70, (this.height - 184) / 2);
            int modalHalf = (modalW - 46) / 2;
            addPrimaryButton("OPEN CRATE", b -> {
                crateRoomId=selectedCratePreview;
                selectedCratePreview="";
                show(Page.CRATE_ROOM);
                beginCrateOpening();
            }, modalX + 18, modalY + 136, modalHalf, 28);
            addSecondaryButton("CANCEL", b -> { selectedCratePreview = ""; show(Page.INVENTORY); },
                modalX + 28 + modalHalf, modalY + 136, modalHalf, 28);
        }
        if (secretModesOpen) {
            addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose())
                .bounds(this.width - 38, 12, 26, 24).build());
        }
    }

    private static String pageIcon(Page p){
        return switch(p){
            case COMING_SOON -> "comingsoon";
            case BATTLE_PASS -> "battlepass";
            case CRATE_ROOM -> "crates";
            case REDEEM,CODE -> "redeem";
            case MODES -> "playbingo";
            default -> p.name().toLowerCase(java.util.Locale.ROOT);
        };
    }
    private void addNavButton(String label, Page target, int x, int y, int width) {
        addMenuIconButton(pageIcon(target),label,b->show(target),x,y,width,30);
    }
    private void addMenuIconButton(String id,String label,java.util.function.Consumer<Button> action,int x,int y,int w,int h){
        var stack=menuIcons.stack(id);
        if(!stack.isEmpty()&&w>=38&&h>=16){
            int size=Math.min(18,h-4);
            String prefix=" ";
            while(font.width(prefix)<size+8)prefix+=" ";
            label=prefix+font.plainSubstrByWidth(label,Math.max(1,w-font.width(prefix)-8));
            menuIconSlots.add(new MenuIconSlot(id,x+4,y+(h-size)/2,size));
        }
        addRenderableWidget(Button.builder(Component.literal(label),b->action.accept(b)).bounds(x,y,w,h).build());
    }

    private void addPrimaryButton(String label, java.util.function.Consumer<Button> action,
                                  int x, int y, int width, int height) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.accept(button))
            .bounds(x, y, width, height).build());
    }

    private void addSecondaryButton(String label, java.util.function.Consumer<Button> action,
                                    int x, int y, int width, int height) {
        addRenderableWidget(Button.builder(Component.literal(label), button -> action.accept(button))
            .bounds(x, y, width, height).build());
    }

    static void drawPlayerHead(GuiGraphicsExtractor graphics, PartyGamesRelayClient.Player player, int x, int y) {
        String id = player.uuid();
        try {
            UUID uuid = UUID.fromString(id);
            var localPlayer = Minecraft.getInstance().player;
            if (localPlayer != null && localPlayer.getUUID().equals(uuid)) {
                PlayerFaceExtractor.extractRenderState(graphics, localPlayer.getSkin(), x, y, 24);
                return;
            }
            PlayerSkin skin = PARTY_SKINS.get(id);
            if (skin == null) {
                if (PENDING_SKINS.add(id)) {
                    Minecraft.getInstance().getSkinManager().get(new GameProfile(uuid, player.name()))
                        .whenComplete((result, error) -> {
                            if (result != null) result.ifPresent(value -> PARTY_SKINS.put(id, value));
                            PENDING_SKINS.remove(id);
                        });
                }
                PlayerFaceExtractor.extractRenderState(graphics, DefaultPlayerSkin.get(uuid), x, y, 24);
            } else {
                PlayerFaceExtractor.extractRenderState(graphics, skin, x, y, 24);
            }
        } catch (RuntimeException error) {
            graphics.fill(x, y, x + 24, y + 24, player.host() ? 0xFFFFD84D : 0xFF405A7A);
            String initial = player.name().isEmpty() ? "?" : player.name().substring(0, 1).toUpperCase();
            graphics.centeredText(Minecraft.getInstance().font, Component.literal(initial), x + 12, y + 6, 0xFF111827);
        }
    }


    private void playRedeemSound(boolean success) {
        String soundName = success ? "ui.toast.challenge_complete" : "block.note_block.bass";
        var id = Identifier.fromNamespaceAndPath("minecraft", soundName);
        var sound = net.minecraft.sounds.SoundEvent.createVariableRangeEvent(id);
        Minecraft.getInstance().getSoundManager().play(
            net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound, 1.0F, success ? 1.0F : 0.75F));
    }

    private void appendRedeemDigit(int digit) {
        if (redeemPending || redeemCodeValue.length() >= 5) return;
        redeemCodeValue += digit;
        redeemStatus = "Enter a five-digit code to claim a reward.";
        show(Page.REDEEM);
    }

    private void submitRedeemCode() {
        if (redeemPending) return;
        if (redeemCodeValue.length() != 5) {
            redeemStatus = "Please enter all five digits.";
            playRedeemSound(false);
            show(Page.REDEEM);
            return;
        }
        redeemPending = true;
        redeemStatus = "Checking code...";
        show(Page.REDEEM);
        PartyRewardService.redeem(redeemCodeValue, result -> {
            redeemPending = false;
            redeemStatus = result.text();
            if(result.status()==200){redeemCodeValue="";celebration=System.currentTimeMillis()+1700;}
            playRedeemSound(result.status()==200);
            if (Minecraft.getInstance().gui.screen() == this && page == Page.REDEEM)
                show(Page.REDEEM);
        });
    }

    private void setShopCategory(ShopCategory category) {
        shopCategory = category;
        show(Page.SHOP);
    }

    private void setInventoryCategory(InventoryCategory category) {
        inventoryCategory = category;inventoryPage=0;
        show(Page.INVENTORY);
    }

    private String shopItemLabel(String id,String name,int price){
        if(id.startsWith("crate_"))return name+" • "+(CosmeticProfile.plunderSecondsRemaining()>0?"FREE":price+" Bingold");
        if(CosmeticProfile.isOwned(id))return CosmeticProfile.isEquipped(id)?"EQUIPPED • "+name:"EQUIP • "+name;
        return name+" • "+(CosmeticProfile.plunderSecondsRemaining()>0?"FREE":price+" Bingold");
    }

    private void addShopItem(int x, int y, int width, String id, String name, int price) {
        int displayedPrice = CosmeticProfile.shopPrice(id, price);
        addSecondaryButton(shopItemLabel(id, name, displayedPrice), b -> {
            selectedShopId = id;
            selectedShopName = name;
            selectedShopPrice = displayedPrice;
            shopPopupOpen = true;
            show(Page.SHOP);
        }, x, y, width, 20);
    }

    private String shopPreviewIcon(String id) {
        if (id.startsWith("deadpool")) return "🦸";
        if (id.startsWith("wolf")) return "🐺";
        if (id.contains("duck")) return "🦆";
        if (id.contains("bee")) return "🐝";
        if (id.contains("villager")) return "🧑";
        if (id.contains("enderman")) return "👾";
        if (id.contains("dragon")) return "🐉";
        if (id.equals("crate_key")) return "🗝";
        if (id.startsWith("crate_")) return "🎁";
        if (id.startsWith("pet_pack")) return "🎁";
        if (id.contains("hat")) return "🎩";
        if (id.contains("scarf")) return "🧣";
        if (id.contains("wings")) return "🪽";
        if (id.contains("crown")) return "👑";
        if (id.startsWith("sound_")) return "🔊";
        if (id.equals("particle_hearts")) return "💗";
        if (id.equals("particle_sparkles")) return "✨";
        if (id.equals("particle_stars")) return "⭐";
        if (id.equals("particle_notes")) return "🎵";
        if (id.equals("particle_fireflies")) return "🟡";
        if (id.startsWith("stamp_") || id.startsWith("card_")) return "🎨";
        return "✨";
    }

    private String shopItemDescription(String id) {
        if(id.startsWith("bingold:"))return "Spend this currency in the shop.";
        if(id.startsWith("crate:"))return "Open with a reusable key in Crates.";
        if(id.startsWith("animation_"))return "Changes how your crate reward appears.";
        if(id.equals("name_tag"))return "Rename any of your pets.";
        if(id.startsWith("wolf_dye_"))return "Change your wolf’s collar colour.";
        if (id.equals("crate_key")) return "A reusable key opens crates of any type. Crates show their full item list and drop odds before you buy.";
        if (id.startsWith("crate_")) {
            var pool=CosmeticProfile.cratePool(id);
            long total=pool.stream().mapToLong(item->Long.parseLong(item[1])).sum();
            if(total==0)return "Preview all rewards and their base drop chances.";
            return "DROP ODDS: "+pool.stream().map(item->rewardName(item[0])+" "+String.format(java.util.Locale.ROOT,"%.1f%%",Integer.parseInt(item[1])*100.0/total)).collect(java.util.stream.Collectors.joining(" • "))+". One reusable key. Crate drops are permanent.";
        }
        if (id.equals("wolf")) return "A loyal wolf companion that follows you around the lobby.";
        if (id.equals("toy_duck")) return "A little toy duck companion for your party adventures.";
        if (id.equals("mini_bee")) return "A tiny buzzing bee companion.";
        if (id.equals("villager")) return "A friendly villager companion to follow you.";
        if (id.equals("enderman")) return "A mysterious Enderman companion.";
        if (id.equals("ender_dragon")) return "A rare miniature Ender Dragon companion.";
        if (id.equals("pet_pack_starter")) return "Unlocks the starter collection of pet companions.";
        if (id.equals("pet_pack_mythic")) return "Unlocks the mythic collection of special pets.";
        if (id.startsWith("accessory_hat")) return "A miniature top hat cosmetic for your pet.";
        if (id.startsWith("accessory_scarf")) return "A cosy scarf cosmetic for your pet.";
        if (id.startsWith("accessory_wings")) return "Decorative wings for your pet companion.";
        if (id.startsWith("accessory_crown")) return "A royal crown cosmetic for your pet.";
        if(CosmeticProfile.isCustomHat(id)){var hat=CosmeticProfile.customHat(id);return hat==null?"This hat is no longer available.":hat.name()+" — 3D costume for the currently equipped pet.";}
        if (id.startsWith("sound_"))return "Preview correct marks, misses and pet interactions.";
        if (id.startsWith("particle_")) return switch(id) {
            case "particle_hearts" -> "Keep the original heart particles when numbers are marked.";
            case "particle_sparkles" -> "Make your pet sparkle with magical particles.";
            case "particle_stars" -> "A burst of bright star particles around your pet.";
            case "particle_notes" -> "Musical notes float around your pet when you mark a number.";
            default -> "Tiny fireflies glow around your pet when you mark a number.";
        };
        if (id.startsWith("stamp_")) return "Changes the colour of your Bingo number stamps.";
        if (id.startsWith("card_")) return "Changes the background of your Bingo card.";
        return "A cosmetic unlock for your Bingo Club profile.";
    }

    private void start(PartyGamesGameState.Mode mode) {
        if(!WorldGameExclusivity.allowOther())return;
        if(PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()){if(Minecraft.getInstance().player!=null)Minecraft.getInstance().player.sendSystemMessage(Component.literal("§cOnly the party host can start Bingo."));return;}
        SharedPartyGame.noteGame(switch(mode){case BRITISH_90->"british";case AMERICAN_75->"american";case ARCADE_4X4->"arcade";case IMAGE_5X5->"image";},"");
        PartyGamesGameState.mode = mode;
        PartyGamesRelayClient.sendTutorialStart(mode, null);
        Minecraft.getInstance().gui.setScreen(new PartyGamesTutorialScreen(mode, null));
    }

    private void startMinigame(PartyMinigameState.Game game) {
        if (game == PartyMinigameState.Game.AMONG_US || game == PartyMinigameState.Game.HIDE_AND_SEEK) {
            PartyMinigameMapScreen.openPlay(game);
            return;
        }
        startMinigameNow(game);
    }

    public static void startMinigameWithMap(PartyMinigameState.Game game, String mapName) {
        if (game == PartyMinigameState.Game.HUNGER_GAMES) {
            if (!HungerGamesMapManager.selectForMenu(mapName)) {
                Minecraft client = Minecraft.getInstance();
                if (client.player != null) client.player.sendSystemMessage(
                    Component.literal("§cCould not load Hunger Games / BR arena " + mapName + ". Create it with /amap create " + mapName + " hungergames."));
                return;
            }
            startMinigameNow(game);
            return;
        }
        String mode = game==PartyMinigameState.Game.MURDER_MYSTERY?"murdermystery":game == PartyMinigameState.Game.HOT_POTATO ? "hotpotato" : game == PartyMinigameState.Game.AMONG_US ? "amongus" : "hidenseek";
        if (!PartyMapEditor.selectForMenu(mapName, mode)) {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) client.player.sendSystemMessage(
                Component.literal("§cCould not load " + mapName + " for " + mode + ". Make sure the map is saved and registered for that mode."));
            return;
        }
        startMinigameNow(game,game==PartyMinigameState.Game.HOT_POTATO?mapName:"");
    }

    private static void startMinigameNow(PartyMinigameState.Game game){startMinigameNow(game,"");}
    private static void startMinigameNow(PartyMinigameState.Game game,String hotPotatoMap) {
        if(game==PartyMinigameState.Game.ROCK_PAPER_SCISSORS){QuickDuelScreen.open(QuickDuelState.Game.ROCK_PAPER_SCISSORS);return;}
        Minecraft client = Minecraft.getInstance();
        if (PartyGamesRelayClient.isConnected() && !PartyGamesRelayClient.isHost()) {
            if (client.player != null) client.player.sendSystemMessage(Component.literal("§cOnly the party host can start a minigame."));
            return;
        }
        if(game==PartyMinigameState.Game.HOT_POTATO&&!hotPotatoMap.isBlank()){
            if(PartyGamesRelayClient.isConnected())PartyMinigameState.startHotPotatoMap(hotPotatoMap,PartyGamesRelayClient.players());
            else PartyMinigameState.startSoloHotPotatoMap(hotPotatoMap);
        }else if (PartyGamesRelayClient.isConnected()) PartyMinigameState.start(game, PartyGamesRelayClient.players());
        else if (game == PartyMinigameState.Game.HUNGER_GAMES) PartyMinigameState.startLocalHungerLobby();
        else PartyMinigameState.startSolo(game);
        if (!PartyMinigameState.active()) return;
        if(game==PartyMinigameState.Game.HUNGER_GAMES){client.gui.setScreen(new PartyServerLobbyScreen(true));return;}
        if(game==PartyMinigameState.Game.HOT_POTATO){client.gui.setScreen(null);return;}
        if(game==PartyMinigameState.Game.ROCK_PAPER_SCISSORS){client.gui.setScreen(new PartyMinigameScreen());return;}
        client.gui.setScreen(game == PartyMinigameState.Game.MURDER_MYSTERY || game == PartyMinigameState.Game.AMONG_US
            || game == PartyMinigameState.Game.HUNGER_GAMES
            || game == PartyMinigameState.Game.ROCK_PAPER_SCISSORS ? null : new PartyMinigameScreen());
    }

    public static void startImageBingo(PartyGamesImageTheme.Theme theme) {
        if(!WorldGameExclusivity.allowOther())return;
        SharedPartyGame.noteGame("image","");
        PartyGamesGameState.mode = PartyGamesGameState.Mode.IMAGE_5X5;
        PartyGamesGameState.imageTheme = theme;
        PartyGamesRelayClient.sendTutorialStart(PartyGamesGameState.Mode.IMAGE_5X5, theme);
        Minecraft.getInstance().gui.setScreen(new PartyGamesTutorialScreen(PartyGamesGameState.Mode.IMAGE_5X5, theme));
    }

    private void drawImage(GuiGraphicsExtractor graphics, Identifier image, int x, int y, int width, int height) {
        graphics.blit(image, x, y, x + width, y + height, 0.0F, 1.0F, 0.0F, 1.0F);
    }

    private void panel(GuiGraphicsExtractor graphics, int x, int y, int w, int h, int color) {
        graphics.fill(x, y, x + w, y + h, color);
        // A bright four-colour party stripe gives every card a playful identity.
        int stripe = Math.max(1, w / 4);
        graphics.fill(x, y, x + stripe, y + 4, 0xFFFF5C8A);
        graphics.fill(x + stripe, y, x + stripe * 2, y + 4, 0xFF42D9F5);
        graphics.fill(x + stripe * 2, y, x + stripe * 3, y + 4, 0xFFFFD84D);
        graphics.fill(x + stripe * 3, y, x + w, y + 4, 0xFF8BE36B);
    }

    private void label(GuiGraphicsExtractor graphics, String value, int x, int y, int color) {
        // Call sites provide the left edge; centeredText expects the centre.
        // Offset by half the rendered width so labels no longer drift left.
        Component text = Component.literal(value);
        graphics.centeredText(this.font, text, x + this.font.width(text) / 2, y, color);
    }

    private void centered(GuiGraphicsExtractor graphics, String value, int x, int y, int color) {
        graphics.centeredText(this.font, Component.literal(value), x, y, color);
    }

    /** Draw readable, word-wrapped card copy within the available card width. */
    private void wrappedLabel(GuiGraphicsExtractor graphics, String value, int x, int y,
                              int maxWidth, int lineHeight, int maxLines, int color) {
        StringBuilder line = new StringBuilder();
        int drawn = 0;
        for (String word : value.split("\\s+")) {
            String candidate = line.isEmpty() ? word : line + " " + word;
            if (!line.isEmpty() && this.font.width(candidate) > maxWidth) {
                label(graphics, line.toString(), x, y + drawn * lineHeight, color);
                drawn++;
                line.setLength(0);
                line.append(word);
                if (drawn >= maxLines - 1) break;
            } else {
                if (!line.isEmpty()) line.append(' ');
                line.append(word);
            }
        }
        if (!line.isEmpty() && drawn < maxLines)
            label(graphics, line.toString(), x, y + drawn * lineHeight, color);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
        if(page==Page.CODE){
            graphics.fill(0,0,width,height,INK);centered(graphics,"JOIN A PARTY",width/2,height/2-45,GOLD);
            super.extractRenderState(graphics,mouseX,mouseY,delta);return;
        }
        if(modern()){modernDraw(graphics,mouseX,mouseY);if(page==Page.MINIGAMES)super.extractRenderState(graphics,mouseX,mouseY,delta);return;}
        if(page==Page.BATTLE_PASS){drawBattlePass(graphics,mouseX,mouseY);return;}
        if(page==Page.CRATE_ROOM){drawCrateRoom(graphics,mouseX,mouseY);return;}
        int x = contentLeft();
        int w = contentWidth();
        int centre = x + w / 2;

        graphics.fill(0, 0, this.width, this.height, 0xFF11162F);
        if (page != Page.SHOP) {
            graphics.fill(0, 0, NAV_WIDTH, this.height, 0xFF292B5B);
            graphics.fill(NAV_WIDTH - 2, 0, NAV_WIDTH, this.height, 0xFFFFD84D);
            label(graphics,"BINGO CLUB",54,19,0xFFFFFFFF);
            label(graphics,"PARTY GAMES",54,33,0xFFB9C9FF);
        }
        // Keep the clickable profile head available on every menu, including the full-width shop.
        graphics.fill(8, 8, 42, 42, 0xFFFFD84D);
        drawPlayerHead(graphics,new PartyGamesRelayClient.Player("local",Minecraft.getInstance().getUser().getName(),true,Minecraft.getInstance().getUser().getProfileId().toString()),12,12);
        if (page != Page.SHOP) {
            graphics.centeredText(this.font, Component.literal("🪙 " + CosmeticProfile.bingold()),
                this.width - 125, 18, 0xFFFFE45C);
        }

        if (page != Page.SHOP && page != Page.PROFILE) {
            int navY = Math.max(42, this.height / 2 - 158);
            int activeY = switch (page) {
                case HOME, PROFILE, MODES, TUTORIAL, BATTLE_PASS, CRATE_ROOM -> navY + 10;
                case PARTY, MINIGAMES -> navY + 58;
                case COMING_SOON -> navY + 96;
                case INVENTORY -> navY + 136;
                case SHOP -> navY + 174;
                case CODE, REDEEM -> navY + 212;
            };
            graphics.fill(16, activeY, 20, activeY + 30, 0xFFFFD84D);
        }
        if (secretModesOpen && page != Page.SHOP) {
            int navY = Math.max(42, this.height / 2 - 158);
            String pageLabel = page == Page.COMING_SOON ? "COMING SOON"
                : page == Page.MODES ? "BINGO MODES" : page == Page.MINIGAMES ? "PARTY MINIGAMES" : page.name().replace('_', ' ');
            label(graphics, "BINGO CLUB  /  " + pageLabel, x + 12, 18, 0xFFB8C8FF);
        }
        if (page == Page.HOME) {
            // Home art and title are drawn after the common background/sidebar.
            int heroX = x + 12;
            int heroY = 54;
            int heroW = w - 24;
            int heroH = Math.min(this.height - 142, 300);
            panel(graphics, heroX, heroY, heroW, heroH, 0xFF202B59);
            graphics.fill(heroX + 3, heroY + 3, heroX + heroW - 3, heroY + heroH - 3, 0xFF17213F);
            // Keep the landing page text-and-colour only; no character artwork or image tiles.
            centered(graphics, "BINGO CLUB", heroX + heroW / 2, heroY + 30, 0xFFFFE45C);
            centered(graphics, "YOUR PARTY. YOUR GAMES. YOUR MOMENT.", heroX + heroW / 2, heroY + 56, 0xFFFFFFFF);
            centered(graphics, "Bingo nights • mini-games • prizes • friends", heroX + heroW / 2, heroY + 82, 0xFFB9C9FF);
            
        }
        if (page != Page.HOME) switch (page) {
            case HOME -> { }
            case PROFILE -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 96, 0xFF343B78);
                centered(graphics, "PLAYER PROFILE", centre, 58, 0xFFFFE45C);
                PartyGamesGameScreen.drawPetPreview(graphics, this.font, x + 24, 90, mouseX, mouseY);
                label(graphics, Minecraft.getInstance().getUser().getName(), x + 154, 102, 0xFFFFFFFF);
                label(graphics, "BINGOLD: " + CosmeticProfile.bingold(), x + 154, 128, 0xFFFFE45C);
                label(graphics, "BINGO WINS: " + CosmeticProfile.wins(), x + 154, 154, 0xFFFFFFFF);
                label(graphics, "PET: " + (CosmeticProfile.equipped().isBlank() ? "NONE" : CosmeticProfile.equipped().replace('_', ' ').toUpperCase(java.util.Locale.ROOT)), x + 154, 180, 0xFFFFFFFF);
                label(graphics, "COSTUME: " + (CosmeticProfile.equippedAccessory().isBlank() ? "NONE" : CosmeticProfile.equippedAccessory().replace('_', ' ').toUpperCase(java.util.Locale.ROOT)), x + 154, 206, 0xFFFFFFFF);
            }
            case BATTLE_PASS, CRATE_ROOM -> { }
            case MINIGAMES -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 96, 0xFF343B78);
                centered(graphics, minigamePage==0?"BINGO GAMES":"PARTY GAMES", centre, 82, 0xFFFFE45C);
            }
            case MODES -> {
                int panelY = 48;
                int panelH = Math.max(220, this.height - 96);
                panel(graphics, x + 8, panelY, w - 16, panelH, 0xFF343B78);
                label(graphics, "BINGO + PARTY MINIGAMES", x + 24, 66, 0xFFFFE45C);
                label(graphics, "Choose a game below.", x + 24, 86, 0xFFE0E7FF);
                int rowY = Math.max(132, Math.min(174, this.height / 7 + 24));
                int half = (w - 36) / 2;
                panel(graphics, x + 12, rowY - 8, half, 2, 0xFF4859A5);
                panel(graphics, x + 24 + half, rowY - 8, half, 2, 0xFF4859A5);
                label(graphics, "BINGO MODES", x + 24, rowY - 18, 0xFFFFE45C);
                label(graphics, "PARTY MINIGAMES", x + 24, rowY + 72, 0xFFFFE45C);
            }
            case SHOP -> {
                panel(graphics, 8, 4, this.width - 16, this.height - 8, 0xFF343B78);
                centered(graphics, "THE BINGOLD SHOP", centre, 12, 0xFFFFFFFF);
                centered(graphics, "Your balance: 🪙 " + CosmeticProfile.bingold(), centre, 27, 0xFFFFE45C);
                if (shopCategory == ShopCategory.SOUND_PACKS) {
                    label(graphics, "SOUND EFFECTS", x + 24, 144, 0xFFFFE45C);
                    wrappedLabel(graphics, "Choose Pet Sounds, Scribble Sounds, or Bingo Calls. The categories are ready for your new recordings.",
                        x + 24, 166, w - 48, 14, 3, 0xFFFFFFFF);
                } else if (shopCategory == ShopCategory.SCRIBBLE_SOUNDS) {
                    label(graphics, "SCRIBBLE SOUND EFFECTS", x + 24, 144, 0xFFFFE45C);
                    wrappedLabel(graphics, "Scribble sound-effect slots are ready. Recordings have not been supplied yet.",
                        x + 24, 166, w - 48, 14, 3, 0xFFFFFFFF);
                } else if (shopCategory == ShopCategory.BINGO_CALLS) {
                    label(graphics, "BINGO CALL PACKS", x + 24, 144, 0xFFFFE45C);
                    wrappedLabel(graphics, "British 90-ball • American 75-ball • Arcade calls • Themed announcers. The pack categories are ready for additional recordings.",
                        x + 24, 166, w - 48, 14, 3, 0xFFFFFFFF);
                }
                if (!shopPopupOpen && !selectedShopId.isEmpty()) {
                    panel(graphics, x + 12, this.height - 72, w - 24, 56, 0xFF252D60);
                    label(graphics, shopPreviewIcon(selectedShopId), x + 24, this.height - 56, 0xFFFFFFFF);
                    label(graphics, selectedShopName, x + 66, this.height - 60, 0xFFFFE45C);
                    wrappedLabel(graphics, shopItemDescription(selectedShopId), x + 28, this.height - 40, w - 52, 12, 2, 0xFFFFFFFF);
                    String state = CosmeticProfile.isOwned(selectedShopId)
                        ? (CosmeticProfile.isEquipped(selectedShopId) ? "Already equipped" : "Owned — equip it below")
                        : (selectedShopId.startsWith("card_") ? "Unlock requirement: win " + CosmeticProfile.cardColourWinsRequired(selectedShopId) + " games"
                            : selectedShopId.startsWith("sound_") ? "Unlock requirement: win " + CosmeticProfile.soundPackWinsRequired(selectedShopId) + " games"
                            : "Price: 🪙 " + selectedShopPrice);
                    label(graphics, state, x + 66, this.height - 20, 0xFFB9C9FF);
                } else if (!shopPopupOpen) {
                    panel(graphics, x + 12, this.height - 72, w - 24, 56, 0xFF252D60);
                    label(graphics, "SELECT AN ITEM", x + 30, this.height - 56, 0xFFFFE45C);
                    label(graphics, "A description and Buy / Cancel popup will appear when selected.", x + 30, this.height - 34, 0xFFFFFFFF);
                }
            }
            case PARTY -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF343B78);
                label(graphics, "PARTY LOBBY", x + 24, 76, 0xFFFFFFFF);
                label(graphics, PartyGamesRelayClient.status(), x + 24, 100, 0xFFE0E7FF);
                label(graphics, PartyGamesRelayClient.lobbyCode().isEmpty()
                    ? "Create a party to generate an invite code."
                    : "INVITE CODE: " + PartyGamesRelayClient.lobbyCode(), x + 24, 126, 0xFFFFE45C);
                label(graphics, "PLAYERS", x + 24, 158, 0xFFFFFFFF);
                int playerY = 184;
                if (PartyGamesRelayClient.players().isEmpty())
                    label(graphics, "No players yet. Create a lobby or join with an invite code.", x + 24, playerY + 6, 0xFFE0E7FF);
                for (PartyGamesRelayClient.Player player : PartyGamesRelayClient.players()) {
                    drawPlayerHead(graphics, player, x + 24, playerY);
                    label(graphics, player.name() + (player.host() ? "  •  HOST" : ""), x + 60, playerY + 6, 0xFFFFFFFF);
                    playerY += 30;
                }
            }
            case REDEEM -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF343B78);
                label(graphics, "REDEEM A BINGOLD CODE", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Enter the five digits using the keypad below.", x + 24, 98, 0xFFE0E7FF);
                centered(graphics, redeemCodeValue.isEmpty() ? "— — — — —"
                    : String.join(" ", redeemCodeValue.split("")), centre, 130, 0xFFFFE45C);
                label(graphics, redeemStatus, x + 24, 340, 0xFFFFE45C);
                label(graphics, "Each code can be claimed once per Minecraft account.", x + 24, 360, 0xFFE0E7FF);
            }
            case CODE -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF343B78);
                label(graphics, "JOIN A PRIVATE PARTY", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Enter your friend's six-character lobby code.", x + 24, 98, 0xFFE0E7FF);
                label(graphics, PartyGamesRelayClient.status(), x + 24, 152, 0xFFFFE45C);
            }
            case TUTORIAL -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF343B78);
                label(graphics, "HOW TO PLAY", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Every game now opens with a visual, voice-led tutorial.", x + 24, 120, 0xFFF1F3FF);
                label(graphics, "The demo card shows lines, patterns and a full house.", x + 24, 148, 0xFFF1F3FF);
                label(graphics, "Choose a game to see its own tutorial before playing.", x + 24, 176, 0xFFFFE45C);
            }
            case INVENTORY -> {
                label(graphics, "YOUR LOCKER", x + 12, 12, 0xFFFFFFFF);
                label(graphics, inventoryCategory == InventoryCategory.CRATES
                    ? "Crates stack in your inventory. One reusable key opens any crate; rewards are permanent."
                    : "Select an owned item to equip it.", x + 12, 27, 0xFFE0E7FF);
                int count = 0;
                for (String id : new String[]{"wolf","toy_duck","mini_bee","villager","enderman","ender_dragon","crown","slime","paw_trail",
                    "pet_pack_starter","pet_pack_mythic","accessory_hat","accessory_scarf","accessory_wings","accessory_crown","custom_pet_hat",
                    "stamp_green","stamp_red","stamp_blue","stamp_pink","stamp_gold","card_midnight","card_ocean","card_rose","card_gold",
                    "sound_default","sound_wolf","sound_dragon"}) {
                    if (CosmeticProfile.isOwned(id)) count++;
                }
                if (count == 0) label(graphics, "Your inventory is empty. Visit the Bingold Shop to unlock items.", x + 24, 96, 0xFFF1F3FF);
            }
            case COMING_SOON -> {
                int panelTop = 48;
                int panelHeight = Math.max(150, this.height - 64);
                panel(graphics, x + 8, panelTop, w - 16, panelHeight, 0xFF343B78);
                label(graphics, "PARTY MINIGAMES", x + 24, 66, 0xFFFFE45C);
                wrappedLabel(graphics,
                    "Start a minigame by yourself for practice, or invite friends for multiplayer.",
                    x + 24, 88, Math.max(120, w - 150), 14, 2, 0xFFF1F3FF);
                String[] titles = {"HUNGER GAMES / BR", "AMONG US", "HIDE AND SEEK",
                    "HOT POTATO", "ROCK PAPER SCISSORS", "CHECKERS"};
                String[] descriptions = {
                    "Survive the arena, find loot, and be the last player standing.",
                    "Complete tasks, identify the impostor, call meetings, and vote.",
                    "Seekers hunt hiders. Stay hidden until the round ends.",
                    "Pass the potato before its timer runs out to avoid elimination.",
                    "Choose rock, paper or scissors before the countdown ends.",
                    "Play classic draughts against the bot or challenge a party member."
                };
                int gap = 12;
                int innerWidth = Math.max(100, w - 44);
                int cardW = Math.max(100, (innerWidth - gap) / 2);
                int cardH = Math.max(76, Math.min(136, (panelHeight - 104 - gap) / 2));
                int cardTop = 126;
                int first = Math.min(comingSoonPage * 4, titles.length);
                int last = Math.min(first + 4, titles.length);
                for (int i = first; i < last; i++) {
                    int local = i - first;
                    int col = local % 2;
                    int row = local / 2;
                    int cardX = x + 16 + col * (cardW + gap);
                    int cardY = cardTop + row * (cardH + gap);
                    panel(graphics, cardX, cardY, cardW, cardH, 0xFF5263A8);
                    label(graphics, titles[i], cardX + 10, cardY + 12, 0xFFFFE45C);
                    wrappedLabel(graphics, descriptions[i], cardX + 10, cardY + 36,
                        Math.max(64, cardW - 20), 13, 4, 0xFFFFFFFF);
                }
                centered(graphics, "PAGE " + (comingSoonPage + 1) + " / 2",
                    centre, this.height - 28, 0xFFFFE45C);
            }
        }
        if (page == Page.SHOP && shopPopupOpen && !selectedShopId.isEmpty()) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(70, (this.height - 184) / 2);
            graphics.fill(0, 0, this.width, this.height, 0x99000000);
            panel(graphics, modalX, modalY, modalW, 184, 0xFF252D60);
            centered(graphics, shopPreviewIcon(selectedShopId) + "  " + selectedShopName, this.width / 2, modalY + 14, 0xFFFFE45C);
            if(petReward(selectedShopId)){
                PartyGamesGameScreen.drawPetPreview(graphics,font,modalX+12,modalY+12,mouseX,mouseY,selectedShopId,"","particle_hearts",false);
                wrappedLabel(graphics,shopItemDescription(selectedShopId),modalX+124,modalY+38,modalW-144,12,4,0xFFFFFFFF);
                centered(graphics,"Move mouse to rotate",modalX+66,modalY+108,0xFFFFFFFF);
            }else if(CosmeticProfile.isCustomHat(selectedShopId)){
                largeItem(graphics,CosmeticProfile.petHatStack(selectedShopId),modalX+22,modalY+44,48);
                wrappedLabel(graphics,shopItemDescription(selectedShopId),modalX+82,modalY+38,modalW-104,14,4,0xFFFFFFFF);
            }else wrappedLabel(graphics, shopItemDescription(selectedShopId), modalX + 22, modalY + 38, modalW - 44, 14, 4, 0xFFFFFFFF);
            String requirement = CosmeticProfile.isOwned(selectedShopId)
                ? (CosmeticProfile.isEquipped(selectedShopId) ? "Already equipped" : "Owned")
                : selectedShopId.startsWith("card_") ? "Win " + CosmeticProfile.cardColourWinsRequired(selectedShopId) + " games"
                : selectedShopId.startsWith("sound_") ? "Win " + CosmeticProfile.soundPackWinsRequired(selectedShopId) + " games"
                : "Price: 🪙 " + selectedShopPrice + "  •  Balance: 🪙 " + CosmeticProfile.bingold();
            if(CosmeticProfile.plunderSecondsRemaining()>0)requirement="PLUNDER — FREE";
            centered(graphics, requirement, this.width / 2, modalY + 112, 0xFFB9C9FF);
        }
        if (page == Page.INVENTORY && !selectedCratePreview.isEmpty()) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(70, (this.height - 184) / 2);
            graphics.fill(0, 0, this.width, this.height, 0x99000000);
            panel(graphics, modalX, modalY, modalW, 184, 0xFF252D60);
            String crateName = selectedCratePreview.replace("crate_", "").replace('_', ' ').toUpperCase(java.util.Locale.ROOT);
            centered(graphics, "CRATE PREVIEW • " + crateName, this.width / 2, modalY + 14, 0xFFFFE45C);
            wrappedLabel(graphics, shopItemDescription(selectedCratePreview), modalX + 22, modalY + 38, modalW - 44, 14, 4, 0xFFFFFFFF);
            centered(graphics, "OWNED: " + CosmeticProfile.crateCount(selectedCratePreview)
                + "  •  KEYS: " + CosmeticProfile.crateKeyCount() + "  •  REWARDS ARE PERMANENT",
                this.width / 2, modalY + 112, 0xFFB9C9FF);
        }
        PartyGamesGameScreen.drawPartyHeads(graphics, this.width, 48, PartyGamesRelayClient.players());
        // Render controls after page backgrounds so buttons remain visible and clickable.
        super.extractRenderState(graphics, mouseX, mouseY, delta);
        for(var slot:menuIconSlots)largeItem(graphics,menuIcons.stack(slot.id()),slot.x(),slot.y(),slot.size());
    }

    private float passScale(){return Math.max(.01f,Math.min(width/836f,(height-36)/430f));}
    private int passLeft(){return Math.round((width-836*passScale())/2);}
    private int passTop(){return 36+Math.round((height-36-430*passScale())/2)-Math.round(40*passScale());}
    private static boolean hit(double x,double y,int left,int top,int right,int bottom){return x>=left&&x<right&&y>=top&&y<bottom;}
    private static String rewardName(String reward){
        if(reward.startsWith("wolf_dye_"))return new String[]{"RED","LIGHT BLUE","YELLOW","LIME","PINK","CYAN","PURPLE","BLUE","ORANGE","BLACK"}[Integer.parseInt(reward.substring(9))]+" COLLAR DYE";
        if(reward.startsWith("bingold:"))return reward.substring(8)+" BINGOLD";
        if(reward.startsWith("crate:"))return reward.substring(6).replace('_',' ').toUpperCase(java.util.Locale.ROOT)+" CRATE";
        if(CosmeticProfile.isCustomHat(reward)){var hat=CosmeticProfile.customHat(reward);if(hat!=null)return hat.name().toUpperCase(java.util.Locale.ROOT);}
        return reward.replace('_',' ').toUpperCase(java.util.Locale.ROOT);
    }
    private static boolean petReward(String id){
        return CosmeticProfile.isNpcPet(id)||java.util.List.of("wolf","toy_duck","mini_bee","villager","enderman","ender_dragon","slime","fox","axolotl","panda","turtle","parrot").contains(id);
    }
    private static net.minecraft.world.item.ItemStack rewardStack(String id){
        var item=net.minecraft.world.item.Items.PAPER;
        if(id.equals("scribble")||id.endsWith("call"))item=net.minecraft.world.item.Items.NOTE_BLOCK;
        else if(id.equals("name_tag"))item=net.minecraft.world.item.Items.NAME_TAG;
        else if(id.startsWith("wolf_dye_"))item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft",rewardName(id).replace(" COLLAR DYE","").replace(" ","_").toLowerCase(java.util.Locale.ROOT)+"_dye"));
        else if(id.startsWith("bingold:"))item=net.minecraft.world.item.Items.GOLD_INGOT;
        else if(id.startsWith("crate:"))return crateDisplayStack(id.substring(6));
        else if(id.equals("crate_key"))item=net.minecraft.world.item.Items.TRIPWIRE_HOOK;
        else if(id.startsWith("stamp_"))item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft","green_dye"));
        else if(id.startsWith("card_"))item=net.minecraft.world.item.Items.FILLED_MAP;
        else if(id.startsWith("particle_"))item=net.minecraft.world.item.Items.FIREWORK_STAR;
        else if(id.startsWith("sound_"))item=net.minecraft.world.item.Items.NOTE_BLOCK;
        else if(id.startsWith("animation_"))item=net.minecraft.world.item.Items.FIREWORK_ROCKET;
        else if(CosmeticProfile.isCustomHat(id))return CosmeticProfile.petHatStack(id);
        else if(id.startsWith("accessory_")){
            var stack=new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER);
            stack.set(net.minecraft.core.component.DataComponents.ITEM_MODEL,Identifier.fromNamespaceAndPath("partygames",id));return stack;
        }else if(petReward(id)) {
            String mob=switch(id){case "toy_duck"->"chicken";case "mini_bee"->"bee";default->id;};
            var egg=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft",mob+"_spawn_egg"));
            if(egg!=null&&egg!=net.minecraft.world.item.Items.AIR)item=egg;
            else item=net.minecraft.world.item.Items.PLAYER_HEAD;
        }
        return new net.minecraft.world.item.ItemStack(item);
    }
    static void drawGiftPreview(GuiGraphicsExtractor g,String id,int cx,int cy,int size){
        if(id==null||id.isBlank()||size<=0)return;
        var client=Minecraft.getInstance();
        if(client.level==null||client.player==null)return;
        try{
            if(petReward(id)){
                PartyGamesGameScreen.drawPetPreviewAt(g,client.font,cx-Math.round(size*54/134f),cy-size/2,cx,cy,size/134f,id,
                    "","",false);
                return;
            }
            var stack=rewardStack(id);
            if(stack==null||stack.isEmpty())return;
            g.pose().pushMatrix();g.pose().translate(cx-size/2f,cy-size/2f);g.pose().scale(size/16f,size/16f);
            try{g.item(stack,0,0);}finally{g.pose().popMatrix();}
        }catch(RuntimeException ignored){}
    }
    private void largeItem(GuiGraphicsExtractor g,net.minecraft.world.item.ItemStack stack,int x,int y,float size){
        if(stack==null||stack.isEmpty()||!Float.isFinite(size)||size<=0)return;
        g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(size/16f,size/16f);
        try{g.item(stack,0,0);}
        catch(RuntimeException ex){if(!itemPreviewWarning){itemPreviewWarning=true;System.err.println("[Party Games] Item preview skipped: "+ex);}}
        finally{g.pose().popMatrix();}
    }
    private void drawBattlePass(GuiGraphicsExtractor g,int mouseX,int mouseY){
        zones.clear();pointerX=mouseX;pointerY=mouseY;
        g.fill(0,0,width,height,0xFF0D071A);
        float scale=passScale();int left=passLeft(),top=passTop();
        g.pose().pushMatrix();g.pose().translate(left,top);g.pose().scale(scale,scale);
        int mx=Math.round((mouseX-left)/scale),my=Math.round((mouseY-top)/scale);
        String colour=CosmeticProfile.battlePassColour();
        g.blit(PassArt.get(colour),0,40,836,470,0,1,40/470f,1);
        var mc=Minecraft.getInstance();
        pad(g,712,47,112,28,0xFF332149);
        centered(g,"PASS COLOUR",768,57,WHITE);
        int xp=CosmeticProfile.battlePassXP(),tier=CosmeticProfile.battlePassTier();
        int earned=CosmeticProfile.earnedBattlePassTier();
        g.fill(20,145,370,179,0xAA1B0739);
        centered(g,"TIER "+tier+" / 60",61,150,0xFFFFFFFF);
        g.fill(99,150,260,171,0xFF331B55);
        g.fill(99,150,99+Math.round(161*(tier>=60?1f:(xp%1000)/1000f)),171,0xFFFFCB3B);
        centered(g,tier>=60?"MAX":(xp%1000)+" / 1000 XP",312,155,0xFFFFFFFF);
        for(int col=0;col<10;col++){
            int t=battlePassPage*10+col+1,x=25+col*56;
            centered(g,Integer.toString(t),x+25,201,t<=tier?0xFFFFD84D:0xFFFFFFFF);
            for(int slot=0;slot<2;slot++){
                int y=216+slot*74;
                String reward=CosmeticProfile.battlePassReward(t,slot);
                if(reward.isBlank())continue;
                boolean selected=t==selectedPassTier&&slot==selectedPassSlot;
                boolean claimed=CosmeticProfile.battlePassClaimed(t,slot);
                if(selected){g.fill(x,y,x+50,y+67,0xFFFFD34B);g.fill(x+2,y+2,x+48,y+65,0xFF412061);}
                var customIcon=menuIcons.stack("pass"+t+"slot"+slot);
                largeItem(g,customIcon.isEmpty()?rewardStack(reward):customIcon,x+11,y+8,28);
                if(reward.startsWith("bingold:"))centered(g,reward.substring(8),x+25,y+39,0xFFFFFFFF);
                else if(petReward(reward))centered(g,"PET",x+25,y+39,0xFFFFFFFF);
                else centered(g,claimed?"✓":t<=earned?"READY":CosmeticProfile.temporaryPassReward(reward)?"TEMP":"LOCKED",x+25,y+39,claimed?0xFF87FFAB:t<=earned?0xFFFFE073:0xFFE2D7EF);
                if(t>tier)g.fill(x+2,y+2,x+48,y+38,0x57000000);
                if(claimed)centered(g,"✓",x+43,y+4,0xFF73FF90);
            }
        }
        centered(g,Integer.toString(battlePassPage+1),485,392,0xFFFFFFFF);
        centered(g,"6",518,392,0xFFFFFFFF);
        String reward=CosmeticProfile.battlePassReward(selectedPassTier,selectedPassSlot);
        boolean ready=selectedPassTier<=earned&&!CosmeticProfile.battlePassClaimed(selectedPassTier,selectedPassSlot)&&!reward.isBlank();
        g.fill(19,423,188,451,ready?0xFFFFCC35:0xFF3B2856);
        centered(g,ready?"CLAIM REWARD":CosmeticProfile.battlePassClaimed(selectedPassTier,selectedPassSlot)?"CLAIMED":CosmeticProfile.temporaryPassReward(reward)?"TEMPORARY ACCESS":"LOCKED",103,433,ready?0xFF22102B:0xFFD6C8ED);
        label(g,rewardName(reward),207,424,0xFFFFFFFF);
        label(g,"Tier "+selectedPassTier+(CosmeticProfile.battlePassClaimed(selectedPassTier,selectedPassSlot)?" • Claimed":""),207,437,0xFFDCCAF9);
        int bonus=CosmeticProfile.battlePassBonusRemaining(selectedPassTier);
        if(selectedPassSlot==1&&bonus>1)label(g,bonus+" bonus rewards available",207,449,0xFFFFD84D);
        // Real player on the stage; smaller companion always accompanies them.
        boolean hatPreview=reward.startsWith("accessory_")||CosmeticProfile.isCustomHat(reward);
        if(mc.player!=null&&!reward.startsWith("card_")&&!reward.startsWith("checker_board")){
            String pet=reward.startsWith("wolf_dye_")?"wolf":petReward(reward)?reward:CosmeticProfile.equipped();
            if(hatPreview&&pet.isBlank())pet="wolf";
            String accessory=reward.startsWith("wolf_dye_")||hatPreview?reward:CosmeticProfile.equippedAccessory();
            String particle=reward.startsWith("particle_")?reward:"";
            g.pose().popMatrix();
            // Entity extraction uses screen-space bounds, not the baked 836×470 canvas matrix.
            PartyGamesGameScreen.drawPlayerPreviewSafe(g,left+Math.round(586*scale),top+Math.round(109*scale),left+Math.round(746*scale),top+Math.round(388*scale),Math.max(1,Math.round(103*scale)),mouseX,mouseY,mc.player);
            PartyGamesGameScreen.drawPetPreviewAt(g,font,left+Math.round(690*scale),top+Math.round(215*scale),left+Math.round(764*scale),top+Math.round(284*scale),1.40f*scale,pet,accessory,particle,false);
            g.pose().pushMatrix();g.pose().translate(left,top);g.pose().scale(scale,scale);
            if(CosmeticProfile.isNpcPet(pet)&&!pet.equals("deadpool_pet")&&CosmeticProfile.npcSkin(pet).isBlank())centered(g,"Skin not configured",772,379,0xFFFFD84D);
        }
        if(reward.startsWith("card_")||reward.startsWith("checker_board"))model(g,reward,706,220,166);
        centered(g,font.plainSubstrByWidth(reward.equals("name_tag")?"Rename any of your pets.":reward.startsWith("wolf_dye_")?"Dye your wolf’s collar.":shopItemDescription(reward),266),690,422,WHITE);
        if(passColourPicker){
            g.fill(558,80,829,172,0xF01B102C);centered(g,"BATTLE PASS COLOUR",694,87,0xFFFFFFFF);
            int[] swatches={0xFF7926C1,0xFFCB3B47,0xFF315FD6,0xFF80C8FF,0xFF32A866,0xFF26B8B7,0xFFD363BA,0xFFF39736};
            for(int i=0;i<8;i++){
                int sx=565+i%4*64,sy=104+i/4*32;g.fill(sx,sy,sx+57,sy+25,swatches[i]);
                centered(g,CosmeticProfile.PASS_COLOURS.get(i).replace('_',' '),sx+28,sy+8,0xFFFFFFFF);
            }
        }
        g.fill(0,455,836,470,0xd916132b);
        centered(g,"FOR NOW, THE BATTLE PASS ONLY AFFECTS BINGO",418,459,0xffe3dcef);
        g.pose().popMatrix();
        header(g);
    }
    private boolean clickBattlePass(MouseButtonEvent e){
        if(e.button()!=0)return false;
        if(e.y()<36){passColourPicker=false;return modernClick(e);}
        double x=(e.x()-passLeft())/passScale(),y=(e.y()-passTop())/passScale();
        if(passColourPicker){
            for(int i=0;i<8;i++)if(hit(x,y,565+i%4*64,104+i/4*32,622+i%4*64,129+i/4*32)){
                CosmeticProfile.setBattlePassColour(CosmeticProfile.PASS_COLOURS.get(i));passColourPicker=false;return true;
            }
            passColourPicker=false;return true;
        }
        if(hit(x,y,712,47,824,75)){passColourPicker=true;return true;}
        if(hit(x,y,690,215,836,399)){
            String reward=CosmeticProfile.battlePassReward(selectedPassTier,selectedPassSlot);
            String pet=reward.startsWith("wolf_dye_")?"wolf":petReward(reward)?reward:CosmeticProfile.equipped();
            if(!pet.isBlank())previewPetInteraction(pet);
            return true;
        }
        if(hit(x,y,421,382,458,413)&&battlePassPage>0){battlePassPage--;selectedPassTier=battlePassPage*10+1;selectedPassSlot=0;return true;}
        if(hit(x,y,540,382,579,413)&&battlePassPage<5){battlePassPage++;selectedPassTier=battlePassPage*10+1;selectedPassSlot=0;return true;}
        if(hit(x,y,19,423,188,451)){
            if(CosmeticProfile.claimBattlePass(selectedPassTier,selectedPassSlot))playRedeemSound(true);
            return true;
        }
        for(int col=0;col<10;col++)for(int slot=0;slot<2;slot++)if(hit(x,y,25+col*56,216+slot*74,75+col*56,283+slot*74)){
            int tier=battlePassPage*10+col+1;
            if(!CosmeticProfile.battlePassReward(tier,slot).isBlank()){selectedPassTier=tier;selectedPassSlot=slot;}
            return true;
        }
        return true;
    }

    private int crateColour(){return crateRoomId.equals("crate_mythic")?0xFFFFCF59:crateRoomId.equals("crate_rare")?0xFFB36EFF:0xFF59BDFF;}
    private void drawCrateRoom(GuiGraphicsExtractor g,int mx,int my){
        int cx=width/2,cy=height/2,col=crateColour();
        if(!crateReveal.isBlank()){drawCrateReveal(g,mx,my);return;}
        g.fill(0,0,width,height,0xFF111326);
        centered(g,"CRATES",cx,15,0xFFFFFFFF);
        centered(g,"Bingold "+CosmeticProfile.bingold()+"   •   Keys "+CosmeticProfile.crateKeyCount(),cx,31,col);
        g.fill(12,12,82,34,0xFF312A48);centered(g,"LOCKER",47,19,0xFFFFFFFF);
        centered(g,crateRoomId.substring(6).toUpperCase(java.util.Locale.ROOT)+" CRATE",cx,54,col);
        int descriptionY=Math.max(83,height-102);
        int previewSize=Math.max(1,Math.min(220,Math.min(width*2/3,descriptionY-70)));
        largeItem(g,crateDisplayStack(crateRoomId),cx-previewSize/2,65+Math.max(0,(descriptionY-70-previewSize)/2),previewSize);
        wrappedLabel(g,shopItemDescription(crateRoomId),Math.max(12,cx-135),descriptionY,Math.min(270,width-24),12,3,0xFFD9D6E9);
        int y=height-44,cardW=Math.max(42,Math.min(87,(width-136)/3-5));
        for(int i=0;i<3;i++){
            int x=12+i*(cardW+5);
            g.fill(x,y,x+cardW,y+32,crateRoomId.equals(CRATES[i])?col:0xFF342849);
            centered(g,CRATES[i].substring(6).toUpperCase(java.util.Locale.ROOT),x+cardW/2,y+4,crateRoomId.equals(CRATES[i])?0xFF1C1329:0xFFFFFFFF);
            centered(g,"×"+CosmeticProfile.crateCount(CRATES[i]),x+cardW/2,y+18,crateRoomId.equals(CRATES[i])?0xFF1C1329:0xFFFFFFFF);
        }
        int openX=width-110;g.fill(openX,y,width-12,y+32,col);centered(g,"OPEN CRATE",openX+49,y+11,0xFF1C1329);
        if(!crateStatus.isBlank())centered(g,crateStatus,cx,height-59,0xFFFFD84D);
    }
    private static net.minecraft.world.item.ItemStack crateDisplayStack(String id){
        var stack=CosmeticProfile.crateModel(id);
        return stack.isEmpty()?new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHEST):stack;
    }
    private net.minecraft.world.item.ItemStack revealIcon(String id){
        return crateRevealIcons.computeIfAbsent(id,PartyGamesMenuScreen::rewardStack);
    }
    private long lastReveal;private int lastCue;
    private int revealClaimY(){return Math.min(height-30,height/2+55);}
    private void drawCrateReveal(GuiGraphicsExtractor g,int mx,int my){
        int cx=width/2,cy=height/2,col=crateColour();
        g.fill(0,0,width,height,0xFF241832);
        long elapsed=Math.max(0,System.currentTimeMillis()-crateRevealStart);
        double p=CrateAnimationPlan.progress(elapsed),t=elapsed/1000.0;
        if(preview)centered(g,"THIS IS A PREVIEW",cx,9,0xffff4444);
        int cue=p>=1?3:p>.50?2:p>.2?1:0;
        if(lastReveal!=crateRevealStart||lastCue!=cue){
            lastReveal=crateRevealStart;lastCue=cue;
            PartyGamesAudio.playMinecraftSound(cue==3?"entity.player.levelup":cue==2&&crateRevealAnimation.equals("animation_open")?"block.chest.open":crateRevealAnimation.equals("animation_vault")?"block.iron_door.open":"block.note_block.chime",.65f+cue*.24f);
        }
        if(p<1){
            String animation=crateRevealAnimation;
            if(animation.equals("animation_chest")){
                int shake=(int)(Math.sin(t*28)*7*(1-p));
                largeItem(g,crateDisplayStack(crateRoomId),cx-42+shake,cy-33,84);
                if(p>.55)largeItem(g,revealIcon(crateReveal),cx-22,cy-20-(int)(50*Math.sin((p-.55)*6)),44);
            }else if(animation.equals("animation_open")){
                int shake=p<.5?(int)(Math.sin(t*22)*6):0;
                int rise=(int)(Math.min(1,Math.max(0,(p-.48)*3))*65);
                if(rise==0)largeItem(g,crateRevealIcons.computeIfAbsent("opening_crate",k->new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.CHEST)),cx-48+shake,cy-48,96);
                else{
                    pad(g,cx-42,cy-18-rise/2,84,22,0xffa86326);pad(g,cx-39,cy-15-rise/2,78,16,0xff432513);
                    largeItem(g,revealIcon(crateReveal),cx-23,cy+2-rise,46);
                    pad(g,cx-42,cy+4,84,39,0xff663619);pad(g,cx-39,cy+7,78,33,0xffc47c32);pad(g,cx-6,cy+4,12,15,GOLD);
                }
            }else if(animation.equals("animation_roll")){
                int finish=Math.max(24,crateRollPool.size()+1);double position=CrateAnimationPlan.rollPosition(p)*finish/24;
                int start=(int)Math.floor(position);
                for(int i=start-4;i<=start+4;i++){
                    int x=cx+(int)Math.round((i-position)*48);
                    if(x+22<0||x-22>width)continue;
                    g.fill(x-22,cy-30,x+22,cy+30,col);g.fill(x-20,cy-28,x+20,cy+28,0xFF24233E);
                    largeItem(g,revealIcon(i==finish||crateRollPool.isEmpty()?crateReveal:crateRollPool.get(Math.floorMod(i,crateRollPool.size()))),x-14,cy-14,28);
                }
                g.fill(cx-2,cy-39,cx+2,cy-30,0xFFFFFFFF);g.fill(cx-2,cy+30,cx+2,cy+39,0xFFFFFFFF);
            }else if(animation.equals("animation_comet")){
                double q=Math.min(1,p*1.25);int x=cx+(int)((1-q)*Math.min(150,width/2)),y=cy-(int)((1-q)*Math.min(95,height/3));
                for(int i=1;i<=20;i++){int dx=x+i*5,dy=y-i*3;g.fill(dx-2,dy-2,dx+3,dy+3,i%3==0?0xFFFFFFFF:col);}
                largeItem(g,revealIcon(crateReveal),x-26,y-26,52);
            }else if(animation.equals("animation_portal")){
                for(int i=0;i<42;i++){
                    double angle=i*Math.PI/21+t*3.5,r=44+5*Math.sin(i*1.7+t*7);
                    int px=cx+(int)(Math.cos(angle)*r),py=cy+(int)(Math.sin(angle)*r);
                    g.fill(px-3,py-3,px+3,py+3,i%5==0?0xFFFFFFFF:col);
                }
                float size=(float)(60*Math.max(0,Math.min(1,(p-.25)*2)));
                largeItem(g,revealIcon(crateReveal),cx-Math.round(size/2),cy-Math.round(size/2),size);
            }else if(animation.equals("animation_rain")){
                for(int i=0;i<32;i++){
                    int x=cx-100+i*23%201,y=cy-85+(int)((t*90+i*37)%165);
                    g.fill(x-1,y-3,x+2,y+5,col);g.fill(x-4,y,x+5,y+2,0xFFFFFFFF);
                }
                int y=cy-(int)(Math.max(0,1-p*1.6)*80);
                largeItem(g,revealIcon(crateReveal),cx-27,y-27,54);
            }else if(animation.equals("animation_vault")){
                int spread=(int)(Math.max(0,Math.min(1,(p-.49)*2.1))*72);
                largeItem(g,revealIcon(crateReveal),cx-28,cy-28,56);
                for(int side:new int[]{-1,1}){
                    int l=side<0?cx-69-spread:cx+spread;
                    g.fill(l,cy-52,l+69,cy+52,0xFF69728B);
                    g.fill(l+4,cy-48,l+65,cy+48,0xFF333C52);
                    for(int row=0;row<4;row++)g.fill(l+7,cy-39+row*24,l+62,cy-36+row*24,0xFF69728B);
                    g.fill(l+(side<0?56:8),cy-8,l+(side<0?61:13),cy+8,col);
                }
            }
            centered(g,"OPENING...",cx,Math.min(height-13,cy+75),0xFFFFFFFF);
            return;
        }
        for(int i=0;i<36;i++){
            double a=i*Math.PI/18+t*(1+Math.floorMod(crateRevealAnimation.hashCode(),5)*.3);int r=58+(int)(12*Math.sin(t*5+i*(1+Math.floorMod(crateRevealAnimation.hashCode(),4))));
            int x=cx+(int)(Math.cos(a)*r),y=cy+(int)(Math.sin(a)*r);
            g.fill(x,y,x+3,y+3,col);
        }
        centered(g,preview?"PREVIEW":"YOU GOT",cx,Math.max(4,cy-76),col);
        if(petReward(crateReveal)&&Minecraft.getInstance().level!=null){
            PartyGamesGameScreen.drawPetPreviewAt(g,font,cx-54,cy-84,mx,my,1,crateReveal,"","",false);
        }else largeItem(g,revealIcon(crateReveal),cx-32,cy-49,64);
        centered(g,rewardName(crateReveal),cx,Math.min(revealClaimY()-12,cy+34),0xFFFFFFFF);
        int y=revealClaimY();
        if(preview){
            g.fill(cx-60,y,cx-2,y+25,col);centered(g,"REPLAY",cx-31,y+8,0xFF1C1329);
            g.fill(cx+2,y,cx+60,y+25,col);centered(g,"CLOSE",cx+31,y+8,0xFF1C1329);
        }else{
            g.fill(cx-60,y,cx+60,y+25,col);centered(g,"CLAIM",cx,y+8,0xFF1C1329);
        }
    }
    private void beginCrateOpening(){
        crateRollPool=CosmeticProfile.cratePool(crateRoomId).stream().map(item->item[0]).toList();
        if(CosmeticProfile.openCrate(crateRoomId)){
            crateReveal=CosmeticProfile.lastCrateReward();
            crateRevealAnimation=CosmeticProfile.crateAnimation();
            crateRevealIcons.clear();crateRevealStart=System.currentTimeMillis();crateStatus="";playRedeemSound(true);
        }else{crateStatus="Crate could not be opened. Check your crate, key and remaining rewards.";playRedeemSound(false);}
    }
    private boolean clickCrateRoom(MouseButtonEvent e){
        if(e.button()!=0)return false;
        double x=e.x(),y=e.y();int cx=width/2,cy=height/2;
        if(!crateReveal.isBlank()){
            if(System.currentTimeMillis()-crateRevealStart>=CrateAnimationPlan.DURATION_MS&&hit(x,y,cx-60,revealClaimY(),cx+60,revealClaimY()+25)){crateReveal="";crateStatus="";crateRevealIcons.clear();}
            return true;
        }
        if(hit(x,y,12,12,82,34)){show(Page.INVENTORY);return true;}
        int cardW=Math.max(42,Math.min(87,(width-136)/3-5));
        for(int i=0;i<3;i++)if(hit(x,y,12+i*(cardW+5),height-44,12+i*(cardW+5)+cardW,height-12)){crateRoomId=CRATES[i];crateStatus="";return true;}
        if(hit(x,y,width-110,height-44,width-12,height-12)){
            beginCrateOpening();
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if(page==Page.CODE)return super.mouseClicked(event,doubleClick);
        if(page==Page.MINIGAMES&&minigameSearch!=null){
            if(event.x()>=minigameSearch.getX()&&event.x()<minigameSearch.getX()+minigameSearch.getWidth()&&event.y()>=minigameSearch.getY()&&event.y()<minigameSearch.getY()+minigameSearch.getHeight())return super.mouseClicked(event,doubleClick);
            if(event.button()==0)setFocused(null);
        }
        if(modern())return modernClick(event);
        if(page==Page.BATTLE_PASS)return clickBattlePass(event);
        if(page==Page.CRATE_ROOM)return clickCrateRoom(event);
        if(page==Page.PROFILE && event.button()==0 && hit(event.x(),event.y(),contentLeft()+24,90,contentLeft()+132,224) && !CosmeticProfile.equipped().isBlank()){
            PartyGamesGameState.interactWithPet();PartyGamesGameState.petMoodTicks=24;PartyGamesGameState.petHappyReaction=true;return true;
        }
        if (page == Page.SHOP && shopPopupOpen) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(70, (this.height - 184) / 2);
            int half = (modalW - 46) / 2;
            boolean onBuy = event.x() >= modalX + 18 && event.x() <= modalX + 18 + half
                && event.y() >= modalY + 136 && event.y() <= modalY + 164;
            boolean onCancel = event.x() >= modalX + 28 + half && event.x() <= modalX + 28 + half * 2
                && event.y() >= modalY + 136 && event.y() <= modalY + 164;
            if (!onBuy && !onCancel) return true;
        }
        if (page == Page.INVENTORY && !selectedCratePreview.isEmpty()) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(70, (this.height - 184) / 2);
            int half = (modalW - 46) / 2;
            boolean onOpen = event.x() >= modalX + 18 && event.x() <= modalX + 18 + half
                && event.y() >= modalY + 136 && event.y() <= modalY + 164;
            boolean onCancel = event.x() >= modalX + 28 + half && event.x() <= modalX + 28 + half * 2
                && event.y() >= modalY + 136 && event.y() <= modalY + 164;
            if (!onOpen && !onCancel) return true;
        }
        if (event.button() == 0 && event.x() >= 8 && event.x() <= 42
            && event.y() >= 8 && event.y() <= 42) {
            secretHeadClicks++;
            if (secretHeadClicks >= 10) {
                secretHeadClicks = 0;
                secretModesOpen = true;
                minigamePage = 0;
                show(Page.MINIGAMES);
            } else {
                show(Page.PROFILE);
            }
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
    private record Area(int x,int y,int w,int h,Runnable action){}
    private final java.util.ArrayList<Area> zones=new java.util.ArrayList<>();
    private int layout=1,section,offset,contents=-1,chosen=-1,sub;
    private int wheelIndex,wheelCount;private java.util.function.IntConsumer wheelChange;
    private boolean confirm,locker,preview,fromShop;
    private long petBurstStart;
    private String burstPet="";
    private void previewPetInteraction(String id){
        if(id.equals("slime"))PartyGamesGameState.splitSlime();previewSound(id,2);burstPet=id;
        petBurstStart=System.currentTimeMillis();
        PartyGamesGameState.petActionTicks=24;
        PartyGamesGameState.petMoodTicks=24;
        PartyGamesGameState.petHappyReaction=true;
    }
    private String notice="";
    private long celebration;
    private int pointerX,pointerY;
    private static final int GOLD=0xffffcf58,WHITE=0xffffffff,INK=0xff19162e;
    private static final String[] tabs={"PETS","HATS","SOUNDS","STAMPS","CARDS","EFFECTS","CRATE ROLLS","CRATES"};
    private static final Page[] pages={Page.HOME,Page.BATTLE_PASS,Page.COMING_SOON,Page.INVENTORY,Page.SHOP,Page.CRATE_ROOM,Page.PARTY,Page.REDEEM};
    private static final String[] nav={"HOME","PASS","SOON","LOCKER","SHOP","CRATES","PARTY","CODE"};
    void inventory(int n){page=Page.INVENTORY;layout=n;locker=n==2;}
    private boolean modern(){return java.util.List.of(Page.HOME,Page.PROFILE,Page.SHOP,Page.INVENTORY,Page.COMING_SOON,Page.REDEEM,Page.PARTY,Page.MINIGAMES,Page.CRATE_ROOM).contains(page);}
    private int accent(){return PassArt.palette[CosmeticProfile.tint(false)];}
    private void go(Page p){
        stopSample();fromShop=false;section=offset=sub=0;chosen=contents=-1;confirm=false;notice="";locker=p==Page.INVENTORY&&layout==2;
        if(p==Page.INVENTORY&&section==7)section=0;
        show(p);
    }
    private void pad(GuiGraphicsExtractor g,int x,int y,int w,int h,int col){
        g.fill(x+3,y,x+w-3,y+h,col);g.fill(x,y+3,x+3,y+h-3,col);g.fill(x+w-3,y+3,x+w,y+h-3,col);
    }
    private void key(GuiGraphicsExtractor g,String title,int x,int y,int w,int h,boolean active,Runnable fn){
        boolean hover=hit(pointerX,pointerY,x,y,x+w,y+h);
        int bg=hover?WHITE:active?GOLD:0xff383357;
        pad(g,x,y+2,w,h,0xff110f24);pad(g,x,y,w,h,bg);
        centered(g,font.plainSubstrByWidth(title,Math.max(1,w-4)),x+w/2,y+(h-8)/2,hover||active?INK:WHITE);
        zones.add(new Area(x,y,w,h,fn));
    }
    private void menuKey(GuiGraphicsExtractor g,String id,String title,int x,int y,int w,int h,boolean active,Runnable fn){
        var stack=menuIcons.stack(id);
        if(stack.isEmpty()||w<25||h<15){key(g,title,x,y,w,h,active,fn);return;}
        boolean hover=hit(pointerX,pointerY,x,y,x+w,y+h);
        int bg=hover?WHITE:active?GOLD:0xff383357;
        pad(g,x,y+2,w,h,0xff110f24);pad(g,x,y,w,h,bg);
        int size=Math.min(17,Math.min(h-4,w/3)),start=x+size+6;
        largeItem(g,stack,x+3,y+(h-size)/2,size);
        centered(g,font.plainSubstrByWidth(title,Math.max(1,x+w-start-4)),(start+x+w)/2,y+(h-8)/2,hover||active?INK:WHITE);
        zones.add(new Area(x,y,w,h,fn));
    }
    @Override public void removed(){stopSample();super.removed();}
    private void head(){
        if(++secretHeadClicks>=10){secretHeadClicks=0;secretModesOpen=true;tabletopGamesView=false;minigamePage=0;show(Page.MINIGAMES);}
        else go(Page.PROFILE);
    }
    private void header(GuiGraphicsExtractor g){
        var mc=Minecraft.getInstance();g.fill(0,0,width,35,0xff16132b);g.fill(0,34,width,36,accent());
        if(mc.player!=null)PlayerFaceExtractor.extractRenderState(g,mc.player.getSkin(),6,5,24);
        zones.add(new Area(4,3,28,28,this::head));
        int w=(width-104)/8;
        for(int i=0;i<8;i++){Page p=pages[i];if(page==Page.HOME&&i!=5)continue;
            if(page==Page.HOME)menuKey(g,pageIcon(p),"CRATES",width-139,6,66,21,false,()->go(p));
            else menuKey(g,pageIcon(p),w<38?new String[]{"H","BP","?","L","S","C","P","#"}[i]:nav[i],34+i*w,6,w-2,21,page==p,()->go(p));}
        var coin=menuIcons.stack("coin");
        if(!coin.isEmpty())largeItem(g,coin,width-70,9,16);
        centered(g,(coin.isEmpty()?"◆ ":"")+CosmeticProfile.bingold(),width-29,13,GOLD);
        if(page==Page.HOME){label(g,font.plainSubstrByWidth(mc.getUser().getName()+"  •  PROFILE",width-182),36,13,WHITE);zones.add(new Area(34,4,width-178,24,()->go(Page.PROFILE)));}
    }
    private final long splashOpened=System.currentTimeMillis();
    private static final String[] HOME_SPLASHES={"/warp minigames!","Right-click a game NPC!","Bring your friends!","Eyes down!","Bingold awaits!","One more round?","/warp minigames!"};
    private void homeSplash(GuiGraphicsExtractor g,int side,int titleRight,int titleTop,int half){
        long age=Math.max(0,System.currentTimeMillis()-splashOpened);
        String tip=HOME_SPLASHES[(int)((age/8500)%HOME_SPLASHES.length)];
        float scale=Math.min(1.12f,Math.max(30,half*1.15f)/Math.max(1,font.width(tip)))*(1f+.035f*(float)Math.sin(age/450.0));
        scale=Math.max(.55f,scale);float textWidth=font.width(tip)*scale;
        float x=Math.min(width-9-textWidth/2,titleRight-textWidth*.34f),y=Math.max(46,titleTop-5);
        g.pose().pushMatrix();try{g.pose().translate(x,y);g.pose().rotate(-.30f);g.pose().scale(scale,scale);
            centered(g,tip,1,1,0xff4a340a);centered(g,tip,0,0,0xffffff55);
        }finally{g.pose().popMatrix();}
    }
    private void modernDraw(GuiGraphicsExtractor g,int mx,int my){
        zones.clear();wheelChange=null;pointerX=mx;pointerY=my;
        if(!crateReveal.isBlank()){drawCrateReveal(g,mx,my);return;}
        g.fill(0,0,width,height,0xff121127);
        for(int i=0;i<32;i++)g.fill(0,35+i*(height-35)/32,width,36+(i+1)*(height-35)/32,((68-i*2)<<24)|(accent()&0xffffff));
        int cx=width/2,cy=(height+36)/2;var mc=Minecraft.getInstance();
        if(page==Page.HOME){
            int shift=(int)((System.currentTimeMillis()/110)%(width*4L)),face=shift/width;
            for(int i=0;i<2;i++){int x=i*width-shift%width;
                g.blit(Identifier.fromNamespaceAndPath("minecraft","textures/gui/title/background/panorama_"+((face+i)%4)+".png"),x,35,x+width,height,0,1,.17f,.83f);}
            g.fill(0,35,width,height,0x61090725);
            int side=Math.min(176,width/3),h=Math.min(32,(height-54)/6);
            g.fill(0,35,side,height,0xeb15122d);cx=(width+side)/2;
            for(int i=0;i<5;i++){Page p=new Page[]{Page.HOME,Page.COMING_SOON,Page.INVENTORY,Page.SHOP,Page.REDEEM}[i];
                menuKey(g,pageIcon(p),(p==Page.INVENTORY?"LOCKER":p.name().replace('_',' '))+(p==Page.REDEEM?" CODE":""),9,44+i*h,side-18,h-5,i==0,()->go(p));}
            menuKey(g,"minigames","FORTNITE ARCADE",9,44+5*h,side-18,h-5,false,FortniteArcadeHub::open);
            for(int i=0;i<10;i++){int w=(10-i)*2;
                g.fill(side+i*2,36,side+i*2+2,cy+w*2,i%3==0?0xffad285a:0xff761845);
                g.fill(width-i*2-2,36,width-i*2,cy+w*2,i%3==0?0xffad285a:0xff761845);}
            int half=Math.min((width-side)/2-23,158);
            int bh=Math.max(12,Math.min(25,(height-35-48-20)/4));
            int titleTop=Math.max(37,(height+35-(48+16+4*bh))/2);
            pad(g,cx-half,titleTop,half*2,48,GOLD);pad(g,cx-half+3,titleTop+3,half*2-6,42,INK);
            for(int i=-half+8;i<half-4;i+=12)for(int y:new int[]{titleTop+5,titleTop+41})g.fill(cx+i,y,cx+i+3,y+3,((System.currentTimeMillis()/350+i/12)%3==0)?WHITE:GOLD);
            centered(g,"MINECRAFT",cx,titleTop+13,GOLD);centered(g,"★ PARTY GAMES ★",cx,titleTop+26,WHITE);
            int buttonY=titleTop+52;
            menuKey(g,"minigames","PARTY MINIGAMES",cx-half,buttonY,half*2,bh,true,()->{tabletopGamesView=false;minigamePage=0;show(Page.MINIGAMES);});
            menuKey(g,pageIcon(Page.PARTY),"PARTY",cx-half,buttonY+bh+4,half*2,bh,false,()->go(Page.PARTY));
            menuKey(g,"battlepass","✦ BATTLE PASS ✦",cx-half,buttonY+2*(bh+4),half*2,bh,false,()->go(Page.BATTLE_PASS));
            menuKey(g,pageIcon(Page.INVENTORY),"LOCKER",cx-half,buttonY+3*(bh+4),half*2,bh,false,()->go(Page.INVENTORY));
            homeSplash(g,side,cx+half,titleTop,half);
        }else if(page==Page.PROFILE){
            int x=width/2;
            if(mc.player!=null)PartyGamesGameScreen.drawPlayerPreviewSafe(g,5,52,x-12,height-32,Math.min(78,(height-90)/3),x/2,cy,mc.player);
            float profilePetScale=Math.max(.84f,Math.min(1.35f,Math.min((x-12)/106f,(height-84)/130f)));
            pet(g,CosmeticProfile.equipped(),CosmeticProfile.equippedAccessory(),Math.max(48,x-59),height-91,profilePetScale);
            String[] info={PartyDeveloperRoles.localDeveloper()?"PLAYER PROFILE • DEVELOPER":"PLAYER PROFILE","Bingo wins   "+CosmeticProfile.wins(),"Pass tier   "+CosmeticProfile.battlePassTier()+" / 60","Pet   "+CosmeticProfile.petName(CosmeticProfile.equipped()),"Hat   "+rewardName(CosmeticProfile.equippedAccessory()),"Name tags   "+CosmeticProfile.tags()};
            for(int i=0;i<info.length;i++)label(g,info[i],x+5,44+i*14,i==0?GOLD:WHITE);
            for(int i=0;i<2;i++){boolean hud=i==1;key(g,(hud?"HUD":"MENU")+" COLOUR",x+5,130+i*22,x-15,19,false,()->CosmeticProfile.changeTint(hud));}
            pad(g,x+5,175,x-15,13,CosmeticProfile.hud());
            centered(g,"HUD EXAMPLE  •  42",x+x/2,178,WHITE);
            key(g,"PET SETTINGS",6,height-28,x-12,21,false,this::editPet);
            key(g,"VIEW PLAYER PROFILE",x+5,height-51,x-15,18,false,PartyProfiles::open);
            key(g,"EDIT COSMETICS",x+5,height-28,x-15,21,true,()->go(Page.INVENTORY));
            zones.add(new Area(Math.max(4,x-118),Math.max(38,height-155),Math.min(118,x-4),Math.min(122,height-75),()->{if(!PartyGamesGameState.collectPetEmerald())PartyGamesGameState.interactWithPet();PartyGamesGameState.petMoodTicks=24;PartyGamesGameState.petHappyReaction=true;}));
        }else if(page==Page.REDEEM){
            int y=cy-82;
            for(int i=0;i<5;i++){int x=cx-75+i*31;pad(g,x,y,26,24,i==redeemCodeValue.length()?GOLD:accent());centered(g,i<redeemCodeValue.length()?redeemCodeValue.substring(i,i+1):"–",x+13,y+8,WHITE);}
            for(int i=0;i<12;i++){int n=i;key(g,i==9?"DEL":i==10?"0":i==11?"CLEAR":""+(i+1),cx-76+i%3*52,y+32+i/3*24,48,20,false,()->{
                if(redeemPending)return;if(n==11)redeemCodeValue="";else if(n==9)redeemCodeValue=redeemCodeValue.substring(0,Math.max(0,redeemCodeValue.length()-1));else appendRedeemDigit((n+1)%11);});}
            key(g,redeemPending?"CHECKING…":"REDEEM",cx-76,y+131,152,23,true,this::submitRedeemCode);
            centered(g,redeemStatus,cx,y+162,WHITE);
            if(System.currentTimeMillis()<celebration)for(int i=0;i<36;i++){int x=i*73%width,py=40+(int)((System.currentTimeMillis()/6+i*41)%(height-40));g.fill(x,py,x+3,py+5,i%2==0?GOLD:WHITE);}
        }else if(page==Page.MINIGAMES){
            int searchX=width-Math.min(158,Math.max(65,width*43/100))-10;
            label(g,font.plainSubstrByWidth(tabletopGamesView?"TABLETOP GAMES":"PARTY MINIGAMES",Math.max(1,searchX-20)),10,50,GOLD);
            boolean searching=!minigameQuery.isBlank();
            var allIds=new java.util.ArrayList<String>(MenuIcons.BINGO);allIds.addAll(MenuIcons.GAMES);
            var tabletop=java.util.Set.of("checkers","connectfour","memorymatch","tictactoe");
            var ids=new java.util.ArrayList<String>();var labels=new java.util.ArrayList<String>();
            if(!tabletopGamesView&&(!searching||MenuGameSearch.matches("tabletop","TABLETOP GAMES",minigameQuery))){ids.add("tabletop");labels.add("TABLETOP GAMES");}
            for(int n=0;n<allIds.size();n++){
                String value=allIds.get(n),title=SharedPartyGame.title(value);
                boolean inView=tabletopGamesView?tabletop.contains(value):searching||!tabletop.contains(value);
                if(inView&&MenuGameSearch.matches(value,title,minigameQuery)){ids.add(value);labels.add(title);}
            }
            if(tabletopGamesView&&!searching){ids.add("tabletop_back");labels.add("ALL MINIGAMES");}
            if(ids.isEmpty())centered(g,"No matching games. Try another name.",width/2,Math.max(83,(height+36)/2),WHITE);
            String[] names=labels.toArray(String[]::new);
            int cols=width>=480?3:2,rows=Math.max(1,Math.min(4,(height-92)/27)),per=cols*rows,pagesCount=Math.max(1,(names.length+per-1)/per);
            minigamePage=Math.max(0,Math.min(minigamePage,pagesCount-1));
            int w=Math.max(35,Math.min(205,(width-48)/cols)),h=Math.max(18,Math.min(44,(height-89)/rows));
            int startX=(width-cols*w)/2-(pagesCount>1?7:0);
            for(int i=0;i<per&&minigamePage*per+i<names.length;i++){
                int n=minigamePage*per+i;String id=ids.get(n);
                menuKey(g,id.equals("tabletop")?"connectfour":id.equals("tabletop_back")?"minigames":id,names[n],startX+i%cols*w+3,76+i/cols*h,w-6,h-6,false,()->{
                    if(SharedPartyGame.GAMES.contains(id))SharedPartyGame.selectForOpen(id);
                    switch(id){
                        case "tabletop"->{tabletopGamesView=true;minigamePage=0;minigameQuery="";if(minigameSearch!=null)minigameSearch.setValue("");}
                        case "tabletop_back"->{tabletopGamesView=false;minigamePage=0;minigameQuery="";if(minigameSearch!=null)minigameSearch.setValue("");}
                        case "british"->start(PartyGamesGameState.Mode.BRITISH_90);
                        case "american"->start(PartyGamesGameState.Mode.AMERICAN_75);
                        case "arcade"->start(PartyGamesGameState.Mode.ARCADE_4X4);
                        case "image"->PartyGamesImageVoteScreen.openHostVote();
                        case "hungergames"->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HUNGER_GAMES);
                        case "amongus"->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.AMONG_US);
                        case "hidenseek"->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HIDE_AND_SEEK);
                        case "hotpotato"->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HOT_POTATO);
                        case "rockpaperscissors"->QuickDuelScreen.open(QuickDuelState.Game.ROCK_PAPER_SCISSORS);
                        case "checkers"->PartyCheckersScreen.open();
                        case "murdermystery"->PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.MURDER_MYSTERY);
                        case "memorybuilders"->MemoryBuilders.open();
                        case "connectfour"->QuickDuelScreen.open(QuickDuelState.Game.CONNECT_FOUR);
                        case "tictactoe"->QuickDuelScreen.open(QuickDuelState.Game.TIC_TAC_TOE);
                        case "memorymatch"->QuickDuelScreen.open(QuickDuelState.Game.MEMORY_MATCH);
                        case "drawguess"->PartyDrawingGames.open(PartyDrawingGames.Game.DRAW_GUESS);
                        case "garticphone"->PartyDrawingGames.open(PartyDrawingGames.Game.GARTIC_PHONE);
                        case "npat"->PartyNpat.open();
                        case "hangman"->PartyHangman.open();
                        case "guesswho"->PartyGuessWho.open();
                        case "partycards"->PartyFamilyCards.open();
                        case "buildguess"->BuildGuess.open();
                        case "buildbattle"->BuildBattle.open();
                        case "rhythm"->PartyRhythm.open();
                        case "ride"->PartyRhythmRide.open();
                        case "memoryfour"->PartyMemoryFour.open();
                        case "lava"->PartyFloorLava.open();
                    }
                });
            }
            if(pagesCount>1)arrows(g,minigamePage,pagesCount,n->minigamePage=n);
        }else if(page==Page.COMING_SOON){
            var ids=MenuIcons.GAMES;
            int pages=Math.max(1,(ids.size()+3)/4);
            comingSoonPage=Math.max(0,Math.min(comingSoonPage,pages-1));
            int w=(width-46)/2,h=(height-54)/2;
            for(int i=0;i<4;i++){int n=i+4*comingSoonPage,x=9+i%2*w,y=43+i/2*h;
                if(n>=ids.size())continue;String id=ids.get(n);pad(g,x,y,w-6,h-6,PassArt.palette[n%PassArt.palette.length]);int size=Math.min(w-20,h-33);
                var custom=menuIcons.stack(id);
                largeItem(g,custom.isEmpty()?new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.PAPER):custom,x+(w-size)/2,y+4,size);
                g.fill(x+3,y+h-26,x+w-9,y+h-7,INK);centered(g,font.plainSubstrByWidth(SharedPartyGame.title(id),Math.max(10,w-20)),x+w/2,y+h-20,WHITE);}
            arrows(g,comingSoonPage,pages,n->comingSoonPage=n);
        }else if(page==Page.PARTY)lobby(g);
        else if(page==Page.CRATE_ROOM)room(g);
        else catalogue(g);
        if(page==Page.SHOP){g.fill(0,height-12,width,height,0xff16132b);centered(g,"FOR NOW, THIS SHOP ONLY AFFECTS BINGO",width/2,height-10,0xffc8c3e0);}
        header(g);
    }
    private void pet(GuiGraphicsExtractor g,String id,String hat,int x,int y,float s){
        PartyGamesGameScreen.drawPetPreviewAt(g,font,x-Math.round(54*s),y-Math.round(70*s),x,y-8,s,id,hat,page==Page.PROFILE&&PartyGamesGameState.petMoodTicks>0?CosmeticProfile.equippedParticleEffect():"",false);
    }
    private void arrows(GuiGraphicsExtractor g,int index,int count,java.util.function.IntConsumer change){
        if(count>1){wheelIndex=index;wheelCount=count;wheelChange=change;}
        int y=height/2;key(g,"▲",width-30,y-23,24,22,false,()->change.accept(Math.max(0,index-1)));
        centered(g,(index+1)+"/"+count,width-18,y+7,WHITE);
        key(g,"▼",width-30,y+22,24,22,false,()->change.accept(Math.min(count-1,index+1)));
    }
    private net.minecraft.client.resources.sounds.SimpleSoundInstance sample;
    private void stopSample(){if(sample!=null){Minecraft.getInstance().getSoundManager().stop(sample);sample=null;}}
    private void previewSound(String id,int action){
        stopSample();String path=PartyGamesAudio.petClip(id,action);if(path.isBlank())return;
        var event=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("minecraft",path));
        sample=net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(event,1f,1f);
        Minecraft.getInstance().getSoundManager().play(sample);
    }
    private void listen(String id){
        stopSample();
        String path=switch(id){case "scribble"->"bingo/scribble";case "call","american_call","arcade_call"->"bingo/claim";case "sound_dragon"->"entity.ender_dragon.growl";case "sound_party"->"entity.firework_rocket.blast";case "sound_robot"->"block.note_block.bit";default->PartyGamesAudio.petClip(id,2);};
        var sound=net.minecraft.sounds.SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath(path.startsWith("bingo/")?"partygames":"minecraft",path));
        sample=net.minecraft.client.resources.sounds.SimpleSoundInstance.forUI(sound,1f,1f);Minecraft.getInstance().getSoundManager().play(sample);
    }
    private void lobby(GuiGraphicsExtractor g){
        int cx=width/2;
        centered(g,PartyGamesRelayClient.status()+"   "+PartyGamesRelayClient.lobbyCode(),cx,43,WHITE);
        // Keep the host decoration only when it won't squeeze the occupied seats.
        var list=PartyGamesRelayClient.hasPartyMembership()?PartyGamesRelayClient.players():java.util.List.<PartyGamesRelayClient.Player>of();
        int requiredRows=Math.max(1,(list.size()+3)/4);
        int top=height-176>=requiredRows*38?111:62;
        if(top==111){
            pad(g,cx-80,60,160,48,0xff882653);
            pet(g,"villager","party_host",cx,80,.67f);
            g.fill(cx-90,105,cx+90,109,GOLD);
        }
        int available=Math.max(1,height-65-top);
        int rows=Math.max(requiredRows,Math.min(3,Math.max(1,available/38)));
        int rh=Math.max(1,available/rows);
        int spacing=Math.min(53,width/9);
        for(int i=0;i<rows*4;i++){
            int x=cx+(i%4*2-3)*spacing,y=top+i/4*rh;
            int size=Math.max(4,Math.min(24,Math.min(spacing-5,(rh-3)*5/11)));
            boolean occupied=i<list.size(),host=occupied&&list.get(i).host();
            int chairWidth=Math.max(10,Math.min(38,spacing*2-4)),chairX=x-chairWidth/2;
            int chairTop=y+size,chairBottom=Math.min(y+rh-1,y+size*2+3);
            // Draw the chair first: it must never paint over an occupied seat.
            if(chairBottom-chairTop>=4){
                pad(g,chairX,chairTop,chairWidth,chairBottom-chairTop,host?GOLD:0xff903258);
                g.fill(chairX+3,chairTop+1,chairX+chairWidth-3,chairTop+3,0xffdb7093);
            }
            if(occupied){
                var person=list.get(i);
                zones.add(new Area(chairX,y,chairWidth,Math.max(1,rh-1),()->PartyProfiles.open(person)));
                drawSeatedMember(g,person,x,y,size);
            }
        }
        boolean joined=PartyGamesRelayClient.isConnected();int w=width/4;
        if(SharedPartyGame.host()){key(g,"CHANGE GAME • "+SharedPartyGame.caption(),5,height-56,width*2/3-8,20,false,SharedPartyGame::picker);key(g,"PLAY",width*2/3+3,height-56,width/3-8,20,true,SharedPartyGame::play);}
        else centered(g,"HOST SELECTED • "+SharedPartyGame.caption(),width/2,height-49,GOLD);
        key(g,joined?"LEAVE":"CREATE PARTY",5,height-31,w-6,22,true,()->{if(joined)PartyGamesRelayClient.leave();else PartyGamesRelayClient.createLobby(Minecraft.getInstance().getUser().getName());});
        key(g,"JOIN",w+3,height-31,w-6,22,false,()->show(Page.CODE));
        if(joined)key(g,"COPY CODE",2*w+3,height-31,w-6,22,false,()->Minecraft.getInstance().keyboardHandler.setClipboard(PartyGamesRelayClient.lobbyCode()));
        if(PartyGamesClient.authorizedDeveloper())key(g,"SEND GIFT",3*w+3,height-31,w-6,22,false,()->Minecraft.getInstance().gui.setScreen(new PartyGiftScreen(this)));
    }
    /** A seated preview is always drawn for every confirmed roster entry, even while skins load. */
    private void drawSeatedMember(GuiGraphicsExtractor g,PartyGamesRelayClient.Player person,int x,int y,int size){
        var mc=Minecraft.getInstance();
        PlayerSkin skin=null;
        boolean local=person.id().equals(PartyGamesRelayClient.playerId());
        UUID uuid;
        try{uuid=UUID.fromString(person.uuid());}
        catch(RuntimeException ignored){uuid=UUID.nameUUIDFromBytes(("party-seat:"+person.id()).getBytes(java.nio.charset.StandardCharsets.UTF_8));}
        try{
            if(mc.player!=null&&(local||mc.player.getUUID().equals(uuid)))skin=mc.player.getSkin();
            else{
                // Prefer the already loaded account skin; never hide the member if the UUID is absent.
                var info=mc.getConnection()==null?null:mc.getConnection().getPlayerInfo(uuid);
                if(info!=null)skin=info.getSkin();
                if(skin==null){
                    skin=PARTY_SKINS.get(person.uuid());
                    if(skin==null&&person.uuid()!=null&&!person.uuid().isBlank()){
                        String id=person.uuid();
                        if(PENDING_SKINS.add(id))mc.getSkinManager().get(new GameProfile(uuid,person.name()))
                            .whenComplete((result,error)->{if(result!=null)result.ifPresent(value->PARTY_SKINS.put(id,value));PENDING_SKINS.remove(id);});
                    }
                }
            }
        }catch(RuntimeException ignored){}
        if(skin==null)skin=DefaultPlayerSkin.get(uuid);
        int left=x-size/2, right=left+size, headY=y+1,bodyY=headY+size;
        int bodyBottom=bodyY+Math.max(2,size*3/4),arm=Math.max(1,size/2);
        int kneeBottom=bodyBottom+Math.max(1,size/4),mid=left+size/2;
        try{
            var texture=skin.body().texturePath();
            // Front-facing body, sleeves and bent legs, using the 64x64 skin atlas.
            seatSkin(g,texture,left,bodyY,right,bodyBottom,20,28,20,32);
            seatSkin(g,texture,left,bodyY,right,bodyBottom,20,28,36,48);
            seatSkin(g,texture,left-arm,bodyY,left,bodyBottom,44,48,20,32);
            seatSkin(g,texture,left-arm,bodyY,left,bodyBottom,44,48,36,48);
            seatSkin(g,texture,right,bodyY,right+arm,bodyBottom,36,40,52,64);
            seatSkin(g,texture,right,bodyY,right+arm,bodyBottom,52,56,52,64);
            seatSkin(g,texture,left,bodyBottom,mid,kneeBottom,4,8,20,32);
            seatSkin(g,texture,mid,bodyBottom,right,kneeBottom,20,24,52,64);
            PlayerFaceExtractor.extractRenderState(g,skin,left,headY,size);
        }catch(RuntimeException error){
            // Never leave an occupied seat blank because the texture renderer failed.
            g.fill(left-arm,bodyY,right+arm,bodyBottom,0xff48719a);
            g.fill(left,bodyBottom,right,kneeBottom,0xff263e61);
            g.fill(left,headY,right,bodyY,0xffd4a47b);
        }
    }
    private static void seatSkin(GuiGraphicsExtractor g,Identifier texture,int x1,int y1,int x2,int y2,int u1,int u2,int v1,int v2){
        if(x2>x1&&y2>y1)g.blit(texture,x1,y1,x2,y2,u1/64f,u2/64f,v1/64f,v2/64f);
    }
    private String[][] stock(){
        ShopCategory category=new ShopCategory[]{ShopCategory.PETS,ShopCategory.ACCESSORIES,ShopCategory.PET_SOUND_PACKS,ShopCategory.STAMP_COLOURS,ShopCategory.CARD_COLOURS,ShopCategory.PARTICLE_EFFECTS,ShopCategory.CRATE_ANIMATIONS,ShopCategory.CRATES}[section];
        String[][] items = switch (category) {
                    case PETS -> new String[][] {
                        {"wolf", "WOLF", "3500"}, {"toy_duck", "TOY DUCK", "4000"},
                        {"mini_bee", "MINI BEE", "4500"}, {"villager", "VILLAGER", "8500"},
                        {"enderman", "ENDERMAN", "12000"}, {"ender_dragon", "ENDER DRAGON", "35000"},
                        {"slime", "SLIME", "6500"}, {"fox", "FOX", "7500"}, {"axolotl", "AXOLOTL", "9000"},
                        {"panda", "PANDA", "10500"}, {"turtle", "TURTLE", "8000"}, {"parrot", "PARROT", "9500"}
                    };
                    case PET_PACKS -> new String[][] {
                        {"pet_pack_starter", "STARTER PET PACK", "12000"},
                        {"pet_pack_mythic", "MYTHIC PET PACK", "50000"}
                    };
                    case ACCESSORIES -> new String[][] {
                        {"accessory_hat", "MINI TOP HAT", "2500"}, {"accessory_scarf", "PET SCARF", "3500"},
                        {"accessory_wings", "PET WINGS", "9000"}, {"accessory_crown", "ROYAL CROWN", "11000"},
                        {"accessory_glasses", "PET GLASSES", "3000"}, {"accessory_bow", "PET BOW", "2800"},
                        {"accessory_backpack", "PET BACKPACK", "5000"}, {"accessory_halo", "PET HALO", "8500"}
                    };
                    case SOUND_PACKS, SCRIBBLE_SOUNDS, BINGO_CALLS -> new String[0][0];
                    case PET_SOUND_PACKS -> new String[][] {
                        
                        {"sound_wolf", "WOLF SOUND PACK", "0"},
                        {"sound_dragon", "DRAGON SOUND PACK", "0"},
                        {"sound_party", "PARTY SOUND PACK", "0"},
                        {"sound_robot", "ROBOT SOUND PACK", "0"}
                    };
                    case STAMP_COLOURS -> new String[][] {
                        {"stamp_green", "CLASSIC GREEN", "1000"}, {"stamp_red", "RUBY RED", "1500"},
                        {"stamp_blue", "OCEAN BLUE", "1500"}, {"stamp_pink", "CANDY PINK", "2000"},
                        {"stamp_gold", "GOLD", "3500"}, {"stamp_purple", "ROYAL PURPLE", "2200"}, {"stamp_cyan", "CYAN", "2200"}, {"stamp_rainbow", "RAINBOW", "5000"}
                    };
                    case CARD_COLOURS -> new String[][] {
                        {"card_midnight", "MIDNIGHT", "0"}, {"card_ocean", "OCEAN", "1800"},
                        {"card_rose", "ROSE", "1800"}, {"card_gold", "GOLD", "1800"}, {"card_forest", "FOREST", "1800"}, {"card_lavender", "LAVENDER", "1800"}
                    };
                    case PARTICLE_EFFECTS -> new String[][] {
                        {"particle_hearts", "CLASSIC HEARTS", "0"}, {"particle_sparkles", "MAGIC SPARKLES", "1200"},
                        {"particle_stars", "STAR BURST", "1800"}, {"particle_notes", "MUSIC NOTES", "1800"},
                        {"particle_fireflies", "FIREFLIES", "2400"}
                    };
                    case CRATE_ANIMATIONS -> new String[][] {
                        {"animation_roll","REWARD ROLL","450"},{"animation_open","CHEST OPEN","650"},{"animation_comet","COMET","550"},
                        {"animation_portal","PORTAL","650"},{"animation_rain","STARFALL","750"},{"animation_vault","VAULT","900"}
                    };
                    case CRATES -> new String[][] {
                        {"crate_companion", "COMPANION CRATE", "2500"},
                        {"crate_rare", "RARE PET CRATE", "6500"},
                        {"crate_mythic", "MYTHIC PET CRATE", "15000"},
                        {"crate_key", "CRATE KEY", "750"}
                    };
                };

        var result=new java.util.ArrayList<String[]>(java.util.Arrays.asList(items));
        if(section==2&&sub!=0)return sub==1?new String[][]{{"scribble","SCRIBBLE","0"}}:new String[][]{{"call","BRITISH","0"},{"american_call","AMERICAN","0"},{"arcade_call","ARCADE","0"}};
        if(section==2&&sub==0)for(String pet:PartyGiftCatalog.PETS)if(!pet.equals("wolf")&&!pet.equals("ender_dragon"))result.add(new String[]{"sound_"+pet,rewardName(pet)+" SOUNDS","1200"});

        if(section==6&&page==Page.SHOP)result.add(0,new String[]{"animation_chest","CHEST SHAKE","0"});
        if(section==4)for(String id:java.util.List.of("coral","mint","plum","sky","slate","copper"))result.add(new String[]{"card_"+id,id.toUpperCase(java.util.Locale.ROOT),"1800"});
        if(section==1)for(var hat:CosmeticProfile.customHats())if(page==Page.INVENTORY||hat.availability().equals("shop"))result.add(new String[]{hat.id(),hat.name(),""+hat.price()});
        if(page==Page.SHOP&&section==0)for(String npc:CosmeticProfile.npcPets())
            if(CosmeticProfile.npcHasShopPrice(npc)&&result.stream().noneMatch(v->v[0].equals(npc)))
                result.add(new String[]{npc,rewardName(npc),Integer.toString(CosmeticProfile.shopPrice(npc,0))});
        if(page==Page.INVENTORY){
            if(section==0){result.add(new String[]{"deadpool_pet","DEADPOOL","0"});for(String p:CosmeticProfile.npcPets())if(result.stream().noneMatch(v->v[0].equals(p)))result.add(new String[]{p,rewardName(p),"0"});}
            if(section==6)result.add(0,new String[]{"animation_chest","CHEST SHAKE","0"});
            result.removeIf(v->!CosmeticProfile.isOwned(v[0])&&!(v[0].startsWith("sound_")&&!v[0].equals("sound_wolf")&&CosmeticProfile.isOwned(v[0].equals("sound_dragon")?"ender_dragon":v[0].substring(6))));
        }else result.removeIf(v->v[0].equals("crate_key")||CosmeticProfile.passExclusive(v[0])||(section!=6&&!v[0].startsWith("crate_")&&CosmeticProfile.isOwned(v[0])));
        return result.toArray(String[][]::new);
    }
    private int rank(String id){return switch(id){case "deadpool_pet","ender_dragon","crate_mythic"->5;case "enderman","accessory_crown","animation_vault"->4;case "panda","axolotl","crate_rare"->3;case "wolf","toy_duck","sound_default","animation_chest"->0;default->1+Math.floorMod(id.hashCode(),3);};}
    private String rarity(String id){return new String[]{"COMMON","UNCOMMON","RARE","EPIC","LEGENDARY","MYTHIC"}[rank(id)];}
    private int rarityColour(String id){return new int[]{0xff677389,0xff298961,0xff315eba,0xff8044b5,0xffb95724,0xffaa385a}[rank(id)];}
    private void model(GuiGraphicsExtractor g,String id,int x,int y,int size){
        if(id.startsWith("wolf_dye_"))pet(g,"wolf",id,x,y,size/90f);
        else if(petReward(id))pet(g,id,"",x,y,size/90f);
        else if(id.startsWith("accessory_")||CosmeticProfile.isCustomHat(id))largeItem(g,rewardStack(id),x-size/2+4,y-size/2,size);
        else if(id.startsWith("particle_"))PartyGamesGameScreen.drawPetPreviewAt(g,font,x-size/2,y-size*2/3,x,y,size/108f,CosmeticProfile.equipped(),"",id,false);
        else if(id.startsWith("checker_board_")){
            int square=Math.max(2,size/8);
            for(int i=0;i<64;i++){
                int left=x+(i%8-4)*square,top=y+(i/8-4)*square;
                g.fill(left,top,left+square,top+square,((i%8+i/8)&1)==0?0xffffb8df:0xff438ec5);
            }
        }else if(id.startsWith("card_")||id.startsWith("stamp_")){
            int step=Math.max(3,size/6);
            for(int i=0;i<25;i++){int l=x+(i%5-2)*step,t=y+(i/5-2)*step;g.fill(l-step/2,t-step/2,l+step-step/2-1,t+step-step/2-1,id.startsWith("stamp_")&&i%3!=0?INK:CosmeticProfile.swatch(id));}
        }else largeItem(g,rewardStack(id),x-size/2,y-size/2,size);
    }
    private void giftShopButton(GuiGraphicsExtractor g,int x,int y,int w,int h,String label,Runnable action){
        boolean hover=hit(pointerX,pointerY,x,y,x+w,y+h);
        pad(g,x,y+2,w,h,0xff170e2b);pad(g,x,y,w,h,hover?0xffc54fbd:0xff8e3c93);
        g.fill(x+3,y+2,x+w-3,y+3,0xffff87cf);
        PartyGiftArt.present(g,x+6,y+4,12,0);
        centered(g,font.plainSubstrByWidth(label,Math.max(1,w-26)),x+(w+18)/2,y+6,WHITE);
        zones.add(new Area(x,y,w,h,action));
    }
    private void catalogue(GuiGraphicsExtractor g){
        boolean shop=page==Page.SHOP;int footer=shop?12:0,count=shop?8:7,w=(width-12)/count;
        if(locker){
            int h=(height-64)/4;
            for(int i=0;i<7;i++){int n=i;key(g,tabs[i],8+i%2*width/4,50+i/2*h,width/4-5,h-6,false,()->{locker=false;section=n;offset=0;chosen=-1;});}
            var mc=Minecraft.getInstance();if(mc.player!=null)PartyGamesGameScreen.drawPlayerPreviewSafe(g,width/2,45,width,height-20,Math.min(82,height/4),width*3/4,height/2,mc.player);
            pet(g,CosmeticProfile.equipped(),CosmeticProfile.equippedAccessory(),width-48,height-68,.8f);return;
        }
        for(int i=0;i<count;i++){int n=i;key(g,tabs[i],6+i*w,43,w-2,19,section==i,()->{section=n;offset=0;sub=0;chosen=-1;confirm=false;notice="";stopSample();});}
        int top=72;
        if(section==2){for(int i=0;i<3;i++){int n=i;key(g,new String[]{"PET SOUNDS","SCRIBBLE","BINGO CALLS"}[i],8+i*(width-12)/3,69,(width-12)/3-4,18,sub==i,()->{sub=n;offset=0;chosen=-1;confirm=false;stopSample();});}top+=23;}
        var items=stock();boolean split=!shop&&layout==3;
        if(!shop&&layout==2)key(g,"LOCKER",6,height-24,64,18,false,()->{locker=true;confirm=false;});
        if(chosen>=items.length)chosen=-1;
        if(chosen<0||split&&!confirm){
            int cols=split?2:width>=480?4:3,rows=height-top>206?2:1,per=rows*cols,pagesCount=Math.max(1,(items.length+per-1)/per);
            offset=Math.min(offset,pagesCount-1);
            int cw=((split?width/2:width)-42)/cols,ch=(height-top-30-footer-(shop&&!notice.isBlank()?12:0))/rows;
            for(int i=0;i<per&&offset*per+i<items.length;i++){
                int n=offset*per+i,x=8+i%cols*cw,y=top+i/cols*ch;var item=items[n];String id=item[0];
                int color=rarityColour(id);pad(g,x,y,cw-5,ch-6,color);
                g.fill(x+3,y+3,x+cw-8,y+5,n==chosen?GOLD:0x66ffffff);
                centered(g,font.plainSubstrByWidth(rarity(id),cw-9),x+cw/2-2,y+9,WHITE);
                model(g,id,x+cw/2-2,y+ch/2-7,Math.max(12,Math.min(ch-55,cw-14)));
                g.fill(x+2,y+ch-34,x+cw-7,y+ch-8,0xdb16132b);
                centered(g,font.plainSubstrByWidth(item[1],cw-10),x+cw/2-2,y+ch-31,WHITE);
                centered(g,section==2&&sub>0?"LISTEN":CosmeticProfile.isEquipped(id)?"EQUIPPED":CosmeticProfile.isOwned(id)?"OWNED":"◆ "+CosmeticProfile.shopPrice(id,Integer.parseInt(item[2])),x+cw/2-2,y+ch-19,GOLD);
                zones.add(new Area(x,y,cw-5,ch-6,()->{chosen=n;notice="";stopSample();}));
            }
            arrows(g,offset,pagesCount,n->{offset=n;chosen=-1;});
            if(items.length==0)centered(g,shop?"No new items in this category":"No unlocked items here yet",width/2,height/2,WHITE);
            if(chosen<0){
                if(shop){
                    int bw=Math.min(124,(width-20)/2);
                    if(!notice.isBlank())centered(g,font.plainSubstrByWidth(notice,Math.max(1,width-18)),width/2,height-37-footer,GOLD);
                    giftShopButton(g,7,height-25-footer,bw,20,"GIFTS ("+CosmeticProfile.pendingGifts().size()+")",()->Minecraft.getInstance().gui.setScreen(new PartyGiftInboxScreen(this)));
                    if(PartyGamesClient.authorizedDeveloper())
                        giftShopButton(g,width-bw-7,height-25-footer,bw,20,"SEND GIFT",()->Minecraft.getInstance().gui.setScreen(new PartyGiftScreen(this)));
                }else centered(g,notice,width/2,height-17,GOLD);
                return;
            }
        }
        var item=items[chosen];String id=item[0];int price=CosmeticProfile.plunderSecondsRemaining()>0?0:CosmeticProfile.shopPrice(id,Integer.parseInt(item[2]));
        int x=split&&!confirm?width/2:12,space=width-x-(split?36:12),cx=x+space/2;
        if(confirm){
            centered(g,"BUY "+item[1]+"?",cx,top+10,WHITE);
            centered(g,"◆ "+price+"   •   Balance after purchase  "+(CosmeticProfile.bingold()-price),cx,top+32,GOLD);
            key(g,"CONFIRM",cx-108,top+56,104,23,true,()->{
                boolean ok=id.startsWith("crate_")?CosmeticProfile.buyCrate(id,price):CosmeticProfile.buyOrEquip(id,price);
                notice=ok?"Purchased "+item[1]:"Purchase failed";playRedeemSound(ok);confirm=false;chosen=-1;});
            key(g,"CANCEL",cx+4,top+56,104,23,false,()->confirm=false);return;
        }
        centered(g,item[1]+"  •  "+rarity(id),cx,top,WHITE);
        int size=Math.min(115,Math.max(24,height-top-104-footer));
        model(g,id,cx,top+16+size/2,size);
        if(petReward(id)){
            zones.add(new Area(cx-size/2,top+16,size,size,()->previewPetInteraction(id)));
            double phase=(System.currentTimeMillis()-petBurstStart)/900.0;
            if(id.equals(burstPet)&&phase>=0&&phase<1){
                for(int i=0;i<8;i++){
                    double angle=i*Math.PI/4;
                    int px=cx+(int)(Math.cos(angle)*size*(.18+.27*phase));
                    int py=top+16+(int)(size*(.53+.26*Math.sin(angle)-.23*phase));
                    centered(g,"♥",px,py,((int)(255-240*phase)<<24)|0xFF659A);
                }
            }
        }
        wrappedLabel(g,notice.isEmpty()?shopItemDescription(id):notice,x+3,top+size+20,space-6,10,2,WHITE);
        if(section==2&&sub==0){for(int i=0;i<3;i++){int action=i;key(g,new String[]{"MARK","MISS","PET"}[i],x+i*space/3,height-57-footer,space/3-2,19,false,()->previewSound(id,action));}}
        else if(section==2)key(g,"PLAY",x,height-57-footer,space,19,false,()->listen(id));
        if(section==7&&!id.equals("crate_key"))key(g,"PREVIEW CONTENTS",x,height-57-footer,space,19,false,()->{go(Page.CRATE_ROOM);fromShop=true;crateRoomId=id;contents=0;});
        if(section==6&&shop)key(g,"PREVIEW",x,height-57-footer,space,19,false,()->demo(id));
        if(petReward(id))key(g,"PREVIEW INTERACTION",x,height-57-footer,space,19,false,()->previewPetInteraction(id));
        boolean giftable=shop&&PartyGamesClient.authorizedDeveloper()&&PartyGiftCatalog.listed(id);
        int side=space/3;
        key(g,"BACK",x,height-31-footer,giftable?side-3:side,21,false,()->{chosen=-1;stopSample();});
        if(giftable)giftShopButton(g,x+side,height-31-footer,side-3,21,"GIFT",()->Minecraft.getInstance().gui.setScreen(new PartyGiftScreen(this,PartyGiftCatalog.normalizeShopId(id))));
        boolean owned=(!shop&&section==2&&sub==0)||CosmeticProfile.isOwned(id)&&!id.startsWith("crate_");
        int buyX=giftable?x+2*side:x+side+3;
        if(section!=2||sub==0)key(g,owned?"EQUIP":price>CosmeticProfile.bingold()?"NEED "+price:"BUY ◆ "+price,buyX,height-31-footer,x+space-buyX,21,true,()->{
            if(owned||(!shop&&section==2&&sub==0)){CosmeticProfile.buyOrEquip(id,0);notice="Equipped";}else if(price<=CosmeticProfile.bingold())confirm=true;});
    }
    private void demo(String animation){
        crateRollPool=CosmeticProfile.pool(crateRoomId,true).stream().map(a->a[0]).toList();
        if(crateRollPool.isEmpty()){notice="No rewards available to preview.";crateStatus=notice;return;}
        preview=true;crateRevealAnimation=animation;
        crateReveal=crateRollPool.get(0);crateRevealStart=System.currentTimeMillis();crateRevealIcons.clear();
    }
    private void room(GuiGraphicsExtractor g){
        int cx=width/2;
        if(contents>=0){
            var all=CosmeticProfile.pool(crateRoomId,true);var eligible=CosmeticProfile.cratePool(crateRoomId);
            long total=eligible.stream().mapToLong(a->Long.parseLong(a[1])).sum();
            int cw=(width-48)/4,ch=(height-98)/2;
            for(int i=0;i<8&&i+contents*8<all.size();i++){
                int x=8+i%4*cw,y=43+i/4*ch;var a=all.get(i+contents*8);String id=a[0];
                boolean available=eligible.stream().anyMatch(v->v[0].equals(id));
                String odds=available&&total>0?String.format(java.util.Locale.ROOT,"%.2f%%",100d*Integer.parseInt(a[1])/total) :String.format(java.util.Locale.ROOT,"BASE %.2f%%",100d*Integer.parseInt(a[1])/Math.max(1,all.stream().mapToLong(v->Long.parseLong(v[1])).sum()));
                pad(g,x,y,cw-4,ch-4,rarityColour(id));model(g,id,x+cw/2,y+ch/2-9,Math.min(cw-9,ch-32));
                centered(g,font.plainSubstrByWidth(rewardName(id),cw-7),x+cw/2,y+ch-26,WHITE);centered(g,odds,x+cw/2,y+ch-15,GOLD);
                zones.add(new Area(x,y,cw,ch,()->notice=rarity(id)+" • "+odds+" • "+shopItemDescription(id)));
            }
            arrows(g,contents,Math.max(1,(all.size()+7)/8),n->contents=n);key(g,"BACK",7,height-35,54,22,false,()->{if(fromShop){go(Page.SHOP);section=7;}else contents=-1;});
            wrappedLabel(g,notice,68,height-40,width-80,11,3,WHITE);return;
        }
        int w=(width-12)/3;
        for(int i=0;i<3;i++){String id=CRATES[i];key(g,id.substring(6).toUpperCase(java.util.Locale.ROOT)+" ×"+CosmeticProfile.crateCount(id),6+i*w,44,w-3,22,id.equals(crateRoomId),()->{crateRoomId=id;crateStatus="";});}
        // Scale the selected crate to the available stage instead of capping it at 90 px.
        // On wider screens a single footer row frees more room for the model.
        boolean compactFooter=width>=320;
        int statusY=height-(compactFooter?49:84),stageTop=70,stageBottom=statusY-5;
        int size=Math.max(1,Math.min(220,Math.min(width*2/3,stageBottom-stageTop)));
        largeItem(g,crateDisplayStack(crateRoomId),cx-size/2,stageTop+Math.max(0,(stageBottom-stageTop-size)/2),size);
        centered(g,crateStatus.isEmpty()?"Reusable keys  "+CosmeticProfile.crateKeyCount():crateStatus,cx,statusY,GOLD);
        if(compactFooter){
            int buttonW=(width-26)/3;
            key(g,"CONTENTS",7,height-34,buttonW,23,false,()->{contents=0;notice="Select a reward for details.";});
            key(g,"BUY KEY • 750",13+buttonW,height-34,buttonW,23,false,()->crateStatus=CosmeticProfile.buyCrateKey(750)?"Key added":"Insufficient Bingold");
            key(g,"OPEN CRATE",19+2*buttonW,height-34,width-26-2*buttonW,23,true,this::beginCrateOpening);
        }else{
            key(g,"PREVIEW CONTENTS",7,height-64,width-14,22,false,()->{contents=0;notice="Select a reward for details.";});
            key(g,"BUY KEY • 750",7,height-34,cx-10,23,false,()->crateStatus=CosmeticProfile.buyCrateKey(750)?"Key added":"Insufficient Bingold");
            key(g,"OPEN CRATE",cx+3,height-34,cx-10,23,true,this::beginCrateOpening);
        }
    }
    @Override public boolean mouseScrolled(double mx,double my,double sx,double sy){
        if(sy!=0&&page==Page.BATTLE_PASS){int next=MenuWheel.page(battlePassPage,6,sy);if(next!=battlePassPage){battlePassPage=next;selectedPassTier=next*10+1;selectedPassSlot=0;}return true;}
        if(sy!=0&&modern()&&wheelChange!=null&&!confirm&&crateReveal.isBlank()){int next=MenuWheel.page(wheelIndex,wheelCount,sy);if(next!=wheelIndex){wheelIndex=next;wheelChange.accept(next);zones.clear();}return true;}
        return super.mouseScrolled(mx,my,sx,sy);
    }
    private boolean modernClick(MouseButtonEvent e){
        if(e.button()!=0)return false;
        wheelChange=null;
        if(!crateReveal.isBlank()){
            if(System.currentTimeMillis()-crateRevealStart>=CrateAnimationPlan.DURATION_MS&&hit(e.x(),e.y(),width/2-60,revealClaimY(),width/2+60,revealClaimY()+25)){
                if(preview && e.x()<width/2-2){crateRevealStart=System.currentTimeMillis();return true;}
                if(preview && e.x()<width/2+2)return true;
                preview=false;crateReveal="";crateRevealIcons.clear();
            }return true;
        }
        for(int i=zones.size()-1;i>=0;i--){var a=zones.get(i);if(hit(e.x(),e.y(),a.x,a.y,a.x+a.w,a.y+a.h)){zones.clear();a.action.run();return true;}}
        return true;
    }

}
