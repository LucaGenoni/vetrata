package it.polimi.se2018.network.server.web;

import it.polimi.se2018.controller.GameTimes;
import it.polimi.se2018.network.server.Server;
import it.polimi.se2018.network.server.room.RoomSettings;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

import java.io.IOException;
import java.net.InetAddress;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

/**
 * The page and the protocol of the WebSocket, with right and wrong requests.
 */
class WebServerTest {
    private static final Duration NEVER = Duration.ofHours(1);
    private static final String HELLO = "{\"t\":\"hello\",\"name\":\"Zoè\",\"token\":\"0123456789abcdef\"}";

    private final Server server = new Server(new RoomSettings(4, NEVER, new GameTimes(NEVER, NEVER)));
    private final WebServer web = new WebServer(server, 0, "PC \"di\" Luca", "192.168.1.23");

    @BeforeEach
    void start() throws Exception {
        server.start(web);
    }

    @AfterEach
    void stop() {
        server.stopServer();
    }

    private String host() {
        return "127.0.0.1:" + web.getLocalPort();
    }

    private String answerTo(String request) throws IOException {
        try (RawBrowser browser = new RawBrowser(web.getLocalPort())) {
            browser.write(request);
            return browser.readAll();
        }
    }

    private String get(String path) throws IOException {
        return answerTo("GET " + path + " HTTP/1.1\r\nHost: " + host() + "\r\n\r\n");
    }

    private RawBrowser open() throws IOException {
        RawBrowser browser = new RawBrowser(web.getLocalPort());
        browser.write(RawBrowser.upgrade(host(), "http://" + host()));
        assertTrue(browser.readHead().startsWith("HTTP/1.1 101 "));
        return browser;
    }

    //------------------------------------------------------------------------------------------------------------------
    // PAGE
    //------------------------------------------------------------------------------------------------------------------

    @ParameterizedTest
    @CsvSource({"/probe/a.mjs, text/javascript", "/probe/a.wasm, application/wasm", "/probe/font-1.2.woff2?v=1, font/woff2",
            "/probe/a.svg, image/svg+xml"})
    void theFilesHaveTheirType(String path, String type) throws IOException {
        String answer = get(path);
        assertTrue(answer.startsWith("HTTP/1.1 200 "), answer);
        assertTrue(answer.contains("Content-Type: " + type), answer);
        assertTrue(answer.endsWith("\r\n\r\nprobe\n"), answer);
    }

    @ParameterizedTest
    @ValueSource(strings = {"/../configurations/connection_configuration.properties", "/probe/../../gui/style.css",
            "/probe/..%2f..%2fgui/style.css", "/%2e%2e/gui/style.css", "/probe/..\\..\\gui\\style.css", "//gui/style.css",
            "/gui/style.css", "/probe", "/probe/", "/probe/.hidden.json", "/probe/secret.txt", "/missing.html",
            "/it/polimi/se2018/VetrataLauncher.class", "/probe/a.mjs/../../../gui/style.css"})
    void nothingElseIsServed(String path) throws IOException {
        assertTrue(get(path).startsWith("HTTP/1.1 404 "), path);
    }

    @Test
    void onlyTheAwaitedPageGivesTheInvite() throws IOException {
        List<String> links = new ArrayList<>();
        String link = "https%3A%2F%2Fsite.example%2Fvetrata%2F%23s%3Dabc-_1";
        assertTrue(get("/invite/token/" + link).startsWith("HTTP/1.1 403 "));
        web.awaitInvite("token", links::add);
        assertTrue(get("/invite/other/" + link).startsWith("HTTP/1.1 403 "));
        assertTrue(get("/invite/token/javascript%3Aalert(1)").startsWith("HTTP/1.1 400 "));
        assertTrue(get("/invite/token/%zz").startsWith("HTTP/1.1 400 "));
        assertEquals(List.of(), links);
        assertTrue(get("/invite/token/" + link).startsWith("HTTP/1.1 200 "));
        assertTrue(get("/invite/token/" + link).startsWith("HTTP/1.1 403 "), "Only once");
        assertEquals(List.of("https://site.example/vetrata/#s=abc-_1"), links);
    }

    @Test
    void thePageKnowsWhereItIs() throws IOException {
        String answer = get("/server.json");
        assertTrue(answer.contains("application/json"));
        assertTrue(answer.contains("\"name\":\"PC \\\"di\\\" Luca\""), answer);
        assertTrue(answer.contains("\"url\":\"http://192.168.1.23:" + web.getLocalPort() + "/\""), answer);
        assertFalse(answer.contains("Access-Control"));
    }

    @ParameterizedTest
    @CsvSource({"localhost:1, 200", "192.168.1.23, 200", "[::1]:80, 200", "sito.example, 403", "127.0.0.1.sito.example:80, 403",
            "'', 403"})
    void theNameOfAnotherSiteIsRefused(String host, String status) throws IOException {
        String answer = answerTo("GET /server.json HTTP/1.1\r\nHost: " + host + "\r\n\r\n");
        assertTrue(answer.startsWith("HTTP/1.1 " + status), answer);
    }

    @ParameterizedTest
    @CsvSource({"POST / HTTP/1.1|Host: localhost, 405", "GET http://localhost/ HTTP/1.1|Host: localhost, 400", "ciao, 400",
            "GET / HTTP/1.1|Host: localhost|Host: sito.example, 400"})
    void wrongRequestsAreRefused(String request, String status) throws IOException {
        assertTrue(answerTo(request.replace("|", "\r\n") + "\r\n\r\n").startsWith("HTTP/1.1 " + status));
    }

    @Test
    void aRequestTooLongIsRefused() throws IOException {
        String answer = answerTo("GET /" + "a".repeat(8192 - "GET /".length()));
        assertTrue(answer.startsWith("HTTP/1.1 400 "), answer);
    }

    @Test
    void nobodyTakesAllTheConnections() throws Exception {
        ConnectionLimit limit = new ConnectionLimit(3, 2);
        InetAddress first = InetAddress.getByName("10.0.0.1");
        InetAddress second = InetAddress.getByName("10.0.0.2");
        assertTrue(limit.enter(first) && limit.enter(first));
        assertFalse(limit.enter(first));
        assertTrue(limit.enter(second));
        assertFalse(limit.enter(second));
        limit.leave(first);
        assertTrue(limit.enter(second));
    }

    //------------------------------------------------------------------------------------------------------------------
    // WEBSOCKET
    //------------------------------------------------------------------------------------------------------------------

    /**
     * The key and the answer are the example of RFC 6455.
     */
    @Test
    void theHandshakeIsTheOneOfTheStandard() throws IOException {
        try (RawBrowser browser = new RawBrowser(web.getLocalPort())) {
            browser.write(RawBrowser.upgrade(host(), "http://" + host()));
            assertTrue(browser.readHead().contains("Sec-WebSocket-Accept: s3pPLMBiTxaQ9kYGzzhZRbK+xOo=\r\n"));
        }
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(strings = {"http://sito.example", "null", "https://127.0.0.1", "http://localhost", "http://127.0.0.1:1"})
    void onlyThePageOfThisServerCanPlay(String origin) throws IOException {
        assertTrue(answerTo(RawBrowser.upgrade(host(), origin)).startsWith("HTTP/1.1 403 "));
    }

    @Test
    void aSiteWithTheAddressOfThisComputerCannotPlay() throws IOException {
        String site = "sito.example:" + web.getLocalPort();
        assertTrue(answerTo(RawBrowser.upgrade(site, "http://" + site)).startsWith("HTTP/1.1 403 "));
    }

    @Test
    void aMessageCanArriveInPiecesWithAPingInTheMiddle() throws IOException {
        byte[] hello = HELLO.getBytes(java.nio.charset.StandardCharsets.UTF_8);
        int half = HELLO.indexOf('è') + 1; // in the middle of a letter
        try (RawBrowser browser = open()) {
            browser.send(RawBrowser.FIRST_FRAGMENT, java.util.Arrays.copyOf(hello, half));
            browser.send(RawBrowser.PING, "eco");
            browser.send(RawBrowser.MIDDLE_FRAGMENT, "");
            browser.send(RawBrowser.LAST_FRAGMENT, java.util.Arrays.copyOfRange(hello, half, hello.length));
            RawBrowser.Frame pong = browser.read();
            assertEquals(RawBrowser.PONG, pong.first());
            assertEquals("eco", pong.text());
            assertEquals("welcome", type(browser.read()));
            RawBrowser.Frame view = browser.read();
            assertEquals("view", type(view));
            assertTrue(view.text().contains("Zoè"));
        }
    }

    private static String type(RawBrowser.Frame message) {
        return message.text().replaceFirst("(?s).*\"t\":\"(\\w+)\".*", "$1");
    }

    private void assertClosedWith(int code, byte[] frames) throws IOException {
        try (RawBrowser browser = open()) {
            browser.write(frames);
            RawBrowser.Frame answer = browser.read();
            assertEquals(RawBrowser.CLOSE, answer.first());
            assertEquals(code, answer.closeCode());
            assertEquals("", browser.readAll());
        }
    }

    private static byte[] bytes(int... values) {
        byte[] bytes = new byte[values.length];
        for (int i = 0; i < values.length; i++) bytes[i] = (byte) values[i];
        return bytes;
    }

    @Test
    void whoBreaksTheRulesIsClosed() throws IOException {
        assertClosedWith(1002, bytes(0x81, 2, 'h', 'i'));                  // no mask
        assertClosedWith(1002, bytes(0xC1, 0x80, 0, 0, 0, 0));             // unknown extension
        assertClosedWith(1002, bytes(0x80, 0x80, 0, 0, 0, 0));             // the end of nothing
        assertClosedWith(1002, bytes(0x01, 0x80, 0, 0, 0, 0, 0x81, 0x80, 0, 0, 0, 0)); // two messages together
        assertClosedWith(1002, bytes(0x09, 0x80, 0, 0, 0, 0));             // a ping in pieces
        assertClosedWith(1002, bytes(0x89, 0xFE, 0, 126));                 // a ping too long
        assertClosedWith(1002, bytes(0x83, 0x80, 0, 0, 0, 0));             // unknown type
        assertClosedWith(1003, bytes(0x82, 0x80, 0, 0, 0, 0));             // binary
        assertClosedWith(1007, bytes(0x81, 0x81, 0, 0, 0, 0, 0xFF));       // not UTF-8
        assertClosedWith(1009, bytes(0x81, 0xFE, 0x03, 0xE9));             // 1001 bytes
        assertClosedWith(1009, bytes(0x81, 0xFF, 0x7F, 255, 255, 255, 255, 255, 255, 255)); // 2^63 - 1 bytes
        assertClosedWith(1009, bytes(0x81, 0xFF, 0xFF, 255, 255, 255, 255, 255, 255, 255)); // negative
    }

    @Test
    void thePiecesTogetherHaveALimitToo() throws IOException {
        try (RawBrowser browser = open()) {
            browser.send(RawBrowser.FIRST_FRAGMENT, "a".repeat(600));
            browser.send(RawBrowser.LAST_FRAGMENT, "a".repeat(600));
            assertEquals(1009, browser.read().closeCode());
        }
    }

    @Test
    void theGoodbyeIsReturned() throws IOException {
        try (RawBrowser browser = open()) {
            browser.send(RawBrowser.CLOSE, bytes(0x03, 0xE8));
            assertEquals(1000, browser.read().closeCode());
            assertEquals("", browser.readAll());
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "ciao", "[", "[]", "null", "{}", "{\"t\":1}", "{\"t\":\"hello\"}", "{\"t\":99999999999999999999}",
            "{\"t\":\"hello\",\"name\":\"Ada\",\"token\":\"corto\"}", "{\"t\":\"hello\",\"name\":\"Ada\",\"token\":7}",
            "{\"t\":\"action\",\"action\":{\"type\":\"place\"}}", "{\"t\":\"action\"}"})
    void whatIsNotAMessageIsIgnored(String text) throws IOException {
        try (RawBrowser browser = open()) {
            browser.send(RawBrowser.TEXT, text);
            browser.send(RawBrowser.TEXT, HELLO);
            assertEquals("welcome", type(browser.read()));
        }
    }
}
