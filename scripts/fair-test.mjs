// Plays games where the host is honest, that must all be verified, and games where he cheats, that must all be found out.
// node scripts/fair-test.mjs [games] [wasm|js] [first seed]
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";
import { goodAction, ManualClock, randomFrom } from "./player.mjs";

const GAMES = Number(process.argv[2] ?? 10);
const ENGINE = process.argv[3] ?? "wasm";
const FIRST_SEED = Number(process.argv[4] ?? 1);

globalThis.fetch = async (url) => new Response(await readFile(url)); // Node can't fetch a file
const { collector, createFairHost, createWitness, randomNumber, split } = await import("../docs/fair.mjs");

/** @param cheat changes what a guest receives, as a host with another page could do. */
async function play(seed, { cheat = (seat, view) => view } = {}) {
  const random = randomFrom(seed);
  const size = 2 + (seed % 3);
  const clock = new ManualClock();
  const views = [];
  const online = Array(size).fill(true);
  const memories = Array.from({ length: size }, () => ({ text: "", get() { return this.text; }, set(text) { this.text = text; } }));
  const guests = memories.map((memory) => createWitness(memory));
  const host = await createFairHost({ clock, engine: ENGINE, onView: (seat, view) => {
    views[seat] = view;
    if (online[seat] && seat < size) guests[seat].saw(JSON.parse(JSON.stringify(cheat(seat, view))));
  } });
  // somebody comes and goes before the game, so the seats are not in order of arrival
  for (let seat = 0; seat < size; seat++) assert.equal(host.join(`Giocatore ${seat}`).seat, seat);
  if (seed % 2) { host.leave(1); assert.equal(host.join("Chi arriva dopo").seat, 1); }
  const luck = guests.map((guest) => guest.deal(host.commit));
  assert.equal(await host.start(luck), null);
  for (let steps = 0; views[0].phase !== "end"; steps++) {
    assert.ok(steps < 20000);
    const choice = random();
    const seat = Math.floor(random() * size);
    clock.advance(random() * 3);
    if (choice < 0.01 && online.filter(Boolean).length > 1) { if (online[seat]) { online[seat] = false; host.down(seat); } }
    else if (choice < 0.05) { if (!online[seat]) { online[seat] = true; host.up(seat); } }
    else if (choice < 0.055) clock.advance(100);
    else if (choice < 0.06) guests[seat] = createWitness(memories[seat]); // the page is loaded again
    else if (online[seat] && (views[seat].request !== "NONE" || choice > 0.98 || views[0].breakOwner === seat)) {
      const action = views[seat].request !== "NONE" && choice < 0.98 ? goodAction(views[seat], random)
        : { type: ["pause", "resume", "endTurn", "cancel"][Math.floor(random() * 4)] };
      const signed = { ...action, turnId: views[seat].turnId };
      guests[seat].sent(signed);
      host.action(seat, signed);
    }
  }
  // the end is told again to everybody, as to who comes back
  online.forEach((_, seat) => guests[seat].saw(JSON.parse(JSON.stringify(cheat(seat, views[seat])))));
  const proof = await host.proof();
  host.up(0);
  host.action(0, { type: "endTurn" });
  assert.deepEqual(await host.proof(), proof);
  return { guests, proof };
}

/** As the guests receive it. */
function delivered(proof) {
  const collect = collector();
  const messages = split(proof).map((message) => JSON.parse(JSON.stringify(message)));
  assert.ok(messages.every((message) => JSON.stringify(message).length < 60000));
  return messages.map(collect).at(-1);
}

const begin = performance.now();
let entries = 0;
let longest = 0;
let checking = 0;
const seeds = Array.from({ length: GAMES }, (_, index) => FIRST_SEED + index);
for (const seed of seeds) {
  const { guests, proof } = await play(seed);
  entries += proof.log.length;
  longest = Math.max(longest, JSON.stringify(proof).length);
  const start = performance.now();
  const verdicts = await Promise.all(guests.map((guest, seat) => guest.check(delivered(proof), seat, { engine: ENGINE })));
  checking += (performance.now() - start) / guests.length;
  for (const verdict of verdicts) assert.deepEqual(verdict, { ok: true, code: verdicts[0].code }, `game ${seed}`);
}
console.log(`${ENGINE}: ${GAMES} honest games verified in ${Math.round(performance.now() - begin)} ms, on average ${Math.round(entries / GAMES)} entries and ${Math.round(checking / GAMES)} ms to check one, the longest proof ${longest} characters`);

// ---- the host cheats

const found = [];
async function mustFind(name, reason, game, change = () => {}) {
  const proof = structuredClone(game.proof);
  change(proof, game);
  const verdict = await game.guests[1].check(delivered(proof), 1, { engine: ENGINE });
  assert.equal(verdict.ok, false, `${name} was not found out`);
  assert.match(verdict.reason, reason, name);
  found.push(name);
}

const honest = await play(FIRST_SEED + 1);
const entriesOf = (proof, what, seat) => proof.log.filter(([, kind, from]) => kind === what && (seat === undefined || from === seat));
await mustFind("another secret, chosen later", /cambiato il numero/, honest, (proof) => { proof.secret = randomNumber(); });
await mustFind("the number of the guest left out", /non dipendono/, honest, (proof) => { proof.luck[1] = ""; });
await mustFind("the number of another player changed", /non segue le regole|più tempo|prima del dovuto/, honest, (proof) => { proof.luck[0] = randomNumber(); });
await mustFind("a move in the place of the guest", /non hai fatto/, honest, (proof) => {
  entriesOf(proof, "action", 1)[0][3] = { type: "endTurn", turnId: 999 };
});
await mustFind("a move of the host removed", /non segue le regole|diversa|più tempo/, honest, (proof) => {
  proof.log.splice(proof.log.indexOf(entriesOf(proof, "action", 0).find(([, , , action]) => action.type === "window")), 1);
});
await mustFind("the end cut off", /non segue le regole|diversa/, honest, (proof) => { proof.log.length -= 5; });
await mustFind("a time that ends too early", /prima del dovuto/, honest, (proof) => {
  proof.log.splice(proof.log.findIndex(([, what]) => what === "start") + 1, 0, [proof.log.find(([, what]) => what === "start")[0], "time"]);
});
await mustFind("the times out of order", /non è in ordine/, honest, (proof) => { proof.log.at(-1)[0] = 0; });
await mustFind("something that is not a move", /sconosciuto/, honest, (proof) => { proof.log.at(-1)[1] = "constructor"; });
await mustFind("more time than the others", /più tempo/, honest, (proof) => { entriesOf(proof, "action").at(-1)[0] += 10 ** 7; });
for (const nonsense of [null, {}, { ...honest.proof, log: [null] }, { ...honest.proof, log: [[0, "action", {}, []]] }]) {
  assert.equal((await honest.guests[1].check(nonsense, 1, { engine: ENGINE })).ok, false);
}
const die = (view) => view.players[0].window?.rows.flat().find((cell) => cell.die)?.die;
/** Some games end before their time, when the players go away: there the host may have had no occasion to cheat. */
async function playCheating(change) {
  for (let seed = FIRST_SEED + 2; ; seed++) {
    let cheated = false;
    const game = await play(seed, { cheat(seat, view) {
      const changed = change(seat, view);
      cheated ||= seat === 1 && changed !== view;
      return changed;
    } });
    if (cheated) return game;
  }
}
await mustFind("a die changed in the window of the host", /non segue le regole/, await playCheating((seat, view) => {
  if (view.round < 4 || !die(view)) return view;
  const copy = structuredClone(view);
  die(copy).value = 7 - die(copy).value;
  return copy;
}));
await mustFind("points added at the end", /non segue le regole|diversa/, await playCheating((seat, view) => {
  if (!view.podium) return view;
  const copy = structuredClone(view);
  copy.podium.rows[0].values[copy.podium.rows[0].values.length - 1] += 5;
  return copy;
}));
const twice = createWitness();
const first = twice.deal("a");
assert.equal(twice.deal("a"), first);
assert.notEqual(twice.deal("b"), first);
assert.match((await twice.check({ ...honest.proof }, 1, { engine: ENGINE })).reason, /più di una volta/);
found.push("the dice prepared twice");
const old = await honest.guests[1].check({ ...honest.proof, version: "old" }, 1);
assert.equal(old.ok, null);
console.log(`${found.length} ways to cheat found out: ${found.join(", ")}`);
