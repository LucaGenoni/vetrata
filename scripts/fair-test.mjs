// Plays games where the host is honest, that must all be verified, and games where he cheats, that must all be found out.
// node scripts/fair-test.mjs [games] [wasm|js] [first seed]
// node scripts/fair-test.mjs proofs [folder] [games]: checks the games of the Java program, written by GameWitnessTest in target/proofs
import assert from "node:assert/strict";
import { readdir, readFile } from "node:fs/promises";
import { goodAction, ManualClock, randomFrom } from "./player.mjs";

const OF_PROGRAM = process.argv[2] === "proofs";
const GAMES = OF_PROGRAM ? 0 : Number(process.argv[2] ?? 10);
const ENGINE = OF_PROGRAM ? "wasm" : process.argv[3] ?? "wasm";
const FIRST_SEED = Number(process.argv[4] ?? 1);

globalThis.fetch = async (url) => new Response(await readFile(url)); // Node can't fetch a file
const { collector, createFairHost, createWitness, randomNumber, split } = await import("../docs/fair.mjs");
const { isTableRight } = await import("../docs/table.mjs");
const { diff, patch, viewReceiver, viewSender } = await import("../docs/patch.mjs");

const HONEST = (seat, view) => view;

/** @param cheat changes what a guest receives, as a host with another page could do. */
async function play(seed, { cheat = HONEST } = {}) {
  const random = randomFrom(seed);
  const size = 2 + (seed % 5);
  const clock = new ManualClock();
  const views = [];
  const problems = []; // the host goes on even if a page fails
  const online = Array(size).fill(true);
  const memories = Array.from({ length: size }, () => ({ text: "", get() { return this.text; }, set(text) { this.text = text; } }));
  const guests = memories.map((memory) => createWitness(memory));
  // every view goes as in the true rooms, only with what changed
  const lines = guests.map(() => {
    const receive = viewReceiver();
    let arrived;
    const show = viewSender((message) => {
      const text = JSON.stringify(message);
      sizes[message.t].push(text.length);
      arrived = receive(JSON.parse(text));
    }, true);
    return (view) => {
      sizes.whole.push(JSON.stringify(view).length);
      show(view);
      if (view.check) checks++;
      if (cheat === HONEST) assert.ok(isTableRight(arrived), "the table of the round is another");
      assert.equal(JSON.stringify(arrived), JSON.stringify(view), "the changes give another view");
      return arrived;
    };
  });
  const host = await createFairHost({ clock, engine: ENGINE, onView: (seat, view) => {
    views[seat] = view;
    try {
      if (online[seat] && seat < size) guests[seat].saw(lines[seat](cheat(seat, view)));
    } catch (error) {
      problems.push(error);
    }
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
  online.forEach((_, seat) => guests[seat].saw(lines[seat](cheat(seat, views[seat]))));
  assert.deepEqual(problems, []);
  const proof = await host.proof();
  host.up(0);
  host.action(0, { type: "endTurn" });
  assert.deepEqual(await host.proof(), proof);
  return { guests, proof };
}

if (OF_PROGRAM) {
  const folder = process.argv[3] ?? "target/proofs";
  const files = (await readdir(folder)).slice(0, Number(process.argv[4] ?? 8));
  assert.ok(files.length > 0);
  for (const file of files) {
    const game = JSON.parse(await readFile(`${folder}/${file}`, "utf8"));
    const proof = JSON.parse(game.proof);
    for (const seat of proof.luck.keys()) {
      const sent = proof.log.filter(([, what, from]) => what === "action" && from === seat).map(([, , , action]) => JSON.stringify(action));
      const memory = (tables) => JSON.stringify({ commit: game.commit, number: proof.luck[seat], sent, tables, broken: false });
      const verdict = await createWitness({ get: () => memory(game.tables), set() {} }).check(proof, seat);
      assert.deepEqual(verdict, { ok: true, code: game.code }, `${file}, player ${seat}`);
      const [round] = Object.keys(game.tables).slice(-1);
      const cheated = { ...game.tables, [round]: `${game.tables[round]}1` };
      assert.equal((await createWitness({ get: () => memory(cheated), set() {} }).check(proof, seat)).ok, false);
    }
  }
  console.log(`${files.length} games of the Java program verified by the page, with the same tables and the same code`);
  process.exit(0);
}

/** As the guests receive it. */
function delivered(proof) {
  const collect = collector();
  const messages = split(proof).map((message) => JSON.parse(JSON.stringify(message)));
  assert.ok(messages.every((message) => JSON.stringify(message).length < 60000));
  return messages.map(collect).at(-1);
}

let checks = 0;
const sizes = { whole: [], view: [], patch: [] };
const middle = (list) => list.sort((a, b) => a - b)[list.length >> 1];
for (const [before, after] of [[1, 1], [1, 2], [null, {}], [{}, null], [[], {}], [[1], [1, 2]], [[1, 2], [1, 3]], [{ a: 1 }, { b: 1 }], [{ a: [1] }, { a: [] }],
  [{ a: { b: null }, c: "x" }, { a: { b: [0] }, c: "x" }], [{ "0,1": "a" }, { "0,1": "b" }]]) {
  const old = JSON.stringify(before);
  const changes = JSON.parse(JSON.stringify({ changes: diff(before, after) })).changes;
  assert.deepEqual(patch(before, changes), after);
  assert.equal(JSON.stringify(before), old);
}
assert.throws(() => patch({ a: 1 }, JSON.parse('{"__proto__":[1]}')));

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
console.log(`a whole view is ${middle(sizes.whole)} characters, its changes ${middle(sizes.patch)}`);
console.log(`${checks} tables compared at the beginning of a round`);
assert.ok(middle(sizes.patch) < 800);
assert.ok(checks > GAMES * 10);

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
await mustFind("the number of the guest changed", /non dipendono/, honest, (proof) => { proof.luck[1] = randomNumber(); });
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
// a change lost on the way is noticed at the next round
{
  const receive = viewReceiver();
  const views = [];
  const show = viewSender((message) => views.push(message), true);
  let lost = false;
  let noticed = false;
  await play(FIRST_SEED + 6, { cheat(seat, view) {
    if (seat !== 1 || noticed) return view;
    show(view);
    const message = JSON.parse(JSON.stringify(views.at(-1)));
    if (!lost && message.changes?.players?.[0]?.window) lost = true;
    else {
      try {
        noticed = !isTableRight(receive(message));
      } catch {
        noticed = true;
      }
    }
    return view;
  } });
  assert.ok(lost && noticed);
}
const twice = createWitness();
const first = twice.deal("a");
assert.equal(twice.deal("a"), first);
assert.notEqual(twice.deal("b"), first);
assert.match((await twice.check({ ...honest.proof }, 1, { engine: ENGINE })).reason, /più di una volta/);
found.push("the dice prepared twice");
assert.equal((await honest.guests[1].check({ ...honest.proof, luck: [honest.proof.luck[0], "", ""] }, 1, { engine: ENGINE })).ok, null);
const old = await honest.guests[1].check({ ...honest.proof, version: "old" }, 1);
assert.equal(old.ok, null);
console.log(`${found.length} ways to cheat found out: ${found.join(", ")}`);
