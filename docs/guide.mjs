import { button, el, openDialog } from "./dom.mjs";
import { dieView, windowGrid } from "./pieces.mjs";

const die = (value, color) => ({ value, color });

/** An empty window with some dice: [row, column, die]. */
function example(label, dice, marks) {
  const rows = Array.from({ length: 4 }, () => Array.from({ length: 5 }, () => ({ die: null, value: 0, color: null })));
  for (const [row, column, placed] of dice) rows[row][column].die = placed;
  return windowGrid({ rows }, { label, small: true, marks: new Set(marks) });
}

const pair = (answer, left, right, reason) => el("li", {}, dieView(left), dieView(right), el("strong", {}, answer), el("span", {}, reason));

export const TIE_RULE = "A parità di punti vince chi ne ha di più con l'obiettivo segreto, poi chi ha più segnalini rimasti, poi chi ha cominciato più tardi l'ultimo round.";

const term = (name, text) => el("div", {}, el("dt", {}, name), el("dd", {}, text));

/** The rules of the game. The game goes on behind them. */
export function openGuide() {
  const close = () => dialog.close();
  const dialog = openDialog("Guida",
    el("div", { class: "dialog-top" }, el("h2", { tabindex: "-1", autofocus: true }, "Guida"), button("Chiudi", close)),
    el("h3", {}, "Lo scopo"),
    el("p", {}, "Riempi la tua vetrata di dadi per raggiungere gli obiettivi. Dopo 10 round vince chi ha più punti."),
    example("Esempio di vetrata", [[0, 0, die(5, "BLUE")], [0, 1, die(2, "RED")], [1, 0, die(3, "YELLOW")],
      [1, 2, die(6, "GREEN")], [2, 1, die(1, "PURPLE")]]),
    el("h3", {}, "Dove piazzare i dadi"),
    el("p", {}, "Il primo dado va sul bordo. Ogni altro dado deve toccarne uno già piazzato, anche in diagonale: qui può andare in una delle caselle segnate."),
    example("Esempio con un solo dado", [[0, 1, die(4, "BLUE")]], ["0,0", "0,2", "1,0", "1,1", "1,2"]),
    el("h3", {}, "Colori e valori"),
    el("p", {}, "Una casella colorata accetta solo dadi di quel colore, una con i punti solo quel valore. Fianco a fianco non possono stare due dadi con lo stesso colore o lo stesso valore."),
    el("ul", { class: "pairs" },
      pair("Sì", die(4, "BLUE"), die(2, "RED"), "Colore e valore diversi"),
      pair("No", die(4, "BLUE"), die(2, "BLUE"), "Stesso colore"),
      pair("No", die(4, "BLUE"), die(4, "RED"), "Stesso valore")),
    el("h3", {}, "Il tuo turno"),
    el("p", {}, "Puoi piazzare un dado della riserva, usare una carta strumento, fare tutte e due le cose o passare il turno."),
    el("p", {}, "In ogni round giochi due volte: si va dal primo all'ultimo giocatore, poi si torna indietro. Chi è ultimo gioca quindi due turni di fila."),
    el("p", {}, "Le carte strumento cambiano o spostano i dadi. Puoi usarne una per turno: costa 1 segnalino a chi la usa per primo, poi 2."),
    el("p", {}, "Quello che puoi giocare ha il bordo dorato. Finché non passi il turno puoi tornare indietro, tranne quando un dado è già stato rilanciato o pescato."),
    el("p", {}, "Se il tempo finisce, il turno passa. Chiunque può mettere in pausa la partita, al massimo per 5 minuti."),
    el("h3", {}, "I punti"),
    el("p", {}, "Alla fine si sommano:"),
    el("dl", { class: "terms" },
      term("Obiettivi pubblici", "sono uguali per tutti e danno punti ogni volta che li raggiungi. Se ne scegli uno, la vetrata mostra i dadi che contano"),
      term("Obiettivo segreto", "sommi i valori dei tuoi dadi di un colore, che gli altri non conoscono"),
      term("Segnalini rimasti", "1 punto ciascuno"),
      term("Caselle vuote", "1 punto in meno ciascuna")),
    el("p", {}, "Durante la partita vedi già i punti e la posizione di tutti, senza contare gli obiettivi segreti."),
    el("p", {}, TIE_RULE),
    button("Chiudi", close));
}
