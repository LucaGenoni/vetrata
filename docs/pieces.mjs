import { el, signed, svg } from "./dom.mjs";

const COLORS = { RED: "Rosso", YELLOW: "Giallo", GREEN: "Verde", BLUE: "Blu", PURPLE: "Viola" };

/** Places of the dots in a 3x3 grid, for each value. */
export const DOTS = [[], [4], [0, 8], [0, 4, 8], [0, 2, 6, 8], [0, 2, 4, 6, 8], [0, 2, 3, 5, 6, 8]];

export const colorName = (color) => COLORS[color] ?? "";
const colorClass = (color) => (COLORS[color] ? color.toLowerCase() : "");

/** The English initial, because in Italian green and purple start with the same letter. */
export const sign = (color) => (COLORS[color] ? color[0] : "");

export const dieLabel = (die) => `${colorName(die.color)} ${die.value}`;

export const count = (number, one, many) => `${number} ${number === 1 ? one : many}`;

function dots(value, height) {
  return (DOTS[value] ?? []).map((place) => svg("circle", {
    cx: 20 + ((place % 3) - 1) * 10.5, cy: height / 2 + (Math.floor(place / 3) - 1) * height * 0.29, r: 3.1,
  }));
}

function text(content, y, size) {
  const node = svg("text", { x: 20, y, "font-size": size, "text-anchor": "middle" });
  node.textContent = content;
  return node;
}

/** A die: dots and the sign of its color. A small one has a digit, because the dots would be too tiny. */
export function dieFace(die, small = false) {
  const face = svg("svg", { viewBox: "0 0 40 40", class: `die ${colorClass(die.color)} v${die.value}`, "aria-hidden": "true" });
  face.append(svg("rect", { x: 0.75, y: 0.75, width: 38.5, height: 38.5, rx: 4 }));
  if (small) face.append(text(die.value, 19, 19), text(sign(die.color), 35, 14.5));
  else face.append(...dots(die.value, 29), text(sign(die.color), 36.2, 11.5));
  return face;
}

/** A die that is only shown. */
export function dieView(die, small = false, out = false) {
  return el("span", { class: `die-box${out ? " out" : ""}`, role: "img", "aria-label": dieLabel(die) }, dieFace(die, small));
}

function restriction(cell, small) {
  const face = svg("svg", { viewBox: "0 0 40 40", "aria-hidden": "true" });
  if (cell.color) face.append(text(sign(cell.color), small ? 26 : 25.5, small ? 17 : 15));
  else if (cell.value) face.append(...dots(cell.value, 40));
  return face;
}

function cellLabel(cell, row, column) {
  const place = `Riga ${row + 1}, colonna ${column + 1}`;
  const rule = cell.color ? `solo ${colorName(cell.color).toLowerCase()}` : cell.value ? `solo valore ${cell.value}` : "";
  if (cell.die) return `${place}: ${dieLabel(cell.die)}`;
  return `${place}: vuota${rule && `, ${rule}`}`;
}

/**
 * The 4x5 cells of a window.
 * @param onPick called with row and column; without it no cell can be chosen.
 * @param gains  for each cell, how the die in hand changes the points there ({ total }), or null.
 * @param sources for each "row,column" of a die that gives the points looked at, its mark; null if none is looked at.
 * @param scheme true to draw the restrictions of all the cells, as if there were no dice.
 * @param marks  set of "row,column" to point out.
 */
export function windowGrid(window, { label, small = false, onPick = null, marks = new Set(), gains = [], sources = null, scheme = false }) {
  const cells = window.rows.flatMap((line, row) => line.map((full, column) => {
    const cell = scheme ? { ...full, die: null } : full;
    const pick = onPick && cell.selectable;
    const gain = gains[row]?.[column]?.total;
    const marked = marks.has(`${row},${column}`);
    const source = sources?.[`${row},${column}`];
    const kind = cell.die ? "full" : cell.color ? colorClass(cell.color) : cell.value ? "value" : "";
    return el(pick ? "button" : "span", {
      type: pick ? "button" : null,
      role: pick ? null : "img",
      class: `cell ${kind}${pick ? " pick" : ""}${marked ? " marked" : ""}${source ? " source" : sources && !pick ? " out" : ""}`,
      "aria-label": cellLabel(cell, row, column) + (marked ? ", ultima mossa" : "") + (source ? `, dà punti: ${source}` : "") + (gain == null ? "" : `, ${signed(gain)} punti`),
      "data-row": row, "data-column": column, "data-key": `cell-${row}-${column}`,
      onclick: pick ? () => onPick(row, column) : null,
    }, cell.die ? dieFace(cell.die, small) : restriction(cell, small),
      gain != null && el("span", { class: "gain", "aria-hidden": "true" }, signed(gain)), source && el("span", { class: "source-mark", "aria-hidden": "true" }, source));
  }));
  return el("div", { class: `window${small ? " small" : ""}`, role: "group", "aria-label": label }, cells);
}

/** A window as small as a stamp, only with its colors. */
export function stamp(window, marks = new Set()) {
  return el("span", { class: "stamp" }, window.rows.flatMap((line, row) => line.map((cell, column) => el("span", {
    class: `cell ${cell.die ? `face ${colorClass(cell.die.color)} v${cell.die.value}` : cell.color ? colorClass(cell.color) : cell.value ? "value" : ""}`
      + (marks.has(`${row},${column}`) ? " marked" : ""),
  }))));
}

/** A die that is only a spot of color. */
export const spot = (die) => el("span", { class: `spot face ${colorClass(die.color)} v${die.value}` });

/** A finished window, to show what the game is about. */
export function sampleWindow() {
  const letters = { R: "RED", Y: "YELLOW", G: "GREEN", B: "BLUE", P: "PURPLE" };
  const rows = ["R5 B3 G1 Y6 P2", "G2 Y6 P4 B5 R3", "P4 R1 B3 G2 Y6", "Y1 G5 R6 P4 B2"].map((line) => line.split(" ")
    .map(([color, value]) => ({ die: { value: Number(value), color: letters[color] }, value: 0, color: null })));
  return windowGrid({ rows }, { label: "Vetrata finita" });
}
