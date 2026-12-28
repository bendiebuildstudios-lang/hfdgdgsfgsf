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
    private enum Page { HOME, MODES, SHOP, PARTY, CODE, REDEEM, TUTORIAL, INVENTORY, COMING_SOON }
    private enum ShopCategory { PETS, PET_PACKS, ACCESSORIES, SOUND_PACKS, STAMP_COLOURS, CARD_COLOURS }
    private enum InventoryCategory { PETS, PACKS, ACCESSORIES, SOUND_PACKS, STAMP_COLOURS, CARD_COLOURS }
    private ShopCategory shopCategory = ShopCategory.PETS;
    private String selectedShopId = "";
    private String selectedShopName = "";
    private int selectedShopPrice;
    private boolean shopPopupOpen;
    private InventoryCategory inventoryCategory = InventoryCategory.PETS;
    private int secretHeadClicks;
    private boolean secretModesOpen;
    private EditBox inviteCodeInput;
    private String redeemCodeValue = "";
    private String redeemStatus = "Enter a five-digit code to claim Bingold.";
    private boolean redeemPending;
    private static final Map<String, PlayerSkin> PARTY_SKINS = new ConcurrentHashMap<>();
    private static final Set<String> PENDING_SKINS = ConcurrentHashMap.newKeySet();
    private Page page = Page.HOME;

    private static final int NAV_WIDTH = 174;
    private static final Identifier HERO_IMAGE =
        Identifier.fromNamespaceAndPath("partygames", "textures/bingo/fortnite/victory_royale.png");
    private static final Identifier FOOD_IMAGE =
        Identifier.fromNamespaceAndPath("partygames", "textures/bingo/food/pizzaa.png");
    private static final Identifier MARVEL_IMAGE =
        Identifier.fromNamespaceAndPath("partygames", "textures/bingo/marvel/dp.png");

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
        int navX = 22;
        int navY = Math.max(42, this.height / 2 - 158);
        int navW = NAV_WIDTH - 42;

        if (page != Page.SHOP) {
            addRenderableWidget(Button.builder(Component.literal("HOME"), b -> {
                secretModesOpen = false;
                secretHeadClicks = 0;
                show(Page.HOME);
            }).bounds(navX, navY, navW, 30).build());
            addNavButton("PARTY LOBBY", Page.PARTY, navX, navY + 46, navW);
            addNavButton("BINGOLD SHOP", Page.SHOP, navX, navY + 88, navW);
            addNavButton("JOIN WITH CODE", Page.CODE, navX, navY + 130, navW);
            addNavButton("INVENTORY", Page.INVENTORY, navX, navY + 172, navW);
            addNavButton("MINIGAMES", Page.COMING_SOON, navX, navY + 214, navW);
            addNavButton("REDEEM CODE", Page.REDEEM, navX, navY + 256, navW);
        }

        int x = contentLeft();
        int w = contentWidth();
        int centre = x + w / 2;
        int top = 112;
        int gap = 12;
        int half = (w - gap) / 2;

        switch (page) {
            case HOME -> {
                if (secretModesOpen) {
                    // Hidden selector: only the four Bingo mode choices live here.
                    // Minigames have their own page in this unlocked menu.
                    int gameY = top + 54;
                    addPrimaryButton("BRITISH BINGO  •  90 BALL", b -> start(PartyGamesGameState.Mode.BRITISH_90),
                        x + 12, gameY, half, 36);
                    addSecondaryButton("AMERICAN BINGO  •  75 BALL", b -> start(PartyGamesGameState.Mode.AMERICAN_75),
                        x + half + gap, gameY, half, 36);
                    addSecondaryButton("IMAGE GAME • THEME VOTE", b ->
                        PartyGamesImageVoteScreen.openHostVote(),
                        x + 12, gameY + 48, half, 36);
                    addSecondaryButton("ARCADE BINGO  •  4 × 4", b -> start(PartyGamesGameState.Mode.ARCADE_4X4),
                        x + half + gap, gameY + 48, half, 36);
                }
            }
            case MODES -> {
                int cardY = top + 72;
                addPrimaryButton("BRITISH BINGO  •  90 BALL", b -> start(PartyGamesGameState.Mode.BRITISH_90),
                    x + 12, cardY, half, 34);
                addSecondaryButton("AMERICAN BINGO  •  75 BALL", b -> start(PartyGamesGameState.Mode.AMERICAN_75),
                    x + half + gap, cardY, half, 34);
                addSecondaryButton("IMAGE GAME • THEME VOTE", b ->
                    PartyGamesImageVoteScreen.openHostVote(),
                    x + 12, cardY + 52, half, 34);
                addSecondaryButton("ARCADE BINGO  •  4 × 4", b -> start(PartyGamesGameState.Mode.ARCADE_4X4),
                    x + half + gap, cardY + 52, half, 34);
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
                addSecondaryButton("HOME", b -> { shopPopupOpen = false; secretModesOpen = false; secretHeadClicks = 0; show(Page.HOME); }, x + 4, 10, 72, 24);
                int catW = (w - 36) / 3;
                addSecondaryButton("PETS", b -> setShopCategory(ShopCategory.PETS), x + 12, top + 24, catW, 24);
                addSecondaryButton("PET PACKS", b -> setShopCategory(ShopCategory.PET_PACKS), x + 18 + catW, top + 24, catW, 24);
                addSecondaryButton("ACCESSORIES", b -> setShopCategory(ShopCategory.ACCESSORIES), x + 24 + catW * 2, top + 24, catW, 24);
                addSecondaryButton("SOUND PACKS", b -> setShopCategory(ShopCategory.SOUND_PACKS), x + 12, top + 54, catW, 24);
                addSecondaryButton("STAMP COLOURS", b -> setShopCategory(ShopCategory.STAMP_COLOURS), x + 18 + catW, top + 54, catW, 24);
                addSecondaryButton("CARD COLOURS", b -> setShopCategory(ShopCategory.CARD_COLOURS), x + 24 + catW * 2, top + 54, catW, 24);
                int itemY = top + 90;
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
                    case SOUND_PACKS -> new String[][] {
                        {"sound_default", "DEFAULT PET SOUNDS", "0"},
                        {"sound_wolf", "WOLF SOUND PACK", "0"},
                        {"sound_dragon", "DRAGON SOUND PACK", "0"}, {"sound_party", "PARTY SOUND PACK", "0"}, {"sound_robot", "ROBOT SOUND PACK", "0"}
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
                };
                for (String[] item : items) {
                    int col = row % 2;
                    int line = row / 2;
                    addShopItem(x + 12 + col * (half + gap), itemY + line * 31, half, item[0], item[1], Integer.parseInt(item[2]));
                    row++;
                }
            }
            case INVENTORY -> {
                int tabW = (w - 36) / 3;
                addSecondaryButton("PETS", b -> setInventoryCategory(InventoryCategory.PETS), x + 12, top + 24, tabW, 24);
                addSecondaryButton("PACKS", b -> setInventoryCategory(InventoryCategory.PACKS), x + 18 + tabW, top + 24, tabW, 24);
                addSecondaryButton("ACCESSORIES", b -> setInventoryCategory(InventoryCategory.ACCESSORIES), x + 24 + tabW * 2, top + 24, tabW, 24);
                addSecondaryButton("SOUND PACKS", b -> setInventoryCategory(InventoryCategory.SOUND_PACKS), x + 12, top + 54, tabW, 24);
                addSecondaryButton("STAMP COLOURS", b -> setInventoryCategory(InventoryCategory.STAMP_COLOURS), x + 18 + tabW, top + 54, tabW, 24);
                addSecondaryButton("CARD COLOURS", b -> setInventoryCategory(InventoryCategory.CARD_COLOURS), x + 24 + tabW * 2, top + 54, tabW, 24);
                String[][] items = switch (inventoryCategory) {
                    case PETS -> new String[][] {
                        {"wolf", "WOLF"}, {"toy_duck", "TOY DUCK"}, {"mini_bee", "MINI BEE"},
                        {"villager", "VILLAGER"}, {"enderman", "ENDERMAN"}, {"ender_dragon", "ENDER DRAGON"},
                        {"slime", "SLIME"}, {"crown", "CROWN"}, {"paw_trail", "PAW TRAIL"}
                    };
                    case PACKS -> new String[][] {
                        {"pet_pack_starter", "STARTER PET PACK"}, {"pet_pack_mythic", "MYTHIC PET PACK"}
                    };
                    case ACCESSORIES -> new String[][] {
                        {"accessory_hat", "MINI TOP HAT"}, {"accessory_scarf", "PET SCARF"},
                        {"accessory_wings", "PET WINGS"}, {"accessory_crown", "ROYAL CROWN"}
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
                };
                int count = 0;
                for (String[] item : items) {
                    if (!CosmeticProfile.isOwned(item[0])) continue;
                    int col = count % 2;
                    int line = count / 2;
                    addSecondaryButton(shopItemLabel(item[0], item[1], 0), b -> {
                        CosmeticProfile.buyOrEquip(item[0], 0);
                        show(Page.INVENTORY);
                    }, x + 12 + col * (half + gap), top + 88 + line * 38, half, 32);
                    count++;
                }
            }
            case COMING_SOON -> {
                int gameY = top + 18;
                String[] labels = {"AMONG US", "HIDE AND SEEK", "HOT POTATO", "HUNGER GAMES / BR", "ROCK PAPER SCISSORS"};
                PartyMinigameState.Game[] games = PartyMinigameState.Game.values();
                for (int i = 0; i < games.length; i++) {
                    final PartyMinigameState.Game game = games[i];
                    int col = i % 2;
                    int row = i == 4 ? 2 : i / 2;
                    int buttonW = i == 4 ? w - 24 : half;
                    int buttonX = i == 4 ? x + 12 : x + 12 + col * (half + gap);
                    addSecondaryButton(labels[i], b -> startMinigame(game), buttonX,
                        gameY + row * 48, buttonW, 36);
                }
            }
            case PARTY -> {
                addSecondaryButton("JOIN PARTY", b -> show(Page.CODE), x + 194, this.height - 76,
                    Math.max(140, Math.min(180, w - 206)), 34);
                addSecondaryButton("LEAVE PARTY", b -> PartyGamesRelayClient.leave(), x + 12, this.height - 36, 170, 26);
                addSecondaryButton("COPY INVITE CODE", b -> {
                    String code = PartyGamesRelayClient.lobbyCode();
                    if (!code.isBlank()) Minecraft.getInstance().keyboardHandler.setClipboard(code);
                }, x + 194, this.height - 36, Math.max(140, Math.min(180, w - 206)), 26);
            }
            case REDEEM -> {
                int keyW = 48;
                int keyH = 28;
                int keyGap = 8;
                int startX = centre - (keyW * 3 + keyGap * 2) / 2;
                int startY = top + 82;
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
                    redeemStatus = "Enter a five-digit code to claim Bingold.";
                    show(Page.REDEEM);
                }, startX + 2 * (keyW + keyGap), startY + 3 * (keyH + 7), keyW, keyH);
                addPrimaryButton(redeemPending ? "CHECKING..." : "REDEEM",
                    b -> submitRedeemCode(), centre - 82, startY + 4 * (keyH + 7) + 2, 164, 30);
                addSecondaryButton("BACK", b -> show(Page.HOME), centre - 55, startY + 4 * (keyH + 7) + 38, 110, 26);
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
            int modalY = Math.max(90, (this.height - 126) / 2);
            addPrimaryButton(CosmeticProfile.isOwned(selectedShopId) ? "EQUIP" : "BUY", b -> {
                boolean success = CosmeticProfile.buyOrEquip(selectedShopId, selectedShopPrice);
                if (!success && Minecraft.getInstance().player != null)
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal("§cNot enough Bingold or unlock requirement not met."));
                else shopPopupOpen = false;
                show(Page.SHOP);
            }, modalX + 18, modalY + 88, (modalW - 46) / 2, 28);
            addSecondaryButton("CANCEL", b -> { shopPopupOpen = false; show(Page.SHOP); },
                modalX + 28 + (modalW - 46) / 2, modalY + 88, (modalW - 46) / 2, 28);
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


    private void appendRedeemDigit(int digit) {
        if (redeemPending || redeemCodeValue.length() >= 5) return;
        redeemCodeValue += digit;
        redeemStatus = "Enter a five-digit code to claim Bingold.";
        show(Page.REDEEM);
    }

    private void submitRedeemCode() {
        if (redeemPending) return;
        if (redeemCodeValue.length() != 5) {
            redeemStatus = "Please enter all five digits.";
            show(Page.REDEEM);
            return;
        }
        redeemPending = true;
        redeemStatus = "Checking code...";
        show(Page.REDEEM);
        PartyGamesRelayClient.redeemCode(redeemCodeValue, result -> {
            redeemPending = false;
            if (result > 0) {
                int balance = CosmeticProfile.addBingold(result);
                redeemCodeValue = "";
                redeemStatus = "Success! +" + result + " Bingold. Balance: " + balance + ".";
            } else if (result == -2) {
                redeemStatus = "You have already redeemed this code.";
            } else if (result == -1) {
                redeemStatus = "That code is invalid. Check the five digits.";
            } else {
                redeemStatus = "Could not reach the code service. Try again.";
            }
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

    private String shopItemLabel(String id, String name, int price) {
        if (CosmeticProfile.isOwned(id)) return CosmeticProfile.isEquipped(id) ? "EQUIPPED  •  " + name : "EQUIP  •  " + name;
        if (id.startsWith("card_")) return name + "  •  WIN " + CosmeticProfile.cardColourWinsRequired(id) + " GAMES";
        if (id.startsWith("sound_")) return name + "  •  WIN " + CosmeticProfile.soundPackWinsRequired(id) + " GAMES";
        return name + "  •  " + price + " BINGOLD";
    }

    private void addShopItem(int x, int y, int width, String id, String name, int price) {
        addSecondaryButton((id.equals(selectedShopId) ? "▶  " : "") + shopItemLabel(id, name, price), b -> {
            selectedShopId = id;
            selectedShopName = name;
            selectedShopPrice = price;
            shopPopupOpen = true;
            show(Page.SHOP);
        }, x, y, width, 26);
    }

    private String shopPreviewIcon(String id) {
        if (id.startsWith("wolf")) return "🐺";
        if (id.contains("duck")) return "🦆";
        if (id.contains("bee")) return "🐝";
        if (id.contains("villager")) return "🧑";
        if (id.contains("enderman")) return "👾";
        if (id.contains("dragon")) return "🐉";
        if (id.startsWith("pet_pack")) return "🎁";
        if (id.contains("hat")) return "🎩";
        if (id.contains("scarf")) return "🧣";
        if (id.contains("wings")) return "🪽";
        if (id.contains("crown")) return "👑";
        if (id.startsWith("sound_")) return "🔊";
        if (id.startsWith("stamp_") || id.startsWith("card_")) return "🎨";
        return "✨";
    }

    private String shopItemDescription(String id) {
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
        if (id.startsWith("sound_")) return id.equals("sound_default") ? "The standard companion sound set."
            : "Earn this sound pack for free by winning " + CosmeticProfile.soundPackWinsRequired(id) + " Bingo games.";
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
        Minecraft client = Minecraft.getInstance();
        if (PartyGamesRelayClient.isConnected() && !PartyGamesRelayClient.isHost()) {
            if (client.player != null) client.player.sendSystemMessage(Component.literal("§cOnly the party host can start a minigame."));
            return;
        }
        if (PartyGamesRelayClient.isConnected()) {
            PartyMinigameState.start(game, PartyGamesRelayClient.players());
        } else {
            PartyMinigameState.startSolo(game);
        }
        if (!PartyMinigameState.active) return;
        client.gui.setScreen(game == PartyMinigameState.Game.AMONG_US
            ? null : new PartyMinigameScreen());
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
        int x = contentLeft();
        int w = contentWidth();
        int centre = x + w / 2;

        graphics.fill(0, 0, this.width, this.height, 0xFF11162F);
        graphics.fill(8, 8, 42, 42, 0xFFFFD84D);
        drawPlayerHead(graphics,new PartyGamesRelayClient.Player("local",Minecraft.getInstance().getUser().getName(),true,Minecraft.getInstance().getUser().getProfileId().toString()),12,12);
        if (page != Page.SHOP) {
            graphics.fill(0, 0, NAV_WIDTH, this.height, 0xFF292B5B);
            graphics.fill(NAV_WIDTH - 2, 0, NAV_WIDTH, this.height, 0xFFFFD84D);
            label(graphics,"BINGO CLUB",54,19,0xFFFFFFFF);
            label(graphics,"PARTY GAMES",54,33,0xFFB9C9FF);
        }

        if (secretModesOpen && page != Page.SHOP) {
            int navY = Math.max(42, this.height / 2 - 158);
            int activeY = switch (page) {
                case HOME, MODES, TUTORIAL -> navY;
                case PARTY -> navY + 46;
                case SHOP -> navY + 88;
                case CODE -> navY + 130;
                case INVENTORY -> navY + 172;
                case COMING_SOON -> navY + 214;
                case REDEEM -> navY + 256;
            };
            graphics.fill(16, activeY, 20, activeY + 30, 0xFFFFD84D);
            String pageLabel = page == Page.COMING_SOON ? "MINIGAMES" : page.name().replace('_', ' ');
            label(graphics, "BINGO CLUB  /  " + pageLabel, x + 12, 18, 0xFFB8C8FF);
            graphics.centeredText(this.font, Component.literal("🪙 " + CosmeticProfile.bingold()),
                this.width - 125, 18, 0xFFFFE45C);
        } else {
            // Decorative landing page only: no action buttons or navigation rail.
            int margin = Math.max(18, this.width / 24);
            int heroX = contentLeft() + 8;
            int heroY = Math.max(62, this.height / 8);
            int heroW = Math.max(180, this.width - heroX - margin);
            int heroH = Math.max(170, this.height - heroY - 54);
            panel(graphics, heroX, heroY, heroW, heroH, 0xFF252F67);
            label(graphics, "BINGO CLUB", heroX + 28, heroY + 26, 0xFFFFE45C);
            label(graphics, "YOUR NIGHT. YOUR NUMBERS.", heroX + 28, heroY + 56, 0xFFFFFFFF);
            wrappedLabel(graphics, "Classic Bingo, colourful cards and party games — all in one place.",
                heroX + 28, heroY + 88, Math.max(120, heroW - 56), 16, 3, 0xFFE5EAFE);
            int tileGap = 12;
            int tileY = heroY + Math.min(150, Math.max(116, heroH / 2));
            int tileW = Math.max(70, (heroW - 56 - tileGap * 2) / 3);
            String[] tileTitles = {"CLASSIC BINGO", "PARTY LOBBIES", "MINIGAME FUN"};
            String[] tileCopy = {"90-ball and 75-ball favourites", "Invite friends to play together", "A whole party of games awaits"};
            int[] tileColours = {0xFF4859A5, 0xFF365E83, 0xFF76518F};
            for (int i = 0; i < tileTitles.length; i++) {
                int tx = heroX + 20 + i * (tileW + tileGap);
                panel(graphics, tx, tileY, tileW, Math.max(58, heroY + heroH - tileY - 18), tileColours[i]);
                label(graphics, tileTitles[i], tx + 9, tileY + 12, 0xFFFFE45C);
                wrappedLabel(graphics, tileCopy[i], tx + 9, tileY + 34, Math.max(48, tileW - 18), 13, 3, 0xFFFFFFFF);
            }
            centered(graphics, "CLICK YOUR PLAYER HEAD 10 TIMES TO OPEN GAME SELECTOR",
                heroX + heroW / 2, this.height - 26, 0xFFB9C9FF);
        }
        if (secretModesOpen) switch (page) {
            case HOME -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF343B78);
                label(graphics, "BINGO MODE SELECTOR", x + 24, 76, 0xFFFFE45C);
                label(graphics, "Choose a Bingo game below, or open MINIGAMES from the menu.", x + 24, 100, 0xFFE0E7FF);
            }
            case MODES -> {
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF343B78);
                label(graphics, "CHOOSE YOUR GAME", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Four ways to play. One big BINGO.", x + 24, 96, 0xFFE0E7FF);
                int rowY = 144;
                int half = (w - 36) / 2;
                panel(graphics, x + 12, rowY, half, 78, 0xFF4859A5);
                panel(graphics, x + 24 + half, rowY, half, 78, 0xFF4859A5);
                centered(graphics, "BRITISH", x + 12 + half / 2, rowY + 27, 0xFFFFFFFF);
                centered(graphics, "AMERICAN", x + 24 + half + half / 2, rowY + 27, 0xFFFFFFFF);
                label(graphics, "IMAGE BINGO  •  FORTNITE / MARVEL / DISNEY / FOOD", x + 24, rowY + 100, 0xFFFFE45C);
                label(graphics, "ARCADE BINGO  •  FAST 4 × 4 CARDS", x + 24, rowY + 118, 0xFFFFE45C);
            }
            case SHOP -> {
                panel(graphics, 8, 4, this.width - 16, this.height - 8, 0xFF343B78);
                label(graphics, "THE BINGOLD SHOP", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Your balance: " + CosmeticProfile.bingold() + " BINGOLD", x + 24, 96, 0xFFFFE45C);
                label(graphics, "Choose any item to view its details, even if you cannot afford it.", x + 24, 116, 0xFFE0E7FF);
                if (!selectedShopId.isEmpty()) {
                    panel(graphics, x + 12, this.height - 72, w - 24, 56, 0xFF252D60);
                    label(graphics, shopPreviewIcon(selectedShopId), x + 24, this.height - 56, 0xFFFFFFFF);
                    label(graphics, selectedShopName, x + 66, this.height - 60, 0xFFFFE45C);
                    wrappedLabel(graphics, shopItemDescription(selectedShopId), x + 66, this.height - 40, w - 100, 12, 2, 0xFFFFFFFF);
                    String state = CosmeticProfile.isOwned(selectedShopId)
                        ? (CosmeticProfile.isEquipped(selectedShopId) ? "Already equipped" : "Owned — equip it below")
                        : (selectedShopId.startsWith("card_") ? "Unlock requirement: win " + CosmeticProfile.cardColourWinsRequired(selectedShopId) + " games"
                            : selectedShopId.startsWith("sound_") ? "Unlock requirement: win " + CosmeticProfile.soundPackWinsRequired(selectedShopId) + " games"
                            : "Price: " + selectedShopPrice + " Bingold");
                    label(graphics, state, x + 66, this.height - 20, 0xFFB9C9FF);
                } else {
                    panel(graphics, x + 12, 344, w - 24, 92, 0xFF252D60);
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
                label(graphics, redeemStatus, x + 24, 414, 0xFFFFE45C);
                label(graphics, "Each code can be claimed once per Minecraft account.", x + 24, 436, 0xFFE0E7FF);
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
                panel(graphics, x + 8, 48, w - 16, this.height - 116, 0xFF343B78);
                label(graphics, "YOUR INVENTORY", x + 24, 76, 0xFFFFFFFF);
                label(graphics, "Choose a section: Pets, Packs, Accessories or colours.", x + 24, 96, 0xFFE0E7FF);
                label(graphics, "Select an owned item below to equip it.", x + 24, 116, 0xFFFFE45C);
                label(graphics, "SECTION: " + inventoryCategory.name().replace('_', ' '), x + 24, 138, 0xFFFFE45C);
                int count = 0;
                for (String id : new String[]{"wolf","toy_duck","mini_bee","villager","enderman","ender_dragon","crown","slime","paw_trail",
                    "pet_pack_starter","pet_pack_mythic","accessory_hat","accessory_scarf","accessory_wings","accessory_crown",
                    "stamp_green","stamp_red","stamp_blue","stamp_pink","stamp_gold","card_midnight","card_ocean","card_rose","card_gold",
                    "sound_default","sound_wolf","sound_dragon"}) {
                    if (CosmeticProfile.isOwned(id)) count++;
                }
                if (count == 0) label(graphics, "Your inventory is empty. Visit the Bingold Shop to unlock items.", x + 24, 152, 0xFFF1F3FF);
                else label(graphics, count + " owned unlocks", x + 24, 142, 0xFFF1F3FF);
            }
            case COMING_SOON -> {
                int panelTop = 48;
                int panelHeight = Math.max(150, this.height - 64);
                panel(graphics, x + 8, panelTop, w - 16, panelHeight, 0xFF343B78);
                label(graphics, "PARTY MINIGAMES", x + 24, 66, 0xFFFFE45C);
                wrappedLabel(graphics,
                    "Start a minigame by yourself for practice, or invite friends for multiplayer.",
                    x + 24, 88, Math.max(120, w - 48), 14, 2, 0xFFF1F3FF);

                // Three columns on wide screens, two on normal windowed sizes,
                // and one compact column on very narrow windows.
                int columns = w >= 720 ? 3 : w >= 390 ? 2 : 1;
                int gap = 10;
                int innerWidth = Math.max(100, w - 32);
                int cardW = Math.max(90, (innerWidth - gap * (columns - 1)) / columns);
                int cardH = columns == 3 ? 142 : columns == 2 ? 104 : 72;
                int cardTop = 122;
                String[] titles = {"HUNGER GAMES / BR", "AMONG US", "HIDE AND SEEK", "HOT POTATO", "ROCK PAPER SCISSORS"};
                String[] descriptions = {
                    "Survive the arena, find loot, and be the last player standing.",
                    "Complete tasks, identify the impostor, call meetings, and vote.",
                    "Seekers hunt hiders. Stay hidden until the round ends.",
                    "Pass the potato before its timer runs out to avoid elimination.",
                    "Challenge another player to a best-of-three showdown."
                };
                for (int i = 0; i < titles.length; i++) {
                    int col = i % columns;
                    int row = i / columns;
                    int cardX = x + 16 + col * (cardW + gap);
                    int cardY = cardTop + row * (cardH + gap);
                    panel(graphics, cardX, cardY, cardW, cardH, 0xFF5263A8);
                    label(graphics, titles[i], cardX + 10, cardY + 12, 0xFFFFE45C);
                    wrappedLabel(graphics, descriptions[i], cardX + 10, cardY + 36,
                        Math.max(64, cardW - 20), 13, columns == 1 ? 3 : 4, 0xFFFFFFFF);
                }
                int rows = (titles.length + columns - 1) / columns;
                int footerY = cardTop + rows * cardH + (rows - 1) * gap + 12;
                if (footerY < this.height - 38) {
                    wrappedLabel(graphics,
                        "ROCK PAPER SCISSORS  •  ONLINE CHALLENGES  •  BEST OF THREE",
                        x + 24, footerY, Math.max(120, w - 48), 14, 2, 0xFFFFE45C);
                } else {
                    centered(graphics, "ROCK PAPER SCISSORS  •  BEST OF THREE",
                        centre, this.height - 24, 0xFFFFE45C);
                }
            }
        }
        if (page == Page.SHOP && shopPopupOpen && !selectedShopId.isEmpty()) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(90, (this.height - 126) / 2);
            graphics.fill(0, 0, this.width, this.height, 0x99000000);
            panel(graphics, modalX, modalY, modalW, 132, 0xFF252D60);
            centered(graphics, shopPreviewIcon(selectedShopId) + "  " + selectedShopName, this.width / 2, modalY + 14, 0xFFFFE45C);
            wrappedLabel(graphics, shopItemDescription(selectedShopId), this.width / 2, modalY + 38, modalW - 44, 14, 2, 0xFFFFFFFF);
            String requirement = CosmeticProfile.isOwned(selectedShopId)
                ? (CosmeticProfile.isEquipped(selectedShopId) ? "Already equipped" : "Owned")
                : selectedShopId.startsWith("card_") ? "Win " + CosmeticProfile.cardColourWinsRequired(selectedShopId) + " games"
                : selectedShopId.startsWith("sound_") ? "Win " + CosmeticProfile.soundPackWinsRequired(selectedShopId) + " games"
                : "Price: " + selectedShopPrice + " Bingold  •  Balance: " + CosmeticProfile.bingold();
            centered(graphics, requirement, this.width / 2, modalY + 68, 0xFFB9C9FF);
        }
        PartyGamesGameScreen.drawPartyHeads(graphics, this.width, 48, PartyGamesRelayClient.players());
        // Render controls after page backgrounds so buttons remain visible and clickable.
        super.extractRenderState(graphics, mouseX, mouseY, delta);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (page == Page.SHOP && shopPopupOpen) {
            int modalW = Math.min(430, this.width - 40);
            int modalX = (this.width - modalW) / 2;
            int modalY = Math.max(90, (this.height - 126) / 2);
            int half = (modalW - 46) / 2;
            boolean onBuy = event.x() >= modalX + 18 && event.x() <= modalX + 18 + half
                && event.y() >= modalY + 88 && event.y() <= modalY + 116;
            boolean onCancel = event.x() >= modalX + 28 + half && event.x() <= modalX + 28 + half * 2
                && event.y() >= modalY + 88 && event.y() <= modalY + 116;
            if (!onBuy && !onCancel) return true;
        }
        if (event.button() == 0 && event.x() >= 8 && event.x() <= 42
            && event.y() >= 8 && event.y() <= 42) {
            if (!secretModesOpen) {
                secretHeadClicks++;
                if (secretHeadClicks >= 10) {
                    secretHeadClicks = 0;
                    secretModesOpen = true;
                    show(Page.MODES);
                }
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
