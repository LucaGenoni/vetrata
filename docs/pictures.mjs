/* The picture of each card: small drawings of what it does. The Java program draws the same file. */
import { el, svg } from "./dom.mjs";
import { DOTS } from "./pieces.mjs";

const SIZE = 48;
const pictures = await (await fetch(new URL("./pictures.json", import.meta.url))).json();

const dots = (value, x, y, size) => (DOTS[value] ?? []).map((place) => svg("circle", {
  cx: x + size * (0.24 + 0.26 * (place % 3)), cy: y + size * (0.24 + 0.26 * Math.floor(place / 3)), r: size * 0.1,
}));

const square = (x, y, size) => svg("rect", { x, y, width: size, height: size, rx: size * 0.14 });

const DRAW = {
  // a die that shows only its color has the shade of the middle
  die: (secret, x, y, size, color, value) => {
    const shade = (color === "SECRET" ? secret : color).toLowerCase();
    return svg("g", { class: `piece ${shade} v${value || 3}` }, square(x, y, size), ...dots(value, x, y, size));
  },
  cell: (secret, x, y, size, color, value) => svg("g", { class: `place ${color.toLowerCase()}` }, square(x, y, size), ...dots(value, x, y, size)),
  line: (secret, path) => svg("path", { class: "stroke", d: path }),
  fill: (secret, path, color) => svg("path", { class: `piece ${color.toLowerCase()} v3`, d: path }),
};

/** @param card a card of the view. The name is next to it, so the picture says nothing to who can't see it. */
export function picture(card) {
  const shapes = (pictures[card.picture] ?? []).map(([kind, ...values]) => DRAW[kind](card.color, ...values));
  return el("span", { class: "picture", "aria-hidden": "true" }, svg("svg", { viewBox: `0 0 ${SIZE} ${SIZE}` }, ...shapes));
}
