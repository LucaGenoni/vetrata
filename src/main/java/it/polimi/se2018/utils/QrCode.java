package it.polimi.se2018.utils;

import java.nio.charset.StandardCharsets;
import java.util.stream.IntStream;

/**
 * A QR code for a short text, like an address: bytes, versions from 1 to 6, correction M.
 * With these versions all the blocks of data have the same length.
 */
public final class QrCode {
    /** Light squares that must stay around the code. */
    public static final int MARGIN = 4;

    // by version, from 1
    private static final int[] DATA_BYTES = {0, 16, 28, 44, 64, 86, 108};
    private static final int[] CHECK_BYTES = {0, 10, 16, 26, 18, 24, 16};
    private static final int[] BLOCKS = {0, 1, 1, 1, 2, 2, 4};
    private static final int BYTE_MODE = 4;
    private static final int MASKS = 8;
    private static final int FINDER = 4;

    private final int size;
    private final boolean[][] dark;  // rows, then columns
    private final boolean[][] fixed; // what does not hold data

    /**
     * @throws IllegalArgumentException if the text is too long, over 106 bytes.
     */
    public QrCode(String text) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        int version = IntStream.range(1, DATA_BYTES.length).filter(v -> bytes.length + 2 <= DATA_BYTES[v]).findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Text too long for a QR code"));
        size = version * 4 + 17;
        dark = new boolean[size][size];
        fixed = new boolean[size][size];
        drawFixedParts(version);
        drawData(withChecks(data(bytes, DATA_BYTES[version]), CHECK_BYTES[version], BLOCKS[version]));
        chooseMask();
    }

    public int getSize() {
        return size;
    }

    /**
     * @return false also outside of the code.
     */
    public boolean isDark(int x, int y) {
        return x >= 0 && y >= 0 && x < size && y < size && dark[y][x];
    }

    //------------------------------------------------------------------------------------------------------------------
    // DATA
    //------------------------------------------------------------------------------------------------------------------

    /**
     * The mode takes half a byte, so all the rest is shifted by half a byte.
     */
    private static int[] data(byte[] text, int length) {
        int[] data = new int[length];
        data[0] = BYTE_MODE << 4 | text.length >> 4;
        data[1] = (text.length & 0xF) << 4;
        for (int i = 0; i < text.length; i++) {
            data[i + 1] |= (text[i] & 0xFF) >> 4;
            data[i + 2] = (text[i] & 0xF) << 4;
        }
        for (int i = text.length + 2; i < length; i++) data[i] = (i - text.length) % 2 == 0 ? 0xEC : 0x11;
        return data;
    }

    /**
     * @return the bytes of the blocks, taken in turn from each one: first the data and then the checks.
     */
    private static int[] withChecks(int[] data, int checkBytes, int blocks) {
        int blockLength = data.length / blocks;
        int[] all = new int[data.length + checkBytes * blocks];
        int[] divisor = divisor(checkBytes);
        for (int block = 0; block < blocks; block++) {
            int[] rest = new int[checkBytes];
            for (int i = 0; i < blockLength; i++) {
                int value = data[block * blockLength + i];
                all[i * blocks + block] = value;
                divide(rest, value, divisor);
            }
            for (int i = 0; i < checkBytes; i++) all[data.length + i * blocks + block] = rest[i];
        }
        return all;
    }

    /**
     * One step of the division of Reed-Solomon.
     */
    private static void divide(int[] rest, int value, int[] divisor) {
        int factor = value ^ rest[0];
        System.arraycopy(rest, 1, rest, 0, rest.length - 1);
        rest[rest.length - 1] = 0;
        for (int i = 0; i < rest.length; i++) rest[i] ^= multiply(divisor[i], factor);
    }

    /**
     * @return the product of (x - 2^i) for each i under the degree, without the first coefficient, that is 1.
     */
    private static int[] divisor(int degree) {
        int[] divisor = new int[degree];
        divisor[degree - 1] = 1;
        int root = 1;
        for (int i = 0; i < degree; i++) {
            for (int j = 0; j < degree; j++)
                divisor[j] = multiply(divisor[j], root) ^ (j + 1 < degree ? divisor[j + 1] : 0);
            root = multiply(root, 2);
        }
        return divisor;
    }

    /**
     * Product in the field of 256 elements of the QR codes.
     */
    private static int multiply(int a, int b) {
        int product = 0;
        for (int bit = 7; bit >= 0; bit--) {
            product = product << 1 ^ (product >> 7) * 0x11D;
            product ^= (b >> bit & 1) * a;
        }
        return product;
    }

    //------------------------------------------------------------------------------------------------------------------
    // DRAWING
    //------------------------------------------------------------------------------------------------------------------

    private void drawFixedParts(int version) {
        for (int i = 0; i < size; i++) {
            fix(6, i, i % 2 == 0);
            fix(i, 6, i % 2 == 0);
        }
        drawSquare(3, 3, FINDER);
        drawSquare(size - 4, 3, FINDER);
        drawSquare(3, size - 4, FINDER);
        if (version > 1) drawSquare(size - 7, size - 7, 2);
        drawFormat(0); // takes its place
    }

    /**
     * Rings around a dark center: the finders, in three corners, end with a light one.
     */
    private void drawSquare(int centerX, int centerY, int radius) {
        for (int y = -radius; y <= radius; y++) {
            for (int x = -radius; x <= radius; x++) {
                int ring = Math.max(Math.abs(x), Math.abs(y));
                fix(centerX + x, centerY + y, radius == FINDER ? ring != 2 && ring != FINDER : ring != 1);
            }
        }
    }

    private void fix(int x, int y, boolean isDark) {
        if (x < 0 || y < 0 || x >= size || y >= size) return;
        dark[y][x] = isDark;
        fixed[y][x] = true;
    }

    /**
     * Writes twice the number of the mask. The bits of the correction M are 0.
     */
    private void drawFormat(int mask) {
        int rest = mask << 10;
        for (int bit = 12; bit >= 10; bit--) if ((rest >> bit & 1) == 1) rest ^= 0x537 << bit - 10;
        int bits = (mask << 10 | rest) ^ 0x5412;
        for (int i = 0; i < 15; i++) {
            boolean isDark = (bits >> i & 1) == 1;
            if (i < 8) {
                fix(8, i < 6 ? i : i + 1, isDark);
                fix(size - 1 - i, 8, isDark);
            } else {
                fix(i == 8 ? 7 : 14 - i, 8, isDark);
                fix(8, size - 15 + i, isDark);
            }
        }
        fix(8, size - 8, true);
    }

    /**
     * The data go up and down in columns two squares wide, from the right. The line at 6 is not counted.
     */
    private void drawData(int[] bytes) {
        int bit = 0;
        boolean up = false;
        for (int right = size - 1; right > 0; right -= right == 8 ? 3 : 2) {
            up = !up;
            for (int step = 0; step < size; step++) {
                int y = up ? size - 1 - step : step;
                for (int x = right; x > right - 2; x--) {
                    if (fixed[y][x]) continue;
                    if (bit < bytes.length * 8) dark[y][x] = (bytes[bit / 8] >> 7 - bit % 8 & 1) == 1;
                    bit++;
                }
            }
        }
    }

    //------------------------------------------------------------------------------------------------------------------
    // MASK
    //------------------------------------------------------------------------------------------------------------------

    /**
     * The mask that makes the code easier to read for a camera.
     */
    private void chooseMask() {
        int best = 0;
        int bestPenalty = Integer.MAX_VALUE;
        for (int mask = 0; mask < MASKS; mask++) {
            applyMask(mask);
            int penalty = penalty();
            if (penalty < bestPenalty) {
                best = mask;
                bestPenalty = penalty;
            }
            applyMask(mask); // the second time removes it
        }
        applyMask(best);
    }

    private void applyMask(int mask) {
        drawFormat(mask);
        for (int y = 0; y < size; y++)
            for (int x = 0; x < size; x++) if (!fixed[y][x]) dark[y][x] ^= isInverted(mask, x, y);
    }

    private static boolean isInverted(int mask, int x, int y) {
        int product = x * y;
        return 0 == switch (mask) {
            case 0 -> (x + y) % 2;
            case 1 -> y % 2;
            case 2 -> x % 3;
            case 3 -> (x + y) % 3;
            case 4 -> (x / 3 + y / 2) % 2;
            case 5 -> product % 2 + product % 3;
            case 6 -> (product % 2 + product % 3) % 2;
            default -> ((x + y) % 2 + product % 3) % 2;
        };
    }

    private int penalty() {
        int penalty = 0;
        int darkSquares = 0;
        for (int i = 0; i < size; i++) {
            StringBuilder row = new StringBuilder();
            StringBuilder column = new StringBuilder();
            for (int j = 0; j < size; j++) {
                row.append(dark[i][j] ? '1' : '0');
                column.append(dark[j][i] ? '1' : '0');
                if (dark[i][j]) darkSquares++;
                if (i > 0 && j > 0 && isOneColor(i, j)) penalty += 3;
            }
            penalty += linePenalty(row.toString()) + linePenalty(column.toString());
        }
        return penalty + 10 * (Math.abs(darkSquares * 20 - size * size * 10) / (size * size));
    }

    private boolean isOneColor(int row, int column) {
        boolean color = dark[row][column];
        return dark[row - 1][column] == color && dark[row][column - 1] == color && dark[row - 1][column - 1] == color;
    }

    /**
     * Penalty for the long runs of one color and for what looks like a corner of the code.
     */
    private static int linePenalty(String line) {
        int penalty = 0;
        int run = 0;
        for (int i = 0; i < line.length(); i++) {
            run = i > 0 && line.charAt(i) == line.charAt(i - 1) ? run + 1 : 1;
            if (run == 5) penalty += 3;
            else if (run > 5) penalty++;
            if (line.startsWith("10111010000", i) || line.startsWith("00001011101", i)) penalty += 40;
        }
        return penalty;
    }
}
