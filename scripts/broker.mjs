// A tiny MQTT broker over WebSocket for the tests: exact topics, QoS 0, nothing is stored.
import { createHash } from "node:crypto";
import { createServer } from "node:http";
import { readPackets } from "../docs/p2p/mqtt.mjs";

/** `log` receives every published message: it is what a real broker could read. */
export function startBroker(port, log = []) {
  const clients = new Set();
  const server = createServer((_, response) => response.writeHead(426).end());
  server.on("upgrade", (request, socket) => {
    const accept = createHash("sha1").update(request.headers["sec-websocket-key"] + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").digest("base64");
    socket.write(
      `HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: ${accept}\r\nSec-WebSocket-Protocol: mqtt\r\n\r\n`,
    );
    const client = { topics: new Set(), send: (bytes) => socket.write(frame(bytes)) };
    clients.add(client);
    let raw = Buffer.alloc(0);
    let stream = new Uint8Array(0);
    socket.on("data", (data) => {
      raw = Buffer.concat([raw, data]);
      for (let next; (next = unframe(raw)); ) {
        raw = raw.subarray(next.end);
        if (next.opcode === 8) return socket.end();
        const { packets, rest } = readPackets(Buffer.concat([stream, next.payload]));
        stream = rest;
        packets.forEach(({ header, body }) => handle(client, header, body));
      }
    });
    socket.on("close", () => clients.delete(client));
    socket.on("error", () => {});
  });

  function handle(client, header, body) {
    const type = header >> 4;
    const text = (at) => Buffer.from(body.subarray(at + 2, at + 2 + body[at] * 256 + body[at + 1])).toString();
    if (type === 1) client.send([0x20, 2, 0, 0]);
    else if (type === 8) {
      client.topics.add(text(2));
      client.send([0x90, 3, body[0], body[1], 0]);
    } else if (type === 3) publish(text(0), body.slice(2 + Buffer.byteLength(text(0))));
    else if (type === 12) client.send([0xd0, 0]);
  }

  function publish(topic, payload) {
    log.push({ topic, payload: Buffer.from(payload) });
    const name = Buffer.from(topic);
    const body = [name.length >> 8, name.length & 255, ...name, ...payload];
    const length = body.length > 127 ? [(body.length & 127) | 128, body.length >> 7] : [body.length];
    for (const client of clients) if (client.topics.has(topic)) client.send([0x30, ...length, ...body]);
  }

  server.listen(port, "127.0.0.1");
  return {
    log,
    clients,
    publish,
    raw: (bytes) => clients.forEach((client) => client.send(bytes)),
    close: () => {
      server.close();
      server.closeAllConnections();
    },
  };
}

function frame(bytes) {
  const size = bytes.length;
  return Buffer.from([0x82, ...(size > 125 ? [126, size >> 8, size & 255] : [size]), ...bytes]);
}

function unframe(raw) {
  if (raw.length < 6) return null;
  let size = raw[1] & 127;
  let at = 2;
  if (size === 126) [size, at] = [raw.readUInt16BE(2), 4];
  if (raw.length < at + 4 + size) return null;
  const mask = raw.subarray(at, at + 4);
  const payload = raw.subarray(at + 4, at + 4 + size).map((byte, i) => byte ^ mask[i & 3]);
  return { opcode: raw[0] & 15, payload, end: at + 4 + size };
}
