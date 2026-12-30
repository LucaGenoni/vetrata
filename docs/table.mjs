/* What is on the table and everybody can see, in one line. The game writes the same from its own model (TableText.java)
   at the beginning of each round: if the two are different, some change has been lost on the way. */

const dieText = ({ color, value }) => color[0] + value;
const diceText = (dice) => dice.map(dieText).join("");

export function tableText({ draftPool, roundTrack, toolCards, players }) {
  return [diceText(draftPool), roundTrack.map(diceText).join("/"), toolCards.map(({ cost }) => cost).join(","),
    ...players.map(({ tokens, window }) => `${tokens}:${window ? window.rows.flat().map(({ die }) => (die ? dieText(die) : ".")).join("") : ""}`)].join("|");
}

/** Finds mistakes, not frauds. */
export function sum(text) {
  let one = 7;
  let other = 0x811c9dc5;
  for (let i = 0; i < text.length; i++) {
    one = (Math.imul(one, 31) + text.charCodeAt(i)) | 0;
    other = Math.imul(other ^ text.charCodeAt(i), 16777619);
  }
  return `${(one >>> 0).toString(16)}-${(other >>> 0).toString(16)}`;
}

/** @returns false only for a view that comes with a check and does not match it. */
export const isTableRight = (view) => !view.check || view.check.sum === sum(tableText(view));
