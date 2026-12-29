import { button, el, openDialog } from "./dom.mjs";
import { colorName, count, dieFace, dieLabel, dieView, windowGrid } from "./pieces.mjs";
import { openGuide } from "./guide.mjs";

const LAST_SECONDS = 10;
const IN_PROGRESS = ["TOOL_CARD", "DRAFT_DIE", "CELL", "TRACK_DIE", "VALUE", "STEP"];
const TABS = { opponents: "Avversari", tools: "Carte", objectives: "Obiettivi", track: "Round", more: "Altro" };

/** The panel that holds what has to be chosen. */
const PANEL_OF = { TOOL_CARD: "tools", TRACK_DIE: "track" };

const heading = (text) => el("h2", { class: "heading" }, text);
const isWide = () => matchMedia("(min-width: 700px)").matches;

/**
 * The screens of the game, drawn from the last view.
 * @param act   sends an action.
 * @param leave goes out of the game.
 * @param hosting true if the game lives in this page.
 * @param again starts another game, or null; invite lets a player come back, or null.
 */
export function createTable(root, { act, leave, hosting, again, invite }) {
  let view = null;
  let marks = new Map();
  let news = "";
  let deadline = null;
  let panel = "";
  let opened = false;      // the panel was opened by a request, so it closes with it
  let unseen = false;
  let lookingAtTable = false;
  let wanted = null;       // a die touched before pressing "Piazza un dado"
  let drawn = new Map();

  const status = el("section", { class: "status", "aria-label": "Turno" });
  const time = el("p", { class: "time", role: "timer" });
  const parts = {};
  for (const name of ["mine", "me", "reserve", "actions", "tabs", ...Object.keys(TABS)]) {
    parts[name] = el(name === "tabs" ? "nav" : "section", { class: name, id: `part-${name}`, "aria-label": {
      mine: "La tua vetrata", me: "Le tue cose", reserve: "Riserva", actions: "Mosse", tabs: "Altre parti del tavolo", ...TABS,
    }[name] });
  }
  const cards = el("div", { class: "cards" }, parts.tools, parts.objectives);
  const board = el("div", { class: "table" }, status, parts.me, parts.mine, parts.reserve, parts.actions, parts.tabs,
    parts.opponents, cards, parts.track, parts.more);
  const page = el("div", { class: "page" });

  board.addEventListener("keydown", moveWithArrows);
  board.addEventListener("keydown", (event) => { if (event.key === "Escape" && panel) show(""); });

  // ---- drawing

  /** Draws a part again only if its data changed; the focus stays where it was. */
  function draw(target, data, build) {
    const signature = JSON.stringify(data);
    if (drawn.get(target) === signature) return;
    drawn.set(target, signature);
    const focused = target.contains(document.activeElement) ? document.activeElement.dataset.key : null;
    target.replaceChildren(...[build()].flat().filter(Boolean));
    if (focused) target.querySelector(`[data-key="${CSS.escape(focused)}"]:not(:disabled)`)?.focus({ preventScroll: true });
  }

  function update(next, what = { texts: [], marks: new Map() }) {
    const before = view;
    view = next;
    deadline = next.secondsLeft == null ? null : Date.now() + next.secondsLeft * 1000;
    if (what.texts.length) {
      news = what.texts.slice(-2).join(" ");
      marks = new Map([...marks, ...what.marks]);
      unseen = panel !== "opponents" && !isWide();
    }
    if (before?.request !== view.request) followRequest();
    const hadFocus = root.contains(document.activeElement);
    render();
    if (hadFocus && !root.contains(document.activeElement)) focusChoice();
    answerWanted();
  }

  function render() {
    if (view.phase === "windows") renderChoice();
    else if (view.phase === "end" && !view.podium && !view.players[view.me].window) renderEarlyEnd();
    else if (view.phase === "end" && view.podium && !lookingAtTable) renderEnd();
    else renderTable();
    tick();
  }

  function use(screen) {
    if (root.firstChild !== screen || root.childNodes.length !== 1) {
      root.replaceChildren(screen);
      scrollTo(0, 0);
    }
  }

  function renderStatus() {
    const playing = view.players[view.me]?.playing;
    const { text, kind } = view.notice ?? {};
    const shown = text || (nothingToPick() ? "Non c'è niente da scegliere: annulla la mossa." : news);
    status.className = `status${playing ? " mine-turn" : ""}`;
    draw(status, [view.phase, view.round, view.rounds, playing, view.prompt, shown, kind], () => [
      view.phase === "play" && el("p", { class: "round" },
        `Round ${view.round} di ${view.rounds}${playing && !view.prompt.startsWith("Tocca a te") ? ", tocca a te" : ""}`),
      time,
      el("p", { class: "prompt" }, view.prompt),
      el("p", { class: `notice ${text ? kind : "info"}` }, shown),
    ]);
  }

  // ---- choice of the window

  function renderChoice() {
    renderStatus();
    const chosen = view.players[view.me]?.window?.name;
    const canChoose = view.request === "WINDOW";
    if (!page.contains(status)) drawn.delete(page);
    draw(page, [view.phase, view.windows, view.objectives, view.toolCards, chosen, canChoose], () => [
      status,
      el("div", { class: "choices" }, view.windows.map((window, index) => {
        const content = [
          el("span", { class: "window-name" }, window.name),
          windowGrid(window, { label: `Vetrata ${window.name}`, small: true }),
          el("span", { class: "muted" }, `Difficoltà ${window.difficulty}${window.name === chosen ? ", scelta" : ""}`),
        ];
        const style = `choice${window.name === chosen ? " chosen" : ""}`;
        if (!canChoose) return el("div", { class: style }, content);
        return el("button", { type: "button", class: style, "data-key": `window-${index}`, "data-pick": true,
          onclick: () => act({ type: "window", index }) }, content);
      })),
      heading("Obiettivi"), objectiveList(),
      heading("Carte strumento"), toolList(),
      el("div", { class: "row" }, button("Guida", openGuide), button("Esci", askToLeave)),
    ]);
    use(page);
  }

  // ---- table

  function renderTable() {
    const me = view.players[view.me];
    const { request } = view;
    renderStatus();
    draw(parts.me, [me.tokens, view.points, me.hand], () => [
      el("p", {}, count(me.tokens, "segnalino", "segnalini")),
      view.points != null && el("p", {}, count(view.points, "punto", "punti")),
      me.hand.length > 0 && el("p", { class: "hand" }, "In mano", me.hand.map((die) => dieView(die))),
    ]);
    draw(parts.mine, [me.window, request], () => me.window && windowGrid(me.window, {
      label: `La tua vetrata, ${me.window.name}`,
      onPick: request === "CELL" ? (row, column) => act({ type: "answer", info: [row, column] }) : null,
    }));
    const canTake = request === "DRAFT_DIE" || (request === "MOVE" && !me.hand.length);
    draw(parts.reserve, [view.draftPool, request, me.hand.length], () => [
      heading("Riserva"),
      el("div", { class: "dice" }, view.draftPool.map((die, index) => (canTake
        ? pickDie(die, request === "DRAFT_DIE", `draft-${index}`, () => take(index))
        : dieView(die)))),
      !view.draftPool.length && el("p", { class: "muted" }, "La riserva è vuota."),
    ]);
    draw(parts.actions, [request, me.playing, me.hand.length, view.phase, Boolean(view.podium), nothingToPick()], actions);
    draw(parts.opponents, [view.players, [...marks].map(([player, cells]) => [player, ...cells])], opponents);
    draw(parts.tools, [view.toolCards, request], () => [heading("Carte strumento"), toolList(request === "TOOL_CARD")]);
    draw(parts.objectives, view.objectives, () => [heading("Obiettivi"), objectiveList()]);
    draw(parts.track, [view.roundTrack, view.round, view.turn, view.turns, view.phase, request], track);
    draw(parts.more, view.phase, () => [
      button("Guida", openGuide),
      invite && view.phase === "play" && button("Fai rientrare un giocatore", invite),
      button("Esci", askToLeave),
    ]);
    renderPanel();
    if (status.parentNode !== board) board.prepend(status);
    use(board);
  }

  function pickDie(die, strong, key, onclick) {
    return el("button", { type: "button", class: `die-box${strong ? " pick" : ""}`, "aria-label": dieLabel(die),
      "data-key": key, "data-pick": strong, onclick }, dieFace(die));
  }

  /** Touching a die is a shorter way to say "place a die, this one". */
  function take(index) {
    if (view.request === "DRAFT_DIE") {
      act({ type: "answer", info: [index] });
      return;
    }
    wanted = { index, die: JSON.stringify(view.draftPool[index]), until: Date.now() + 3000 };
    act({ type: "place" });
  }

  function answerWanted() {
    if (!wanted || view.request === "NONE") return;
    const { index, die, until } = wanted;
    if (view.request === "MOVE" && view.notice?.kind !== "error" && Date.now() < until) return;
    wanted = null;
    if (view.request === "DRAFT_DIE" && Date.now() < until && JSON.stringify(view.draftPool[index]) === die) {
      setTimeout(() => act({ type: "answer", info: [index] }, true));
    }
  }

  /** The window has no cell for this request: the only way out is to cancel. */
  function nothingToPick() {
    return view.request === "CELL" && !view.players[view.me].window?.rows.flat().some((cell) => cell.selectable);
  }

  function actions() {
    const { request } = view;
    const me = view.players[view.me];
    if (view.phase === "end") {
      return [view.podium && button("Classifica", () => { lookingAtTable = false; render(); }, { class: "primary" }),
        again && button("Nuova partita", again), button("Esci", askToLeave)];
    }
    const answer = (text, value, props) => button(text, () => act({ type: "answer", info: [value] }),
      { class: "primary", "data-key": `answer-${value}`, "data-pick": true, ...props });
    const pass = button("Passa il turno", () => act({ type: "endTurn" }), { "data-key": "pass", disabled: !me.playing });
    if (IN_PROGRESS.includes(request)) {
      return [
        request === "VALUE" && el("div", { class: "answers", role: "group", "aria-label": "Valore del dado" },
          [1, 2, 3, 4, 5, 6].map((value) => answer(String(value), value))),
        request === "STEP" && el("div", { class: "answers" },
          answer("Diminuisci di 1", -1, { disabled: me.hand[0]?.value === 1 }),
          answer("Aumenta di 1", 1, { disabled: me.hand[0]?.value === 6 })),
        button("Annulla", () => act({ type: "cancel" }), {
          "data-key": "cancel", class: nothingToPick() ? "primary" : null, "data-pick": nothingToPick() }), pass,
      ];
    }
    const canMove = request === "MOVE";
    return [
      button(me.hand.length ? "Piazza il dado in mano" : "Piazza un dado", () => act({ type: "place" }),
        { class: "primary", "data-key": "place", "data-pick": canMove, disabled: !canMove }),
      button("Usa una carta", () => act({ type: "tool" }), { "data-key": "tool", disabled: !canMove }),
      pass,
    ];
  }

  function opponents() {
    const others = view.players.map((player, index) => ({ player, index })).filter(({ index }) => index !== view.me);
    return [heading("Avversari"), el("div", { class: "opponent-list" }, others.map(({ player, index }) => el("article", { class: "opponent" },
      el("h3", {}, player.name),
      el("p", { class: "facts" },
        el("span", {}, count(player.tokens, "segnalino", "segnalini")),
        !player.online ? el("span", { class: "away" }, "Assente") : player.playing && el("span", { class: "now" }, "Di turno"),
        player.hand.map((die) => dieView(die, true))),
      player.window && windowGrid(player.window, { label: `Vetrata di ${player.name}`, small: true, marks: marks.get(index) }))))];
  }

  function toolList(canChoose = false) {
    return el("ul", { class: "card-list tool-list" }, view.toolCards.map((card, index) => {
      const content = [el("span", { class: "card-name" }, card.name), el("span", { class: "card-badge" }, `Costo ${card.cost}`),
        el("span", { class: "card-text" }, card.description)];
      return el("li", {}, canChoose
        ? el("button", { type: "button", class: "card pick", "data-key": `tool-${index}`, "data-pick": true,
          onclick: () => act({ type: "toolCard", index }) }, content)
        : el("div", { class: "card" }, content));
    }));
  }

  function objectiveList() {
    return el("ul", { class: "card-list" }, view.objectives.map((card) => el("li", {}, el("div", { class: "card" },
      el("span", { class: "card-name" }, card.name),
      el("span", { class: `card-badge ${card.color ? `secret ${card.color.toLowerCase()}` : ""}` },
        card.color ? `Segreto, ${colorName(card.color).toLowerCase()}` : count(card.points, "punto", "punti")),
      el("span", { class: "card-text" }, card.description)))));
  }

  function track() {
    const canChoose = view.request === "TRACK_DIE";
    return [
      heading(`Tracciato dei round${view.phase === "play" ? `, turno ${view.turn} di ${view.turns}` : ""}`),
      el("ol", { class: `rounds${canChoose ? " choosing" : ""}` }, view.roundTrack.map((dice, round) => el("li", {
        class: round + 1 === view.round && view.phase === "play" ? "current" : "",
      },
      el("span", { class: "round-number" }, String(round + 1)),
      el("span", { class: "dice" }, dice.map((die, index) => (canChoose
        ? pickDie(die, true, `track-${round}-${index}`, () => act({ type: "answer", info: [round, index] }))
        : dieView(die, true))))))),
    ];
  }

  // ---- panels, only on a narrow screen: a wide one shows everything

  function followRequest() {
    const needed = PANEL_OF[view.request];
    if (needed) {
      panel = needed;
      opened = true;
    } else if (opened || IN_PROGRESS.includes(view.request)) {
      panel = "";
      opened = false;
    }
  }

  function show(name) {
    panel = name;
    opened = false;
    if (name === "opponents") unseen = false;
    renderPanel();
    if (name) parts[name].scrollTop = 0;
  }

  /** The panel never hides what the move needs: the reserve or the window stays in view. */
  function renderPanel() {
    board.dataset.panel = panel;
    board.dataset.cover = { DRAFT_DIE: "window", CELL: "reserve" }[view.request] ?? "all";
    draw(parts.tabs, [panel, unseen], () => Object.entries(TABS).map(([name, text]) => el("button", {
      type: "button", "data-key": `tab-${name}`, "aria-expanded": String(panel === name), "aria-controls": `part-${name}`,
      onclick: () => show(panel === name ? "" : name),
    }, text, name === "opponents" && unseen && el("span", { class: "dot" }, el("span", { class: "visually-hidden" }, " (novità)")))));
    const needed = PANEL_OF[view.request];
    if (needed && isWide()) requestAnimationFrame(() => parts[needed].scrollIntoView({ block: "nearest" }));
  }

  // ---- keyboard

  function focusChoice() {
    const choice = [...root.querySelectorAll("[data-pick], .cell.pick")].find((node) => node.checkVisibility({ visibilityProperty: true }));
    (choice ?? root.querySelector("button:not(:disabled)"))?.focus({ preventScroll: true });
  }

  /** The arrows go to the nearest choice in that direction. */
  function moveWithArrows(event) {
    const step = { ArrowUp: [0, -1], ArrowDown: [0, 1], ArrowLeft: [-1, 0], ArrowRight: [1, 0] }[event.key];
    const from = event.target.closest("button");
    const group = from?.closest(".window, .dice, .answers, .rounds");
    if (!step || !group) return;
    event.preventDefault();
    const center = (node) => {
      const box = node.getBoundingClientRect();
      return [box.left + box.width / 2, box.top + box.height / 2];
    };
    const [x, y] = center(from);
    let best = null;
    for (const node of (group.closest(".rounds") ?? group).querySelectorAll("button")) {
      const [dx, dy] = center(node).map((value, i) => value - [x, y][i]);
      const ahead = dx * step[0] + dy * step[1];
      const aside = Math.abs(dx * step[1]) + Math.abs(dy * step[0]);
      if (ahead > 2 && (!best || ahead + aside * 3 < best.cost)) best = { node, cost: ahead + aside * 3 };
    }
    best?.node.focus();
  }

  // ---- end

  /** The others left before the windows were chosen: there is no table and no ranking. */
  function renderEarlyEnd() {
    draw(page, [view.notice], () => [
      el("h1", { tabindex: "-1" }, "La partita è finita."),
      view.notice?.text && el("p", { class: `notice ${view.notice.kind}` }, view.notice.text),
      el("div", { class: "row" }, again && button("Nuova partita", again, { class: "primary" }), button("Esci", askToLeave)),
    ]);
    use(page);
  }

  function renderEnd() {
    const position = view.podium.rows.findIndex((row) => row.player === view.me);
    const winner = view.players[view.podium.rows[0]?.player]?.name;
    draw(page, [view.podium, view.players, view.notice], () => [
      el("h1", { tabindex: "-1" }, position === 0 ? "Hai vinto." : `Ha vinto ${winner}.`),
      position > 0 && el("p", {}, `Sei al posto numero ${position + 1}.`),
      view.notice?.text && el("p", { class: `notice ${view.notice.kind}` }, view.notice.text),
      el("ol", { class: "ranking" }, view.podium.rows.map(({ player, values }, index) => el("li", { class: player === view.me ? "self" : "" },
        el("span", { class: "place" }, String(index + 1)),
        el("span", { class: "who" }, view.players[player]?.name ?? ""),
        el("span", { class: "total" }, count(values.at(-1), "punto", "punti")),
        el("dl", {}, view.podium.columns.slice(0, -1).map((name, i) => el("div", {}, el("dt", {}, name), el("dd", {}, String(values[i])))))))),
      el("div", { class: "row" },
        again && button("Nuova partita", again, { class: "primary" }),
        button("Guarda il tavolo", () => { lookingAtTable = true; render(); }),
        button("Esci", askToLeave)),
      !again && el("p", { class: "muted" }, "Chi ha aperto la stanza può cominciare una nuova partita."),
    ]);
    use(page);
  }

  // ---- others

  function askToLeave() {
    if (view.phase === "end" && !hosting) {
      leave();
      return;
    }
    const dialog = openDialog("Esci dalla partita",
      el("h2", {}, "Vuoi uscire?"),
      el("p", {}, hosting ? "La partita vive su questo dispositivo: se esci finisce per tutti." : "La partita va avanti senza di te."),
      el("div", { class: "row" }, button("Resta", () => dialog.close(), { autofocus: true }),
        button("Esci", () => { dialog.close(); leave(); }, { class: "primary" })));
  }

  function secondsLeft() {
    return deadline == null ? null : Math.max(0, Math.ceil((deadline - Date.now()) / 1000));
  }

  function tick() {
    const left = secondsLeft();
    time.hidden = left == null;
    if (left == null) return;
    const text = `${Math.floor(left / 60)}:${String(left % 60).padStart(2, "0")}`;
    if (time.textContent !== text) time.textContent = text;
    time.classList.toggle("last", left <= LAST_SECONDS);
  }

  return { update, tick, secondsLeft };
}
