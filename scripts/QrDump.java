import it.polimi.se2018.utils.QrCode;

import java.nio.charset.StandardCharsets;
import java.util.Scanner;

/**
 * Writes the QR code of each line of the input: the squares row by row, 1 for the dark ones.
 */
class QrDump {
    public static void main(String[] args) {
        Scanner lines = new Scanner(System.in, StandardCharsets.UTF_8);
        while (lines.hasNextLine()) {
            QrCode code = new QrCode(lines.nextLine());
            StringBuilder squares = new StringBuilder();
            for (int y = 0; y < code.getSize(); y++)
                for (int x = 0; x < code.getSize(); x++) squares.append(code.isDark(x, y) ? 1 : 0);
            System.out.println(squares);
        }
    }
}
