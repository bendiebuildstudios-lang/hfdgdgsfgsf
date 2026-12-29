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
    private int shopPage = 0;
    private int battlePassPage = 0, selectedPassTier=1, selectedPassSlot=0;
    private boolean passColourPicker;
    private String crateRoomId="crate_companion",crateReveal="",crateStatus="";
    private java.util.List<String> crateRollPool=java.util.List.of();
    private long crateRevealStart;
    private static final String[] CRATES={"crate_companion","crate_rare","crate_mythic"};
    private static final String[] CRATE_ANIMATIONS={"animation_chest","animation_roll","animation_comet","animation_portal","animation_rain","animation_vault"};
    private static final String[] ANIMATION_NAMES={"Chest Shake","Reward Roll","Comet","Portal","Starfall","Vault"};
    private static final int[] ANIMATION_PRICES={0,450,550,650,750,900};
    private int comingSoonPage = 0;
    private int minigamePage = 0;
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

    private void show(Page next) {
        page = next;
        this.clearWidgets();
        this.init();
    }

    private int contentLeft() { return page == Page.SHOP ? 18 : NAV_WIDTH + 28; }
    private int contentWidth() { return Math.max(220, this.width - contentLeft() - (page == Page.SHOP ? 18 : 28)); }

    @Override
    protected void init() {
        if(page==Page.BATTLE_PASS||page==Page.CRATE_ROOM)return;
        int navX = 22;
        int navY = Math.max(42, this.height / 2 - 158);
        int navW = NAV_WIDTH - 42;

        if (page != Page.SHOP) {
            addRenderableWidget(Button.builder(Component.literal("HOME"), b -> {
                secretModesOpen = false;
                show(Page.HOME);
            }).bounds(navX, navY + 10, navW, 28).build());
            addNavButton("PARTY", Page.PARTY, navX, navY + 58, navW);
            addNavButton("COMING SOON", Page.COMING_SOON, navX, navY + 96, navW);
            addNavButton("INVENTORY", Page.INVENTORY, navX, navY + 136, navW);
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
                addSecondaryButton("← BACK TO GAME MENU", b -> show(Page.MODES), x + 12, 52, 164, 26);
                int buttonGap = 14;
                int buttonW = (w - 48 - buttonGap) / 2;
                int buttonH = Math.max(18, Math.min(32, (this.height - 120) / 5 - 8));
                int startX = x + 24;
                int startY = 90;
                addPrimaryButton("OPEN CHECKERS", b -> PartyCheckersScreen.open(),
                    startX, startY, buttonW, buttonH);
                addPrimaryButton("START HUNGER GAMES / BR",
                    b -> startMinigame(PartyMinigameState.Game.HUNGER_GAMES),
                    startX + buttonW + buttonGap, startY, buttonW, buttonH);
                addPrimaryButton("AMONG US • PLAY / CREATE MAP",
                    b -> PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.AMONG_US),
                    startX, startY + buttonH + 8, buttonW, buttonH);
                addPrimaryButton("HIDE AND SEEK • PLAY / CREATE MAP",
                    b -> PartyMinigameMapScreen.openPlay(PartyMinigameState.Game.HIDE_AND_SEEK),
                    startX + buttonW + buttonGap, startY + buttonH + 14, buttonW, buttonH);
                addPrimaryButton("START HOT POTATO",
                    b -> startMinigame(PartyMinigameState.Game.HOT_POTATO),
                    startX, startY + (buttonH + 8) * 2, buttonW, buttonH);
                addPrimaryButton("BRITISH BINGO", b -> start(PartyGamesGameState.Mode.BRITISH_90), startX + buttonW + buttonGap, startY + (buttonH + 8) * 2, buttonW, buttonH);
                addSecondaryButton("AMERICAN BINGO", b -> start(PartyGamesGameState.Mode.AMERICAN_75), startX, startY + (buttonH + 8) * 3, buttonW, buttonH);
                addSecondaryButton("ARCADE BINGO", b -> start(PartyGamesGameState.Mode.ARCADE_4X4), startX + buttonW + buttonGap, startY + (buttonH + 8) * 3, buttonW, buttonH);
                addSecondaryButton("IMAGE BINGO • THEME VOTE", b -> PartyGamesImageVoteScreen.openHostVote(), startX, startY + (buttonH + 8) * 4, buttonW, buttonH);
            }
            case MODES -> {
                int compactGap = 8;
                int cardY = Math.max(140, Math.min(174, this.height / 7 + 24));
                int buttonH = this.height < 760 ? 20 : 22;
                int rowStep = buttonH + compactGap;
                addPrimaryButton("BRITISH BINGO  •  90 BALL", b -> start(PartyGamesGameState.Mode.BRITISH_90),
                    x + 12, cardY, half, buttonH);
                addSecondaryButton("AMERICAN BINGO  •  75 BALL", b -> start(PartyGamesGameState.Mode.AMERICAN_75),
                    x + half + gap, cardY, half, buttonH);
                addSecondaryButton("IMAGE GAME • THEME VOTE", b -> PartyGamesImageVoteScreen.openHostVote(),
                    x + 12, cardY + rowStep, half, buttonH);
                addSecondaryButton("ARCADE BINGO  •  4 × 4", b -> start(PartyGamesGameState.Mode.ARCADE_4X4),
                    x + half + gap, cardY + rowStep, half, buttonH);
                int miniY = cardY + rowStep * 2 + 12;
                addPrimaryButton("PARTY MINIGAMES  •  BROWSE GAME PAGES  ↓",
                    b -> { minigamePage = 0; show(Page.MINIGAMES); },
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
                        {"sound_default", "DEFAULT PET SOUNDS", "0"},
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
                        {"card_midnight", "MIDNIGHT", "0"}, {"card_ocean", "OCEAN", "0"},
                        {"card_rose", "ROSE", "0"}, {"card_gold", "GOLD", "0"}, {"card_forest", "FOREST", "0"}, {"card_lavender", "LAVENDER", "0"}
                    };
                    case PARTICLE_EFFECTS -> new String[][] {
                        {"particle_hearts", "CLASSIC HEARTS", "0"}, {"particle_sparkles", "MAGIC SPARKLES", "1200"},
                        {"particle_stars", "STAR BURST", "1800"}, {"particle_notes", "MUSIC NOTES", "1800"},
                        {"particle_fireflies", "FIREFLIES", "2400"}
                    };
                    case CRATE_ANIMATIONS -> new String[][] {
                        {"animation_roll","REWARD ROLL","450"},{"animation_comet","COMET","550"},
                        {"animation_portal","PORTAL","650"},{"animation_rain","STARFALL","750"},{"animation_vault","VAULT","900"}
                    };
                    case CRATES -> new String[][] {
                        {"crate_companion", "COMPANION CRATE", "2500"},
                        {"crate_rare", "RARE PET CRATE", "6500"},
                        {"crate_mythic", "MYTHIC PET CRATE", "15000"},
                        {"crate_key", "CRATE KEY", "750"}
                    };
                };
                if (shopCategory == ShopCategory.ACCESSORIES && !CosmeticProfile.petHatItem().isBlank()
                        && "shop".equalsIgnoreCase(CosmeticProfile.petHatAvailability())) {
                    String[][] expanded = java.util.Arrays.copyOf(items, items.length + 1);
                    expanded[items.length] = new String[] {"custom_pet_hat", "CUSTOM PET HAT • " + CosmeticProfile.petHatName(),
                        Integer.toString(CosmeticProfile.petHatValue())};
                    items = expanded;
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
                if (inventoryCategory == InventoryCategory.ACCESSORIES && !CosmeticProfile.petHatItem().isBlank()
                        && CosmeticProfile.isOwned("custom_pet_hat")) {
                    String[][] expanded = java.util.Arrays.copyOf(items, items.length + 1);
                    expanded[items.length] = new String[] {"custom_pet_hat", "CUSTOM PET HAT • " + CosmeticProfile.petHatName()};
                    items = expanded;
                }
                if(inventoryCategory==InventoryCategory.PETS){
                    java.util.ArrayList<String[]> extended=new java.util.ArrayList<>(java.util.Arrays.asList(items));
                    for(String pet:CosmeticProfile.npcPets())if(extended.stream().noneMatch(row->row[0].equals(pet)))extended.add(new String[]{pet,pet.replace('_',' ').toUpperCase(java.util.Locale.ROOT)});
                    items=extended.toArray(new String[0][]);
                }
                int count = 0;
                for (String[] item : items) {
                    if (!CosmeticProfile.isOwned(item[0])) continue;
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
                String crateId = selectedCratePreview;
                boolean opened = CosmeticProfile.openCrate(crateId);
                if (Minecraft.getInstance().player != null) {
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal(opened
                        ? "§aCrate opened! You won " + CosmeticProfile.lastCrateReward().replace('_', ' ') + "."
                        : "§cYou need a crate key or an unowned reward to open this crate."));
                }
                selectedCratePreview = "";
                show(Page.INVENTORY);
            }, modalX + 18, modalY + 136, modalHalf, 28);
            addSecondaryButton("CANCEL", b -> { selectedCratePreview = ""; show(Page.INVENTORY); },
                modalX + 28 + modalHalf, modalY + 136, modalHalf, 28);
        }
        if (secretModesOpen) {
            addRenderableWidget(Button.builder(Component.literal("✕"), b -> onClose())
                .bounds(this.width - 38, 12, 26, 24).build());
        }
    }

    private void addNavButton(String label, Page target, int x, int y, int width) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> show(target))
            .bounds(x, y, width, 30).build());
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
            if(result.status()==200)redeemCodeValue="";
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
        inventoryCategory = category;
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
        if (id.equals("crate_key")) return "A reusable key opens crates of any type. Crates show their full item list and drop odds before you buy.";
        if (id.startsWith("crate_")) {
            var pool=CosmeticProfile.cratePool(id);
            int total=pool.stream().mapToInt(item->Integer.parseInt(item[1])).sum();
            if(total==0)return "Every available reward is already owned.";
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
        if (id.equals("custom_pet_hat")) return "Custom pet hat: " + CosmeticProfile.petHatName() + ". This costume is attached to the pet you currently have equipped.";
        if (id.startsWith("sound_")) return id.equals("sound_default") ? "The standard companion sound set."
            : "Earn this sound pack for free by winning " + CosmeticProfile.soundPackWinsRequired(id) + " Bingo games.";
        if (id.startsWith("particle_")) return switch(id) {
            case "particle_hearts" -> "Keep the original heart particles when numbers are marked.";
            case "particle_sparkles" -> "Make your pet sparkle with magical particles.";
            case "particle_stars" -> "A burst of bright star particles around your pet.";
            case "particle_notes" -> "Musical notes float around your pet when you mark a number.";
            default -> "Tiny fireflies glow around your pet when you mark a number.";
        };
        if (id.startsWith("stamp_")) return "Changes the colour of your Bingo number stamps.";
        if (id.startsWith("card_")) return "A custom Bingo card colour. Earn it by winning the required games.";
        return "A cosmetic unlock for your Bingo Club profile.";
    }

    private void start(PartyGamesGameState.Mode mode) {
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
        String mode = game == PartyMinigameState.Game.AMONG_US ? "amongus" : "hidenseek";
        if (!PartyMapEditor.selectForMenu(mapName, mode)) {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null) client.player.sendSystemMessage(
                Component.literal("§cCould not load " + mapName + " for " + mode + ". Make sure the map is saved and registered for that mode."));
            return;
        }
        startMinigameNow(game);
    }

    private static void startMinigameNow(PartyMinigameState.Game game) {
        Minecraft client = Minecraft.getInstance();
        if (PartyGamesRelayClient.isConnected() && !PartyGamesRelayClient.isHost()) {
            if (client.player != null) client.player.sendSystemMessage(Component.literal("§cOnly the party host can start a minigame."));
            return;
        }
        if (PartyGamesRelayClient.isConnected()) PartyMinigameState.start(game, PartyGamesRelayClient.players());
        else PartyMinigameState.startSolo(game);
        if (!PartyMinigameState.active()) return;
        client.gui.setScreen(game == PartyMinigameState.Game.AMONG_US
            || game == PartyMinigameState.Game.ROCK_PAPER_SCISSORS ? null : new PartyMinigameScreen());
    }

    public static void startImageBingo(PartyGamesImageTheme.Theme theme) {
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
                centered(graphics, "CHOOSE A PARTY MINIGAME", centre, 94, 0xFFFFE45C);
                centered(graphics, "All five games are shown here — choose one to open or start it.",
                    centre, 126, 0xFFB9C9FF);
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
                label(graphics, "YOUR INVENTORY", x + 12, 12, 0xFFFFFFFF);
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
            }else if(selectedShopId.equals("custom_pet_hat")){
                largeItem(graphics,CosmeticProfile.petHatStack(),modalX+22,modalY+44,48);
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
    }

    private float passScale(){return Math.min(width/836f,height/470f);}
    private int passLeft(){return Math.round((width-836*passScale())/2);}
    private int passTop(){return Math.round((height-470*passScale())/2);}
    private static boolean hit(double x,double y,int left,int top,int right,int bottom){return x>=left&&x<right&&y>=top&&y<bottom;}
    private static String rewardName(String reward){
        if(reward.startsWith("bingold:"))return reward.substring(8)+" BINGOLD";
        if(reward.startsWith("crate:"))return reward.substring(12).replace('_',' ').toUpperCase(java.util.Locale.ROOT)+" CRATE";
        if(reward.equals("custom_pet_hat"))return CosmeticProfile.petHatName().toUpperCase(java.util.Locale.ROOT);
        return reward.replace('_',' ').toUpperCase(java.util.Locale.ROOT);
    }
    private static boolean petReward(String id){
        return CosmeticProfile.isNpcPet(id)||java.util.List.of("wolf","toy_duck","mini_bee","villager","enderman","ender_dragon","slime","fox","axolotl","panda","turtle","parrot").contains(id);
    }
    private static net.minecraft.world.item.ItemStack rewardStack(String id){
        var item=net.minecraft.world.item.Items.PAPER;
        if(id.startsWith("bingold:"))item=net.minecraft.world.item.Items.GOLD_INGOT;
        else if(id.startsWith("crate:"))return CosmeticProfile.crateModel(id.substring(6));
        else if(id.equals("crate_key"))item=net.minecraft.world.item.Items.TRIPWIRE_HOOK;
        else if(id.startsWith("stamp_"))item=net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath("minecraft","green_dye"));
        else if(id.startsWith("card_"))item=net.minecraft.world.item.Items.FILLED_MAP;
        else if(id.startsWith("particle_"))item=net.minecraft.world.item.Items.FIREWORK_STAR;
        else if(id.startsWith("sound_"))item=net.minecraft.world.item.Items.NOTE_BLOCK;
        else if(id.startsWith("animation_"))item=net.minecraft.world.item.Items.FIREWORK_ROCKET;
        else if(id.equals("custom_pet_hat"))return CosmeticProfile.petHatStack();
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
    private void largeItem(GuiGraphicsExtractor g,net.minecraft.world.item.ItemStack stack,int x,int y,float size){
        if(stack.isEmpty())return;
        g.pose().pushMatrix();g.pose().translate(x,y);g.pose().scale(size/16f,size/16f);
        try{g.item(stack,0,0);}finally{g.pose().popMatrix();}
    }
    private void drawBattlePass(GuiGraphicsExtractor g,int mouseX,int mouseY){
        g.fill(0,0,width,height,0xFF0D071A);
        float scale=passScale();int left=passLeft(),top=passTop();
        g.pose().pushMatrix();g.pose().translate(left,top);g.pose().scale(scale,scale);
        int mx=Math.round((mouseX-left)/scale),my=Math.round((mouseY-top)/scale);
        String colour=CosmeticProfile.battlePassColour();
        g.blit(Identifier.fromNamespaceAndPath("partygames","textures/gui/battlepass/"+colour+".png"),0,0,836,470,0,1,0,1);
        var mc=Minecraft.getInstance();
        g.fill(9,4,50,43,0xFF211039);
        if(mc.player!=null)PlayerFaceExtractor.extractRenderState(g,mc.player.getSkin(),13,6,35);
        else PlayerFaceExtractor.extractRenderState(g,DefaultPlayerSkin.get(mc.getUser().getProfileId()),13,6,35);
        // Preserve the approved baked labels, adding only live balances and state.
        largeItem(g,new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT),650,10,22);
        centered(g,Integer.toString(CosmeticProfile.bingold()),706,18,0xFFFFD84D);
        g.fill(744,8,790,36,0xA428124B);centered(g,"PARTY "+PartyGamesRelayClient.players().size(),767,17,0xFFFFFFFF);
        int xp=CosmeticProfile.battlePassXP(),tier=CosmeticProfile.battlePassTier();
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
                largeItem(g,rewardStack(reward),x+11,y+8,28);
                if(reward.startsWith("bingold:"))centered(g,reward.substring(8),x+25,y+39,0xFFFFFFFF);
                else if(petReward(reward))centered(g,"PET",x+25,y+39,0xFFFFFFFF);
                else centered(g,claimed?"✓":t<=tier?"READY":"LOCKED",x+25,y+39,claimed?0xFF87FFAB:t<=tier?0xFFFFE073:0xFFE2D7EF);
                if(t>tier)g.fill(x+2,y+2,x+48,y+38,0x57000000);
                if(claimed)centered(g,"✓",x+43,y+4,0xFF73FF90);
            }
        }
        centered(g,Integer.toString(battlePassPage+1),485,392,0xFFFFFFFF);
        centered(g,"6",518,392,0xFFFFFFFF);
        String reward=CosmeticProfile.battlePassReward(selectedPassTier,selectedPassSlot);
        boolean ready=selectedPassTier<=tier&&!CosmeticProfile.battlePassClaimed(selectedPassTier,selectedPassSlot)&&!reward.isBlank();
        g.fill(19,423,188,451,ready?0xFFFFCC35:0xFF3B2856);
        centered(g,ready?"CLAIM REWARD":CosmeticProfile.battlePassClaimed(selectedPassTier,selectedPassSlot)?"CLAIMED":"LOCKED",103,433,ready?0xFF22102B:0xFFD6C8ED);
        label(g,rewardName(reward),207,424,0xFFFFFFFF);
        label(g,"Tier "+selectedPassTier+(CosmeticProfile.battlePassClaimed(selectedPassTier,selectedPassSlot)?" • Claimed":""),207,437,0xFFDCCAF9);
        // Real player on the stage; smaller companion always accompanies them.
        if(mc.player!=null){
            net.minecraft.client.gui.screens.inventory.InventoryScreen.extractEntityInInventoryFollowsMouse(g,595,84,751,368,114,0f,mx,my,mc.player);
            String pet=petReward(reward)?reward:CosmeticProfile.equipped();
            String accessory=reward.startsWith("accessory_")||reward.equals("custom_pet_hat")?reward:CosmeticProfile.equippedAccessoryForPet(pet);
            String particle=reward.startsWith("particle_")?reward:CosmeticProfile.equippedParticleEffect();
            g.pose().pushMatrix();g.pose().translate(730,239);g.pose().scale(.88f,.88f);
            PartyGamesGameScreen.drawPetPreview(g,font,0,0,(int)((mx-730)/.88f),(int)((my-239)/.88f),pet,accessory,particle,false);
            g.pose().popMatrix();
            if(CosmeticProfile.isNpcPet(pet)&&CosmeticProfile.npcSkin(pet).isBlank())centered(g,"Skin not configured",772,367,0xFFFFD84D);
        }
        if(passColourPicker){
            g.fill(558,40,829,132,0xF01B102C);centered(g,"BATTLE PASS COLOUR",694,47,0xFFFFFFFF);
            int[] swatches={0xFF7926C1,0xFFCB3B47,0xFF315FD6,0xFF80C8FF,0xFF32A866,0xFF26B8B7,0xFFD363BA,0xFFF39736};
            for(int i=0;i<8;i++){
                int sx=565+i%4*64,sy=64+i/4*32;g.fill(sx,sy,sx+57,sy+25,swatches[i]);
                centered(g,CosmeticProfile.PASS_COLOURS.get(i).replace('_',' '),sx+28,sy+8,0xFFFFFFFF);
            }
        }
        g.pose().popMatrix();
    }
    private boolean clickBattlePass(MouseButtonEvent e){
        if(e.button()!=0)return false;
        double x=(e.x()-passLeft())/passScale(),y=(e.y()-passTop())/passScale();
        if(passColourPicker){
            for(int i=0;i<8;i++)if(hit(x,y,565+i%4*64,64+i/4*32,622+i%4*64,89+i/4*32)){
                CosmeticProfile.setBattlePassColour(CosmeticProfile.PASS_COLOURS.get(i));passColourPicker=false;return true;
            }
            passColourPicker=false;return true;
        }
        if(hit(x,y,795,5,832,39)){passColourPicker=true;return true;}
        if(hit(x,y,8,3,51,43)){if(++secretHeadClicks>=10){secretHeadClicks=0;secretModesOpen=true;show(Page.MINIGAMES);}else show(Page.PROFILE);return true;}
        if(y>=6&&y<=39){
            if(x>=210&&x<263)show(Page.HOME);
            else if(x>=355&&x<405)show(Page.SHOP);
            else if(x>=407&&x<484)show(Page.INVENTORY);
            else if(x>=485&&x<548)show(Page.REDEEM);
            else if(x>=550&&x<638)show(Page.COMING_SOON);
            else if(x>=742&&x<792)show(Page.PARTY);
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
        g.fill(0,0,width,height,0xFF111326);
        centered(g,"CRATES",cx,15,0xFFFFFFFF);
        centered(g,"Bingold "+CosmeticProfile.bingold()+"   •   Keys "+CosmeticProfile.crateKeyCount(),cx,31,col);
        g.fill(12,12,82,34,0xFF312A48);centered(g,"INVENTORY",47,19,0xFFFFFFFF);
        centered(g,crateRoomId.substring(6).toUpperCase(java.util.Locale.ROOT)+" CRATE",cx,54,col);
        var chosen=CosmeticProfile.crateModel(crateRoomId);
        if(crateReveal.isBlank())largeItem(g,chosen,cx-44,cy-55,88);
        wrappedLabel(g,shopItemDescription(crateRoomId),Math.max(12,cx-135),cy+40,270,12,3,0xFFD9D6E9);
        int y=height-44,cardW=Math.max(42,Math.min(87,(width-136)/3-5));
        for(int i=0;i<3;i++){
            int x=12+i*(cardW+5);
            g.fill(x,y,x+cardW,y+32,crateRoomId.equals(CRATES[i])?col:0xFF342849);
            centered(g,CRATES[i].substring(6).toUpperCase(java.util.Locale.ROOT),x+cardW/2,y+4,crateRoomId.equals(CRATES[i])?0xFF1C1329:0xFFFFFFFF);
            centered(g,"×"+CosmeticProfile.crateCount(CRATES[i]),x+cardW/2,y+18,crateRoomId.equals(CRATES[i])?0xFF1C1329:0xFFFFFFFF);
        }
        int openX=width-110;g.fill(openX,y,width-12,y+32,col);centered(g,"OPEN CRATE",openX+49,y+11,0xFF1C1329);
        if(!crateStatus.isBlank())centered(g,crateStatus,cx,height-59,0xFFFFD84D);
        if(crateReveal.isBlank())return;
        g.fill(0,0,width,height,0xFF301E45);
        float t=(System.currentTimeMillis()-crateRevealStart)/1000f;
        String animation=CosmeticProfile.crateAnimation();
        if(t<3.0f){
            if(animation.equals("animation_roll")){
                for(int i=-4;i<=4;i++){
                    int x=cx+i*47-(int)(Math.sin(t*0.5)*48*t)%47;
                    g.fill(x-21,cy-28,x+21,cy+28,col);g.fill(x-19,cy-26,x+19,cy+26,0xFF24233E);
                    String id=crateRollPool.isEmpty()?crateReveal:crateRollPool.get(Math.floorMod(i+(int)(t*13),crateRollPool.size()));
                    if(i==0&&t>2.5f)id=crateReveal;
                    largeItem(g,rewardStack(id),x-13,cy-13,26);
                }
                g.fill(cx-2,cy-35,cx+2,cy+35,0xFFFFFFFF);
            }else if(animation.equals("animation_chest")){
                largeItem(g,chosen,cx-50+(int)(Math.sin(t*20)*9),cy-50,100);
            }else{
                // Four different original timings and movements, each on the same rarity theme.
                for(int i=0;i<24;i++){
                    double a=i*Math.PI/12+t*(animation.equals("animation_portal")?4:1.5);
                    double r=animation.equals("animation_comet")?t*45+i*2:animation.equals("animation_vault")?Math.max(4,90-t*30):45+12*Math.sin(t*5+i);
                    int px=cx+(int)(Math.cos(a)*r),py=cy+(int)(Math.sin(a)*r);
                    if(animation.equals("animation_rain")){px=cx-90+i*8;py=cy-78+(int)((t*70+i*13)%155);}
                    g.fill(px-2,py-2,px+3,py+3,col);
                }
                int offset=animation.equals("animation_comet")?(int)(Math.max(0,1.5-t)*-90):animation.equals("animation_rain")?(int)(Math.max(0,1-t)*-70):0;
                largeItem(g,chosen,cx-44+offset,cy-44,88);
            }
            centered(g,"OPENING...",cx,cy+75,0xFFFFFFFF);
        }else{
            for(int i=0;i<40;i++){
                double a=i*Math.PI/20+t;int r=58+(int)(12*Math.sin(t*3+i));
                int px=cx+(int)(Math.cos(a)*r),py=cy+(int)(Math.sin(a)*r);
                g.fill(px,py,px+3,py+3,col);
            }
            largeItem(g,rewardStack(crateReveal),cx-32,cy-48,64);
            centered(g,"YOU GOT",cx,cy-73,col);centered(g,rewardName(crateReveal),cx,cy+29,0xFFFFFFFF);
            g.fill(cx-60,cy+46,cx+60,cy+74,col);centered(g,"CLAIM",cx,cy+56,0xFF1C1329);
        }
    }
    private boolean clickCrateRoom(MouseButtonEvent e){
        if(e.button()!=0)return false;
        double x=e.x(),y=e.y();int cx=width/2,cy=height/2;
        if(!crateReveal.isBlank()){
            if(System.currentTimeMillis()-crateRevealStart>=3000&&hit(x,y,cx-60,cy+46,cx+60,cy+74)){crateReveal="";crateStatus="";}
            return true;
        }
        if(hit(x,y,12,12,82,34)){show(Page.INVENTORY);return true;}
        int cardW=Math.max(42,Math.min(87,(width-136)/3-5));
        for(int i=0;i<3;i++)if(hit(x,y,12+i*(cardW+5),height-44,12+i*(cardW+5)+cardW,height-12)){crateRoomId=CRATES[i];crateStatus="";return true;}
        if(hit(x,y,width-110,height-44,width-12,height-12)){
            crateRollPool=CosmeticProfile.cratePool(crateRoomId).stream().map(item->item[0]).toList();
            if(CosmeticProfile.openCrate(crateRoomId)){crateReveal=CosmeticProfile.lastCrateReward();crateRevealStart=System.currentTimeMillis();playRedeemSound(true);}
            else{crateStatus="You need an owned crate, key and an unowned reward.";playRedeemSound(false);}
            return true;
        }
        return true;
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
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
}
