import { button, el, openDialog } from "./dom.mjs";
import { film, guide } from "./film.mjs";

export const TIE_RULE = guide.ties;

/**
 * The rules of the game, one page at a time. The game goes on behind them.
 * @param solo true for the rules of the solo mode; the buttons pass their event, that is not true.
 */
export function openGuide(solo) {
  const book = guide.pages.map((page) => (solo === true ? { ...page, ...page.solo } : page));
  const films = book.map(({ scene }) => film(scene));
  // all the pages are in the same place, so the dialog has the height of the longest and the buttons do not move
  const pages = book.map(({ title, text }, index) => el("section", { class: "guide-page" },
    el("h2", { tabindex: "-1" }, title), el("p", {}, text), films[index].node));
  const number = el("span", { class: "muted" });
  const previous = button("Indietro", () => show(current - 1));
  const next = button("Avanti", () => (current === pages.length - 1 ? dialog.close() : show(current + 1)), { class: "primary" });
  let current = 0;

  function show(index) {
    films[current].stop();
    current = index;
    pages.forEach((page, place) => { page.inert = place !== index; });
    number.textContent = `${index + 1} di ${pages.length}`;
    previous.disabled = index === 0;
    next.textContent = index === pages.length - 1 ? "Ho capito" : "Avanti";
    pages[index].querySelector("h2").focus({ preventScroll: true });
    pages[index].scrollTop = 0;
    films[index].play();
  }

  const dialog = openDialog("Guida",
    el("div", { class: "guide-pages" }, pages),
    el("div", { class: "guide-buttons" }, number, previous, next),
    button("Chiudi", () => dialog.close(), { class: "guide-close quiet" }));
  dialog.classList.add("guide");
  dialog.addEventListener("close", () => films[current].stop());
  show(0);
}
