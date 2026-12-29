package it.polimi.se2018.view.cli;

import it.polimi.se2018.utils.QrCode;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class TestCliQrCode {

    @Test
    void everySquareIsInItsHalfOfACharacter() {
        QrCode code = new QrCode("http://192.168.1.23:8080");
        String[] rows = CliQrCode.draw(code).split("\n");
        for (int y = 0; y < 2 * rows.length; y++) {
            for (int x = 0; x < rows[0].length(); x++) {
                String darkHere = y % 2 == 0 ? "▀█" : "▄█";
                boolean dark = darkHere.indexOf(rows[y / 2].charAt(x)) >= 0;
                assertEquals(code.isDark(x - QrCode.MARGIN, y - QrCode.MARGIN), dark, x + ", " + y);
            }
        }
    }
}
