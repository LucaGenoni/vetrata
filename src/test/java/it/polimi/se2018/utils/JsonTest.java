package it.polimi.se2018.utils;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.StringReader;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

class JsonTest {

    @Test
    void readsEveryKindOfValue() throws Exception {
        String text = " {\"b\" : [1, -20,0, 1.5,2e3 , true,false,null, {}, []],\n\t\"a\":\"x\\n\\\"\\\\\\/\\u00e8\\u0041è🎲\"} \r\n";
        Map<?, ?> read = (Map<?, ?>) Json.parse(text);
        assertEquals(Arrays.asList(1L, -20L, 0L, 1.5, 2000.0, true, false, null, Map.of(), List.of()), read.get("b"));
        assertEquals("x\n\"\\/èAè🎲", read.get("a"));
        assertEquals(List.of("b", "a"), List.copyOf(read.keySet()));
        assertEquals(read, Json.parse(new StringReader(text)));
        assertEquals("a", Json.parse("\"a\""));
        assertNull(Json.parse("null"));
        assertEquals(Long.MIN_VALUE, Json.parse("-9223372036854775808"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", " ", "{", "[", "[1", "[1,", "[1,]", "[,]", "{\"a\"}", "{\"a\":}", "{\"a\":1,}", "{a:1}", "{'a':1}", "{1:2}",
            "\"", "\"a", "\"\\x\"", "\"\\u12\"", "\"\\u12g4\"", "\"\n\"", "01", "-", "+1", "1.", ".5", "1e", "1e+", "--1", "NaN", "Infinity", "tru",
            "nul", "1 2", "{} x", "[1] [2]", "9223372036854775808", "// a\n1", "\u0000", "]", "}"})
    void refusesWhatIsNotJson(String text) {
        assertThrows(Json.JsonException.class, () -> Json.parse(text));
    }

    @Test
    void refusesWhatIsTooDeep() {
        assertNotNull(Json.parse("[".repeat(50) + "]".repeat(50)));
        for (String open : new String[]{"[", "{\"a\":"}) assertThrows(Json.JsonException.class, () -> Json.parse(open.repeat(100_000)));
    }

    /** Whatever arrives, either it is read or it is refused in the known way. */
    @Test
    void neverFailsInAnotherWay() {
        Random random = new Random(1);
        String pieces = "{}[]\",:\\u01eE+-.tfn alr\u0000é";
        String good = "{\"t\":\"action\",\"action\":{\"type\":\"answer\",\"info\":[1,-2.5e3],\"x\":null,\"y\":\"\\u00e8\"}}";
        for (int i = 0; i < 200_000; i++) {
            StringBuilder text = new StringBuilder(good);
            for (int change = 0; change <= random.nextInt(4); change++) {
                int at = random.nextInt(text.length());
                if (random.nextBoolean()) text.setCharAt(at, pieces.charAt(random.nextInt(pieces.length())));
                else text.delete(at, Math.min(text.length(), at + 1 + random.nextInt(5)));
                if (text.isEmpty()) text.append(' ');
            }
            try {
                Json.parse(text.toString());
            } catch (Json.JsonException _) {
                // refused
            }
        }
    }
}
