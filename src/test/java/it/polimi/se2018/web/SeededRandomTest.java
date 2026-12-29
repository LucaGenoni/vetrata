package it.polimi.se2018.web;

import org.junit.jupiter.api.Test;

import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.*;

class SeededRandomTest {
    private static final String SEED = "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f";

    /** The example of RFC 8439, section 2.3.2. */
    @Test
    void theNumbersAreTheOnesOfChaCha20() {
        SeededRandom random = new SeededRandom(SEED, 1, new int[]{0x09000000, 0x4a000000, 0});
        int[] expected = {0xe4e7f110, 0x15593bd1, 0x1fdd0f50, 0xc47120a3, 0xc7f4d1c7, 0x0368c033, 0x9aaa2204, 0x4e6cd4c3,
                0x466482d2, 0x09aa9f07, 0x05d7c214, 0xa2028bd9, 0xd19c12b5, 0xb94e16de, 0xe883d0cb, 0x4e3c50a2};
        assertArrayEquals(expected, IntStream.range(0, 16).map(i -> random.nextWord()).toArray());
    }

    @Test
    void theSameSeedGivesTheSameDice() {
        assertArrayEquals(dice(SEED), dice(SEED));
        assertFalse(java.util.Arrays.equals(dice(SEED), dice(SEED.replace("1f", "1e"))));
    }

    @Test
    void everyFaceComesOutAsOften() {
        SeededRandom random = new SeededRandom(SEED);
        int[] times = new int[6];
        for (int i = 0; i < 60_000; i++) times[random.nextInt(6)]++;
        for (int count : times) assertEquals(10_000, count, 400);
    }

    @Test
    void aWrongSeedIsRefused() {
        assertThrows(IllegalArgumentException.class, () -> new SeededRandom("12"));
        assertThrows(IllegalArgumentException.class, () -> new SeededRandom("x".repeat(64)));
    }

    private static int[] dice(String seed) {
        SeededRandom random = new SeededRandom(seed);
        return IntStream.range(0, 100).map(i -> random.nextInt(6)).toArray();
    }
}
