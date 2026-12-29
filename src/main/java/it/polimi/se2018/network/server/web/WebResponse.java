package it.polimi.se2018.network.server.web;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;

/**
 * An answer after which the connection is closed.
 *
 * @param status code and name, for example "200 OK".
 */
record WebResponse(String status, String type, byte[] body) {

    static WebResponse text(String status, String text) {
        return new WebResponse(status, "text/plain; charset=utf-8", text.getBytes(StandardCharsets.UTF_8));
    }

    static WebResponse json(String json) {
        return new WebResponse("200 OK", "application/json; charset=utf-8", json.getBytes(StandardCharsets.UTF_8));
    }

    /**
     * @param withBody false to answer to a HEAD.
     */
    void write(OutputStream output, boolean withBody) throws IOException {
        ByteArrayOutputStream answer = new ByteArrayOutputStream(body.length + 512);
        answer.writeBytes(("HTTP/1.1 " + status + "\r\n"
                + "Content-Type: " + type + "\r\n"
                + "Content-Length: " + body.length + "\r\n"
                + "Cache-Control: no-cache\r\n"
                + "X-Content-Type-Options: nosniff\r\n"
                + "X-Frame-Options: DENY\r\n"
                + "Referrer-Policy: no-referrer\r\n"
                + "Connection: close\r\n\r\n").getBytes(StandardCharsets.US_ASCII));
        if (withBody) answer.writeBytes(body);
        answer.writeTo(output);
        output.flush();
    }
}
