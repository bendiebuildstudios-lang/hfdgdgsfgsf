package uk.bendiebuildstudios.partygames;

import java.util.Random;

/** Seven alternative recordings for a single Deadpool Bingo tile. */
final class DeadpoolCall {
    static final int RECORDING_COUNT = 7;

    private DeadpoolCall() {}

    static int pick(Random random) {
        return 1 + random.nextInt(RECORDING_COUNT);
    }

    static int validRecording(int recording) {
        return recording >= 1 && recording <= RECORDING_COUNT ? recording : 2;
    }

    static String soundPath(int recording) {
        return "bingo/image/marvel/deadpool/" + validRecording(recording);
    }

    static boolean greenBeforeCall(int recording, boolean called) {
        return validRecording(recording) == 1 && !called;
    }

    static int next(int recording) {
        return validRecording(recording) % RECORDING_COUNT + 1;
    }
}
