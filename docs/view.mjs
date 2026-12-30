import { button, el, openDialog, signed } from "./dom.mjs";
import { colorName, count, dieFace, dieLabel, dieView, spot, stamp, windowGrid } from "./pieces.mjs";
import { picture } from "./pictures.mjs";
import { openGuide, TIE_RULE } from "./guide.mjs";

const LAST_SECONDS = 10;
const IN_PROGRESS = ["DRAFT_DIE", "CELL", "TRACK_DIE", "VALUE", "STEP"];
const PANELS = { opponents: "Avversari", tools: "Carte strumento", objectives: "Obiettivi", track: "Tracciato dei round", more: "Altro" };

/** The panel that holds what has to be chosen. */
const PANEL_OF = { TRACK_DIE: "track" };

const number = (value) => signed(value).replace("+", "");
/** The die that pays a tool card in the solo mode, as small as a word. */
const priceDie = ({ color, value }) => el("span", { class: `price${color ? ` ${color.toLowerCase()} v5` : ""}` }, color ? colorName(color).slice(0, 2) : String(value));
/** The same, in a word or two. */
const priceWord = ({ color, value }) => (color ? colorName(color).toLowerCase() : `valore ${value}`);
const heading = (text) => el("h2", { class: "heading" }, text);
const isWide = () => matchMedia("(min-width: 880px) and (min-height: 620px)").matches;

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
  let helper = null;       // the dialog that explains a card
  let lookingAtTable = false;
  let drawn = new Map();
  let verdict = null;      // of the game that is over: { ok, code, reason }
  let chosen = null;       // the card whose text is shown, with the dice that give the points if it is an objective: { kind, index }
  let scheme = false;      // the window is shown without its dice
  let pointed = null;      // the cell under the mouse or the finger, [row, column]

  const status = el("section", { class: "status", "aria-label": "Turno" });
  const time = el("p", { class: "time", role: "timer" });
  const parts = {};
  for (const name of ["mine", "me", "rounds-strip", "stamps", "note", "strip", "reserve", "actions", ...Object.keys(PANELS)]) {
    parts[name] = el("section", { class: name, id: `part-${name}`, "aria-label": {
      mine: "La tua vetrata", me: "Le tue cose", reserve: "Riserva", actions: "Mosse",
      "rounds-strip": "Round", stamps: "Avversari in breve", strip: "Carte e obiettivi", note: "Spiegazione", ...PANELS,
    }[name] });
  }
  parts.note.setAttribute("aria-live", "polite");
  const cards = el("div", { class: "cards" }, parts.tools, parts.objectives);
  const board = el("div", { class: "table" }, status, parts["rounds-strip"], parts.me, parts.stamps, parts.note, parts.mine, parts.strip,
    parts.reserve, parts.actions, parts.opponents, cards, parts.track, parts.more);
  const page = el("div", { class: "page" });

  board.addEventListener("keydown", moveWithArrows);
  board.addEventListener("keydown", (event) => {
    if (event.key !== "Escape") return;
    if (chosen) look(null);
    else if (panel) show("");
    else if (view?.choices.back) act({ type: "cancel" });
  });

  for (const type of ["pointerover", "pointerdown", "focusin"]) parts.mine.addEventListener(type, ({ target }) => {
    const cell = target.closest(".cell.pick");
    if (type !== "focusin" || cell?.matches(":focus-visible")) lookAt(cell && [Number(cell.dataset.row), Number(cell.dataset.column)]);
  });
  parts.mine.addEventListener("pointerleave", () => lookAt(null));

  // ---- where the points come from

  function lookAt(cell) {
    if (String(cell) === String(pointed) || view.request !== "CELL") return;
    pointed = cell;
    renderStatus();
    renderObjectives();
    renderStrip();
  }

  /** How the die in hand changes the points: in the cell pointed at, otherwise in the best one. */
  function gainShown() {
    const { gains } = view.choices;
    const there = pointed && gains[pointed[0]]?.[pointed[1]];
    return there || gains.flat().reduce((best, gain) => (gain && gain.total > (best?.total ?? -Infinity) ? gain : best), null);
  }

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
    pointed = null;
    deadline = next.secondsLeft == null ? null : Date.now() + next.secondsLeft * 1000;
    if (what.texts.length) {
      news = what.texts.slice(-2).join(" ");
      marks = new Map([...marks, ...what.marks]);
    }
    if (before?.request !== view.request) followRequest();
    if (before?.turnId !== view.turnId || before?.request !== view.request) {
      helper?.close();
      chosen = null;
      scheme = false;
    }
    const hadFocus = root.contains(document.activeElement);
    render();
    if (hadFocus && !root.contains(document.activeElement)) focusChoice();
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
    const shown = text || gainShown()?.text || news;
    const onBreak = view.breakOwner != null;
    status.className = `status${onBreak ? " on-break" : playing ? " mine-turn" : ""}`;
    root.classList.toggle("stopped", onBreak);
    // on a phone the windows of the others are too small to have a die beside them
    const rival = !playing && !isWide() && !onBreak && !text ? view.players.find((player) => player.playing && player.hand.length) : null;
    draw(status, [rival?.hand, view.solo?.target, view.turn, view.breakOwner, view.choices.changeBreak, view.phase, view.round, view.rounds, playing, view.prompt, shown, kind], () => [
      view.phase === "play" && el("p", { class: "round" }, `Round ${view.round} di ${view.rounds}${view.solo ? `, turno ${view.turn} di ${view.turns}`
        : playing && !view.prompt.startsWith("Tocca a te") ? ", tocca a te" : ""}`),
      el("div", { class: "clock" }, time, view.solo && view.phase !== "windows" && el("p", { class: "target" },
        "Da battere", el("strong", {}, String(view.solo.target))), view.choices.changeBreak && button(view.breakOwner == null ? "Pausa" : "Riprendi",
        () => act({ type: view.breakOwner == null ? "pause" : "resume" }),
        { "data-key": "break", class: view.breakOwner == null ? "quiet" : "primary" })),
      el("p", { class: "prompt" }, view.prompt),
      rival ? el("p", { class: "notice info rival-hand" }, "Ha in mano", rival.hand.map((die) => dieView(die)))
        : el("p", { class: `notice ${text ? kind : "info"}${!text && gainShown() ? " gain-text" : ""}` }, shown),
    ]);
  }

  // ---- choice of the window

  function renderChoice() {
    renderStatus();
    const chosen = view.players[view.me]?.window?.name;
    const canChoose = view.request === "WINDOW";
    if (!page.contains(status)) drawn.delete(page);
    page.classList.toggle("solo", Boolean(view.solo));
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
      el("div", { class: "strip" }, groups()),
      heading("Obiettivi"), objectiveList(),
      heading("Carte strumento"), toolList(),
      el("div", { class: "row" }, button("Guida", () => openGuide(Boolean(view.solo))), button("Esci", askToLeave)),
    ]);
    use(page);
  }

  // ---- table

  function renderTable() {
    const me = view.players[view.me];
    const { request } = view;
    renderStatus();
    const { score } = view;
    draw(parts.me, [me.tokens, score, me.hand, scheme], () => [
      score && el("p", { class: "score" }, el("strong", {}, number(score.total)), " punti", el("span", { class: "long" }, " adesso")),
      me.window && button(scheme ? "Vedi i dadi" : "Vedi lo schema", showScheme, { class: "scheme quiet", "data-key": "scheme" }),
      score && el("p", { class: "score-parts" }, `Obiettivi ${signed(score.objectives.reduce((sum, points) => sum + points, 0))}, `
        + `${view.solo ? "" : `segnalini ${signed(score.tokens)}, `}vuote ${signed(-score.emptyCells)}`),
      me.hand.length > 0 && el("p", { class: "hand" }, "In mano", me.hand.map((die) => dieView(die))),
    ]);
    const sources = chosen?.kind === "goal" ? me.sources[chosen.index] : null;
    draw(parts.mine, [me.window, request, view.choices.gains, sources, scheme], () => me.window && windowGrid(me.window, {
      label: `La tua vetrata, ${me.window.name}`,
      gains: view.choices.gains,
      sources,
      scheme,
      onPick: request === "CELL" ? (row, column) => act({ type: "answer", info: [row, column] }) : null,
    }));
    const { choices } = view;
    const choosing = me.playing && request !== "NONE";
    draw(parts.reserve, [view.draftPool, request, choices.dice, choosing, me.hand], () => [
      heading("Riserva"),
      el("div", { class: "dice" }, view.draftPool.map((die, index) => (choices.dice[index]
        ? pickDie(die, request !== "CELL", `draft-${index}`, () => take(index))
        : dieView(die, false, choosing))),
      me.hand.length > 0 && el("span", { class: "held" }, me.hand.map((die) => dieView(die)))),
      !view.draftPool.length && el("p", { class: "muted" }, "La riserva è vuota."),
    ]);
    draw(parts.actions, [request, me.playing, me.hand[0]?.value, view.phase, Boolean(view.podium), choices.back, choices.enough, choices.onlyPass, view.breakOwner, chosen, choices.cards], actions);
    draw(parts.opponents, [chosen, view.phase, view.players, [...marks].map(([player, cells]) => [player, ...cells])], opponents);
    draw(parts.tools, [view.toolCards, choices.cards], () => [heading("Carte strumento"), toolList(true)]);
    renderObjectives();
    renderStrip();
    draw(parts.note, [panel, chosen, view.toolCards, view.objectives, view.score, choices.cards, me.tokens], note);
    draw(parts["rounds-strip"], [view.roundTrack, view.round, view.phase, panel === "track"], roundsStrip);
    draw(parts.stamps, [view.players, [...marks].map(([player, cells]) => [player, ...cells]), panel === "opponents"], () => !view.solo && stamps());
    board.classList.toggle("solo", Boolean(view.solo));
    draw(parts.track, [view.roundTrack, view.round, view.turn, view.turns, view.phase, request], track);
    draw(parts.more, view.phase, () => others());
    renderPanel();
    if (status.parentNode !== board) board.prepend(status);
    use(board);
  }

  // ---- everything in one screen, for a phone: pictures and stamps, and the words on request

  function renderStrip() {
    draw(parts.strip, [view.toolCards, view.objectives, view.choices.cards, view.score, view.players[view.me].playing, gainShown(), chosen], groups);
  }

  /** What can be used and what gives points never stand in the same row. */
  function groups() {
    const inTurn = view.players[view.me]?.playing && view.phase === "play";
    const gained = gainShown()?.objectives ?? [];
    const tools = view.toolCards.map((card, index) => {
      const { usable, inUse } = view.choices.cards[index] ?? {};
      const state = inUse ? " in-use" : usable ? " usable" : inTurn ? " off" : "";
      return tile(card, `tile${state}`, `tool-tile-${index}`, () => look("tool", index),
        el("span", { class: "tile-name", "aria-hidden": "true" }, card.name),
        el("span", { class: "visually-hidden" }, `${card.name}. ${toolFacts(index)}`),
        card.price ? el("span", { class: "tile-note" }, card.cost || inUse ? ["paga ", priceDie(card.price)] : "usata")
          : el("span", { class: "tile-note", role: "img", "aria-label": `Costo ${card.cost}` }, "\u25cf".repeat(card.cost)));
    });
    const goals = view.objectives.map((card, index) => {
      const now = view.phase === "windows" ? null : view.score?.objectives[index];
      return tile(card, `tile goal${gained[index] ? " gaining" : ""}`, `goal-tile-${index}`, () => look("goal", index),
        el("span", { class: "visually-hidden" }, card.name),
        gained[index] ? el("span", { class: "tile-note gain" }, signed(gained[index]))
          : el("span", { class: `tile-note${now ? " some" : ""}` }, now == null ? "" : signed(now)),
        timesReached(index) > 0 && el("span", { class: "times" }, `×${timesReached(index)}`));
    });
    return [heading("Carte strumento"), el("div", { class: `tiles${tools.length > 3 ? " many" : ""}` }, tools),
      heading("Obiettivi"), el("div", { class: "tiles goals" }, goals)];
  }

  function tile(card, style, key, onclick, ...notes) {
    const open = chosen && key === `${chosen.kind}-tile-${chosen.index}`;
    return el("button", { type: "button", class: `${style}${open ? " open" : ""}`, "data-key": key, "aria-expanded": String(Boolean(open)), onclick }, picture(card), el("span", { class: "tile-side" }, notes));
  }

  /** Shows or hides the text of a card. The window stays in sight, with the dice that give the points of an objective. */
  function look(kind, index) {
    if (view.phase === "windows") {
      explain(kind, index);
      return;
    }
    const same = chosen?.kind === kind && chosen.index === index;
    if (panel) show("");
    chosen = same || !kind ? null : { kind, index };
    scheme = false;
    renderTable();
  }

  /** Hides the dice of the window for a moment, to read the restrictions under them. */
  function showScheme() {
    if (panel) show("");
    scheme = !scheme;
    chosen = null;
    renderTable();
  }

  /** The place in the ranking of the points that everybody can see. */
  const standing = ({ position, publicPoints }) => `${position}° con ${number(publicPoints)} ${publicPoints === 1 ? "punto" : "punti"}`;

  const factsOf = (kind, index) => (kind === "tool" ? toolFacts(index) : objectiveFacts(index));
  const cardOf = (kind, index) => (kind === "tool" ? view.toolCards : view.objectives)[index];

  function note() {
    if (!chosen) return null;
    const card = cardOf(chosen.kind, chosen.index);
    return [
      el("h2", {}, card.name),
      el("div", { class: "note-buttons" }, button("Chiudi", () => look(null), { class: "quiet", "data-key": "close-note" }),
        chosen.kind === "goal" && !card.secret && !view.solo && button(panel === "opponents" ? "La tua" : "Avversari",
          () => show(panel === "opponents" ? "" : "opponents", true), { class: "quiet", "data-key": "note-opponents" })),
      el("p", {}, card.description.replaceAll("\n", ". ")),
      el("p", { class: "facts-line" }, factsOf(chosen.kind, chosen.index)),
    ];
  }

  /** Before the game there is no window to look at, so the text can cover the page. */
  function explain(kind, index) {
    const card = cardOf(kind, index);
    const dialog = openDialog(card.name,
      el("div", { class: "helper" }, picture(card), el("div", {}, el("h2", {}, card.name), el("p", {}, factsOf(kind, index)))),
      el("p", { class: "card-text" }, card.description),
      el("div", { class: "row" }, button("Chiudi", () => dialog.close())));
    dialog.addEventListener("click", ({ target }) => { if (target === dialog) dialog.close(); });
    dialog.addEventListener("close", () => { if (helper === dialog) helper = null; });
    helper = dialog;
  }

  function toolFacts(index) {
    const { inUse, problem } = view.choices.cards[index] ?? {};
    const { price } = view.toolCards[index];
    if (price) {
      if (inUse) return "La stai usando.";
      if (problem) return `${problem}.`;
      return view.toolCards[index].cost ? `Si paga con ${price.die}.` : "Hai già usato questa carta.";
    }
    const cost = `Costa ${count(view.toolCards[index].cost, "segnalino", "segnalini")}`;
    if (view.phase === "windows") return `${cost}.`;
    if (inUse || problem) return inUse ? "La stai usando." : `${problem}.`;
    return `${cost}, ne hai ${view.players[view.me].tokens}.`;
  }

  function objectiveFacts(index) {
    const { secret, points } = view.objectives[index];
    const now = view.phase === "windows" ? null : view.score?.objectives[index];
    if (secret) return now == null ? "È il tuo obiettivo segreto." : `È segreto. Adesso ti dà ${count(now, "punto", "punti")}.`;
    if (now == null) return "È uguale per tutti i giocatori.";
    return `Adesso: ${count(timesReached(index), "volta", "volte")} × ${count(points, "punto", "punti")} = ${now}.`;
  }

  function roundsStrip() {
    return el("button", { type: "button", class: "slots", "data-key": "open-track", "aria-expanded": String(panel === "track"),
      "aria-label": `Tracciato dei round, round ${view.round} di ${view.rounds}`, onclick: () => show(panel === "track" ? "" : "track") },
    view.roundTrack.map((dice, round) => el("span", { class: `slot${round + 1 === view.round && view.phase === "play" ? " current" : ""}` },
      dice.length ? dice.map(spot) : String(round + 1))));
  }

  function stamps() {
    const all = view.players.map((player, index) => ({ player, index })).filter(({ index }) => index !== view.me);
    return el("button", { type: "button", class: "stamp-list", "data-key": "open-opponents", "aria-expanded": String(panel === "opponents"),
      "aria-label": "Guarda gli avversari", onclick: () => show(panel === "opponents" ? "" : "opponents") },
    all.map(({ player, index }) => el("span", { class: `rival${player.playing ? " now" : ""}${player.online ? "" : " away"}` },
      // three names do not fit next to each other; five are in a list, where the style cuts them
      el("span", { class: "rival-name" }, all.length > 1 && all.length < 4 ? [...player.name].slice(0, 5).join("") : player.name),
      player.window && stamp(player.window, marks.get(index)),
      player.publicPoints != null && el("span", { class: "rival-points" }, `${player.position}° `, el("strong", {}, number(player.publicPoints))))));
  }

  function others() {
    return [button("Guida", () => openGuide(Boolean(view.solo))),
      invite && view.phase === "play" && button("Fai rientrare un giocatore", invite),
      button("Esci", askToLeave)];
  }

  function renderObjectives() {
    draw(parts.objectives, [view.objectives, view.score, gainShown(), chosen], () => [heading("Obiettivi"), objectiveList()]);
  }

  function pickDie(die, strong, key, onclick) {
    return el("button", { type: "button", class: `die-box${strong ? " pick" : ""}`, "aria-label": dieLabel(die),
      "data-key": key, "data-pick": strong, onclick }, dieFace(die));
  }

  function take(index) {
    act(view.request === "DRAFT_DIE" ? { type: "answer", info: [index] } : { type: "place", index });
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
    const using = chosen?.kind === "tool" && view.choices.cards[chosen.index]?.usable;
    return [
      // on a phone they are here, when the buttons of the move leave room
      request !== "VALUE" && request !== "STEP" && [using, view.choices.back, view.choices.enough].filter(Boolean).length < 2 && el("div", { class: "others" },
        button("Guida", () => openGuide(Boolean(view.solo)), { class: "quiet", "data-key": "guide" }), button("Esci", askToLeave, { class: "quiet", "data-key": "leave" })),
      request === "VALUE" && el("div", { class: "answers", role: "group", "aria-label": "Valore del dado" },
        [1, 2, 3, 4, 5, 6].map((value) => answer(String(value), value))),
      request === "STEP" && el("div", { class: "answers" },
        answer("Diminuisci di 1", -1, { disabled: me.hand[0]?.value === 1 }),
        answer("Aumenta di 1", 1, { disabled: me.hand[0]?.value === 6 })),
      using && button("Usa la carta",
        () => act({ type: "toolCard", index: chosen.index }), { "data-key": "use", class: "primary" }),
      view.choices.back && button(view.choices.back, () => act({ type: "cancel" }), { "data-key": "cancel", class: "back" }),
      view.choices.enough && button("Basta così", () => act({ type: "enough" }), { "data-key": "enough", class: "primary" }),
      button("Passa il turno", () => act({ type: "endTurn" }), {
        "data-key": "pass", disabled: !me.playing || view.breakOwner != null, class: view.choices.onlyPass ? "primary" : "quiet" }),
    ];
  }

  function opponents() {
    const others = view.players.map((player, index) => ({ player, index })).filter(({ index }) => index !== view.me);
    const me = view.players[view.me];
    return [heading("Avversari"), closePanel(),
      me.publicPoints != null && el("p", { class: "ranking-now" }, "Senza contare gli obiettivi segreti sei ", el("strong", {}, standing(me)), "."),
      invite && view.phase === "play" && button("Fai rientrare un giocatore", invite, { class: "let-in quiet", "data-key": "let-in" }),
      el("div", { class: "opponent-list" }, others.map(({ player, index }) => el("article", { class: "opponent" },
      el("h3", {}, player.name),
      player.publicPoints != null && el("p", { class: "standing" }, standing(player)),
      el("p", { class: "facts" },
        el("span", {}, count(player.tokens, "segnalino", "segnalini")),
        !player.online ? el("span", { class: "away" }, "Assente") : player.playing && el("span", { class: "now" }, "Di turno")),
      el("div", { class: "beside" }, player.window && windowGrid(player.window, { label: `Vetrata di ${player.name}`, small: true, marks: marks.get(index),
        sources: chosen?.kind === "goal" ? player.sources[chosen.index] : null }),
        player.hand.length > 0 && el("p", { class: "rival-hand" }, "In mano", player.hand.map((die) => dieView(die)))))))];
  }

  function toolList(inTurn = false) {
    return el("ul", { class: "card-list tool-list" }, view.toolCards.map((card, index) => {
      const content = [picture(card), el("span", { class: "card-name" }, card.name), el("span", { class: "card-badge" },
        !card.price ? `Costo ${card.cost}` : card.cost || view.choices.cards[index]?.inUse ? `Paga: ${priceWord(card.price)}` : "Usata"),
        el("span", { class: "card-text" }, card.description)];
      const { usable, inUse, problem } = view.choices.cards[index] ?? {};
      if (inTurn) content.push(el("span", { class: "card-status" }, inUse ? "La stai usando" : usable ? "Puoi usarla" : problem));
      return el("li", {}, inTurn && usable
        ? el("button", { type: "button", class: "card pick", "data-key": `tool-${index}`,
          onclick: () => act({ type: "toolCard", index }) }, content)
        : el("div", { class: `card${inUse ? " in-use" : ""}` }, content));
    }));
  }

  /** How many times an objective is reached now: it gives its points each time. Null for the secret one, that only sums. */
  function timesReached(index) {
    const { secret, points } = view.objectives[index];
    return secret || view.phase === "windows" || !view.score ? null : view.score.objectives[index] / points;
  }

  /** What an objective gives now. */
  function nowPoints(points) {
    return el("span", { class: `now-points${points ? " some" : ""}`, title: "Punti in questo momento" },
      el("span", { class: "visually-hidden" }, "adesso "), signed(points));
  }

  function objectiveList() {
    const gained = gainShown()?.objectives ?? [];
    return el("ul", { class: "card-list" }, view.objectives.map((card, index) => {
      const content = [el("span", { class: "picture-side" }, picture(card),
        // the place of the number is always there, so nothing moves when it comes
        view.phase !== "windows" && el("span", { class: `gain${gained[index] ? "" : " none"}` }, signed(gained[index] ?? 0))),
      el("span", { class: "card-name" }, card.name),
        el("span", { class: "card-side" }, el("span", { class: `card-badge ${card.color ? `secret ${card.color.toLowerCase()}` : ""}` },
          card.color ? `Segreto, ${colorName(card.color).toLowerCase()}` : card.secret ? "Segreto" : `${count(card.points, "punto", "punti")}${timesReached(index) == null ? "" : ` × ${timesReached(index)}`}`),
        view.phase !== "windows" && view.score && nowPoints(view.score.objectives[index])),
        el("span", { class: "card-text" }, card.description)];
      if (view.phase === "windows") return el("li", {}, el("div", { class: "card" }, content));
      const open = chosen?.kind === "goal" && chosen.index === index;
      return el("li", {}, el("button", { type: "button", class: `card goal${open ? " open" : ""}${gained[index] ? " gaining" : ""}`, "data-key": `goal-${index}`,
        "aria-pressed": String(open), title: "Mostra i dadi che danno i punti", onclick: () => look("goal", index) }, content));
    }));
  }

  const closePanel = () => button("Chiudi", () => show(""), { class: "close-panel", "data-key": "close-panel" });

  function track() {
    const canChoose = view.request === "TRACK_DIE";
    return [
      heading(`Tracciato dei round${view.phase === "play" ? `, turno ${view.turn} di ${view.turns}` : ""}`),
      closePanel(),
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

  /** @param keep true if the text of the objective stays, to see the points of the others. */
  function show(name, keep = false) {
    panel = name;
    opened = false;
    if (!keep) chosen = null;
    renderTable();
    if (name) parts[name].scrollTop = 0;
  }

  /** The panel never hides what the move needs: the reserve or the window stays in view. */
  function renderPanel() {
    board.dataset.panel = panel;
    board.dataset.request = view.request;
    board.toggleAttribute("data-crowd", view.players.length > 4);
    board.dataset.cover = { DRAFT_DIE: "window", CELL: "reserve" }[view.request] ?? "all";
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

  /** The end of the solo mode: the points against the score to beat. There is nobody to check the game with. */
  function renderSoloEnd() {
    draw(page, [view.podium, view.solo], () => {
      const { columns, rows: [{ values }] } = view.podium;
      const total = values.at(-1);
      const lines = columns.slice(0, -1).map((name, i) => [name, values[i]]).filter(([name]) => name !== "Segnalini rimasti")
        .map(([name, value]) => [name, name === "Caselle vuote" ? signed(-value) : String(value)]);
      return [
        el("h1", { tabindex: "-1" }, view.solo.won ? "Hai vinto." : "Hai perso."),
        el("p", { class: "solo-result" }, "Hai fatto ", el("strong", {}, count(total, "punto", "punti").replace("-", "\u2212")),
          ". Il punteggio da battere era ", el("strong", {}, String(view.solo.target)), "."),
        el("p", { class: "muted" }, "Si vince solo con più punti del punteggio da battere."),
        el("dl", { class: "solo-points" }, lines.map(([name, value]) => el("div", {}, el("dt", {}, name), el("dd", {}, value)))),
        el("div", { class: "row" },
          again && button("Nuova partita", again, { class: "primary" }),
          button("Guarda il tavolo", () => { lookingAtTable = true; render(); }),
          button("Esci", askToLeave)),
      ];
    });
    use(page);
  }

  function renderEnd() {
    if (view.solo) {
      renderSoloEnd();
      return;
    }
    const position = view.podium.rows.findIndex((row) => row.player === view.me);
    const winner = view.players[view.podium.rows[0]?.player]?.name;
    draw(page, [view.podium, view.players, view.notice, verdict], () => [
      el("h1", { tabindex: "-1" }, position === 0 ? "Hai vinto." : `Ha vinto ${winner}.`),
      position > 0 && el("p", {}, `Sei al posto numero ${position + 1}.`),
      view.notice?.text && el("p", { class: `notice ${view.notice.kind}` }, view.notice.text),
      el("ol", { class: "ranking" }, view.podium.rows.map(({ player, values }, index) => el("li", { class: player === view.me ? "self" : "" },
        el("span", { class: "place" }, String(index + 1)),
        el("span", { class: "who" }, view.players[player]?.name ?? ""),
        el("span", { class: "total" }, count(values.at(-1), "punto", "punti")),
        el("dl", {}, view.podium.columns.slice(0, -1).map((name, i) => el("div", {}, el("dt", {}, name), el("dd", {}, String(values[i])))))))),
      el("p", { class: "muted" }, TIE_RULE),
      verdictLine(),
      el("div", { class: "row" },
        again && button("Nuova partita", again, { class: "primary" }),
        button("Guarda il tavolo", () => { lookingAtTable = true; render(); }),
        button("Esci", askToLeave)),
      !again && el("p", { class: "muted" }, "Chi ha aperto la stanza può cominciare una nuova partita."),
    ]);
    use(page);
  }

  /** Whether the game was played by the rules, as this device found out by playing it again. */
  function verdictLine() {
    const { ok, code, reason } = verdict ?? {};
    const line = (kind, ...content) => el("p", { class: `verdict-line ${kind}`, role: ok === false ? "alert" : "status" }, content);
    if (ok) return line("yes", el("strong", {}, "✓ Partita verificata"), ` Dadi, mosse e punti sono giusti. Codice ${code}: se è uguale per tutti, avete visto la stessa partita.`);
    if (ok === false) return line("no", el("strong", {}, "✗ La partita non torna"), ` ${reason} Può essere una manomissione o un errore del gioco.`);
    return line("", reason ?? "");
  }

  function setVerdict(next) {
    verdict = next;
    render();
  }

  // ---- others

  function askToLeave() {
    if (view.phase === "end" && !hosting) {
      leave();
      return;
    }
    const dialog = openDialog("Esci dalla partita",
      el("h2", {}, "Vuoi uscire?"),
      el("p", {}, view.solo ? "Se esci, questa partita non si può riprendere."
        : hosting ? "La partita vive su questo dispositivo: se esci finisce per tutti." : "La partita va avanti senza di te."),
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

  return { update, tick, secondsLeft, setVerdict };
}
