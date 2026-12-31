/* The small films of the guide: dice that go to the window, with a tick or a cross. The Java program plays the same file. */
import { button, el, signed, svg } from "./dom.mjs";
import { count, dieFace, dieView, windowGrid } from "./pieces.mjs";
import { picture } from "./pictures.mjs";

const FLIGHT = 650;
const READING = 1900;
const REST = 2200;
const LETTERS = { R: "RED", Y: "YELLOW", G: "GREEN", B: "BLUE", P: "PURPLE" };

/* The texts and the films. */
export const guide = await (await fetch(new URL("./guide.json", import.meta.url))).json();

const readDie = (text) => ({ color: LETTERS[text[0]], value: Number(text[1]) });

/** "." empty cell, "B5" a die, "b" a cell for a color, "5" a cell for a value. */
function readCell(text) {
  const cell = { die: null, value: 0, color: null };
  if (/^\d$/.test(text)) cell.value = Number(text);
  else if (text.length === 2) cell.die = readDie(text);
  else cell.color = LETTERS[text.toUpperCase()] ?? null;
  return cell;
}

function drawing(name) {
  const [height, path] = guide.drawings[name];
  return svg("svg", { viewBox: `0 0 40 ${height}` }, svg("path", { d: path }));
}

const verdict = (ok) => el("span", { class: `verdict ${ok ? "yes" : "no"}` }, drawing(ok ? "yes" : "no"));
const arrow = (kind) => el("li", { class: `arrow to-${kind}` }, drawing(kind));

/** What the film says to who can't see it. */
const story = ({ steps }) => steps.map(({ ok, points, say }) =>
  `${ok == null ? "" : ok ? "Sì: " : "No: "}${say}${points == null ? "" : `, ${signed(points)}`}`).join(". ");

/** The turns of a round: a line that goes to the last player, and one that comes back under it. */
function roundPath(names) {
  const turn = (name, number) => el("li", { class: "turn" }, el("span", {}, `${number}. ${name}`), el("span", { class: "turn-die" }));
  const there = names.map((name, index) => turn(name, index + 1));
  const back = names.map((name, index) => turn(name, 2 * names.length - index));
  const line = (turns, kind) => turns.flatMap((node, index) => (index ? [arrow(kind), node] : [node]));
  return {
    node: el("ol", { class: "round-path" }, line(there, "right"), arrow("turn"), line(back, "left")),
    turns: [...there, ...back.reverse()],
  };
}

function rankingTable({ names, rows }) {
  const lines = rows.map(([label, ...values]) => el("tr", {}, el("th", { scope: "row" }, label), values.map((value) => el("td", {}, String(value)))));
  const heads = names.map((name) => el("th", { scope: "col" }, name));
  return { node: el("table", { class: "film-ranking" }, el("tr", {}, el("td"), heads), lines), lines, heads };
}

/** @returns { node, play, stop }: it goes round until it is stopped. */
export function film(scene) {
  const still = matchMedia("(prefers-reduced-motion: reduce)").matches;
  const stage = el("div", { class: "stage", "aria-hidden": "true" });
  const say = el("p", { class: "say", "aria-hidden": "true" }, "\u00a0");
  const toggle = button("Ferma", () => (run ? stop() : play()), { class: "quiet" });
  const node = el("div", { class: "film" }, el("p", { class: "visually-hidden" }, story(scene)), stage, el("div", { class: "film-line" }, say, toggle));
  let run = null; // the round that is playing: a new one makes the old one end

  let grid, dice, card, tokens, total, path, ranking, sum, left, placed;
  const cellAt = ([row, column]) => grid.children[row * 5 + column];

  function build() {
    sum = 0;
    left = scene.tokens;
    placed = [];
    say.textContent = "\u00a0";
    say.classList.remove("no");
    if (scene.round) {
      path = roundPath(scene.round);
      stage.replaceChildren(path.node);
      return;
    }
    if (scene.ranking) {
      ranking = rankingTable(scene.ranking);
      stage.replaceChildren(ranking.node);
      return;
    }
    grid = windowGrid({ rows: scene.window.map((row) => row.split(" ").map(readCell)) }, { label: "" });
    dice = (scene.reserve ?? []).map((text) => dieView(readDie(text)));
    card = scene.card == null ? null : el("div", { class: "film-card" }, picture({ picture: `tool-${scene.card}` }));
    tokens = left == null ? null : el("span", {}, count(left, "segnalino", "segnalini"));
    total = scene.total ? el("strong", { class: "film-total" }, "0 punti") : null;
    stage.replaceChildren(grid, el("div", { class: "film-side" }, card, dice.length > 0 && el("div", { class: "film-dice" }, dice.map((die) => el("span", { class: "film-place" }, die))), tokens, total));
  }

  /** From the reserve to a cell, or back. */
  async function fly(die, cell, back) {
    if (still) return;
    const from = die.getBoundingClientRect();
    const to = cell.getBoundingClientRect();
    const frames = [{ transform: "none" }, { transform: `translate(${to.left - from.left}px, ${to.top - from.top}px) scale(${to.width / from.width})` }];
    if (back) frames.reverse();
    die.classList.add("flying");
    await die.animate(frames, { duration: FLIGHT, easing: "ease-in-out", fill: "forwards" }).finished;
  }

  function land(die) {
    die.getAnimations().forEach((animation) => animation.cancel());
    die.classList.remove("flying");
  }

  async function place(step, wait) {
    const die = dice[step.die];
    const cell = cellAt(step.to);
    await fly(die, cell);
    await wait(0);
    const full = cell.cloneNode(false);
    full.className = "cell full";
    full.append(die.firstElementChild.cloneNode(true), verdict(step.ok));
    cell.replaceWith(full);
    land(die);
    die.classList.add("gone");
    placed[step.die] = { full, cell };
    await wait(READING);
    full.querySelector(".verdict").remove();
    if (!step.ok) await takeBack(step.die, wait);
  }

  async function takeBack(index, wait) {
    const { full, cell } = placed[index];
    full.replaceWith(cell);
    dice[index].classList.remove("gone");
    await fly(dice[index], cell, true);
    await wait(0);
    land(dice[index]);
  }

  async function turnOver(step, wait) {
    const die = dice[step.use];
    card.classList.add("used");
    if (tokens) tokens.textContent = count(left -= step.cost, "segnalino", "segnalini");
    die.classList.add("turning");
    await wait(300);
    die.replaceChildren(dieFace({ ...readDie(scene.reserve[step.use]), value: step.value }));
    await wait(READING);
  }

  /** In the solo mode a die pays the card and leaves the game. */
  async function pay(step, wait) {
    const die = dice[step.pay];
    card.classList.add("used");
    die.classList.add("pick");
    await wait(READING);
    die.classList.remove("pick");
    die.classList.add("gone");
  }

  async function score(step, wait) {
    const chosen = step.cells.map(cellAt);
    for (const cell of grid.children) cell.classList.toggle("out", chosen.length > 0 && !chosen.includes(cell));
    chosen.forEach((cell) => cell.classList.add("source"));
    sum += step.points;
    total.replaceChildren(count(sum, "punto", "punti"), el("span", { class: `film-gain${step.points < 0 ? " less" : ""}` }, signed(step.points)));
    await wait(READING + 400);
    for (const cell of grid.children) cell.classList.remove("source", "out");
  }

  async function choose(step, wait) {
    const chosen = step.choose === "all" ? [...dice, card] : [dice[step.choose], ...step.cells.map(cellAt)];
    chosen.forEach((piece) => piece.classList.add("pick"));
    await wait(READING + 400);
    chosen.forEach((piece) => piece.classList.remove("pick"));
  }

  async function act(step, wait) {
    say.textContent = step.say;
    say.classList.toggle("no", step.ok === false);
    if (step.die != null) return place(step, wait);
    if (step.pay != null) return pay(step, wait);
    if (step.use != null) return turnOver(step, wait);
    if (step.points != null) return score(step, wait);
    if (step.choose != null) return choose(step, wait);
    if (step.back != null) await takeBack(step.back, wait);
    if (step.turn != null) {
      path.turns.forEach((turn, index) => turn.classList.toggle("now", index === step.turn));
      path.turns[step.turn].lastElementChild.replaceChildren(dieView(readDie(step.gets)));
    }
    if (step.row != null) {
      ranking.lines.forEach((line, index) => line.classList.toggle("now", index === step.row));
      if (step.winner != null) ranking.heads[step.winner].append(verdict(true));
    }
    await wait(READING);
  }

  async function play() {
    const mine = run = {};
    toggle.textContent = "Ferma";
    const wait = (time) => new Promise((next, end) => { setTimeout(() => (run === mine ? next() : end(mine)), time); });
    try {
      for (;;) {
        build();
        await wait(700);
        for (const step of scene.steps) await act(step, wait);
        await wait(REST);
      }
    } catch (reason) {
      if (reason !== mine) throw reason; // otherwise it was only stopped
    }
  }

  function stop() {
    run = null;
    toggle.textContent = "Riparti";
  }

  build();
  return { node, play, stop };
}
