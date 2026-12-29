// Plays whole games through docs/game/host.mjs with right, wrong and malformed moves, disconnections and returns.
// node scripts/web-test.mjs [games] [wasm|js] [first seed]
import assert from "node:assert/strict";
import { readFile } from "node:fs/promises";

const GAMES = Number(process.argv[2] ?? 60);
const ENGINE = process.argv[3] ?? "wasm";
const FIRST_SEED = Number(process.argv[4] ?? 1);
const TURN = 90;
const COME_BACK = 60;
const BREAK = 300;

// Node can't fetch a file
globalThis.fetch = async (url) => new Response(await readFile(url));

const { createHost } = await import("../docs/game/host.mjs");

const MALFORMED = [
  undefined, null, 3, "place", [], {}, { type: null }, { type: "constructor" }, { type: "window" }, { type: "answer" },
  { type: "answer", info: null }, { type: "answer", info: "00" }, { type: "answer", info: [null] },
  { type: "answer", info: [0.5, 1] }, { type: "answer", info: [1e30] }, { type: "answer", info: [2 ** 31, 0] },
  { type: "answer", info: Array(5000).fill(1) }, { type: "toolCard", index: "1" }, { type: "window", index: {} },
  { type: "x".repeat(100000) }, { type: "answer", info: [[1]] }, JSON.parse("[".repeat(3000) + "]".repeat(3000)),
];

function randomFrom(seed) {
  let state = seed;
  return () => {
    state = (state + 0x6d2b79f5) | 0;
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 2 ** 32;
  };
}

// Time that passes only when the test says so.
class ManualClock {
  time = 0;
  tasks = new Map();
  last = 0;
  now = () => this.time;
  schedule = (task, milliseconds) => {
    this.tasks.set(++this.last, { task, at: this.time + milliseconds });
    return this.last;
  };
  cancel = (id) => this.tasks.delete(id);

  advance(seconds) {
    this.time += seconds * 1000;
    for (const [id, { task, at }] of [...this.tasks]) {
      if (at <= this.time && this.tasks.delete(id)) task();
    }
  }
}

class Game {
  views = [];
  updates = [];
  count = { moves: 0, refused: 0, malformed: 0, downs: 0, ups: 0, timeouts: 0, breaks: 0, requests: new Set() };

  constructor(seed) {
    this.random = randomFrom(seed);
    this.size = 2 + (seed % 3);
    this.online = Array(this.size).fill(true);
    this.clock = new ManualClock();
  }

  below = (n) => Math.floor(this.random() * n);
  pick = (list) => list[this.below(list.length)];

  async open() {
    this.host = await createHost({
      clock: this.clock,
      engine: ENGINE,
      onView: (seat, view) => {
        this.views[seat] = view;
        this.updates[seat] = (this.updates[seat] ?? 0) + 1;
      },
    });
    checkLobby(this);
  }

  async play() {
    await this.open();
    assert.equal(this.host.start(), null);
    assert.deepEqual(this.views.map((view) => view.secondsLeft), Array(this.size).fill(TURN));
    let steps = 0;
    while (this.views[0].phase !== "end") {
      assert.ok(++steps < 20000, "the game never ends");
      this.step();
      this.check();
    }
    this.checkEnd();
  }

  // One change of the game, that must reach each seat once.
  change(run) {
    this.updates.fill(0);
    run();
    assert.deepEqual(this.updates, Array(this.size).fill(1));
  }

  step() {
    const choice = this.random();
    if (choice < 0.003) this.down();
    else if (choice < 0.02) this.up();
    else if (choice < 0.03) this.timeout();
    else if (choice < 0.035) this.rest();
    else if (choice < 0.06) this.wrong(this.pick(MALFORMED), "malformed");
    else if (choice < 0.1) this.outOfTurn();
    else this.move();
  }

  down() {
    const seat = this.below(this.size);
    if (!this.online[seat]) return;
    this.count.downs++;
    this.online[seat] = false;
    this.change(() => this.host.down(seat));
    const { breakOwner, phase, players, secondsLeft } = this.views[0];
    if (breakOwner === null && phase === "play" && players[seat].playing) assert.equal(secondsLeft, COME_BACK);
  }

  up() {
    const seat = this.online.indexOf(false);
    if (seat < 0) return;
    this.count.ups++;
    this.online[seat] = true;
    this.change(() => this.host.up(seat));
  }

  timeout() {
    const left = this.views[0].secondsLeft;
    this.clock.advance(1);
    assert.equal(this.clock.tasks.size, 1);
    this.count.timeouts++;
    this.change(() => this.clock.advance(left - 1));
  }

  // A player stops the time, others lose the connection in the meantime, then the game goes on.
  rest() {
    const present = this.seats((view, seat) => this.online[seat]);
    if (present.length < 2 || this.views[0].phase === "end") return;
    const owner = this.pick(present);
    const [other] = present.filter((seat) => seat !== owner);
    const left = this.views[0].secondsLeft;
    const waiting = this.views[0].players.some((player) => player.playing && !player.online);
    this.count.breaks++;
    this.change(() => this.host.action(owner, { type: "pause" }));
    for (const view of this.views) {
      assert.equal(view.breakOwner, owner);
      assert.equal(view.request, "NONE");
      assert.equal(view.secondsLeft, BREAK);
    }
    for (const type of ["endTurn", "pause", "resume", "cancel"]) {
      this.change(() => this.host.action(other, { type }));
      assert.equal(this.views[other].notice.kind, "error");
    }
    if (this.random() < 0.5) this.down();
    if (this.random() < 0.5) this.up();
    if (this.online[owner] && this.random() < 0.7) this.change(() => this.host.action(owner, { type: "resume" }));
    else this.change(() => this.clock.advance(BREAK));
    assert.equal(this.views[0].breakOwner, null);
    if (!waiting && this.online.every(Boolean)) assert.equal(this.views[0].secondsLeft, left);
  }

  // The board stays as it is and the player reads an error.
  wrong(action, kind) {
    if (!this.online.includes(true)) return;
    const seat = this.pick(this.seats((view, seat) => this.online[seat]));
    const before = board(this.views[seat]);
    const request = this.views[seat].request;
    this.count[kind]++;
    this.change(() => this.host.action(seat, action));
    assert.equal(this.views[seat].notice.kind, "error");
    assert.notEqual(this.views[seat].notice.text, "");
    assert.equal(this.views[seat].request, request);
    assertSame(board(this.views[seat]), before);
  }

  outOfTurn() {
    const waiting = this.seats((view, seat) => this.online[seat] && view.request === "NONE");
    if (waiting.length === 0) return;
    const seat = this.pick(waiting);
    const before = board(this.views[seat]);
    this.count.refused++;
    this.change(() => this.host.action(seat, this.anyAction()));
    assert.equal(this.views[seat].notice.kind, "error");
    assert.equal(this.views[seat].request, "NONE");
    assertSame(board(this.views[seat]), before);
  }

  seats(filter) {
    return this.views.map((view, seat) => seat).filter((seat) => filter(this.views[seat], seat));
  }

  move() {
    const asked = this.seats((view, seat) => this.online[seat] && view.request !== "NONE");
    if (asked.length === 0) return;
    const seat = this.pick(asked);
    this.count.moves++;
    this.count.requests.add(this.views[seat].request);
    const good = this.random() >= 0.1;
    const { request } = this.views[seat];
    const action = good ? this.goodAction(this.views[seat]) : this.anyAction();
    this.change(() => this.host.action(seat, action));
    // what is shown as possible is never refused
    if (good && ["MOVE", "CELL"].includes(request)) assert.notEqual(this.views[seat].notice.kind, "error", JSON.stringify(action));
  }

  anyAction() {
    const number = () => this.below(8) - 1;
    return this.pick([
      { type: "window", index: number() }, { type: "place" }, { type: "place", index: number() },
      { type: "tool" }, { type: "toolCard", index: number() },
      { type: "answer", info: [] }, { type: "answer", info: [number()] }, { type: "answer", info: [number(), number()] },
      { type: "cancel" }, { type: "enough" }, { type: "endTurn" },
    ]);
  }

  // Something that the page would let the player do.
  goodAction(view) {
    const index = (list) => this.below(list.length);
    if (view.request === "WINDOW") return { type: "window", index: index(view.windows) };
    if (view.request === "MOVE") {
      const { dice, cards, onlyPass } = view.choices;
      const actions = [...dice.flatMap((free, index) => (free ? [{ type: "place", index }] : [])),
        ...cards.flatMap((card, index) => (card.usable ? [{ type: "toolCard", index }] : []))];
      assert.equal(onlyPass, actions.length === 0);
      return actions.length && this.random() < 0.8 ? this.pick(actions) : { type: "endTurn" };
    }
    if (view.choices.back && this.random() < 0.1) return { type: "cancel" };
    if (view.choices.enough && this.random() < 0.3) return { type: "enough" };
    if (view.request === "TOOL_CARD") return { type: "toolCard", index: index(view.toolCards) };
    if (view.request === "DRAFT_DIE") return { type: "answer", info: [index(view.draftPool)] };
    if (view.request === "VALUE") return { type: "answer", info: [1 + this.below(6)] };
    if (view.request === "STEP") return { type: "answer", info: [this.pick([1, -1])] };
    if (view.request === "TRACK_DIE") {
      const rounds = view.roundTrack.flatMap((dice, round) => (dice.length ? [round] : []));
      if (rounds.length === 0) return { type: "cancel" };
      const round = this.pick(rounds);
      return { type: "answer", info: [round, index(view.roundTrack[round])] };
    }
    assert.equal(view.request, "CELL");
    const cells = selectable(view);
    return cells.length ? { type: "answer", info: this.pick(cells) } : { type: view.choices.back ? "cancel" : "endTurn" };
  }

  check() {
    this.views.forEach((view, seat) => this.checkView(view, seat));
    const shared = this.views.map(common);
    for (const other of shared) assertSame(other, shared[0]);
    const { phase } = this.views[0];
    const current = this.views[0].players.findIndex((player) => player.playing);
    const asked = this.seats((view) => view.request !== "NONE");
    if (phase === "end") assert.deepEqual(asked, []);
    else if (phase === "play") {
      // who is missing is waited for only in their turn
      assert.deepEqual(asked, this.online[current] ? [current] : []);
    } else {
      assert.deepEqual(asked, this.seats((view, seat) => this.online[seat] && view.players[view.me].window === null));
    }
    this.views.forEach((view, seat) => {
      if (this.online[seat]) assert.equal(view.prompt.startsWith("Si aspetta il rientro"), phase === "play" && !this.online[current]);
    });
  }

  checkView(view, seat) {
    assert.equal(view.me, seat);
    assert.equal(view.players.length, this.size);
    assert.deepEqual(view.players.map((player) => player.online), this.online);
    assert.equal(view.windows.length, 4);
    assert.equal(view.toolCards.length, 3);
    assert.equal(view.objectives.length, 4);
    assert.equal(view.rounds, 10);
    assert.equal(view.turns, 2 * this.size);
    assert.notEqual(view.prompt, "");
    if (view.phase === "end") assert.equal(view.secondsLeft, null);
    else assert.ok(view.secondsLeft > 0 && view.secondsLeft <= TURN);
    assert.ok(view.request === "CELL" || selectable(view).length === 0);
    this.checkSecrets(view, seat);
  }

  checkSecrets(view, seat) {
    assert.equal(view.objectives.filter((objective) => objective.color !== null).length, 1);
    const text = JSON.stringify(view);
    this.views.forEach((other, otherSeat) => {
      if (otherSeat !== seat) assert.ok(!text.includes(JSON.stringify(secret(other).name)), "a secret objective is shown");
    });
  }

  checkEnd() {
    const { podium } = this.views[0];
    assert.equal(this.clock.tasks.size, 0);
    if (podium === null) {
      assert.ok(this.online.filter(Boolean).length < 2);
      return;
    }
    assert.deepEqual(podium.rows.map((row) => row.player).sort(), this.online.map((_, seat) => seat));
    const totals = podium.rows.map((row) => row.values.at(-1));
    assert.deepEqual(totals, [...totals].sort((a, b) => b - a));
    for (const row of podium.rows) assert.equal(row.values.length, podium.columns.length);
    for (const row of podium.rows) assert.equal(this.views[row.player].points, row.values.at(-1));
  }
}

// The text is compared first because it is much faster.
function assertSame(actual, expected) {
  if (JSON.stringify(actual) !== JSON.stringify(expected)) assert.deepEqual(actual, expected);
}

const secret = (view) => view.objectives.find((objective) => objective.color !== null);

function selectable(view) {
  const rows = view.players[view.me].window?.rows ?? [];
  return rows.flatMap((row, i) => row.flatMap((cell, j) => (cell.selectable ? [[i, j]] : [])));
}

const withoutChoice = (window) => window && { ...window, rows: window.rows.map((row) => row.map(({ selectable, ...cell }) => cell)) };

// What is on the table, the same for all the players.
function common(view) {
  const { phase, secondsLeft, round, turn, toolCards, draftPool, roundTrack, podium } = view;
  const objectives = view.objectives.filter((objective) => objective.color === null);
  // the points of the private objective come only to its owner
  view.players.forEach((player, index) => assert.ok(index === view.me || player.sources.length <= objectives.length, "A secret has been told"));
  const players = view.players.map((player) => ({
    ...player, window: withoutChoice(player.window), sources: player.sources.slice(0, objectives.length),
  }));
  return { phase, secondsLeft, round, turn, toolCards, draftPool, roundTrack, podium, players, objectives };
}

const board = (view) => ({ ...common(view), windows: view.windows, points: view.points });

function checkLobby(game) {
  const { host, views } = game;
  assert.equal(typeof host.start(), "string");
  assert.deepEqual(host.join("  Zoë   Ñandú 2 "), { seat: 0 });
  assert.equal(views[0].phase, "lobby");
  assert.equal(views[0].players[0].name, "Zoë Ñandú 2");
  assert.equal(typeof host.start(), "string");
  for (const name of ["zoë ñandú 2", "<b>", "a\u001b[2J", "x".repeat(21), "😀", {}]) {
    assert.equal(typeof host.join(name).error, "string", String(name));
  }
  assert.deepEqual(host.join("Via"), { seat: 1 });
  assert.deepEqual(host.join(null), { seat: 2 });
  host.leave(1);
  host.leave(7);
  host.leave(undefined);
  assert.deepEqual(views[2].players.map((player) => player.name), ["Zoë Ñandú 2", "Anon1"]);
  assert.equal(views[2].me, 1);
  host.action(0, { type: "place" });
  assert.equal(views[0].notice.kind, "error");
  host.leave(2);
  views.length = 1;
  for (let seat = 1; seat < game.size; seat++) assert.deepEqual(host.join(`Giocatore ${seat}`), { seat });
  if (game.size === 4) assert.equal(typeof host.join("Quinto").error, "string");
  game.updates = Array(game.size).fill(0);
}

const total = { moves: 0, refused: 0, malformed: 0, downs: 0, ups: 0, timeouts: 0, breaks: 0, podiums: 0, ends: 0 };
const requests = new Set();
const sizes = {};
const begin = performance.now();
for (let seed = FIRST_SEED; seed < FIRST_SEED + GAMES; seed++) {
  const game = new Game(seed);
  try {
    await game.play();
  } catch (error) {
    console.error(`Game ${seed} failed`);
    throw error;
  }
  for (const key of Object.keys(game.count)) if (key !== "requests") total[key] += game.count[key];
  game.count.requests.forEach((request) => requests.add(request));
  if (game.views[0].podium) total.podiums++;
  else total.ends++;
  sizes[game.size] = (sizes[game.size] ?? 0) + 1;
}
if (GAMES >= 20) assert.equal(requests.size, 8, `requests seen: ${[...requests]}`);
console.log(`${ENGINE}: ${GAMES} games in ${Math.round(performance.now() - begin)} ms, by number of players`, sizes);
console.log(total);
