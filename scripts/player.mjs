// What the tests of the web version share: a player that moves by chance and a clock moved by hand.
import assert from "node:assert/strict";

export function randomFrom(seed) {
  let state = seed;
  return () => {
    state = (state + 0x6d2b79f5) | 0;
    let t = Math.imul(state ^ (state >>> 15), 1 | state);
    t = (t + Math.imul(t ^ (t >>> 7), 61 | t)) ^ t;
    return ((t ^ (t >>> 14)) >>> 0) / 2 ** 32;
  };
}

/** Time that passes only when the test says so. */
export class ManualClock {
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

/** Something that the page would let the player do. */
export function goodAction(view, random) {
  const below = (n) => Math.floor(random() * n);
  const pick = (list) => list[below(list.length)];
  const index = (list) => below(list.length);
  if (view.request === "WINDOW") return { type: "window", index: index(view.windows) };
  if (view.request === "MOVE") {
    const { dice, cards, onlyPass } = view.choices;
    const actions = [...dice.flatMap((free, index) => (free ? [{ type: "place", index }] : [])),
      ...cards.flatMap((card, index) => (card.usable ? [{ type: "toolCard", index }] : []))];
    assert.equal(onlyPass, actions.length === 0);
    return actions.length && random() < 0.8 ? pick(actions) : { type: "endTurn" };
  }
  if (view.choices.back && random() < 0.1) return { type: "cancel" };
  if (view.choices.enough && random() < 0.3) return { type: "enough" };
  if (view.request === "TOOL_CARD") return { type: "toolCard", index: index(view.toolCards) };
  if (view.request === "DRAFT_DIE") return { type: "answer", info: [index(view.draftPool)] };
  if (view.request === "VALUE") return { type: "answer", info: [1 + below(6)] };
  if (view.request === "STEP") return { type: "answer", info: [pick([1, -1])] };
  if (view.request === "TRACK_DIE") {
    const rounds = view.roundTrack.flatMap((dice, round) => (dice.length ? [round] : []));
    if (rounds.length === 0) return { type: "cancel" };
    const round = pick(rounds);
    return { type: "answer", info: [round, index(view.roundTrack[round])] };
  }
  assert.equal(view.request, "CELL");
  const cells = selectable(view);
  return cells.length ? { type: "answer", info: pick(cells) } : { type: view.choices.back ? "cancel" : "endTurn" };
}

export function selectable(view) {
  const rows = view.players[view.me].window?.rows ?? [];
  return rows.flatMap((row, i) => row.flatMap((cell, j) => (cell.selectable ? [[i, j]] : [])));
}
