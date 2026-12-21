package uk.bendiebuildstudios.partygames;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

public final class PartyGamesGameState {
    public enum Mode { BRITISH_90, AMERICAN_75, IMAGE_5X5 }

    private static final Random RANDOM = new Random();
    public static Mode mode = Mode.BRITISH_90;
    public static int[][] card = new int[5][9];
    public static boolean[][] marked = new boolean[5][9];
    public static final List<Integer> called = new ArrayList<>();
    public static boolean active = false;
    public static boolean won = false;
    public static int winTicks = 0;

    private PartyGamesGameState() {}

    public static void start(Mode selectedMode) {
        mode = selectedMode;
        called.clear();
        won = false;
        winTicks = 0;
        active = true;
        card = new int[5][9];
        marked = new boolean[5][9];
        if (mode == Mode.BRITISH_90) generateBritishCard();
        else if (mode == Mode.AMERICAN_75) generateAmericanCard();
        else generateImageCard();
    }

    private static void generateBritishCard() {
        // A standard 90-ball ticket: 3 rows, 9 columns, 15 numbers total.
        // Retry until each row has five cells and every column has one or two cells.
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
            for (int n = min; n <= max; n++) pool.add(n);
            Collections.shuffle(pool, RANDOM);
            List<Integer> rows = new ArrayList<>();
            for (int row = 0; row < 3; row++) if (occupied[row][col]) rows.add(row);
            rows.sort(Integer::compareTo);
            Collections.sort(pool);
            for (int i = 0; i < rows.size(); i++) card[rows.get(i)][col] = pool.get(i);
        }
    }

    private static void balanceBritishRows() {
        int[] rowCounts = new int[3];
        for (int r = 0; r < 3; r++)
            for (int c = 0; c < 9; c++) if (card[r][c] != 0) rowCounts[r]++;
        for (int target = 0; target < 3; target++) {
            while (rowCounts[target] < 5) {
                boolean moved = false;
                for (int source = 0; source < 3 && !moved; source++) {
                    if (rowCounts[source] <= 5) continue;
                    for (int col = 0; col < 9; col++) {
                        if (card[source][col] != 0 && card[target][col] == 0) {
                            card[target][col] = card[source][col];
                            card[source][col] = 0;
                            rowCounts[target]++;
                            rowCounts[source]--;
                            moved = true;
                            break;
                        }
                    }
                }
                if (!moved) break;
            }
        }
    }

    private static void generateAmericanCard() {
        int[][] ranges = {{1,15},{16,30},{31,45},{46,60},{61,75}};
        for (int col = 0; col < 5; col++) {
            List<Integer> pool = new ArrayList<>();
            for (int n = ranges[col][0]; n <= ranges[col][1]; n++) pool.add(n);
            Collections.shuffle(pool, RANDOM);
            for (int row = 0; row < 5; row++) {
                if (row == 2 && col == 2) {
                    card[row][col] = 0;
                    marked[row][col] = true;
                } else {
                    card[row][col] = pool.get(row < 2 ? row : row - 1);
                }
            }
        }
    }

    private static void generateImageCard() {
        List<Integer> tiles = new ArrayList<>();
        for (int i = 1; i <= 25; i++) tiles.add(i);
        Collections.shuffle(tiles, RANDOM);
        for (int i = 0; i < 25; i++) card[i / 5][i % 5] = tiles.get(i);
    }

    public static int drawNext() {
        if (!active || won) return -1;
        int max = mode == Mode.BRITISH_90 ? 90 : mode == Mode.AMERICAN_75 ? 75 : 25;
        if (called.size() >= max) return -1;
        int number;
        do { number = RANDOM.nextInt(max) + 1; } while (called.contains(number));
        called.add(number);
        for (int r = 0; r < 5; r++)
            for (int c = 0; c < 9; c++)
                if (card[r][c] == number) marked[r][c] = true;
        return number;
    }

    public static boolean hasWinningLine() {
        int rows = mode == Mode.BRITISH_90 ? 3 : 5;
        int cols = mode == Mode.BRITISH_90 ? 9 : 5;
        if (mode == Mode.BRITISH_90) {
            for (int r = 0; r < 3; r++) {
                boolean complete = true;
                for (int c = 0; c < 9; c++)
                    if (card[r][c] != 0 && !marked[r][c]) complete = false;
                if (complete) return true;
            }
            return false;
        }
        for (int r = 0; r < rows; r++) {
            boolean complete = true;
            for (int c = 0; c < cols; c++) if (!marked[r][c]) complete = false;
            if (complete) return true;
        }
        for (int c = 0; c < cols; c++) {
            boolean complete = true;
            for (int r = 0; r < rows; r++) if (!marked[r][c]) complete = false;
            if (complete) return true;
        }
        boolean diagonalA = true, diagonalB = true;
        for (int i = 0; i < 5; i++) {
            if (!marked[i][i]) diagonalA = false;
            if (!marked[i][4 - i]) diagonalB = false;
        }
        return diagonalA || diagonalB;
    }

    public static boolean claimBingo() {
        if (active && !won && hasWinningLine()) {
            won = true;
            winTicks = 20 * 8;
            return true;
        }
        return false;
    }

    public static void tick() {
        if (winTicks > 0) winTicks--;
    }

    public static int maximumCalls() {
        return mode == Mode.BRITISH_90 ? 90 : mode == Mode.AMERICAN_75 ? 75 : 25;
    }

    public static int rows() { return mode == Mode.BRITISH_90 ? 3 : 5; }
    public static int columns() { return mode == Mode.BRITISH_90 ? 9 : 5; }
    public static String modeName() {
        return switch (mode) {
            case BRITISH_90 -> "British 90-ball";
            case AMERICAN_75 -> "American 75-ball";
            case IMAGE_5X5 -> "Image Bingo • 5×5";
        };
    }
}
