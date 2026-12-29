// The way round for two devices that cannot reach each other directly: an encrypted channel through the MQTT brokers.
// It has the same face as an RTCDataChannel. Brokers may lose or repeat a message: here every piece is numbered,
// confirmed by the other side and sent again if needed.

import { connectBroker } from "./mqtt.mjs";

const PIECE = 3000; // characters
const WINDOW = 16; // pieces sent and not yet confirmed
const MAX_QUEUE = 400;
const MAX_TEXT = 64 * 1024;
const AGAIN = 1500;

export class RelayChannel {
  readyState = "connecting";
  onopen = null;
  onmessage = null;
  onclose = null;

  #envelope;
  #to;
  #brokers;
  #queue = []; // { n, t, more }, the first ones may be already sent
  #flying = 0; // how many pieces of the queue were sent
  #number = 0; // of the last piece queued here
  #heard = 0; // of the last piece received in order
  #early = new Map(); // pieces that arrived before one that was lost
  #text = "";
  #sending = Promise.resolve();
  #reading = Promise.resolve();
  #ack = null;
  #again;

  /** @param envelope known only to these two devices. The guest speaks first. */
  constructor(urls, envelope, isHost) {
    this.#envelope = envelope;
    this.#to = isHost ? envelope.toGuest : envelope.toHost;
    const from = isHost ? envelope.toHost : envelope.toGuest;
    this.#brokers = urls.map((url) =>
      connectBroker(url, from, {
        onMessage: (bytes) => {
          this.#reading = this.#reading.then(() => this.#receive(bytes)).catch(() => {});
        },
        onUp: () => this.#repeat(),
      }),
    );
    this.#again = setInterval(() => this.#repeat(), AGAIN);
    if (!isHost) this.#push("", false);
  }

  send(text) {
    if (this.readyState !== "open") throw new Error("the relay is not open");
    for (let at = 0; at < text.length; at += PIECE) this.#push(text.slice(at, at + PIECE), at + PIECE < text.length);
  }

  close() {
    if (this.readyState === "closed") return;
    this.readyState = "closed";
    clearInterval(this.#again);
    clearTimeout(this.#ack);
    this.#brokers.forEach((broker) => broker.close());
    this.onclose?.();
  }

  /** Looks at the brokers at once, after a sleep of the page. */
  check() {
    this.#brokers.forEach((broker) => broker.check());
  }

  #push(t, more) {
    if (this.#queue.length >= MAX_QUEUE) {
      this.close();
      return;
    }
    this.#queue.push({ n: ++this.#number, t, more });
    this.#fill();
  }

  #fill() {
    while (this.#flying < Math.min(WINDOW, this.#queue.length)) this.#publish(this.#queue[this.#flying++]);
  }

  #repeat() {
    for (const piece of this.#queue.slice(0, this.#flying)) this.#publish(piece);
  }

  /** One at a time: the encryption must not change the order. */
  #publish(piece) {
    this.#sending = this.#sending
      .then(async () => {
        const sealed = await this.#envelope.seal(this.#to, { ...piece, a: this.#heard });
        for (const broker of this.#brokers) broker.publish(this.#to, sealed);
      })
      .catch(() => {});
  }

  async #receive(bytes) {
    const from = this.#to === this.#envelope.toGuest ? this.#envelope.toHost : this.#envelope.toGuest;
    const piece = await this.#envelope.open(from, bytes);
    if (!piece || this.readyState === "closed") return;
    this.#confirm(piece.a);
    if (!Number.isSafeInteger(piece.n) || typeof piece.t !== "string") return;
    // Also for a repeated piece: the first confirmation may be lost.
    this.#ack ??= setTimeout(() => {
      this.#ack = null;
      this.#publish({});
    }, 30);
    if (piece.n <= this.#heard || piece.n > this.#heard + WINDOW) return;
    this.#early.set(piece.n, piece);
    for (let next; (next = this.#early.get(this.#heard + 1)); ) {
      this.#early.delete(++this.#heard);
      this.#open();
      this.#read(next);
    }
  }

  #read(piece) {
    this.#text += piece.t;
    if (this.#text.length > MAX_TEXT) {
      this.close();
      return;
    }
    if (piece.more) return;
    const text = this.#text;
    this.#text = "";
    if (text) this.onmessage?.({ data: text });
  }

  #confirm(number) {
    if (!Number.isSafeInteger(number) || number > this.#number) return;
    while (this.#flying > 0 && this.#queue[0].n <= number) {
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
