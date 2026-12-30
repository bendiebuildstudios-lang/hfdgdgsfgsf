package uk.bendiebuildstudios.partygames;

import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvent;

/** Plays prerecorded Bingo calls from the mod's OGG resource pack at their original, unaltered pitch. */
public final class PartyGamesAudio {
    static long danceUntil;
    // Start at the midpoint so players can raise or lower announcement volume.
    private static float volume = 1.0F;
    private static float sliderPosition = 0.5F;
    private static SimpleSoundInstance currentNumberCall;
    private static SimpleSoundInstance currentAnnouncement;
    private static String currentCaption = "";
    private static SoundEvent pendingAmericanNumber;
    private static int pendingAmericanDelay;
    private static int nextDeadpoolPreviewRecording = 1;

    public static String currentCaption() { return currentCaption; }

    private PartyGamesAudio() {}

    public static float volume() { return volume; }
    public static float sliderPosition() { return sliderPosition; }

    public static void setVolume(float value) {
        sliderPosition = Math.max(0.0F, Math.min(1.0F, value));
        // 50% is the original full-volume level; the upper half adds headroom.
        volume = sliderPosition * 2.0F;
    }

    private static int claimDelay;
    public static void tick() {
        if(claimDelay>0&&--claimDelay==0){
            if(isAnnouncementPlaying())claimDelay=1;
            else if(PartyGamesGameState.active)playAnnouncement("we-have-a-bingo");
        }
        if (pendingAmericanNumber == null) return;
        if (--pendingAmericanDelay <= 0) {
            var soundManager = Minecraft.getInstance().getSoundManager();
            if (currentNumberCall != null && soundManager.isActive(currentNumberCall)) return;
            currentNumberCall = SimpleSoundInstance.forUI(pendingAmericanNumber, volume, 1.0F);
            soundManager.play(currentNumberCall);
            pendingAmericanNumber = null;
        }
    }

    public static void playTutorialStep(int step) {
        String clip = switch (step) {
            case 1 -> "first-a-line";
            case 2 -> "then-a-pattern";
            case 3 -> "full-house";
            default -> null;
        };
        if (step == 2 && PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90) clip = "two-lines";
        if (clip != null) playAnnouncement(clip);
    }

    public static void playTutorialDing() {
        Identifier id = Identifier.fromNamespaceAndPath("minecraft", "block.note_block.pling");
        SoundEvent event = SoundEvent.createVariableRangeEvent(id);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, volume, 1.35F));
    }

    public static void playAnnouncement(String clip) {
        String group = switch (PartyGamesGameState.mode) {
            case BRITISH_90 -> "bingo/british/";
            case AMERICAN_75 -> "bingo/american/";
            case IMAGE_5X5 -> imageAudioTheme() == null ? "bingo/british/" : "bingo/image/" + imageAudioTheme() + "/";
            case ARCADE_4X4 -> "bingo/arcade/";
        };
        Identifier soundId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, group + clip);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        if (currentAnnouncement != null) Minecraft.getInstance().getSoundManager().stop(currentAnnouncement);
        currentCaption = PartyGamesCallouts.announcement(PartyGamesGameState.imageTheme, clip);
        float announcementPitch = PartyGamesGameState.mode == PartyGamesGameState.Mode.BRITISH_90 ? 1.06F : 1.0F;
        currentAnnouncement = SimpleSoundInstance.forUI(sound, volume, announcementPitch);
        Minecraft.getInstance().getSoundManager().play(currentAnnouncement);
    }

    public static boolean isAnnouncementPlaying() {
        var soundManager = Minecraft.getInstance().getSoundManager();
        return (currentAnnouncement != null && soundManager.isActive(currentAnnouncement))
            || (currentNumberCall != null && soundManager.isActive(currentNumberCall));
    }

    public static void playVillagerTrade() {
        playMinecraftSound("entity.villager.trade", 1.0F);
    }

    public static void playMarkSound() {
        Identifier soundId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, "bingo/scribble");
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, 1.0F));
    }

    public static void playInvalidBingo() {
        playMinecraftSound("block.note_block.bass", 0.72F);
    }

    static void playMinecraftSound(String path, float pitch) {
        Identifier id = Identifier.fromNamespaceAndPath("minecraft", path);
        SoundEvent event = SoundEvent.createVariableRangeEvent(id);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(event, volume, pitch));
    }

    private static String imageAudioTheme() {
        return switch (PartyGamesGameState.imageTheme) {
            case FOOD -> "bbq";
            case FORTNITE -> "fortnite";
            case DISNEY -> "disney";
            case POKEMON -> "pokemon";case IMAGINEFUN -> "imaginefun";case MARVEL -> "marvel";
        };
    }

    static String petClip(String id,int action){
        String pet=id.replace("sound_","");
        return switch(pet){
            case "wolf"->new String[]{"entity.wolf.pant","entity.wolf.growl","entity.wolf.ambient"}[action];
            case "villager"->new String[]{"entity.villager.yes","entity.villager.no","entity.villager.ambient"}[action];
            case "slime"->new String[]{"entity.slime.squish","entity.slime.hurt","entity.slime.jump"}[action];
            case "mini_bee"->new String[]{"entity.bee.pollinate","entity.bee.hurt","entity.bee.loop"}[action];
            case "dragon","ender_dragon"->new String[]{"entity.ender_dragon.flap","entity.ender_dragon.hurt","entity.ender_dragon.growl"}[action];
            case "toy_duck"->new String[]{"entity.chicken.egg","entity.chicken.hurt","entity.chicken.ambient"}[action];
            case "enderman"->new String[]{"entity.enderman.teleport","entity.enderman.scream","entity.enderman.ambient"}[action];
            case "party"->new String[]{"entity.firework_rocket.twinkle","entity.firework_rocket.blast","entity.firework_rocket.launch"}[action];
            case "axolotl"->new String[]{"entity.axolotl.swim","entity.axolotl.hurt","entity.axolotl.idle_water"}[action];
            case "fox","panda","parrot","turtle"->"entity."+pet+"."+(action==0?"step":action==1?"hurt":pet.equals("axolotl")?"idle_water":pet.equals("turtle")?"ambient_land":"ambient");
            default->"block.note_block."+new String[]{"bell","bass","bit"}[action];
        };
    }
    static void playPetReaction(int action){
        String pack=CosmeticProfile.equippedSoundPack();
        if(pack.isBlank()||pack.equals("sound_default")){
            String pet=CosmeticProfile.equipped();
            if(pet.isBlank()||!CosmeticProfile.isOwned(pet))return;
            if(pet.equals("wolf")&&!CosmeticProfile.isOwned("sound_wolf"))return;
            pack=pet;
        }
        playMinecraftSound(petClip(pack,action),1f);
    }
    public static void playPetInteract(){playPetReaction(2);}
    public static void playPetAngry(){playPetReaction(1);}

    public static void playBingo() {
        // The Bingo call must take priority over every queued/active Bingo voice line.
        pendingAmericanNumber = null;
        pendingAmericanDelay = 0;
        var manager = Minecraft.getInstance().getSoundManager();
        if (currentNumberCall != null) manager.stop(currentNumberCall);
        if (currentAnnouncement != null) manager.stop(currentAnnouncement);
        currentNumberCall = null;
        currentAnnouncement = null;
        currentCaption = "";
        var event=SoundEvent.createVariableRangeEvent(Identifier.fromNamespaceAndPath("partygames","bingo/claim"));
        currentAnnouncement=SimpleSoundInstance.forUI(event,volume,1.0f);
        manager.play(currentAnnouncement);claimDelay=2;
    }

    public static void playWinnerFireworks() {
        playMinecraftSound("entity.firework_rocket.launch", 1.0F);
        playMinecraftSound("entity.firework_rocket.twinkle", 1.1F);
    }

    public static void playHostEnded() {
        Identifier soundId = Identifier.fromNamespaceAndPath("minecraft", "block.bell.use");
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, 0.8F));
    }

    public static void playWolfReaction(String reaction, float pitch) {
        Identifier soundId = Identifier.fromNamespaceAndPath("minecraft", "entity.wolf." + reaction);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, pitch));
    }

    public static void playCountdown(int number) {
        float pitch = switch (number) { case 3 -> 0.95F; case 2 -> 1.15F; default -> 1.45F; };
        Identifier soundId = Identifier.fromNamespaceAndPath("minecraft", "block.note_block.pling");
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, pitch));
    }

    public static void playGo() {
        Identifier soundId = Identifier.fromNamespaceAndPath("minecraft", "block.note_block.pling");
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, 1.15F));
    }

    public static void playEmeraldCollect() {
        playMinecraftSound("entity.experience_orb.pickup", 1.25F);
    }

    public static void playDailyReward() {
        Identifier soundId = Identifier.fromNamespaceAndPath("minecraft", "entity.player.levelup");
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, volume, 1.15F));
    }

    public static void stopNumberCall() {
        danceUntil=0;claimDelay=0;
        pendingAmericanNumber = null;
        pendingAmericanDelay = 0;
        if (currentNumberCall != null) {
            Minecraft.getInstance().getSoundManager().stop(currentNumberCall);
            currentNumberCall = null;
        }
    }

    /** Resolve the numbered recording that belongs to this exact image ID. */
    private static String imageNumberSoundPath(PartyGamesImageTheme.Theme theme, int number) {
        if (theme == null || number < 1 || number > theme.imageCount()) return null;
        return switch (theme) {
            case FOOD -> {
                int track = switch (theme.imageId(number)) {
                    case "pizzaa" -> 1; case "taco" -> 2; case "ramen" -> 3; case "avocado" -> 4;
                    case "burger" -> 5; case "meatball" -> 6; case "donut" -> 7; case "bacon" -> 8;
                    case "fries" -> 9; case "sushi" -> 10; case "pancakes" -> 11; case "banana" -> 12;
                    case "oramge" -> 13; case "cheese" -> 14; case "nacho" -> 15; case "pasta" -> 16;
                    case "corn" -> 17; case "cookie" -> 18; case "popcorn" -> 19; case "toast" -> 20;
                    case "hotdog" -> 21; case "apple" -> 22; case "icecream" -> 23; case "cupcake" -> 24;
                    case "melon" -> 25; case "strawberry" -> 26; case "grape" -> 27; case "carrot" -> 28;
                    case "broccoli" -> 29; case "egg" -> 30; case "fried_chicken" -> 31; case "burrito" -> 32;
                    case "dumpling" -> 33; case "pretzel" -> 34; case "crossiant" -> 35; case "muffin" -> 36;
                    case "chocolate" -> 37; case "sandwich" -> 38; case "waffle" -> 39; case "cake" -> 40;
                    default -> -1;
                };
                yield track > 0 ? "bingo/image/bbq/" + track : null;
            }
            case FORTNITE -> {
                String imageId = theme.imageId(number);
                if(imageId.equals("boogie_bomb_item_fortnite"))yield "bingo/image/fortnite/boogie_bomb";
                if (imageId.equals("burger")) yield "bingo/image/fortnite/durr-burger";
                // Storm King fills picture slot 5; existing Fortnite call recordings
                // remain aligned with their original picture IDs after that insertion.
                if (imageId.equals("stormki")) yield null;
                int recordingNumber = number > 5 ? number - 1 : number;
                yield recordingNumber >= 1 && recordingNumber <= 38
                    ? "bingo/image/fortnite/" + recordingNumber : null;
            }
            case DISNEY -> {
                String id = theme.imageId(number);
                if (id.equals("stitch")) yield "bingo/image/disney/stitch";
                if(id.equals("tigger"))yield "bingo/image/disney/tigger";
                if(id.equals("scrooge"))yield "bingo/image/disney/scrooge";
                if(id.equals("slinky"))yield "bingo/image/disney/slinky";
                int track = switch (id) {
                    case "space" -> 1;
                    case "racehorse" -> 2;
                    case "baloo" -> 16;
                    case "strongman" -> 4;
                    case "jackjack" -> 5;
                    case "runningboi" -> 6;
                    case "dory" -> 7;
                    case "clownfish" -> 8;
                    case "racecar" -> 9;
                    case "baymax" -> 10;
                    case "alien" -> 11;
                    case "migueel" -> 12;
                    case "chefrat" -> 14;
                    case "simba" -> 15;
                    case "balloongrandpa" -> 3;
                    case "winnie" -> 17;
                    case "longhair_princess" -> 18;
                    case "male" -> 23;
                    case "lilo" -> 19;
                    case "tigger" -> 23;
                    case "slinky" -> 20;
                    case "tinkerbelle" -> 21;
                    case "woody" -> 22;
                    case "beast" -> 24;
                    case "genie" -> 25;
                    case "wishmaster","aladdin" -> 27;
                    case "beauty" -> 26;
                    case "snowqueen" -> 28;
                    case "peter_pan" -> 29;
                    case "hook" -> 30;
                    case "pumba" -> 31;
                    case "moana" -> 34;
                    case "demigod" -> 35;
                    case "snow_white" -> 36;
                    case "tapdancingrabbit" -> 37;
                    case "aurora" -> 38;
                    case "storybook_girl" -> 39;
                    case "judy" -> 40;
                    case "bolt" -> 13;
                    case "scrooge" -> 42;
                    default -> -1;
                };
                yield track > 0 ? "bingo/image/disney/" + track : null;
            }
            case POKEMON -> "bingo/image/pokemon/"+number;
            case IMAGINEFUN -> Minecraft.getInstance().getResourceManager().getResource(Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID,"sounds/bingo/image/imaginefun/"+number+".ogg")).isPresent() ? "bingo/image/imaginefun/"+number : null;
            case MARVEL -> {
                if ("dp".equals(theme.imageId(number))) yield DeadpoolCall.soundPath(PartyGamesGameState.deadpoolRecording());
                int track = switch (theme.imageId(number)) {
                    case "sm" -> 4; case "am" -> 8; case "bp" -> 16; case "bw" -> 6; case "ca" -> 2;
                    case "cm" -> 9; case "dd" -> 34; case "do" -> 22;
                    case "ds" -> 10; case "e" -> 26; case "gal" -> 30; case "gam" -> 29;
                    case "gamo" -> 14; case "gg" -> 21; case "gr" -> 28; case "gro" -> 12;
                    case "haw" -> 7; case "joh" -> 38; case "lok" -> 24; case "mag" -> 20;
                    case "moo" -> 17; case "mr" -> 37; case "qui" -> 11; case "red" -> 23;
                    case "roc" -> 13; case "san" -> 25; case "she" -> 33; case "sil" -> 32;
                    case "sta" -> 15; case "tha" -> 19; case "tho" -> 5; case "vis" -> 36;
                    case "wand" -> 18; case "wolv" -> 35; case "x" -> 39;
                    case "to" -> java.util.concurrent.ThreadLocalRandom.current().nextBoolean() ? 3 : 31;
                    default -> -1;
                };
                yield track < 0 ? null : "bingo/image/marvel/" + track;
            }
        };
    }

    private static String imageCaption(PartyGamesImageTheme.Theme theme, int number, String path) {
        if (theme == PartyGamesImageTheme.Theme.DISNEY && theme.imageId(number).equals("snow_white"))
            return path.endsWith("/26") ? "A tale as old as time! — Rose Princess / Snow White" : "Princess with seven mini men! — Snow Woman / Snow White";
        if (theme == PartyGamesImageTheme.Theme.MARVEL && theme.imageId(number).equals("to"))
            return path.endsWith("/31") ? "A pile of ash." : "Sorry Tony, too soon.";
        if(theme==PartyGamesImageTheme.Theme.POKEMON)return theme.imageName(number);
        if(theme==PartyGamesImageTheme.Theme.IMAGINEFUN)return ParkItems.caption(number);
        return PartyGamesCallouts.imageNumber(theme, number);
    }

    public static boolean hasImagePreviewSound(PartyGamesImageTheme.Theme theme, int number) {
        return imageNumberSoundPath(theme, number) != null;
    }

    public static void playImagePreview(PartyGamesImageTheme.Theme theme, int number) {
        String path;
        if (theme == PartyGamesImageTheme.Theme.MARVEL && "dp".equals(theme.imageId(number))) {
            path = DeadpoolCall.soundPath(nextDeadpoolPreviewRecording);
            nextDeadpoolPreviewRecording = DeadpoolCall.next(nextDeadpoolPreviewRecording);
        } else {
            path = imageNumberSoundPath(theme, number);
        }
        if (path == null) return;
        stopNumberCall();
        Identifier soundId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, path);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        currentCaption = imageCaption(theme, number, path);
        currentNumberCall = SimpleSoundInstance.forUI(sound, volume, 1.0F);
        Minecraft.getInstance().getSoundManager().play(currentNumberCall);
    }

    public static void playNumber(PartyGamesGameState.Mode mode, int number) {
        if (number < 1) return;

        String path = switch (mode) {
            case BRITISH_90 -> number <= 90 ? "bingo/british/" + number : null;
            case AMERICAN_75 -> number <= 75 ? "bingo/american/" + number : null;
            case IMAGE_5X5 -> imageNumberSoundPath(PartyGamesGameState.imageTheme, number);
            case ARCADE_4X4 -> number <= 80 ? "bingo/arcade/" + number : null;
        };
        if(path==null && mode==PartyGamesGameState.Mode.IMAGE_5X5 && PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.IMAGINEFUN){
            stopNumberCall();currentCaption=ParkItems.caption(number);return;
        }
        if (path == null) return;

        Identifier soundId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID, path);
        SoundEvent sound = SoundEvent.createVariableRangeEvent(soundId);
        stopNumberCall();
        if(path.endsWith("/boogie_bomb"))danceUntil=System.currentTimeMillis()+7523;
        if (mode == PartyGamesGameState.Mode.AMERICAN_75) {
            String letter = switch ((number - 1) / 15) { case 0 -> "B"; case 1 -> "I"; case 2 -> "N"; case 3 -> "G"; default -> "O"; };
            Identifier letterId = Identifier.fromNamespaceAndPath(PartyGamesClient.MOD_ID,
                "bingo/american/letter-" + letter.toLowerCase(java.util.Locale.ROOT));
            SoundEvent letterSound = SoundEvent.createVariableRangeEvent(letterId);
            currentCaption = letter + " " + number;
            currentNumberCall = SimpleSoundInstance.forUI(letterSound, volume, 1.0F);
            Minecraft.getInstance().getSoundManager().play(currentNumberCall);
            pendingAmericanNumber = sound;
            pendingAmericanDelay = 18;
            return;
        }
        currentCaption = mode == PartyGamesGameState.Mode.IMAGE_5X5
            ? (PartyGamesGameState.imageTheme==PartyGamesImageTheme.Theme.IMAGINEFUN?ParkItems.caption(number):imageCaption(PartyGamesGameState.imageTheme, number, path))
            : "Number " + number;
        float numberPitch = mode == PartyGamesGameState.Mode.BRITISH_90 ? 1.08F : 1.0F;
        currentNumberCall = SimpleSoundInstance.forUI(sound, volume, numberPitch);
        Minecraft.getInstance().getSoundManager().play(currentNumberCall);
    }
}
