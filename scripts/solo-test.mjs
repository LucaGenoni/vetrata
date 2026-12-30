// Plays whole solo games through docs/game/host.mjs, one for each difficulty in turn.
// node scripts/solo-test.mjs [games] [wasm|js] [first seed]
import assert from "node:assert/strict";
import { createHash } from "node:crypto";
import { readFile } from "node:fs/promises";
import { goodAction, ManualClock, randomFrom } from "./player.mjs";

const GAMES = Number(process.argv[2] ?? 100);
const ENGINE = process.argv[3] ?? "wasm";
const FIRST_SEED = Number(process.argv[4] ?? 1);

// Node can't fetch a file
globalThis.fetch = async (url) => new Response(await readFile(url));

const { createHost } = await import("../docs/game/host.mjs");
const { isTableRight } = await import("../docs/table.mjs");

const total = { games: 0, moves: 0, paid: 0, cancelled: 0, won: 0, lost: 0 };

async function play(seed) {
  const random = randomFrom(seed);
  const difficulty = 1 + (seed % 5);
  const clock = new ManualClock();
  let view;
  const host = await createHost({ clock, engine: ENGINE, onView: (seat, next) => { view = next; } });
  assert.equal(typeof host.startSolo(difficulty), "string"); // nobody has joined
  assert.deepEqual(host.join("Tu"), { seat: 0 });
  for (const wrong of [0, 6, 1.5, "3", undefined]) assert.equal(typeof host.startSolo(wrong), "string");
  assert.equal(host.startSolo(difficulty, createHash("sha256").update(`solo ${seed}`).digest("hex")), null);
  let steps = 0;
  while (view.phase !== "end") {
    assert.ok(++steps < 5000, "the game never ends");
    assert.equal(view.secondsLeft, null);
    assert.equal(clock.tasks.size, 0);
    assert.equal(view.players.length, 1);
    assert.equal(view.toolCards.length, difficulty);
    assert.equal(view.objectives.length, 3);
    assert.equal(view.choices.changeBreak, false);
    assert.ok(isTableRight(view), "the table is not the one of the game");
    assert.equal(view.solo.target, view.roundTrack.flat().reduce((sum, die) => sum + die.value, 0));
    assert.notEqual(view.request, "NONE");
    let action = goodAction(view, random);
    // only the dice that pay can be chosen
    if (view.request === "DRAFT_DIE") {
      const free = view.choices.dice.flatMap((can, index) => (can ? [index] : []));
      assert.ok(free.length > 0);
      action = { type: "answer", info: [free[Math.floor(random() * free.length)]] };
    }
    // a player can give up at any point, also a move that leads nowhere
    if (view.phase === "play" && random() < 0.02) action = { type: "endTurn" };
    const used = view.toolCards.filter((card) => card.cost === 0).length;
    host.action(0, action);
    total.moves++;
    const now = view.toolCards.filter((card) => card.cost === 0).length;
    if (now > used) total.paid++;
    if (now < used) total.cancelled++;
  }
  assert.equal(view.round, 10);
  assert.equal(view.solo.won, view.podium.rows[0].values.at(-1) > view.solo.target);
  total[view.solo.won ? "won" : "lost"]++;
  total.games++;
}

const begin = performance.now();
for (let seed = FIRST_SEED; seed < FIRST_SEED + GAMES; seed++) {
  try {
    await play(seed);
  } catch (error) {
    console.error(`Game ${seed} failed`);
    throw error;
  }
}
if (GAMES >= 20) assert.ok(total.paid > 0 && total.cancelled > 0, "no card paid or given back");
console.log(`${ENGINE}: solo in ${Math.round(performance.now() - begin)} ms`, total);
