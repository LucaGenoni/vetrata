// The way round for two devices that cannot reach each other directly: an encrypted channel through the MQTT brokers.
// It has the same face as an RTCDataChannel. Brokers may lose or repeat a message: here every piece is numbered,
// confirmed by the other side and sent again if needed.
// The brokers are of everybody, so the messages are few and small: compressed, on one broker only, with the
// confirmations inside the answers.

import { connectBroker } from "./mqtt.mjs";

const PIECE = 6000; // bytes
const WINDOW = 16; // pieces sent and not yet confirmed
const MAX_QUEUE = 400;
const MAX_TEXT = 256 * 1024; // bytes, when it is not compressed any more
const WORTH_IT = 100; // bytes: shorter texts do not get smaller
const TICK = 500;
const AGAIN = 1500;
const LONGEST_AGAIN = 6000;
const ACK_DELAY = 200;

// The first byte of a message tells what is in it. Then come the last piece received and, if there is one, the piece.
const HAS_PIECE = 1;
const HAS_MORE = 2;
const IS_COMPRESSED = 4;
const CAN_EXPAND = 8;

const canCompress = typeof CompressionStream === "function" && typeof DecompressionStream === "function";
const utf8 = new TextEncoder();

async function through(stream, bytes, limit = Infinity) {
  const reader = new Blob([bytes]).stream().pipeThrough(stream).getReader();
  const parts = [];
  let length = 0;
  for (let next; !(next = await reader.read()).done; ) {
    parts.push(next.value);
    if ((length += next.value.length) > limit) {
      reader.cancel().catch(() => {});
      throw new Error("too long");
    }
  }
  return join(parts);
}

function join(parts) {
  const all = new Uint8Array(parts.reduce((sum, part) => sum + part.length, 0));
  let at = 0;
  for (const part of parts) {
    all.set(part, at);
    at += part.length;
  }
  return all;
}

/** Four bytes for a number. */
const number = (value) => [value >>> 24, (value >>> 16) & 255, (value >>> 8) & 255, value & 255];
const readNumber = (bytes, at) => ((bytes[at] << 24) | (bytes[at + 1] << 16) | (bytes[at + 2] << 8) | bytes[at + 3]) >>> 0;

export class RelayChannel {
  readyState = "connecting";
  onopen = null;
  onmessage = null; // also with "q", that says only that the other side is there
  onclose = null;

  #envelope;
  #to;
  #from;
  #brokers;
  #best = null; // the broker of the last message received: the other side is there
  #queue = []; // { n, flags, data, sent, wait }, the first ones may be already sent
  #flying = 0; // how many pieces of the queue were sent
  #number = 0; // of the last piece queued here
  #heard = 0; // of the last piece received in order
  #early = new Map(); // pieces that arrived before one that was lost
  #parts = [];
  #expands = false; // the other side can read compressed texts
  #lastSent = 0;
  #packing = Promise.resolve();
  #sending = Promise.resolve();
  #reading = Promise.resolve();
  #ack = null;
  #tick;

  /** @param envelope known only to these two devices. The guest speaks first. */
  constructor(urls, envelope, isHost) {
    this.#envelope = envelope;
    this.#to = isHost ? envelope.toGuest : envelope.toHost;
    this.#from = isHost ? envelope.toHost : envelope.toGuest;
    this.#brokers = urls.map((url) => {
      const broker = connectBroker(url, this.#from, {
        onMessage: (bytes) => {
          this.#reading = this.#reading.then(() => this.#receive(bytes, broker)).catch(() => {});
        },
        onUp: () => this.#repeat(true),
      });
      return broker;
    });
    this.#tick = setInterval(() => this.#repeat(), TICK);
    if (!isHost) this.#push(0, new Uint8Array(0));
  }

  send(text) {
    if (this.readyState !== "open") throw new Error("the relay is not open");
    this.#packing = this.#packing
      .then(async () => {
        let bytes = utf8.encode(text);
        let flags = 0;
        if (this.#expands && canCompress && bytes.length > WORTH_IT) {
          const small = await through(new CompressionStream("deflate-raw"), bytes);
          if (small.length < bytes.length) [bytes, flags] = [small, IS_COMPRESSED];
        }
        for (let at = 0; at < bytes.length; at += PIECE) {
          this.#push(flags | (at + PIECE < bytes.length ? HAS_MORE : 0), bytes.subarray(at, at + PIECE));
        }
      })
      .catch(() => this.close());
  }

  /** Says that this side is there, unless it has just said something else. */
  beat(every) {
    if (Date.now() - this.#lastSent >= every / 2) this.#publish(null);
  }

  close() {
    if (this.readyState === "closed") return;
    this.readyState = "closed";
    clearInterval(this.#tick);
    clearTimeout(this.#ack);
    this.#brokers.forEach((broker) => broker.close());
    this.onclose?.();
  }

  /** Looks at the brokers at once, after a sleep of the page. */
  check() {
    this.#brokers.forEach((broker) => broker.check());
  }

  #push(flags, data) {
    if (this.readyState === "closed") return;
    if (this.#queue.length >= MAX_QUEUE) {
      this.close();
      return;
    }
    this.#queue.push({ n: ++this.#number, flags: flags | HAS_PIECE, data, sent: 0, wait: AGAIN });
    this.#fill();
  }

  #fill() {
    while (this.#flying < Math.min(WINDOW, this.#queue.length)) this.#publish(this.#queue[this.#flying++]);
  }

  /** Nobody confirmed these pieces: now on all the brokers, and each time after a longer wait. */
  #repeat(now = false) {
    for (const piece of this.#queue.slice(0, this.#flying)) {
      if (!now && Date.now() - piece.sent < piece.wait) continue;
      piece.wait = Math.min(LONGEST_AGAIN, piece.wait * 1.5);
      this.#publish(piece, true);
    }
  }

  /** One at a time: the encryption must not change the order. */
  #publish(piece, everywhere = false) {
    this.#lastSent = Date.now();
    if (piece) piece.sent = this.#lastSent;
    this.#sending = this.#sending
      .then(async () => {
        clearTimeout(this.#ack); // it goes with this message
        this.#ack = null;
        const flags = (piece?.flags ?? 0) | (canCompress ? CAN_EXPAND : 0);
        const head = [flags, ...number(this.#heard), ...(piece ? number(piece.n) : [])];
        const sealed = await this.#envelope.sealBytes(this.#to, join([new Uint8Array(head), piece?.data ?? new Uint8Array(0)]));
        const brokers = !everywhere && this.#best?.up ? [this.#best] : this.#brokers;
        for (const broker of brokers) broker.publish(this.#to, sealed);
      })
      .catch(() => {});
  }

  async #receive(bytes, broker) {
    const message = await this.#envelope.openBytes(this.#from, bytes);
    if (!message || message.length < 5 || this.readyState === "closed") return;
    this.#best = broker;
    const flags = message[0];
    this.#expands = (flags & CAN_EXPAND) !== 0;
    this.#confirm(readNumber(message, 1));
    this.onmessage?.({ data: "q" });
    if (!(flags & HAS_PIECE) || message.length < 9) return;
    // Also for a repeated piece: the first confirmation may be lost.
    this.#ack ??= setTimeout(() => this.#publish(null), ACK_DELAY);
    const n = readNumber(message, 5);
    if (n <= this.#heard || n > this.#heard + WINDOW) return;
    this.#early.set(n, { flags, data: message.subarray(9) });
    for (let next; (next = this.#early.get(this.#heard + 1)); ) {
      this.#early.delete(++this.#heard);
      this.#open();
      await this.#read(next);
    }
  }

  async #read({ flags, data }) {
    this.#parts.push(data);
    if (this.#parts.length * PIECE > MAX_TEXT) {
      this.close();
      return;
    }
    if (flags & HAS_MORE) return;
    let all = join(this.#parts);
    this.#parts = [];
    if (flags & IS_COMPRESSED) {
      try {
        all = await through(new DecompressionStream("deflate-raw"), all, MAX_TEXT);
      } catch {
        this.close(); // damaged on purpose, or too long
        return;
      }
    }
    if (all.length) this.onmessage?.({ data: new TextDecoder().decode(all) });
  }

  #confirm(upTo) {
    if (upTo > this.#number) return;
    while (this.#flying > 0 && this.#queue[0].n <= upTo) {
      this.#queue.shift();
      this.#flying--;
      this.#open();
    }
    this.#fill();
  }

  #open() {
    if (this.readyState !== "connecting") return;
    this.readyState = "open";
    this.onopen?.();
  }
}
