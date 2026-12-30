// Connects a few browsers directly with WebRTC: one opens the room, the others join from its link.
// Public MQTT brokers carry the encrypted first contact, and the encrypted messages only when a direct way does not exist.

import { connectBroker } from "./mqtt.mjs";
import { RelayChannel } from "./relay.mjs";
import { note } from "./report.mjs";
import { createPair, fromCode, openEnvelope, packDescription, toCode, unpackDescription } from "./signal.mjs";

const DEFAULTS = {
  // The room listens on all of them; a guest tries them in order.
  brokers: ["wss://broker.emqx.io:8084/mqtt", "wss://broker.hivemq.com:8884/mqtt"], // index.html allows only these
  iceServers: [{ urls: "stun:stun.l.google.com:19302" }, { urls: "stun:stun.cloudflare.com:3478" }],
  brokerWait: 6000, // How long openRoom waits for a first broker.
  nextBroker: 2500, // A guest without an answer tries one more broker after this time.
  roomTimeout: 90000, // Who opened the room may be in another app, sending the link.
  slowRoom: 8000,
  connectTimeout: 30000,
  relayAfter: 6000, // Without a direct way for this long after the answer, the messages go through the brokers.
  gatherTimeout: 4000,
  handTimeout: 15 * 60000,
  silence: 8000, // Without any sign for this long, the other side is gone.
};
const BEAT = 2000;
const RELAY_BEAT = 8000;
const RELAY_SILENCE = 26000;
const MAX_MESSAGE = 64 * 1024;
const MAX_WAITING_MESSAGES = 100;
const MAX_PENDING = 8; // five guests of a full room can arrive all together
const MAX_PEERS = 12; // More than the players: a guest who comes back may overlap with the lost connection.
const MAX_REMEMBERED = 1000;

const TEXT = {
  opening: "La stanza si sta aprendo.",
  open: "La stanza è aperta.",
  noBroker:
    "Il servizio che fa incontrare i dispositivi non risponde. Chi è già collegato resta collegato; per far entrare altre persone si può usare l'invito a mano.",
  searching: "Il dispositivo sta cercando la stanza.",
  connecting: "I due dispositivi si stanno collegando.",
  relay: "Il collegamento diretto non riesce: i due dispositivi provano a passare da Internet.",
  slow: "La stanza non risponde ancora. Chi l'ha aperta deve tenere la pagina sullo schermo.",
  connected: "I due dispositivi sono collegati.",
  closed: "Il collegamento è stato chiuso.",
  lost: "Il collegamento si è interrotto.",
  badLink: "Il link d'invito non è completo. Si può chiedere di mandarlo di nuovo.",
  badReply: "Il codice di risposta non è completo. Si può copiare e mandare di nuovo.",
  otherReply: "Questo codice risponde a un altro invito.",
  usedInvite: "Questo invito non è più valido. Serve un nuovo invito.",
  offline: "Il servizio che fa incontrare i dispositivi non risponde. Si può controllare la connessione a Internet oppure usare l'invito a mano.",
  silent: "La stanza non risponde. Chi l'ha aperta deve tenere la pagina aperta sullo schermo.",
  full: "La stanza è piena.",
  blocked:
    "I due dispositivi non riescono a collegarsi. Si può provare con la stessa rete Wi-Fi oppure con l'hotspot di uno dei due.",
  insecure: "Questa pagina deve essere aperta con un indirizzo https.",
  unsupported: "Questo browser non permette il collegamento diretto fra dispositivi.",
};

function failure(code) {
  return Object.assign(new Error(TEXT[code]), { code });
}

function guarded(callback, ...args) {
  try {
    const result = callback?.(...args);
    result?.catch?.((error) => console.error(error));
  } catch (error) {
    console.error(error);
  }
}

function requireSupport() {
  if (!globalThis.isSecureContext || !crypto.subtle) throw failure("insecure");
  if (!globalThis.RTCPeerConnection) throw failure("unsupported");
}

const randomHex = () => Array.from(crypto.getRandomValues(new Uint8Array(12)), (b) => b.toString(16).padStart(2, "0")).join("");

/** Runs `callback` when the page is back on the screen or the network is back. Returns how to stop. */
function onReturn(callback) {
  const visible = () => document.visibilityState === "visible" && callback();
  document.addEventListener("visibilitychange", visible);
  window.addEventListener("online", callback);
  return () => {
    document.removeEventListener("visibilitychange", visible);
    window.removeEventListener("online", callback);
  };
}

/** One WebRTC connection with one reliable, ordered channel. */
class Connection {
  #pc;
  #channel;
  #options;
  #known = new Set();
  #round = 0;
  #waiting = [];
  #ready = null;
  #onMessage = null;
  #onClose = null;
  #reason = null;
  #heard = 0;
  #ticked = 0;
  #timers = [];
  #beatTime = BEAT;
  #silence;
  #relayed = false;
  #stopReturn = () => {};

  /** Resolves when the channel opens, rejects when the connection is closed before. */
  opened;
  onCandidate = () => {};
  onEnd = () => {};

  constructor(options) {
    this.#options = options;
    this.#pc = new RTCPeerConnection({ iceServers: options.iceServers });
    this.#silence = options.silence;
    this.#pc.onicecandidate = ({ candidate }) => {
      if (candidate?.candidate) note(`indirizzo trovato: ${candidate.type} ${candidate.protocol}${candidate.type === "srflx" ? ` porta ${candidate.port}` : ""}`);
      this.onCandidate();
    };
    this.#pc.onconnectionstatechange = () => {
      note(`collegamento diretto: ${this.#pc.connectionState}`);
      if (this.isOpen && this.#pc.connectionState === "failed") this.end("lost");
    };
    this.opened = new Promise((resolve, reject) => {
      this.#ready = resolve;
      this.fail = reject;
    });
    this.opened.catch(() => {});
    this.#use(this.#pc.createDataChannel("data", { negotiated: true, id: 0 }));
    this.peer = this.#createPeer();
  }

  #use(channel) {
    this.#channel = channel;
    channel.onopen = () => {
      note(this.#relayed ? "aperto, attraverso il servizio" : "aperto, diretto");
      this.#startBeat();
      this.#ready();
    };
    channel.onmessage = ({ data }) => this.#receive(data);
    channel.onclose = () => this.end("lost");
    if (channel.readyState === "open") channel.onopen();
  }

  /** Gives up the direct way. The guest decides it, the host follows when the guest speaks from there. */
  relay(channel) {
    if (this.isOpen || this.isEnded) {
      channel.close();
      return;
    }
    this.#relayed = true;
    this.#beatTime = RELAY_BEAT;
    this.#silence = Math.max(this.#silence, RELAY_SILENCE);
    this.#channel.onopen = this.#channel.onmessage = this.#channel.onclose = null;
    this.#pc.close();
    this.#use(channel);
  }

  get isRelayed() {
    return this.#relayed;
  }

  /** The two devices have found each other: only the last step is missing. */
  get isAlmostOpen() {
    return this.#pc.connectionState === "connected";
  }

  get isOpen() {
    return this.#heard > 0 && !this.#reason;
  }

  get isEnded() {
    return this.#reason !== null;
  }

  async offer() {
    await this.#pc.setLocalDescription(await this.#pc.createOffer());
  }

  async answer(description) {
    await this.#pc.setRemoteDescription({ type: "offer", sdp: description.sdp });
    await this.#pc.setLocalDescription(await this.#pc.createAnswer());
    await this.addCandidates(description);
  }

  async acceptAnswer(description) {
    if (this.#pc.signalingState === "have-local-offer") {
      await this.#pc.setRemoteDescription({ type: "answer", sdp: description.sdp });
    }
    await this.addCandidates(description);
  }

  async addCandidates({ candidates }) {
    for (const candidate of candidates) {
      if (this.isEnded || this.#known.has(candidate)) continue;
      this.#known.add(candidate);
      await this.#pc.addIceCandidate({ candidate, sdpMid: "0", sdpMLineIndex: 0 }).catch(() => {});
    }
  }

  /** Browsers give up on an address after about 15 seconds. With a new foundation they try it again. */
  retryCandidates({ candidates }) {
    const round = ++this.#round * 100;
    return this.addCandidates({ candidates: candidates.map((c) => c.replace(/\d+/, (foundation) => round + Number(foundation))) });
  }

  /** The local description with the candidates found so far. */
  describe(tag) {
    return packDescription(this.#pc.localDescription, tag);
  }

  async gathered() {
    if (this.#pc.iceGatheringState === "complete") return;
    await new Promise((resolve) => {
      this.#pc.onicegatheringstatechange = () => this.#pc.iceGatheringState === "complete" && resolve();
      setTimeout(resolve, this.#options.gatherTimeout);
    });
  }

  end(reason, code = "blocked") {
    if (this.#reason) return;
    const wasOpen = this.isOpen;
    this.#reason = reason;
    note(`chiuso: ${reason}${wasOpen ? "" : `, mai aperto (${code})`}`);
    this.#timers.forEach(clearInterval);
    this.#stopReturn();
    if (reason === "left" && this.#channel.readyState === "open") {
      try {
        this.#channel.send("b");
      } catch {}
      // Leaves the time to send the goodbye.
      setTimeout(() => this.#shut(), this.#relayed ? 4000 : 300);
    } else {
      this.#shut();
    }
    this.fail(failure(code));
    guarded(this.onEnd, reason, wasOpen);
    if (wasOpen && this.#onClose) guarded(this.#onClose, reason);
  }

  #shut() {
    this.#pc.close();
    this.#channel.close();
  }

  #startBeat() {
    this.#heard = this.#ticked = Date.now();
    this.#timers.push(setInterval(() => this.#beat(), this.#beatTime));
    this.#stopReturn = onReturn(() => {
      if (this.#relayed) this.#channel.check();
      this.#beat(true);
    });
    const leave = (event) => event.persisted || this.end("left");
    window.addEventListener("pagehide", leave);
    const stop = this.#stopReturn;
    this.#stopReturn = () => {
      stop();
      window.removeEventListener("pagehide", leave);
    };
  }

  #beat(returned = false) {
    const now = Date.now();
    // After a sleep of this page, the other side gets a few seconds to answer.
    if (returned || now - this.#ticked > 3 * this.#beatTime) this.#heard = Math.max(this.#heard, now - this.#silence + 2 * this.#beatTime);
    this.#ticked = now;
    if (now - this.#heard > this.#silence) this.end("lost");
    else if (this.#relayed && !returned) this.#channel.beat(this.#beatTime);
    else this.#sendRaw("p");
  }

  #sendRaw(text) {
    if (this.#reason || this.#channel.readyState !== "open") return false;
    try {
      this.#channel.send(text);
      return true;
    } catch {
      return false;
    }
  }

  // The first letter tells the kind: p ping, q its answer, b goodbye, m message in JSON.
  #receive(data) {
    if (this.#reason) return;
    this.#heard = Date.now();
    if (typeof data !== "string" || data.length > MAX_MESSAGE) return;
    if (data === "p") this.#sendRaw("q");
    else if (data === "b") this.end("closed");
    else if (data[0] === "m") {
      let message;
      try {
        message = JSON.parse(data.slice(1));
      } catch {
        return;
      }
      if (message === null || typeof message !== "object" || Array.isArray(message)) return;
      if (this.#onMessage) guarded(this.#onMessage, message);
      else if (this.#waiting.length < MAX_WAITING_MESSAGES) this.#waiting.push(message);
    }
  }

  #createPeer() {
    const connection = this;
    return {
      /** Returns false when the message cannot leave because the connection is closed. */
      send(object) {
        const text = "m" + JSON.stringify(object);
        if (text.length > MAX_MESSAGE) throw new RangeError("The message is too large.");
        return connection.#sendRaw(text);
      },
      close() {
        connection.end("left");
      },
      get onMessage() {
        return connection.#onMessage;
      },
      /** Messages that arrived before the handler are delivered when it is set. */
      set onMessage(handler) {
        connection.#onMessage = handler;
        if (handler) connection.#waiting.splice(0).forEach((message) => guarded(handler, message));
      },
      get onClose() {
        return connection.#onClose;
      },
      /** Called once with "left" (closed here), "closed" (closed by the other side) or "lost". */
      set onClose(handler) {
        connection.#onClose = handler;
        if (handler && connection.isEnded) queueMicrotask(() => guarded(handler, connection.#reason));
      },
    };
  }
}

function pageAddress(options) {
  return (options.page ?? location.href).split("#")[0];
}

function codeIn(link, name) {
  if (typeof link !== "string") return null;
  return new RegExp(`[#&]${name}=([\\w-]+)`).exec(link.trim())?.[1] ?? null;
}

/** "room" for joinRoom, "hand" for joinByHand, null when the address holds no invitation. */
export function linkKind(link) {
  if (codeIn(link, "s")) return "room";
  return codeIn(link, "h") ? "hand" : null;
}

/**
 * Opens a room. `onPeer(peer)` arrives for each guest who connects, also when a guest comes back:
 * it is always a new peer. The room can be reached until close() or until the page is closed.
 */
export async function openRoom({ onPeer, onState, ...settings } = {}) {
  requireSupport();
  const options = { ...DEFAULTS, ...settings };
  const secret = crypto.getRandomValues(new Uint8Array(16));
  const envelope = await openEnvelope(secret);
  const link = `${pageAddress(options)}#s=${await toCode(secret)}`;
  const sessions = new Map();
  const invites = new Set();
  const connections = new Set();
  const remembered = new Set();
  let closed = false;
  let lastState = "";

  const say = (name) => {
    if (closed || lastState === name) return;
    lastState = name;
    guarded(onState, TEXT[name]);
  };
  say("opening");

  const brokerState = () => say(brokers.some((broker) => broker.up) ? "open" : "noBroker");

  function admit(connection) {
    if (closed || connection.isEnded) return;
    connections.add(connection);
    const { onEnd } = connection;
    connection.onEnd = (...args) => {
      connections.delete(connection);
      onEnd(...args);
    };
    guarded(onPeer, connection.peer);
  }

  async function publish(id, session, message) {
    const sealed = await envelope.seal(envelope.toGuest, { s: id, n: ++session.sent, ...message });
    for (const broker of brokers) broker.publish(envelope.toGuest, sealed);
  }

  async function publishAnswer(id, session) {
    if (session.answered && !session.connection.isEnded) {
      await publish(id, session, { d: await toCode(session.connection.describe()), r: session.pair?.key });
    }
  }

  async function receive(bytes) {
    const message = await envelope.open(envelope.toHost, bytes);
    if (closed || !message || !/^[0-9a-f]{24}$/.test(message.s) || !Number.isSafeInteger(message.n)) return;
    const { s: id, n: number } = message;
    let session = sessions.get(id);
    if (!session) {
      if (remembered.has(id)) return;
      const description = unpackDescription((await fromCode(message.d)) ?? new Uint8Array(0));
      if (description?.type !== "offer" || sessions.has(id) || closed) return;
      if (sessions.size >= MAX_PENDING || connections.size >= MAX_PEERS) {
        await publish(id, { sent: Date.now() }, { full: true });
        return;
      }
      remembered.add(id);
      if (remembered.size > MAX_REMEMBERED) remembered.delete(remembered.values().next().value);
      note("un ospite ha trovato la stanza");
      session = { connection: new Connection(options), heard: number, sent: 0, answered: false };
      sessions.set(id, session);
      welcome(id, session, description, message.r);
      return;
    }
    // A repeated or old message changes nothing; a newer one asks for the answer again.
    if (number <= session.heard) return;
    session.heard = number;
    const description = unpackDescription((await fromCode(message.d)) ?? new Uint8Array(0));
    if (description?.type === "offer" && session.answered) await session.connection.addCandidates(description);
    await publishAnswer(id, session);
  }

  /** Waits for the guest on the way round, in case the direct one does not open. */
  async function waitOnRelay({ connection, pair }, guestKey) {
    const channel = new RelayChannel(options.brokers, await pair.envelopeWith(guestKey), true);
    channel.onopen = () => connection.relay(channel);
    if (connection.isOpen || connection.isEnded) channel.close();
    else connection.opened.catch(() => {}).then(() => connection.isRelayed || channel.close());
  }

  async function welcome(id, session, description, guestKey) {
    const { connection } = session;
    const timer = setTimeout(() => connection.end("lost"), options.connectTimeout);
    let relayTimer = null;
    connection.onCandidate = later(() => publishAnswer(id, session));
    try {
      if (typeof guestKey === "string") {
        session.pair = await createPair();
        relayTimer = setTimeout(() => waitOnRelay(session, guestKey).catch(() => {}), options.relayAfter / 2);
      }
      await connection.answer(description);
      session.answered = true;
      await publishAnswer(id, session);
      await connection.opened;
      admit(connection);
    } catch {
      connection.end("lost");
      if (!closed) {
        guarded(onState, `Un dispositivo ha trovato la stanza ma non è entrato. ${TEXT.blocked}`);
        lastState = "";
      }
    } finally {
      clearTimeout(timer);
      clearTimeout(relayTimer);
      sessions.delete(id);
    }
  }

  let firstBroker;
  const ready = new Promise((resolve) => (firstBroker = resolve));
  const refused = new Set();
  const brokers = options.brokers.map((url) =>
    connectBroker(url, envelope.toHost, {
      onMessage: (bytes) => receive(bytes).catch(() => {}),
      onUp() {
        firstBroker();
        brokerState();
      },
      onDown() {
        refused.add(url);
        if (refused.size === options.brokers.length) firstBroker();
        if (lastState !== "opening") brokerState();
      },
    }),
  );
  const stopReturn = onReturn(() => brokers.forEach((broker) => broker.check()));
  if (!options.brokers.length) firstBroker();
  await Promise.race([ready, new Promise((resolve) => setTimeout(resolve, options.brokerWait))]);
  brokerState();

  return {
    link,

    /** For one guest without brokers. `accept` resolves when the guest is connected; after a wrong code it can be called again. */
    async inviteByHand() {
      if (closed) throw failure("usedInvite");
      if (invites.size >= MAX_PENDING) invites.values().next().value.end("left");
      const connection = new Connection(options);
      invites.add(connection);
      connection.onEnd = () => invites.delete(connection);
      await connection.offer();
      await connection.gathered();
      const offer = connection.describe();
      const tag = await tagOf(offer);
      let accepted = false;
      return {
        link: `${pageAddress(options)}#h=${await toCode(offer)}`,
        async accept(replyCode) {
          if (accepted || connection.isEnded) throw failure("usedInvite");
          const bytes = await fromCode(String(replyCode).replace(/\s+/g, ""));
          const description = bytes && unpackDescription(bytes);
          if (description?.type !== "answer") throw failure("badReply");
          if (description.tag.join() !== tag.join()) throw failure("otherReply");
          if (accepted) throw failure("usedInvite");
          accepted = true;
          const timer = setTimeout(() => connection.end("lost"), options.connectTimeout);
          try {
            await connection.acceptAnswer(description);
            await connection.opened;
          } catch {
            connection.end("lost");
            throw failure("blocked");
          } finally {
            clearTimeout(timer);
            invites.delete(connection);
          }
          admit(connection);
        },
      };
    },

    close() {
      if (closed) return;
      say("closed");
      closed = true;
      stopReturn();
      brokers.forEach((broker) => broker.close());
      for (const { connection } of sessions.values()) connection.end("left");
      for (const connection of [...invites, ...connections]) connection.end("left");
    },
  };
}

/** Groups the calls that arrive close together. */
function later(callback) {
  let timer = null;
  return () => {
    timer ??= setTimeout(() => {
      timer = null;
      callback()?.catch?.(() => {});
    }, 100);
  };
}

async function tagOf(offer) {
  return [...new Uint8Array(await crypto.subtle.digest("SHA-256", offer))].slice(0, 2);
}

function followPeer(connection, onState) {
  guarded(onState, TEXT.connected);
  connection.onEnd = (reason) => guarded(onState, reason === "lost" ? TEXT.lost : TEXT.closed);
  return connection.peer;
}

/**
 * Joins the room of an invitation link. After onClose("lost") call it again with the same link.
 * It rejects with an Error whose message is a text for the user; `code` tells the case.
 */
export async function joinRoom(link, { onState, ...settings } = {}) {
  requireSupport();
  const options = { ...DEFAULTS, ...settings };
  const secret = await fromCode(codeIn(link, "s"));
  if (secret?.length !== 16) throw failure("badLink");
  const envelope = await openEnvelope(secret);
  const id = randomHex();
  const pair = await createPair();
  const connection = new Connection(options);
  const brokers = [];
  const timers = [];
  let sent = 0;
  let heard = -1;
  let reached = false;
  let answered = false;
  guarded(onState, TEXT.searching);

  async function publishOffer() {
    if (connection.isEnded || connection.isRelayed || !brokers.some((broker) => broker.up)) return;
    const message = { s: id, n: ++sent, d: await toCode(connection.describe()), r: pair.key };
    const sealed = await envelope.seal(envelope.toHost, message);
    for (const broker of brokers) broker.publish(envelope.toHost, sealed);
  }

  async function receive(bytes) {
    const message = await envelope.open(envelope.toGuest, bytes);
    if (message?.s !== id || !Number.isSafeInteger(message.n) || message.n <= heard) return;
    if (message.full) {
      if (!answered) connection.end("lost", "full");
      return;
    }
    const description = unpackDescription((await fromCode(message.d)) ?? new Uint8Array(0));
    if (description?.type !== "answer" || message.n <= heard || connection.isRelayed) return;
    heard = message.n;
    if (!answered) {
      answered = true;
      note("la stanza ha risposto");
      guarded(onState, TEXT.connecting);
      if (typeof message.r === "string") timers.push(setTimeout(() => goRound(message.r).catch(() => {}), options.relayAfter));
      timers.push(setTimeout(() => connection.end("lost", "blocked"), options.connectTimeout));
    }
    await connection.acceptAnswer(description);
  }

  async function goRound(hostKey) {
    if (connection.isAlmostOpen) await new Promise((resolve) => setTimeout(resolve, 3000));
    if (connection.isOpen || connection.isEnded) return;
    const envelope = await pair.envelopeWith(hostKey);
    if (connection.isOpen || connection.isEnded) return;
    note("il collegamento diretto non riesce, passo dal servizio");
    guarded(onState, TEXT.relay);
    connection.relay(new RelayChannel(options.brokers, envelope, false));
  }

  function tryNextBroker() {
    if (answered || connection.isEnded || brokers.length >= options.brokers.length) return;
    let used = false;
    const goOn = () => {
      if (!used) tryNextBroker();
      used = true;
    };
    brokers.push(
      connectBroker(options.brokers[brokers.length], envelope.toGuest, {
        onMessage: (bytes) => receive(bytes).catch(() => {}),
        onUp() {
          reached = true;
          publishOffer().catch(() => {});
        },
        onDown: goOn,
      }),
    );
    timers.push(setTimeout(goOn, options.nextBroker));
  }

  try {
    await connection.offer();
    connection.onCandidate = later(publishOffer);
    let ticks = 0; // often at the beginning, then the room is probably asleep
    timers.push(setInterval(() => { if (++ticks < 6 || ticks % 3 === 0) publishOffer().catch(() => {}); }, 2000));
    timers.push(setTimeout(() => answered || connection.end("lost", reached ? "silent" : "offline"), options.roomTimeout));
    timers.push(setTimeout(() => answered || connection.isEnded || guarded(onState, TEXT.slow), options.slowRoom));
    tryNextBroker();
    await connection.opened;
  } finally {
    timers.forEach(clearTimeout);
    brokers.forEach((broker) => broker.close());
    if (!connection.isOpen) connection.end("lost");
  }
  return followPeer(connection, onState);
}

/** Answers an invitation made by hand. `peer` resolves when the room has accepted `replyCode`. */
export async function joinByHand(link, { onState, ...settings } = {}) {
  requireSupport();
  const options = { ...DEFAULTS, ...settings };
  const offer = await fromCode(codeIn(link, "h"));
  const description = offer && unpackDescription(offer);
  if (description?.type !== "offer") throw failure("badLink");
  const connection = new Connection(options);
  await connection.answer(description);
  await connection.gathered();
  const replyCode = await toCode(connection.describe(await tagOf(offer)));
  // The other person needs time to pass the code: meanwhile this side keeps trying.
  const retry = setInterval(() => connection.retryCandidates(description), 8000);
  const timer = setTimeout(() => connection.end("lost"), options.handTimeout);
  const peer = connection.opened
    .then(() => followPeer(connection, onState))
    .finally(() => {
      clearInterval(retry);
      clearTimeout(timer);
    });
  peer.catch(() => {});
  return { replyCode, peer };
}

export { keepAwake } from "./awake.mjs";
