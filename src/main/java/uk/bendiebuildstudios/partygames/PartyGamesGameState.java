package uk.bendiebuildstudios.partygames;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.LinkedHashMap;
import java.util.Random;
import java.util.Set;
import java.util.UUID;


public final class PartyGamesGameState {
    public enum Mode { BRITISH_90, AMERICAN_75, IMAGE_5X5, ARCADE_4X4 }

    private static final Random RANDOM = new Random();
    private static final int AUTO_CALL_INTERVAL_TICKS = 200; // 10 seconds
    private static final int FIRST_CALL_INTERVAL_TICKS = 80; // 4 seconds
    private static int autoCallTicks = 0;
    private static int countdownTicks = 0;
    private static int lastCountdownSecond = 4;
    private static final Set<Integer> growledMisses = new HashSet<>();

    public static Mode mode = Mode.BRITISH_90;
    public static PartyGamesImageTheme.Theme imageTheme = PartyGamesImageTheme.Theme.FOOD;
    public static int[][][] cards = new int[3][5][9];
    public static boolean[][][] markedCards = new boolean[3][5][9];
    public static final List<Integer> called = new ArrayList<>();
    public static boolean active = false;
    public static boolean won = false;
    public static int winTicks = 0;
    public static int petActionTicks = 0;
    private static int petEmeraldCooldownTicks = 20 * 90;
    private static int petEmeraldVisibleTicks = 0;
    private static boolean petEmeraldVisible = false;
    public static boolean petSittingReaction = false;
    public static int petMoodTicks = 0;
    public static boolean petHappyReaction = true;
    public static int special23Ticks = 0;
    public static int roundStage = 0;
    public static int transitionTicks = 0;
    public static boolean roundClaimed = false;
    private static boolean claimPromptPending = false;
    private static boolean replayLastCallPending = false;
    private static int claimAudioHoldTicks=0;
    private static String deferredStageAnnouncement=null;
    public static int hostEndedTicks = 0;
    private static int relaySyncTicks = 0;
    private static String gameId = UUID.randomUUID().toString();
    private static int deadpoolRecording = 2;

    public static int deadpoolRecording() { return deadpoolRecording; }

    public static boolean isDeadpoolGreen(int number) {
        return active && mode == Mode.IMAGE_5X5 && imageTheme == PartyGamesImageTheme.Theme.MARVEL
            && "dp".equals(imageTheme.imageId(number))
            && DeadpoolCall.greenBeforeCall(deadpoolRecording, called.contains(number));
    }
    private static final Set<String> acceptedRemoteClaims = new HashSet<>();
    private static final Map<Integer, List<String>> stageWinners = new LinkedHashMap<>();
    public record WinnerCard(String playerId, int[][][] cards, boolean[][][] marks) {}
    private static final Map<Integer, List<WinnerCard>> stageWinnerCards = new LinkedHashMap<>();
    public static List<WinnerCard> winnerCardsForStage(int stage) {
        return List.copyOf(stageWinnerCards.getOrDefault(stage, List.of()));
    }
    public static boolean[][] winningPattern = new boolean[5][5];

    private PartyGamesGameState() {}

    public static void startImageBingo(PartyGamesImageTheme.Theme theme) {
        startImageBingo(theme, theme == PartyGamesImageTheme.Theme.MARVEL ? DeadpoolCall.pick(RANDOM) : 2);
    }

    private static void startImageBingo(PartyGamesImageTheme.Theme theme, int recording) {
        if(!WorldGameExclusivity.allowOther())return;
        imageTheme = theme;
        start(Mode.IMAGE_5X5, recording);
        if (theme == PartyGamesImageTheme.Theme.DISNEY) PartyDisneySnowWoman.begin();
    }

    static boolean hideBingoHeadsForHunger;

    public static void start(Mode selectedMode) {
        start(selectedMode, selectedMode == Mode.IMAGE_5X5 && imageTheme == PartyGamesImageTheme.Theme.MARVEL
            ? DeadpoolCall.pick(RANDOM) : 2);
    }

    private static void start(Mode selectedMode, int recording) {
        if(!WorldGameExclusivity.allowOther())return;leftForWorld="";
        // Choose a single voice recording before generating any player's card.
        deadpoolRecording = DeadpoolCall.validRecording(recording);
        hideBingoHeadsForHunger = false;
        BingoHallManager.selectPreset(selectedMode,imageTheme);
        if(!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.isHost())BingoHallManager.announceBingoStart();
        gameId = UUID.randomUUID().toString();
        acceptedRemoteClaims.clear();
        stageWinners.clear();
        stageWinnerCards.clear();
        mode = selectedMode;
        called.clear();
        won = false;
        winTicks = 0;
        autoCallTicks = 0;
        countdownTicks = 60;
        lastCountdownSecond = 4;
        growledMisses.clear();
        petActionTicks = 0;
        petSittingReaction = false;
        petEmeraldVisible = false;
        petEmeraldVisibleTicks = 0;
        petEmeraldCooldownTicks = 20 * (90 + RANDOM.nextInt(91));
        special23Ticks = 0;
        roundStage = 0;
        transitionTicks = 0;
        roundClaimed = false;
        claimPromptPending = false;
        replayLastCallPending = false;
        claimAudioHoldTicks=0;
        deferredStageAnnouncement=null;
        hostEndedTicks = 0;
        winningPattern = new boolean[5][5];
        for (int row = 0; row < 5; row++) for (int col = 0; col < 5; col++)
            winningPattern[row][col] = RANDOM.nextFloat() < 0.42F;
        winningPattern[2][2] = true;
        active = true;
        cards = new int[3][5][9];
        markedCards = new boolean[3][5][9];
        if (mode == Mode.BRITISH_90) {
            Set<Integer> usedNumbers = new HashSet<>();
            for (int i = 0; i < 3; i++) {
                cards[i] = new int[3][9];
                generateBritishCard(i, usedNumbers);
            }
        } else if (mode == Mode.AMERICAN_75) {
            generateAmericanCard();
        } else if (mode == Mode.IMAGE_5X5) {
            generateImageCard();
        } else {
            generateArcadeCard();
        }
        validateNoDuplicateCardNumbers();
        PartyGamesRelayClient.publishState();
    }

    /** Every numbered square across all tickets/cards must be unique. */
    private static void validateNoDuplicateCardNumbers() {
        Set<Integer> seen = new HashSet<>();
        for (int ticket = 0; ticket < ticketCount(); ticket++) {
            for (int row = 0; row < rows(); row++) {
                for (int col = 0; col < columns(); col++) {
                    int number = cards[ticket][row][col];
                    if (number > 0 && !seen.add(number))
                        throw new IllegalStateException("Duplicate Bingo card number generated: " + number);
                }
            }
        }
    }

    private static void generateBritishCard(int ticket, Set<Integer> usedNumbers) {
        boolean[][] occupied;
        while (true) {
            occupied = new boolean[3][9];
            int[] columnCounts = new int[9];
            for (int row = 0; row < 3; row++) {
                List<Integer> cols = new ArrayList<>();
                for (int col = 0; col < 9; col++) cols.add(col);
                Collections.shuffle(cols, RANDOM);
                for (int i = 0; i < 5; i++) {
                    int col = cols.get(i);
                    occupied[row][col] = true;
                    columnCounts[col]++;
                }
            }
            boolean valid = true;
            for (int count : columnCounts) if (count < 1 || count > 2) valid = false;
            if (valid) break;
        }
        for (int col = 0; col < 9; col++) {
            List<Integer> pool = new ArrayList<>();
            int min = col == 0 ? 1 : col * 10;
            int max = col == 8 ? 90 : col * 10 + 9;
            for (int n = min; n <= max; n++) if (!usedNumbers.contains(n)) pool.add(n);
            Collections.shuffle(pool, RANDOM);
            List<Integer> rows = new ArrayList<>();
            for (int row = 0; row < 3; row++) if (occupied[row][col]) rows.add(row);
            rows.sort(Integer::compareTo);
            for (int i = 0; i < rows.size(); i++) {
                int number = pool.get(i);
                cards[ticket][rows.get(i)][col] = number;
                usedNumbers.add(number);
            }
        }
    }

    private static void generateAmericanCard() {
        int[][] ranges = {{1,15},{16,30},{31,45},{46,60},{61,75}};
        for (int col = 0; col < 5; col++) {
            List<Integer> pool = new ArrayList<>();
            for (int n = ranges[col][0]; n <= ranges[col][1]; n++) pool.add(n);
            Collections.shuffle(pool, RANDOM);
            int next = 0;
            for (int row = 0; row < 5; row++) {
                if (row == 2 && col == 2) {
                    cards[0][row][col] = 0;
                    continue;
                }
                // Consume a fresh shuffled value for every numbered square. This
                // makes duplicate values impossible within an American card.
                cards[0][row][col] = pool.get(next++);
            }
        }
    }

    private static void generateImageCard() {
        List<Integer> tiles = new ArrayList<>();
        for (int i = 1; i <= imageTheme.imageCount(); i++) tiles.add(i);
        Collections.shuffle(tiles, RANDOM);
        for (int i = 0, tile = 0; i < 25; i++) {
            if (i == 12) cards[0][i / 5][i % 5] = 0;
            else cards[0][i / 5][i % 5] = tiles.get(tile++);
        }
    }

    private static void generateArcadeCard() {
        // Arcade columns are fixed to their colour bands:
        // Red 1-20, Yellow 21-40, Blue 41-60, White 61-80.
        for (int col = 0; col < 4; col++) {
            List<Integer> pool = new ArrayList<>();
            int first = col * 20 + 1;
            for (int n = first; n < first + 20; n++) pool.add(n);
            Collections.shuffle(pool, RANDOM);
            for (int row = 0; row < 4; row++) cards[0][row][col] = pool.get(row);
        }
    }

    public static int drawNext() {
        if (!active || won) return -1;
        int max = maximumCalls();
        if (called.size() >= max) return -1;
        int number;
        do { number = RANDOM.nextInt(max) + 1; } while (called.contains(number));
        called.add(number);
        PartyBingoNpc.onNumberCalled(number);
        if (mode == Mode.ARCADE_4X4 && number == 23) special23Ticks = 60;
        PartyGamesRelayClient.publishState();
        return number;
    }

    public static void markCell(int ticket, int row, int col) {
        if (!active || won || ticket < 0 || ticket >= ticketCount()) return;
        if (row < 0 || row >= rows() || col < 0 || col >= columns()) return;
        boolean changed = false;
        if ((mode == Mode.AMERICAN_75 || mode == Mode.IMAGE_5X5) && row == 2 && col == 2) {
            if (!markedCards[ticket][row][col]) {
                markedCards[ticket][row][col] = true;
                changed = true;
            }
        } else {
            int number = cards[ticket][row][col];
            // Players may mark a number as soon as it is called, including while it
            // remains in the recent-call strip. Marks are permanent for this card.
            if (number > 0 && called.contains(number) && !markedCards[ticket][row][col]) {
                markedCards[ticket][row][col] = true;
                changed = true;
            }
        }
        if (changed) {
            PartyGamesAudio.playMarkSound();PartyGamesAudio.playPetReaction(0);
            if (!CosmeticProfile.equipped().isBlank()) { petMoodTicks = 24; petHappyReaction = true; }
            if (!gift().isEmpty() && RANDOM.nextInt(5) == 0)
                PartyGamesAudio.playVillagerTrade();
        } else if (ticket >= 0 && ticket < ticketCount()
            && cards[ticket][row][col] > 0
            && !called.contains(cards[ticket][row][col])) {
            PartyGamesAudio.playInvalidBingo();
            if (!CosmeticProfile.equipped().isBlank()) { petMoodTicks = 24; petHappyReaction = false; PartyGamesAudio.playPetAngry(); }
        }
    }

    public static List<Integer> recentCalls() {
        return called.subList(Math.max(0, called.size() - 5), called.size());
    }

    public static boolean hasWinningLine() {
        for (int ticket = 0; ticket < ticketCount(); ticket++) {
            for (int r = 0; r < rows(); r++) {
                boolean complete = true;
                int requiredMarks = 0;
                for (int c = 0; c < columns(); c++) {
                    if (mode == Mode.BRITISH_90 && cards[ticket][r][c] == 0) continue;
                    if ((mode == Mode.AMERICAN_75 || mode == Mode.IMAGE_5X5) && r == 2 && c == 2) continue;
                    requiredMarks++;
                    if (!markedCards[ticket][r][c]) complete = false;
                }
                // A British 90-ball line is the five numbered spaces in a row;
                // empty ticket spaces must never prevent the win.
                if (complete && requiredMarks > 0) return true;
            }
            if (mode != Mode.BRITISH_90) {
                for (int c = 0; c < columns(); c++) {
                    boolean complete = true;
                    for (int r = 0; r < rows(); r++) {
                        if ((mode == Mode.AMERICAN_75 || mode == Mode.IMAGE_5X5) && r == 2 && c == 2) continue;
                        if (!markedCards[ticket][r][c]) complete = false;
                    }
                    if (complete) return true;
                }
                boolean diagonalA = true, diagonalB = true;
                for (int i = 0; i < rows(); i++) {
                    if (!((mode == Mode.AMERICAN_75 || mode == Mode.IMAGE_5X5) && i == 2) && !markedCards[ticket][i][i]) diagonalA = false;
                    if (!((mode == Mode.AMERICAN_75 || mode == Mode.IMAGE_5X5) && i == 2) && !markedCards[ticket][i][columns() - 1 - i]) diagonalB = false;
                }
                if (diagonalA || diagonalB) return true;
            }
        }
        return false;
    }

    private static boolean hasTwoLines() {
        for (int ticket = 0; ticket < ticketCount(); ticket++) {
            int completeLines = 0;
            for (int row = 0; row < rows(); row++) {
                boolean complete = true;
                int required = 0;
                for (int col = 0; col < columns(); col++) {
                    if (cards[ticket][row][col] == 0) continue;
                    required++;
                    if (!markedCards[ticket][row][col]) complete = false;
                }
                if (complete && required > 0 && ++completeLines >= 2) return true;
            }
        }
        return false;
    }

    private static boolean hasWinningPattern() {
        for (int row = 0; row < rows(); row++) {
            for (int col = 0; col < columns(); col++) {
                if (!winningPattern[row][col]) continue;
                if ((mode == Mode.AMERICAN_75 || mode == Mode.IMAGE_5X5) && row == 2 && col == 2) continue;
                if (!markedCards[0][row][col]) return false;
            }
        }
        return true;
    }

    private static boolean hasFullHouse() {
        for (int ticket = 0; ticket < ticketCount(); ticket++) {
            boolean complete = true;
            for (int row = 0; row < rows(); row++) {
                for (int col = 0; col < columns(); col++) {
                    if (cards[ticket][row][col] == 0) continue;
                    if (!markedCards[ticket][row][col]) complete = false;
                }
            }
            if (complete) return true;
        }
        return false;
    }

    public static String stageName() {
        if (mode == Mode.BRITISH_90) return switch (roundStage) {
            case 0 -> "WIN: ONE LINE";
            case 1 -> "WIN: TWO LINES";
            default -> "WIN: ONE FULL TICKET";
        };
        return switch (roundStage) {
            case 0 -> "WIN: A LINE";
            case 1 -> "WIN: THE RANDOM PATTERN";
            default -> "WIN: FULL HOUSE";
        };
    }

    private static void beginClaimWindow() {
        roundClaimed = true;
        transitionTicks = 200; // 10 seconds for every player to submit a claim.
        startClaimAudio();
        PartyGamesRelayClient.publishState();
    }

    private static void startClaimAudio(){
        PartyGamesAudio.playBingo(); // cancels the current number and its queued American letter/number
        claimPromptPending=true;
        replayLastCallPending=!called.isEmpty();
        claimAudioHoldTicks=3;
    }

    private static void finishRoundStage() {
        if (roundStage >= 2) { finishGame(); return; }
        roundStage++;
        acceptedRemoteClaims.clear();
        roundClaimed = false;
        claimPromptPending = false;
        replayLastCallPending = false;
        claimAudioHoldTicks=0;
        deferredStageAnnouncement=null;
        transitionTicks = 0;
        String nextAnnouncement = mode == Mode.BRITISH_90
            ? (roundStage == 1 ? "two-lines" : "full-house")
            : (roundStage == 1 ? "then-a-pattern" : "full-house");
        PartyGamesAudio.playAnnouncement(nextAnnouncement);
        PartyGamesRelayClient.publishState();
    }

    private static void finishGame() {
        won = true;
        winTicks = 20 * 8;
        roundClaimed = false;
        claimPromptPending = false;
        replayLastCallPending=false;
        claimAudioHoldTicks=0;
        deferredStageAnnouncement=null;
        transitionTicks = 0;
        rewardCompletedGame();
        PartyGamesRelayClient.publishState();
    }

    private static String lastRewardedGame="";
    private static void rewardCompletedGame(){
        if(gameId.isBlank()||gameId.equals(lastRewardedGame))return;
        lastRewardedGame=gameId;
        String id=PartyGamesRelayClient.playerId();
        boolean winner=!PartyGamesRelayClient.isConnected()||stageWinners.getOrDefault(2,List.of()).contains(id);
        if(winner){
            CosmeticProfile.awardWinBingold();
            Minecraft client=Minecraft.getInstance();
            if(client.player!=null)client.player.sendSystemMessage(Component.literal("§6+35 BINGOLD §7• New balance: "+CosmeticProfile.bingold()));
        }else CosmeticProfile.addBattlePassXP(250);
    }

    private static String leftForWorld="";
    static void leaveForWorld(){
        if(!active)return;
        leftForWorld=gameId;
        if(!PartyGamesRelayClient.isConnected()||PartyGamesRelayClient.isHost())PartyGamesRelayClient.sendHostEndedGame();
        PartyGamesAudio.stopNumberCall();
        active=false;won=false;roundClaimed=false;claimPromptPending=false;replayLastCallPending=false;
        claimAudioHoldTicks=0;deferredStageAnnouncement=null;transitionTicks=0;hostEndedTicks=0;
    }
    public static void endByHost() {
        if (PartyGamesRelayClient.isConnected() && !PartyGamesRelayClient.isHost()) return;
        PartyGamesRelayClient.sendHostEndedGame();
        applyHostEndedGame();
    }

    public static void applyHostEndedGame() {
        if (hostEndedTicks > 0) return;
        PartyGamesAudio.stopNumberCall();
        active = false;
        won = false;
        roundClaimed = false;
        claimPromptPending = false;
        replayLastCallPending = false;
        claimAudioHoldTicks=0;
        deferredStageAnnouncement=null;
        transitionTicks = 0;
        hostEndedTicks = 100;
        PartyGamesAudio.playHostEnded();
    }

    private static boolean validateRemoteCard(JsonObject data, int claimedStage) {
        try {
            JsonArray cardTickets = data.getAsJsonArray("cards");
            JsonArray markTickets = data.getAsJsonArray("marks");
            if (cardTickets == null || markTickets == null || cardTickets.size() != ticketCount()
                || markTickets.size() != ticketCount()) return false;
            boolean anyValid = false;
            for (int ticket = 0; ticket < ticketCount(); ticket++) {
                JsonArray cardRows = cardTickets.get(ticket).getAsJsonArray();
                JsonArray markRows = markTickets.get(ticket).getAsJsonArray();
                if (cardRows.size() != rows() || markRows.size() != rows()) return false;
                boolean[][] marks = new boolean[rows()][columns()];
                int[][] numbers = new int[rows()][columns()];
                for (int row = 0; row < rows(); row++) {
                    JsonArray cr = cardRows.get(row).getAsJsonArray();
                    JsonArray mr = markRows.get(row).getAsJsonArray();
                    if (cr.size() != columns() || mr.size() != columns()) return false;
                    for (int col = 0; col < columns(); col++) {
                        numbers[row][col] = cr.get(col).getAsInt();
                        marks[row][col] = mr.get(col).getAsBoolean();
                        int number = numbers[row][col];
                        boolean free = number == 0 && ((mode == Mode.AMERICAN_75 || mode == Mode.IMAGE_5X5) && row == 2 && col == 2);
                        if (number < 0 || (number > 0 && number > maximumCalls())) return false;
                        if (marks[row][col] && !free && (number == 0 || !called.contains(number))) return false;
                    }
                }
                boolean valid = false;
                if (claimedStage == 0) {
                    for (int row = 0; row < rows(); row++) {
                        boolean complete = true; int count = 0;
                        for (int col = 0; col < columns(); col++) {
                            if (numbers[row][col] == 0) continue;
                            count++; if (!marks[row][col]) complete = false;
                        }
                        if (complete && count > 0) valid = true;
                    }
                    if (mode != Mode.BRITISH_90) {
                        for (int col = 0; col < columns(); col++) {
                            boolean complete = true;
                            for (int row = 0; row < rows(); row++)
                                if (!(numbers[row][col] == 0 && row == 2 && col == 2) && !marks[row][col]) complete = false;
                            if (complete) valid = true;
                        }
                        boolean da = true, db = true;
                        for (int i = 0; i < rows(); i++) {
                            if (!(numbers[i][i] == 0 && i == 2) && !marks[i][i]) da = false;
                            int j = columns() - 1 - i;
                            if (!(numbers[i][j] == 0 && i == 2 && j == 2) && !marks[i][j]) db = false;
                        }
                        if (da || db) valid = true;
                    }
                } else if (claimedStage == 1) {
                    if (mode == Mode.BRITISH_90) {
                        int lines = 0;
                        for (int row = 0; row < rows(); row++) {
                            boolean complete = true; int count = 0;
                            for (int col = 0; col < columns(); col++) {
                                if (numbers[row][col] == 0) continue;
                                count++; if (!marks[row][col]) complete = false;
                            }
                            if (complete && count > 0) lines++;
                        }
                        valid = lines >= 2;
                    } else {
                        valid = true;
                        for (int row = 0; row < rows(); row++) for (int col = 0; col < columns(); col++)
                            if (winningPattern[row][col] && !(row == 2 && col == 2) && !marks[row][col]) valid = false;
                    }
                } else if (claimedStage == 2) {
                    valid = true;
                    for (int row = 0; row < rows(); row++) for (int col = 0; col < columns(); col++)
                        if (numbers[row][col] > 0 && !marks[row][col]) valid = false;
                }
                if (valid) anyValid = true;
            }
            return anyValid;
        } catch (RuntimeException ignored) { return false; }
    }

    private static WinnerCard copyWinnerCard(String playerId, JsonArray cardTickets, JsonArray markTickets) {
        int ticketCount = cardTickets.size();
        int rowCount = ticketCount == 0 ? 0 : cardTickets.get(0).getAsJsonArray().size();
        int colCount = rowCount == 0 ? 0 : cardTickets.get(0).getAsJsonArray().get(0).getAsJsonArray().size();
        int[][][] cardCopy = new int[ticketCount][rowCount][colCount];
        boolean[][][] markCopy = new boolean[ticketCount][rowCount][colCount];
        for (int t = 0; t < ticketCount; t++) for (int r = 0; r < rowCount; r++) for (int c = 0; c < colCount; c++) {
            cardCopy[t][r][c] = cardTickets.get(t).getAsJsonArray().get(r).getAsJsonArray().get(c).getAsInt();
            markCopy[t][r][c] = markTickets.get(t).getAsJsonArray().get(r).getAsJsonArray().get(c).getAsBoolean();
        }
        return new WinnerCard(playerId, cardCopy, markCopy);
    }

    private static WinnerCard copyLocalWinnerCard(String playerId) {
        int[][][] cardCopy = new int[ticketCount()][rows()][columns()];
        boolean[][][] markCopy = new boolean[ticketCount()][rows()][columns()];
        for (int t = 0; t < ticketCount(); t++) for (int r = 0; r < rows(); r++) for (int c = 0; c < columns(); c++) {
            cardCopy[t][r][c] = cards[t][r][c];
            markCopy[t][r][c] = markedCards[t][r][c];
        }
        return new WinnerCard(playerId, cardCopy, markCopy);
    }

    public static void acceptRemoteBingoClaim(JsonObject data, String claimantId) {
        if (!active || won || claimantId == null || claimantId.isBlank() || data == null) return;
        int claimedStage = data.has("stage") ? data.get("stage").getAsInt() : -1;
        String claimedGameId = data.has("gameId") ? data.get("gameId").getAsString() : "";
        if (claimedStage != roundStage || !gameId.equals(claimedGameId)
            || acceptedRemoteClaims.contains(claimantId) || !validateRemoteCard(data, claimedStage)) return;
        acceptedRemoteClaims.add(claimantId);
        stageWinners.computeIfAbsent(roundStage, ignored -> new ArrayList<>()).add(claimantId);
        stageWinnerCards.computeIfAbsent(roundStage, ignored -> new ArrayList<>())
            .add(copyWinnerCard(claimantId, data.getAsJsonArray("cards"), data.getAsJsonArray("marks")));
        if (!roundClaimed) beginClaimWindow();
        PartyGamesRelayClient.publishState();
    }

    private static void recordLocalWinner() {
        String id = PartyGamesRelayClient.playerId();
        if (id == null || id.isBlank()) {
            Minecraft client = Minecraft.getInstance();
            id = client.getUser() == null ? "local" : "local:" + client.getUser().getProfileId();
        }
        acceptedRemoteClaims.add(id);
        stageWinners.computeIfAbsent(roundStage, ignored -> new ArrayList<>()).add(id);
        stageWinnerCards.computeIfAbsent(roundStage, ignored -> new ArrayList<>())
            .add(copyLocalWinnerCard(id));
    }

    public static List<String> winnersForStage(int stage) {
        return List.copyOf(stageWinners.getOrDefault(stage, List.of()));
    }

    public static String currentGameId() { return gameId; }

    public static boolean claimBingo() {
        if (!active || won) return false;
        boolean valid = mode == Mode.BRITISH_90
            ? (roundStage == 0 ? hasWinningLine() : roundStage == 1 ? hasTwoLines() : hasFullHouse())
            : (roundStage == 0 ? hasWinningLine() : roundStage == 1 ? hasWinningPattern() : hasFullHouse());
        if (!valid) return false;
        PartyGamesClient.triggerBingoFireworks();
        if (PartyGamesRelayClient.isConnected() && !PartyGamesRelayClient.isHost()) {
            PartyGamesRelayClient.sendBingoClaim();
            return true;
        }
        recordLocalWinner();
        PartyGamesRelayClient.sendBingoClaim();
        if (!roundClaimed) beginClaimWindow();
        PartyGamesRelayClient.publishState();
        return true;
    }

    public static JsonObject relaySnapshot() {
        JsonObject snapshot = new JsonObject();
        snapshot.addProperty("gameId", gameId);
        snapshot.addProperty("bingoHall",BingoHallManager.activeHallName());
        snapshot.addProperty("bingoTravelCommand",BingoHallManager.travelCommand());
        snapshot.addProperty("mode", mode.name());
        snapshot.addProperty("imageTheme", imageTheme.name());
        snapshot.addProperty("deadpoolRecording", deadpoolRecording);
        snapshot.addProperty("active", active);
        snapshot.addProperty("won", won);
        snapshot.addProperty("roundStage", roundStage);
        snapshot.addProperty("roundClaimed", roundClaimed);
        JsonArray winners = new JsonArray();
        for (Map.Entry<Integer, List<String>> entry : stageWinners.entrySet()) {
            JsonObject item = new JsonObject();
            item.addProperty("stage", entry.getKey());
            JsonArray ids = new JsonArray();
            entry.getValue().forEach(ids::add);
            item.add("ids", ids);
            winners.add(item);
        }
        snapshot.add("stageWinners", winners);
        JsonArray winnerCardsJson = new JsonArray();
        for (Map.Entry<Integer, List<WinnerCard>> entry : stageWinnerCards.entrySet()) {
            for (WinnerCard winner : entry.getValue()) {
                JsonObject item = new JsonObject();
                item.addProperty("stage", entry.getKey());
                item.addProperty("playerId", winner.playerId());
                JsonArray cardTickets = new JsonArray(), markTickets = new JsonArray();
                for (int t = 0; t < winner.cards().length; t++) {
                    JsonArray cardRows = new JsonArray(), markRows = new JsonArray();
                    for (int r = 0; r < winner.cards()[t].length; r++) {
                        JsonArray cardRow = new JsonArray(), markRow = new JsonArray();
                        for (int c = 0; c < winner.cards()[t][r].length; c++) {
                            cardRow.add(winner.cards()[t][r][c]);
                            markRow.add(winner.marks()[t][r][c]);
                        }
                        cardRows.add(cardRow); markRows.add(markRow);
                    }
                    cardTickets.add(cardRows); markTickets.add(markRows);
                }
                item.add("cards", cardTickets); item.add("marks", markTickets);
                winnerCardsJson.add(item);
            }
        }
        snapshot.add("winnerCards", winnerCardsJson);
        snapshot.addProperty("transitionTicks", transitionTicks);
        snapshot.addProperty("special23Ticks", special23Ticks);
        snapshot.addProperty("countdownTicks", countdownTicks);
        JsonArray calls = new JsonArray();
        for (int number : called) calls.add(number);
        snapshot.add("called", calls);
        JsonArray rows = new JsonArray();
        for (int row = 0; row < 5; row++) {
            JsonArray columns = new JsonArray();
            for (int col = 0; col < 5; col++) columns.add(winningPattern[row][col]);
            rows.add(columns);
        }
        snapshot.add("pattern", rows);
        return snapshot;
    }

    public static void applyRelaySnapshot(JsonObject snapshot) {
        try {
            String incoming=snapshot.has("gameId")?snapshot.get("gameId").getAsString():"";
            if(WorldGameExclusivity.active()){leftForWorld=incoming;return;}
            if(!incoming.isBlank()&&incoming.equals(leftForWorld))return;
            boolean wasActive = active;
            boolean wasWon = won;
            int previousStage = roundStage;
            int previousCountdownTicks = countdownTicks;
            int previousCallCount = called.size();
            Mode remoteMode = Mode.valueOf(snapshot.get("mode").getAsString());
            PartyGamesImageTheme.Theme remoteTheme = PartyGamesImageTheme.Theme.valueOf(snapshot.get("imageTheme").getAsString());
            String remoteGameId = snapshot.has("gameId") ? snapshot.get("gameId").getAsString() : "";
            int remoteDeadpoolRecording = DeadpoolCall.validRecording(snapshot.has("deadpoolRecording")
                ? snapshot.get("deadpoolRecording").getAsInt() : 2);
            boolean newGame = !active || !gameId.equals(remoteGameId) || mode != remoteMode || imageTheme != remoteTheme;
            if (newGame) {
                if (remoteMode == Mode.IMAGE_5X5) startImageBingo(remoteTheme, remoteDeadpoolRecording);
                else start(remoteMode);
                gameId = remoteGameId;
                if(snapshot.has("bingoTravelCommand"))BingoHallManager.announceBingoStart(snapshot.has("bingoHall")?snapshot.get("bingoHall").getAsString():"",snapshot.get("bingoTravelCommand").getAsString());
                else BingoHallManager.announceBingoStart();
                boolean showingRemoteTutorial = Minecraft.getInstance().gui.screen() instanceof PartyGamesTutorialScreen tutorial
                    && tutorial.isRemotePreview();
                if (!showingRemoteTutorial)
                    Minecraft.getInstance().gui.setScreen(new PartyGamesTutorialScreen(remoteMode, remoteTheme, true));
            }
            mode = remoteMode;
            imageTheme = remoteTheme;if(newGame)BingoHallManager.selectRemoteHall(snapshot.has("bingoHall")?snapshot.get("bingoHall").getAsString():"",remoteMode,remoteTheme);
            deadpoolRecording = remoteDeadpoolRecording;
            active = snapshot.get("active").getAsBoolean();
            won = snapshot.get("won").getAsBoolean();
            roundStage = snapshot.get("roundStage").getAsInt();
            boolean wasRoundClaimed = roundClaimed;
            roundClaimed = snapshot.has("roundClaimed") && snapshot.get("roundClaimed").getAsBoolean();

            if (snapshot.has("winnerCards")) {
                stageWinnerCards.clear();
                snapshot.getAsJsonArray("winnerCards").forEach(element -> {
                    JsonObject item = element.getAsJsonObject();
                    int stage = item.get("stage").getAsInt();
                    WinnerCard winner = copyWinnerCard(item.has("playerId") ? item.get("playerId").getAsString() : "",
                        item.getAsJsonArray("cards"), item.getAsJsonArray("marks"));
                    stageWinnerCards.computeIfAbsent(stage, ignored -> new ArrayList<>()).add(winner);
                });
            }
            if (snapshot.has("stageWinners")) {
                stageWinners.clear();
                snapshot.getAsJsonArray("stageWinners").forEach(entry -> {
                    JsonObject item = entry.getAsJsonObject();
                    int stage = item.get("stage").getAsInt();
                    List<String> ids = new ArrayList<>();
                    item.getAsJsonArray("ids").forEach(id -> ids.add(id.getAsString()));
                    stageWinners.put(stage, ids);
                });
            }
            if(!wasWon&&won&&PartyGamesRelayClient.isConnected()&&!PartyGamesRelayClient.isHost()){winTicks=20*8;rewardCompletedGame();}
            transitionTicks = snapshot.get("transitionTicks").getAsInt();
            countdownTicks = snapshot.has("countdownTicks") ? snapshot.get("countdownTicks").getAsInt() : countdownTicks;
            if (newGame && active) {
                int second = (countdownTicks + 19) / 20;
                if (second > 0) { lastCountdownSecond = second; PartyGamesAudio.playCountdown(second); }
                else PartyGamesAudio.playGo();
            } else if (previousCountdownTicks > 0 && countdownTicks > 0) {
                int second = (countdownTicks + 19) / 20;
                if (second != lastCountdownSecond) { lastCountdownSecond = second; PartyGamesAudio.playCountdown(second); }
            } else if (previousCountdownTicks > 0 && countdownTicks == 0) {
                PartyGamesAudio.playGo();
            }
            if (!newGame && previousStage != roundStage && transitionTicks == 0) {
                String nextAnnouncement = mode == Mode.BRITISH_90
                    ? (roundStage == 1 ? "two-lines" : "full-house")
                    : (roundStage == 1 ? "then-a-pattern" : "full-house");
                if(claimPromptPending||replayLastCallPending||claimAudioHoldTicks>0||PartyGamesAudio.isCallSequenceBusy())deferredStageAnnouncement=nextAnnouncement;
                else PartyGamesAudio.playAnnouncement(nextAnnouncement);
            }
            special23Ticks = snapshot.has("special23Ticks") ? snapshot.get("special23Ticks").getAsInt() : 0;
            called.clear();
            snapshot.getAsJsonArray("called").forEach(value -> called.add(value.getAsInt()));
            if(!wasRoundClaimed&&roundClaimed)startClaimAudio();
            else if (!roundClaimed && called.size() > previousCallCount && !called.isEmpty())
                PartyGamesAudio.playNumber(mode, called.get(called.size() - 1));
            JsonArray rows = snapshot.getAsJsonArray("pattern");
            for (int row = 0; row < 5 && row < rows.size(); row++) {
                JsonArray columns = rows.get(row).getAsJsonArray();
                for (int col = 0; col < 5 && col < columns.size(); col++)
                    winningPattern[row][col] = columns.get(col).getAsBoolean();
            }
        } catch (RuntimeException ignored) { }
    }

    private static boolean alternateGift;
    static final MenuIcons icons=new MenuIcons();
    private static int slimeCount=1;
    private static long slimeExpiry;
    static int slimeParts(){return System.currentTimeMillis()<slimeExpiry?slimeCount:1;}
    static void splitSlime(){slimeCount=slimeParts()%3+1;slimeExpiry=System.currentTimeMillis()+6000;}
    public static net.minecraft.world.item.ItemStack gift(){
        String id=switch(CosmeticProfile.equipped()){
            case "wolf"->alternateGift?"bone":"cooked_beef";case "villager"->"emerald";case "enderman"->alternateGift?"ender_pearl":"ender_eye";
            case "ender_dragon"->"dragon_egg";case "toy_duck"->"egg";case "mini_bee"->"honeycomb";case "fox"->"sweet_berries";
            case "panda"->"bamboo";case "turtle"->"seagrass";case "axolotl"->"tropical_fish";case "parrot"->"wheat_seeds";case "slime"->"slime_ball";default->"air";};
        if(id.equals("emerald"))return icons.stack(id);
        if ("air".equals(id) || Minecraft.getInstance().player == null || Minecraft.getInstance().level == null) return net.minecraft.world.item.ItemStack.EMPTY;
        try {
            return new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.getValue(net.minecraft.resources.Identifier.fromNamespaceAndPath("minecraft",id)));
        } catch (NullPointerException notReady) {
            // Item components may not be bound during startup or a registry reload.
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
    }
    public static boolean petEmeraldVisible() { return petEmeraldVisible && !gift().isEmpty(); }

    public static boolean collectPetEmerald() {
        if (!petEmeraldVisible()) return false;
        petEmeraldVisible = false;
        petEmeraldVisibleTicks = 0;
        petEmeraldCooldownTicks = 20 * (8 + RANDOM.nextInt(13));
        int balance = CosmeticProfile.addBingold(10);
        Minecraft client = Minecraft.getInstance();
        if (client.player != null) client.player.sendSystemMessage(Component.literal("§aYour companion found a gift! §6+10 Bingold §7• Balance: " + balance));
        PartyGamesAudio.playEmeraldCollect();
        return true;
    }

    public static void interactWithPet() {
        // Pet clicks only toggle a sit/stand pose; number marks control hearts and angry reactions.
        if(CosmeticProfile.equipped().equals("slime"))splitSlime();
        petMoodTicks=24;petHappyReaction=true;
        petActionTicks = 36;
        petSittingReaction = !petSittingReaction;
        PartyGamesAudio.playPetInteract();
    }

    public static void tick() {
        if (hostEndedTicks > 0) {
            hostEndedTicks--;
            if (hostEndedTicks == 0 && Minecraft.getInstance().gui.screen() instanceof PartyGamesGameScreen)
                Minecraft.getInstance().gui.setScreen(new PartyGamesMenuScreen());
            return;
        }
        if (winTicks > 0) winTicks--;
        if (petActionTicks > 0) petActionTicks--;
        if (petMoodTicks > 0) petMoodTicks--;
        if (!gift().isEmpty()) {
            if (petEmeraldVisible) {
                if (--petEmeraldVisibleTicks <= 0) {
                    petEmeraldVisible = false;
                    petEmeraldCooldownTicks = 20 * (8 + RANDOM.nextInt(13));
                }
            } else if (--petEmeraldCooldownTicks <= 0) {
                alternateGift=RANDOM.nextBoolean();petEmeraldVisible = true;
                petEmeraldVisibleTicks = 20 * 3;
            }
        } else {
            petEmeraldVisible = false;
            petEmeraldVisibleTicks = 0;
        }
        if (special23Ticks > 0) special23Ticks--;
        if(claimAudioHoldTicks>0)claimAudioHoldTicks--;
        if (transitionTicks > 0 || roundClaimed || claimPromptPending || replayLastCallPending || deferredStageAnnouncement!=null) {
            if(transitionTicks>0)transitionTicks--;
            if(claimAudioHoldTicks==0&&!PartyGamesAudio.isCallSequenceBusy()){
                if(claimPromptPending){
                    PartyGamesAudio.playAnnouncement("anyone-else-have-a-bingo");
                    claimPromptPending=false;
                    claimAudioHoldTicks=3;
                    if(roundClaimed)transitionTicks=Math.max(transitionTicks,200);
                }else if(replayLastCallPending){
                    if(!called.isEmpty())PartyGamesAudio.playNumber(mode,called.get(called.size()-1));
                    autoCallTicks=0;
                    replayLastCallPending=false;
                    claimAudioHoldTicks=3;
                }else if(deferredStageAnnouncement!=null){
                    PartyGamesAudio.playAnnouncement(deferredStageAnnouncement);
                    deferredStageAnnouncement=null;
                    claimAudioHoldTicks=3;
                }
            }
            if (transitionTicks == 0 && active && !won && roundClaimed
                && (!PartyGamesRelayClient.isConnected() || PartyGamesRelayClient.isHost())) {
                if(claimAudioHoldTicks>0||claimPromptPending||replayLastCallPending||PartyGamesAudio.isCallSequenceBusy())
                    transitionTicks=1;
                else finishRoundStage();
            }
            return;
        }
        // Let stage announcements finish before another number call or countdown sound can mask them.
        if (PartyGamesAudio.isAnnouncementPlaying() && mode != Mode.AMERICAN_75) return;
        if (PartyGamesRelayClient.isConnected() && !PartyGamesRelayClient.isHost()) return;
        if (PartyGamesRelayClient.isConnected() && PartyGamesRelayClient.isHost() && ++relaySyncTicks >= 20) {
            relaySyncTicks = 0;
            PartyGamesRelayClient.publishState();
        }
        if (!active || won) return;
        // A complete call cycle is a hard end condition. Without this guard the
        // host simply stopped calling at 90/75/etc. and left the game active forever.
        if (called.size() >= maximumCalls()) {
            if (!roundClaimed) finishGame();
            return;
        }
        if (countdownTicks > 0) {
            int second = (countdownTicks + 19) / 20;
            if (second != lastCountdownSecond) {
                lastCountdownSecond = second;
                PartyGamesAudio.playCountdown(second);
            }
            countdownTicks--;
            if (countdownTicks == 0) {
                PartyGamesAudio.playGo();
                autoCallTicks = mode == Mode.AMERICAN_75 ? 0 : FIRST_CALL_INTERVAL_TICKS;
            }
            return;
        }
        autoCallTicks++;
        if (autoCallTicks >= nextCallInterval()) {
            autoCallTicks = 0;
            int number = drawNext();
            if (number > 0) {
                PartyGamesAudio.playNumber(mode, number);
                int missedIndex = called.size() - 5;
                if (missedIndex >= 0) {
                    int missed = called.get(missedIndex);
                    if (hasUnmarkedCardNumber(missed) && growledMisses.add(missed)
                        && !CosmeticProfile.equipped().isBlank()) {
                        PartyGamesAudio.playPetAngry();
                    }
                }
            }
        }
    }

    private static String britishCall(int number) {
        return switch (number) {
            case 1 -> "Number one, Kelly's eye";
            case 2 -> "Number two, one little duck";
            case 7 -> "Number seven, lucky seven";
            case 11 -> "Number eleven, legs eleven";
            case 22 -> "Number twenty two, two little ducks";
            case 33 -> "Number thirty three, all the threes";
            case 44 -> "Number forty four, all the fours";
            case 55 -> "Number fifty five, all the fives";
            case 66 -> "Number sixty six, clickety click";
            case 77 -> "Number seventy seven, sunset strip";
            case 88 -> "Number eighty eight, two fat ladies";
            case 90 -> "Number ninety, top of the shop";
            default -> "Number " + number;
        };
    }

    private static boolean hasUnmarkedCardNumber(int number) {
        for (int ticket = 0; ticket < Math.min(ticketCount(), cards.length); ticket++) {
            if (cards[ticket] == null || markedCards[ticket] == null) continue;
            for (int row = 0; row < Math.min(rows(), Math.min(cards[ticket].length, markedCards[ticket].length)); row++) {
                if (cards[ticket][row] == null || markedCards[ticket][row] == null) continue;
                int columns = Math.min(columns(), Math.min(cards[ticket][row].length, markedCards[ticket][row].length));
                for (int col = 0; col < columns; col++) {
                    if (cards[ticket][row][col] == number && !markedCards[ticket][row][col]) return true;
                }
            }
        }
        return false;
    }

    public static boolean countdownActive() { return countdownTicks > 0; }
    public static String countdownLabel() { return Integer.toString((countdownTicks + 19) / 20); }

    public static int nextCallInterval() { return mode == Mode.AMERICAN_75 ? 240 : called.isEmpty() ? FIRST_CALL_INTERVAL_TICKS : AUTO_CALL_INTERVAL_TICKS; }
    public static float callTimerProgress() { return Math.max(0.0F, 1.0F - autoCallTicks / (float) nextCallInterval()); }
    public static int ticksUntilNextCall() { return Math.max(0, nextCallInterval() - autoCallTicks); }
    public static int maximumCalls() { return mode == Mode.BRITISH_90 ? 90 : mode == Mode.AMERICAN_75 ? 75 : mode == Mode.IMAGE_5X5 ? imageTheme.imageCount() : 80; }
    public static int ticketCount() { return mode == Mode.BRITISH_90 ? 3 : 1; }
    public static int rows() { return mode == Mode.BRITISH_90 ? 3 : mode == Mode.ARCADE_4X4 ? 4 : 5; }
    public static int columns() { return mode == Mode.BRITISH_90 ? 9 : mode == Mode.ARCADE_4X4 ? 4 : 5; }
    public static String modeName() {
        return switch (mode) {
            case BRITISH_90 -> "British 90-ball • 3 tickets";
            case AMERICAN_75 -> "American 75-ball";
            case IMAGE_5X5 -> "Image Bingo • " + imageTheme.displayName();
            case ARCADE_4X4 -> "PUPPET BINGO • 4×4";
        };
    }
}
