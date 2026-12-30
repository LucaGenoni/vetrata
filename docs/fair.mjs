/* Who opens the room runs the game, so he could cheat. Here is how the others find it out when the game is over.
   - The luck: the host first gives the fingerprint of a secret number, then every player adds a number of his own, and
     all of them together decide cards and dice.
   - The rules: everything that enters the game is written down. At the end every page plays it again from the secret
     number, and compares it with what it saw and what it did.
   - The table: at the beginning of each round the game says how the table must be, see table.mjs.
   It can't find out who looks at the secret cards of the others, or at the next dice, on his own device. */
import { createHost } from "./game/host.mjs";
import { cleanAction } from "./room.mjs";
import { sha256 } from "./sha256.mjs";
import { tableText } from "./table.mjs";

const MAX_ENTRIES = 20000;
const ROUNDS = 10;
const PROGRAM = "program"; // who hosts is the Java program
const PART = 30000; // characters, less than a message can hold
const CODE_LETTERS = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"; // no I, O, 0, 1

const PAGE_CLOCK = {
  now: () => performance.now(),
  schedule: (task, milliseconds) => setTimeout(task, milliseconds),
  cancel: (scheduled) => clearTimeout(scheduled),
};

const utf8 = new TextEncoder();
const toHex = (bytes) => Array.from(bytes, (byte) => byte.toString(16).padStart(2, "0")).join("");
const digest = (text) => sha256(utf8.encode(text));
const fingerprint = (text) => toHex(digest(text));

export const randomNumber = () => toHex(crypto.getRandomValues(new Uint8Array(32)));
const isNumber = (value) => typeof value === "string" && /^[0-9a-f]{64}$/.test(value);

const commitTo = (secret) => fingerprint(`vetrata secret ${secret}`);
/** @param luck the number of each seat, empty where there is none. */
const seedOf = (secret, luck) => fingerprint(`vetrata seed ${secret} ${luck.join(" ")}`);

let version;

/** Another version of the game could play the same moves in another way. */
function gameVersion() {
  version ??= fetch(new URL("./game/vetrata.wasm", import.meta.url))
    .then((file) => file.arrayBuffer()).then((bytes) => toHex(sha256(new Uint8Array(bytes))));
  return version;
}

class Mismatch extends Error {}

/** The time of a game: it stands still while something happens, so the same thing gives the same result again. */
class GameTime {
  time = 0;
  waiting = null; // the only countdown of the game: { id, task, due }
  #last = 0;

  constructor(onSchedule = () => {}, onCancel = () => {}) {
    this.clock = {
      now: () => this.time,
      schedule: (task, milliseconds) => {
        this.waiting = { id: ++this.#last, task, due: this.time + milliseconds };
        onSchedule(milliseconds);
        return this.#last;
      },
      cancel: (id) => {
        if (this.waiting?.id !== id) return;
        this.waiting = null;
        onCancel();
      },
    };
  }

  isOver(time) {
    return this.waiting !== null && this.waiting.due <= time;
  }

  expire() {
    const { task } = this.waiting;
    this.waiting = null;
    task();
  }
}

/**
 * A game like the one of createHost that also writes down what happens.
 * @param onView called with (seat, view) for every seat at every change.
 */
export async function createFairHost({ onView, clock = PAGE_CLOCK, engine }) {
  const secret = randomNumber();
  const commit = commitTo(secret);
  const log = []; // [time, what, ...values]
  const begin = clock.now();
  let alarm;
  let numbers = [];
  const time = new GameTime(
    (milliseconds) => { alarm = clock.schedule(() => { if (time.waiting) expire(); }, milliseconds); },
    () => clock.cancel(alarm),
  );
  let ended = false; // from there on nothing changes, so who comes back late receives the same end and the same proof
  const host = await createHost({ clock: time.clock, engine, onView(seat, view) {
    ended ||= view.phase === "end";
    onView(seat, view);
  } });

  function expire() {
    clock.cancel(alarm);
    // a browser can wake up a little too early
    time.time = Math.max(time.time, time.waiting.due, Math.round(clock.now() - begin));
    log.push([time.time, "time"]);
    time.expire();
  }

  /** What happens to the game, one thing at a time. */
  function enter(run, ...entry) {
    if (ended) return undefined;
    const now = Math.max(time.time, Math.round(clock.now() - begin));
    // a page that slept can wake up with a message before its alarm
    while (time.isOver(now)) expire();
    if (ended) return undefined;
    time.time = Math.max(time.time, now);
    log.push([time.time, ...entry]);
    return run();
  }

  return {
    commit,
    join: (name) => enter(() => host.join(name), "join", String(name ?? "")),
    leave: (seat) => enter(() => host.leave(seat), "leave", seat),
    action: (seat, action) => enter(() => host.action(seat, action), "action", seat, action),
    down: (seat) => enter(() => host.down(seat), "down", seat),
    up: (seat) => enter(() => host.up(seat), "up", seat),

    /** @param luck the number of each seat. */
    async start(luck = []) {
      numbers = Array.from(luck, (number) => (isNumber(number) ? number : ""));
      const seed = seedOf(secret, numbers);
      return enter(() => host.start(seed), "start");
    },

    /** What the others need to play the game again: to be told only when it is over. */
    async proof() {
      return { version: await gameVersion(), secret, luck: numbers, log };
    },
  };
}

/** Plays a written game again. @returns the views of a seat, as texts, with their number of entry. */
async function replay({ log, times }, seed, seat, engine) {
  const time = new GameTime();
  const seen = [];
  let started = false;
  const host = await createHost({
    clock: time.clock, engine, times: Array.isArray(times) ? times.map(Number) : undefined,
    onView: (to, view) => { if (to === seat) seen.push({ text: JSON.stringify(view), view }); },
  });
  const run = {
    join: (name) => host.join(name),
    leave: (from) => host.leave(from),
    action: (from, action) => host.action(from, action),
    down: (from) => host.down(from),
    up: (from) => host.up(from),
    start: () => {
      if (started || host.start(seed)) throw new Mismatch("La partita non comincia come dovrebbe.");
      started = true;
    },
  };
  for (const [index, entry] of log.entries()) {
    if (!Number.isSafeInteger(entry[0]) || entry[0] < time.time) throw new Mismatch("L'elenco delle mosse non è in ordine.");
    const [now, what, ...values] = entry;
    if (what === "time") {
      if (!time.isOver(now)) throw new Mismatch("Il tempo di un turno è scaduto prima del dovuto.");
      time.time = now;
      time.expire();
    } else {
      if (!Object.hasOwn(run, what)) throw new Mismatch("L'elenco delle mosse contiene qualcosa di sconosciuto.");
      if (time.isOver(now)) throw new Mismatch("Un giocatore ha avuto più tempo del dovuto.");
      time.time = now;
      run[what](...values);
    }
    if (index % 25 === 24) await new Promise((next) => { setTimeout(next); }); // the page stays alive
  }
  return seen;
}

/** Few letters that are the same for everybody only if everybody received the same game. */
function codeOf(proof) {
  const hash = digest(JSON.stringify([proof.secret, proof.luck, proof.log]));
  return Array.from(hash.subarray(0, 6), (byte) => CODE_LETTERS[byte % CODE_LETTERS.length]).join("");
}

const isProof = (proof) => proof && Array.isArray(proof.log) && proof.log.length <= MAX_ENTRIES && proof.log.every(Array.isArray) && Array.isArray(proof.luck) && isNumber(proof.secret);

/**
 * What a player remembers of the game, to compare it with the one that the host tells at the end.
 * @param memory { get(), set(text) }: outlives a reload of the page. What was seen before the reload is lost: from there
 * on it is compared again.
 */
export function createWitness(memory = { get: () => "", set() {} }) {
  let promise = { commit: "", number: "", sent: [], tables: {}, broken: false };
  let views = []; // fingerprints
  let sure = 0; // how many of them come before the last table that was right
  try {
    promise = { ...promise, ...JSON.parse(memory.get()) };
  } catch { /* nothing to remember */ }
  const save = () => memory.set(JSON.stringify(promise));

  return {
    /** False with a host that does not know how to prove anything. */
    get isWaiting() {
      return promise.commit !== "";
    },

    /** The host is about to start. @returns the number of this player. */
    deal(commit) {
      if (promise.commit === commit) return promise.number;
      // to ask again with another secret is a way to choose the dice
      promise = { commit: String(commit), number: randomNumber(), sent: [], tables: {}, broken: promise.commit !== "" };
      views = [];
      sure = 0;
      save();
      return promise.number;
    },

    sent(action) {
      if (!promise.commit) return;
      promise.sent.push(moveText(action));
      save();
    },

    saw(view) {
      if (!promise.commit || view.phase === "lobby") return;
      views.push({ hash: fingerprint(JSON.stringify(view)), round: view.round });
      if (!view.check) return;
      sure = views.length;
      promise.tables[view.check.round] = tableText(view);
      save();
    },

    /** The table was not right, because of a message and not of who plays: what came after the last check does not count. */
    doubt() {
      views.length = sure;
    },

    /** The game is over: the next one has another secret. */
    forget() {
      promise = { commit: "", number: "", sent: [], tables: {}, broken: false };
      views = [];
      sure = 0;
      save();
    },

    /**
     * @param seat the one of this player.
     * @returns { ok, code } or { ok: false, reason }, or { ok: null, reason } if it is not possible to say.
     */
    async check(proof, seat, { engine } = {}) {
      const { commit, number, sent, tables, broken } = promise;
      const seen = views;
      try {
        if (!isProof(proof)) throw new Mismatch("I dati della partita sono incompleti.");
        if (proof.version !== await gameVersion()) {
          return { ok: null, reason: "Le pagine dei giocatori hanno versioni diverse del gioco: basta ricaricarle per la prossima partita." };
        }
        if (broken) throw new Mismatch("Chi ospita ha preparato i dadi più di una volta.");
        if (commitTo(proof.secret) !== commit) throw new Mismatch("Chi ospita ha cambiato il numero che decide i dadi.");
        if (!proof.luck[seat]) return { ok: null, reason: "Il numero del tuo dispositivo non è arrivato in tempo, quindi non ha contato per i dadi." };
        if (proof.luck[seat] !== number) throw new Mismatch("I dadi non dipendono dal numero scelto dal tuo dispositivo.");
        checkMine(proof.log, seat, sent);
        const again = await replay(proof, seedOf(proof.secret, proof.luck), seat, engine);
        // the program groups the changes in its own way, there only the tables are the same
        if (proof.by !== PROGRAM) checkViews(seen, again);
        checkTables(tables, again);
        return { ok: true, code: codeOf(proof) };
      } catch (error) {
        if (!(error instanceof Mismatch)) console.error(error);
        return { ok: false, reason: error instanceof Mismatch ? error.message : "I dati della partita non si possono rigiocare." };
      }
    },
  };
}

/** The Java program leaves out the number of the turn before the first one, the page writes 0. */
function moveText(action) {
  const move = cleanAction(action);
  if (move?.turnId === 0) delete move.turnId;
  return JSON.stringify(move);
}

/** A move can be lost with the connection, but none can appear that the player did not make. */
function checkMine(log, seat, sent) {
  let next = 0;
  for (const [, what, from, action] of log) {
    if (what !== "action" || from !== seat) continue;
    const text = moveText(action);
    while (next < sent.length && sent[next] !== text) next++;
    if (next++ >= sent.length) throw new Mismatch("Fra le tue mosse ce n'è una che non hai fatto.");
  }
}

/** All that was seen must be there, in the same order. Some views may be missing: they were not received. */
function checkViews(seen, again) {
  const expected = again.map(({ text }) => fingerprint(text));
  let next = 0;
  let last = null;
  for (const { hash: text, round } of seen) {
    if (text === last) continue; // told again to who came back
    while (next < expected.length && expected[next] !== text) next++;
    if (next++ >= expected.length) throw new Mismatch(`Quello che hai visto nel round ${round} non segue le regole del gioco.`);
    last = text;
  }
  if (last !== null && last !== expected.at(-1)) throw new Mismatch("La fine della partita è diversa da quella che hai visto.");
}

/** The tables of the beginning of each round, and of the end. */
function checkTables(tables, again) {
  const expected = Object.fromEntries(again.filter(({ view }) => view.check).map(({ view }) => [view.check.round, tableText(view)]));
  for (const [round, text] of Object.entries(tables)) {
    if (text === expected[round]) continue;
    throw new Mismatch(Number(round) === ROUNDS ? "La fine della partita è diversa da quella che hai visto."
      : `Il tavolo che hai visto all'inizio del round ${Number(round) + 1} non segue le regole del gioco.`);
  }
}

/** Too long for one message. */
export function split(proof) {
  const text = JSON.stringify(proof);
  const count = Math.ceil(text.length / PART);
  return Array.from({ length: count }, (_, index) => ({ t: "proof", part: index, of: count, text: text.slice(index * PART, (index + 1) * PART) }));
}

/** Puts the parts together. @returns a function that takes a message and gives the proof with the last one, otherwise null. */
export function collector() {
  let parts = [];
  return ({ part, of, text }) => {
    if (part === 0) parts = [];
    if (part !== parts.length || typeof text !== "string" || !(of <= 100)) return null;
    parts.push(text);
    if (parts.length !== of) return null;
    try {
      return JSON.parse(parts.join(""));
    } catch {
      return {};
    }
  };
}
