package it.polimi.se2018.web;

import java.util.Random;

/**
 * The luck of a game that can be played again: the same seed always gives the same dice. The numbers come from ChaCha20
 * (RFC 8439), because with the generator of Java who sees some dice could find out the next ones.
 */
public class SeededRandom extends Random {
    static final int SEED_LENGTH = 64;

    private static final int ROUNDS = 10;
    private static final int[] CONSTANTS = {0x61707865, 0x3320646e, 0x79622d32, 0x6b206574};

    private final int[] input = new int[16];
    private final int[] block = new int[16];
    private int used = block.length;

    /**
     * @param seed 32 bytes in hexadecimal.
     */
    public SeededRandom(String seed) {
        this(seed, 0, new int[3]);
    }

    SeededRandom(String seed, int counter, int[] nonce) {
        if (seed.length() != SEED_LENGTH) throw new IllegalArgumentException("Wrong seed");
        System.arraycopy(CONSTANTS, 0, input, 0, 4);
        for (int i = 0; i < 8; i++) input[4 + i] = Integer.reverseBytes((int) Long.parseLong(seed.substring(i * 8, i * 8 + 8), 16));
        input[12] = counter;
        System.arraycopy(nonce, 0, input, 13, 3);
    }

    @Override
    protected int next(int bits) {
        return nextWord() >>> (Integer.SIZE - bits);
    }

    /**
     * Written here because it must be the same in every program that plays the game again, with any library.
     */
    @Override
    public int nextInt(int bound) {
        if (bound <= 0) throw new IllegalArgumentException("Wrong bound");
        int bits;
        int value;
        do {
            bits = next(Integer.SIZE - 1);
            value = bits % bound;
        } while (bits - value + (bound - 1) < 0);
        return value;
    }

    int nextWord() {
        if (used == block.length) fillBlock();
        return block[used++];
    }

    private void fillBlock() {
        System.arraycopy(input, 0, block, 0, block.length);
        for (int i = 0; i < ROUNDS; i++) {
            mix(0, 4, 8, 12);
            mix(1, 5, 9, 13);
            mix(2, 6, 10, 14);
            mix(3, 7, 11, 15);
            mix(0, 5, 10, 15);
            mix(1, 6, 11, 12);
            mix(2, 7, 8, 13);
            mix(3, 4, 9, 14);
        }
        for (int i = 0; i < block.length; i++) block[i] += input[i];
        input[12]++;
        used = 0;
    }

    private void mix(int a, int b, int c, int d) {
        half(a, b, d, 16);
        half(c, d, b, 12);
        half(a, b, d, 8);
        half(c, d, b, 7);
    }

    private void half(int sum, int added, int turned, int bits) {
        block[sum] += block[added];
        block[turned] = Integer.rotateLeft(block[turned] ^ block[sum], bits);
    }
}
