package it.polimi.se2018.utils;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The code is compared with one read by a true decoder: scripts/qr-java-test.py does it for all the versions.
 */
class QrCodeTest {
    private static final String ADDRESS = """
            #######..#..##..#.#######
            #.....#.#.##.#....#.....#
            #.###.#.#...#...#.#.###.#
            #.###.#.#.##.####.#.###.#
            #.###.#...#.#.#...#.###.#
            #.....#...#.##..#.#.....#
            #######.#.#.#.#.#.#######
            ........##..#.#..........
            #.....#.##.###.####..###.
            .#.###..#..###.###..####.
            .####.#####..#.#..##.#.##
            .###....#..#...##...##..#
            .....##..###..#.###.....#
            #..#.#.#..#.####.......#.
            #.###.##.##....#.#.#.#.##
            #..#....#...#.#.#...#.#.#
            #.....####..##..#####.#..
            ........#.....###...#.#..
            #######...#.###.#.#.##..#
            #.....#..#.#....#...#...#
            #.###.#..#.###.########..
            #.###.#..##.##....##.#.##
            #.###.#...#.#....#....#.#
            #.....#..##.#..##.###...#
            #######.####..###.#..#..#
            """;

    @Test
    void anAddressBecomesItsCode() {
        QrCode code = new QrCode("http://192.168.1.23:8080");
        StringBuilder rows = new StringBuilder();
        for (int y = 0; y < code.getSize(); y++) {
            for (int x = 0; x < code.getSize(); x++) rows.append(code.isDark(x, y) ? '#' : '.');
            rows.append('\n');
        }
        assertEquals(ADDRESS, rows.toString());
    }

    @Test
    void theSizeGrowsWithTheText() {
        assertEquals(21, new QrCode("").getSize());
        assertEquals(41, new QrCode("a".repeat(106)).getSize());
        assertThrows(IllegalArgumentException.class, () -> new QrCode("a".repeat(107)));
    }

    @Test
    void aroundThereIsNothing() {
        QrCode code = new QrCode("a");
        assertFalse(code.isDark(-1, 0) || code.isDark(0, -1) || code.isDark(21, 0) || code.isDark(0, 21));
    }
}
