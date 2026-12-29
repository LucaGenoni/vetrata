// Minimal MQTT 3.1.1 client over WebSocket: one subscription, QoS 0, automatic reconnection.

import { note } from "./report.mjs";

const MAX_PACKET = 16 * 1024;
const CONNECT_TIMEOUT = 6000;
const PING_EVERY = 25000;
const PING_TIMEOUT = 8000;
const RETRY_DELAYS = [1000, 2000, 5000, 10000, 20000];

const utf8 = new TextEncoder();

function text(value) {
  const bytes = utf8.encode(value);
  return [bytes.length >> 8, bytes.length & 255, ...bytes];
}

function packet(header, body) {
  const length = [];
  let rest = body.length;
  do {
    length.push((rest & 127) | (rest > 127 ? 128 : 0));
    rest >>= 7;
  } while (rest > 0);
  return new Uint8Array([header, ...length, ...body]);
}

/**
 * Splits complete packets off the start of `bytes`.
 * Throws when a packet is malformed or too large.
 */
export function readPackets(bytes) {
  const packets = [];
  let start = 0;
  while (start + 2 <= bytes.length) {
    let length = 0;
    let at = start + 1;
    let shift = 0;
    let more = true;
    while (more && at < bytes.length) {
      if (shift > 21) throw new Error("bad packet length");
      length |= (bytes[at] & 127) << shift;
      more = bytes[at++] > 127;
      shift += 7;
    }
    if (length > MAX_PACKET) throw new Error("packet too large");
    if (more || at + length > bytes.length) break;
    packets.push({ header: bytes[start], body: bytes.subarray(at, at + length) });
    start = at + length;
  }
  return { packets, rest: bytes.slice(start) };
}

/** Stays subscribed to `topic` until close(). `onUp` and `onDown` follow the connection. */
export function connectBroker(url, topic, { onMessage, onUp = () => {}, onDown = () => {} }) {
  let socket = null;
  let up = false;
  let closed = false;
  let failures = 0;
  let connectTimer, pingTimer, pongTimer, retryTimer;

  function open() {
    clearTimeout(retryTimer);
    let pending = new Uint8Array(0);
    let current;
    try {
      current = socket = new WebSocket(url, "mqtt");
    } catch {
      queueMicrotask(drop);
      return;
    }
    current.binaryType = "arraybuffer";
    connectTimer = setTimeout(drop, CONNECT_TIMEOUT);
    current.onopen = () => {
      const id = "c" + Array.from(crypto.getRandomValues(new Uint8Array(10)), (b) => b.toString(16).padStart(2, "0")).join("");
      // Protocol level 4, clean session, keep alive 90 s.
      current.send(packet(0x10, [...text("MQTT"), 4, 2, 0, 90, ...text(id)]));
    };
    current.onmessage = ({ data }) => {
      if (current !== socket) return;
      try {
        if (!(data instanceof ArrayBuffer) || data.byteLength > 4 * MAX_PACKET) throw new Error("bad frame");
        const joined = new Uint8Array(pending.length + data.byteLength);
        joined.set(pending);
        joined.set(new Uint8Array(data), pending.length);
        const { packets, rest } = readPackets(joined);
        pending = rest;
        clearTimeout(pongTimer);
        packets.forEach(receive);
      } catch {
        drop();
      }
    };
    current.onclose = current.onerror = () => {
      if (current === socket) drop();
    };
  }

  function receive({ header, body }) {
    const type = header >> 4;
    if (type === 2) {
      if (body[1] !== 0) throw new Error("connection refused");
      socket.send(packet(0x82, [0, 1, ...text(topic), 0]));
    } else if (type === 9) {
      if (body[2] > 2) throw new Error("subscription refused");
      clearTimeout(connectTimer);
      up = true;
      note(`servizio ${new URL(url).hostname}: risponde`);
      failures = 0;
      pingTimer = setInterval(() => check(PING_TIMEOUT), PING_EVERY);
      onUp();
    } else if (type === 3) {
      const topicLength = (body[0] << 8) | body[1];
      const payloadAt = 2 + topicLength + (header & 6 ? 2 : 0);
      if (payloadAt < body.length) onMessage(body.slice(payloadAt));
    }
  }

  function drop() {
    clearTimeout(connectTimer);
    clearTimeout(pongTimer);
    clearInterval(pingTimer);
    clearTimeout(retryTimer);
    const old = socket;
    socket = null;
    up = false;
    try {
      old?.close();
    } catch {}
    if (closed) return;
    note(`servizio ${new URL(url).hostname}: non risponde`);
    const delay = RETRY_DELAYS[Math.min(failures++, RETRY_DELAYS.length - 1)];
    retryTimer = setTimeout(open, delay * (0.8 + Math.random() * 0.4));
    onDown();
  }

  /** Asks for a sign of life, or reconnects at once when the connection is already down. */
  function check(timeout = 4000) {
    if (closed) return;
    if (up) {
      clearTimeout(pongTimer);
      pongTimer = setTimeout(drop, timeout);
      try {
        socket.send(packet(0xc0, []));
      } catch {
        drop();
      }
    } else if (!socket) {
      failures = 0;
      open();
    }
  }

  open();
  return {
    get up() {
      return up;
    },
    check,
    publish(to, payload) {
      if (up && socket.readyState === WebSocket.OPEN) socket.send(packet(0x30, [...text(to), ...payload]));
    },
    close() {
      closed = true;
      if (up && socket.readyState === WebSocket.OPEN) socket.send(packet(0xe0, []));
      drop();
    },
  };
}
