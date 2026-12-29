import { dieLabel } from "./pieces.mjs";

const key = (die) => (die ? `${die.color}${die.value}` : "");

/**
 * What the other players did between two views.
 * @returns { text, marks } text for the player, marks: Map from player to the set of "row,column" just filled.
 */
export function changes(before, after) {
  const texts = [];
  const marks = new Map();
  if (before?.phase !== "play" || after.phase === "lobby") return { texts, marks };
  after.players.forEach((player, index) => {
    const old = before.players[index];
    if (index === after.me || !old) return;
    if (old.online && !player.online) texts.push(`${player.name} non è più in collegamento.`);
    if (!old.online && player.online) texts.push(`${player.name} è di nuovo in gioco.`);
    if (!old.window || !player.window) return;
    const filled = [];
    player.window.rows.forEach((line, row) => line.forEach((cell, column) => {
      if (cell.die && key(cell.die) !== key(old.window.rows[row][column].die)) filled.push({ row, column, die: cell.die });
    }));
    if (!filled.length) return;
    marks.set(index, new Set(filled.map(({ row, column }) => `${row},${column}`)));
    texts.push(`${player.name} ha piazzato ${filled.map(({ die }) => dieLabel(die)).join(" e ")}.`);
  });
  const active = before.players.findIndex((player) => player.playing);
  if (active >= 0 && active !== after.me) {
    after.toolCards.forEach((card, index) => {
      if (card.cost > (before.toolCards[index]?.cost ?? card.cost)) texts.push(`${after.players[active].name} ha usato ${card.name}.`);
    });
  }
  return { texts, marks };
}
