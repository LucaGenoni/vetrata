import { button, el, openDialog, setText, svg } from "./dom.mjs";
import { openBridge } from "./bridge.mjs";
import { PROGRAM_PAGE, PUBLIC_PAGE } from "./config.mjs";
import { changes } from "./changes.mjs";
import { collector, createFairHost, createWitness, split } from "./fair.mjs";
import { openGuide } from "./guide.mjs";
import { createHost } from "./game/host.mjs";
import { joinByHand, joinRoom, keepAwake, linkKind, openRoom } from "./p2p/p2p.mjs";
import { note, report } from "./p2p/report.mjs";
import { qrMatrix } from "./p2p/qr.mjs";
import { cleanName, createSeats, NAME_LENGTH } from "./room.mjs";
import { viewReceiver } from "./patch.mjs";
import { isTableRight } from "./table.mjs";
import { sampleWindow } from "./pieces.mjs";
import { createTable } from "./view.mjs";
import { findServer, joinServer } from "./ws.mjs";

const RETRY_SECONDS = [0, 1, 2, 4, 8, 8, 8];
const PROOF_TIME = 20000;
const SEATS = 6; // the same as MAX_PLAYERS in GameRules, a test checks it

const app = document.getElementById("app");
const live = document.getElementById("live");
const alertLine = document.getElementById("alert");
const banner = document.getElementById("banner");

let server = null;   // the Java program that serves this page, if there is one
let session = null;  // { host: true, room, seats, … }, { host: false, peer, … }, { bridge: true, room, … } or { solo: true, game, … }
let table = null;
let lastView = null;
let witness = null;  // compares the game with what this page saw, when it is over
let lobby = null;    // the waiting screen, while it is shown
let lobbyClock = null; // draws the countdown of the waiting screen

// ---- small things

/** The storage can be forbidden: the game works without it. */
const store = {
  get(area, key) { try { return window[area].getItem(`vetrata:${key}`) ?? ""; } catch { return ""; } },
  set(area, key, value) { try { window[area].setItem(`vetrata:${key}`, value); } catch { /* forbidden */ } },
  remove(area, key) { try { window[area].removeItem(`vetrata:${key}`); } catch { /* forbidden */ } },
};

function myToken() {
  let token = store.get("sessionStorage", "token");
  if (!token) {
    // randomUUID is missing on http
    token = Array.from(crypto.getRandomValues(new Uint8Array(16)), (byte) => byte.toString(16).padStart(2, "0")).join("");
    store.set("sessionStorage", "token", token);
  }
  return token;
}

function show(...nodes) {
  table = null;
  lobby = lobbyClock = null;
  document.body.classList.remove("playing");
  app.inert = false;
  app.replaceChildren(el("div", { class: "page" }, nodes.flat()));
  scrollTo(0, 0);
  app.querySelector("h1")?.focus({ preventScroll: true });
}

const title = (text = "Vetrata") => el("h1", { tabindex: "-1" }, text);

function setBanner(...content) {
  banner.hidden = content.length === 0;
  banner.replaceChildren(...content);
  if (content.length) setText(alertLine, content.filter((part) => typeof part === "string").join(" "));
}

function shareRow(id, label, text, asLink) {
  const input = el("input", { id, type: "text", readonly: true, value: text, onfocus: () => input.select() });
  const copied = el("span", { class: "copied", role: "status" });
  const copy = async () => {
    try {
      await navigator.clipboard.writeText(text);
      copied.textContent = "Copiato.";
    } catch {
      input.focus();
      copied.textContent = "Il testo è selezionato: copialo dal menu del telefono.";
    }
  };
  const share = () => navigator.share(asLink ? { title: "Vetrata", url: text } : { text }).catch(() => {});
  return el("div", { class: "share" }, el("label", { for: id }, label), input,
    el("div", { class: "row" }, button("Copia", copy), navigator.share && button("Condividi", share), copied));
}

function qrImage(text) {
  const rows = qrMatrix(text);
  const path = rows.flatMap((row, y) => row.map((dark, x) => (dark ? `M${x + 4} ${y + 4}h1v1h-1z` : ""))).join("");
  const size = rows.length + 8;
  return el("div", { class: "qr", role: "img", "aria-label": "Codice QR con il link d'invito" },
    svg("svg", { viewBox: `0 0 ${size} ${size}`, "shape-rendering": "crispEdges" }, svg("path", { d: path })));
}

/** What happened while connecting, to send to who looks for the fault. */
function reportButton() {
  const place = el("div", { class: "report" });
  const copy = async () => {
    const text = report();
    try {
      await navigator.clipboard.writeText(text);
      place.replaceChildren(el("p", { role: "status" }, "Il rapporto tecnico è copiato: si può incollare in un messaggio."));
    } catch {
      place.replaceChildren(shareRow("share-report", "Rapporto tecnico", text, false));
    }
  };
  place.append(button("Copia il rapporto tecnico", copy));
  return place;
}

/** The errors with a code come from p2p.mjs and are written for the player. */
const errorText = (error, fallback) => (typeof error?.code === "string" ? error.message : fallback);

// ---- beginning

/** What the first screen offers depends on where the page comes from and on its link. */
function home(error = "") {
  const invited = linkKind(location.href) !== null;
  if (!invited && location.hash.length > 1) error ||= "Il link d'invito non è completo: chiedi di mandarlo di nuovo.";
  const problem = el("p", { class: "notice error", role: "alert", id: "name-error" }, error);
  const input = el("input", { id: "name", type: "text", maxlength: NAME_LENGTH, autocomplete: "nickname", autocapitalize: "words",
    spellcheck: "false", enterkeyhint: "go", "aria-describedby": "name-error", value: store.get("localStorage", "name") });
  const withName = (next) => {
    const name = cleanName(input.value);
    if (!name) {
      problem.textContent = "Scrivi il tuo nome.";
      input.focus();
      return;
    }
    store.set("localStorage", "name", name);
    problem.textContent = "";
    next(name);
  };
  const create = () => withName(open);
  const paste = linkField(withName);
  const pasteButton = button("Entra in una stanza", () => {
    paste.hidden = !paste.hidden;
    pasteButton.setAttribute("aria-expanded", String(!paste.hidden));
    if (!paste.hidden) paste.querySelector("input").focus();
  }, { "aria-expanded": "false", "aria-controls": "paste" });

  let lead = "Da 1 a 6 giocatori, ognuno dal proprio telefono o computer.";
  let main = "Crea una stanza";
  let submit = create;
  let others = [pasteButton];
  if (invited) {
    lead = "Hai ricevuto un invito a giocare.";
    main = "Entra";
    submit = () => withName(join);
    others = [button("Crea una stanza nuova", forgetInvite)];
  } else if (server) {
    lead = "Il programma Vetrata su questa rete ha una partita aperta.";
    main = server.name ? `Entra nella partita di ${server.name}` : "Entra nella partita";
    submit = () => withName(join);
    others = isSecureContext ? [button("Crea una stanza", create), pasteButton] : []; // the browser has no cryptography on http
  }
  show(el("div", { class: "home" }, title(),
    el("p", { class: "lead" }, lead),
    el("form", { class: "name-form", onsubmit: (event) => { event.preventDefault(); submit(); } },
      el("label", { for: "name" }, "Il tuo nome"), input, problem,
      el("div", { class: "row" }, el("button", { type: "submit", class: "primary" }, main), others)),
    paste,
    el("div", { class: "row" }, !invited && button("Gioca da solo", soloChoice), button("Guida", openGuide),
      !server && !invited && el("a", { class: "program", href: PROGRAM_PAGE }, "Gioca dal PC con il programma Java")),
    el("div", { class: "sample", "aria-hidden": "true" }, sampleWindow())));
}

/** To enter from a link received on this device; a QR code or a link that is opened skips it. */
function linkField(withName) {
  const input = el("input", { id: "invite", type: "text", inputmode: "url", autocomplete: "off", spellcheck: "false", "aria-describedby": "invite-error" });
  const problem = el("p", { class: "notice error", role: "alert", id: "invite-error" });
  const go = (event) => {
    event.preventDefault();
    if (openInvite(input.value)) withName(join);
    else problem.textContent = "Incolla il link d'invito per intero.";
  };
  return el("form", { id: "paste", class: "name-form", hidden: true, onsubmit: go },
    el("label", { for: "invite" }, "Link d'invito"), input, problem, el("button", { type: "submit", class: "primary" }, "Entra"));
}

/** Only the part after # matters: the room is the same from any address of this page. */
function openInvite(text) {
  if (!linkKind(text)) return false;
  history.replaceState(null, "", `#${text.trim().split("#")[1]}`);
  return true;
}

function forgetInvite() {
  history.replaceState(null, "", location.pathname + location.search);
  home();
}

function waiting(text, stop) {
  const line = el("p", { class: "state", role: "status" }, text);
  show(title(), line, el("div", { class: "row" }, button("Annulla", stop)));
  return (next) => setText(line, next);
}

function failure(heading, text, ...buttons) {
  show(title(heading), el("p", {}, text), el("div", { class: "row" }, buttons));
}

/** Goes back to the beginning. */
function leave() {
  store.remove("sessionStorage", "playing");
  const old = session;
  session = null;
  lastView = null;
  witness?.forget();
  setBanner();
  store.remove("sessionStorage", "inside");
  if (old?.host || old?.bridge) {
    old.sleep?.();
    old.seats?.close("Chi ha aperto la stanza è uscito: la partita è finita.");
    setTimeout(() => old.room?.close(), 300);
  } else {
    old?.sleep?.();
    old?.peer?.close();
    store.remove("sessionStorage", "token");
  }
  forgetInvite();
}

// ---- the solo mode: everything stays in this page, without a room

const DIFFICULTIES = ["Estrema", "Difficile", "Media", "Facile", "Molto facile"];

function soloChoice() {
  session?.sleep?.(); // of the game just finished
  session = null;
  lastView = null;
  show(title("Gioca da solo"),
    el("p", {}, "Batti la somma dei dadi sul tracciato: ci finiscono quelli che non usi. Ogni casella vuota toglie 3 punti."),
    el("p", {}, "Ogni carta strumento si usa una volta e si paga con un dado della riserva, che esce dal gioco. Molte si usano prima di piazzare il dado."),
    el("div", { class: "levels", role: "group", "aria-label": "Difficoltà" }, DIFFICULTIES.map((name, index) => button(
      `${name}: ${index === 0 ? "1 carta" : `${index + 1} carte`}`, () => playAlone(index + 1))).reverse()),
    el("div", { class: "row" }, button("Guida", () => openGuide(true)), button("Torna all'inizio", () => home())));
}

async function playAlone(difficulty) {
  const current = session = { solo: true, seat: null };
  witness = null; // there is nobody to check
  lastView = null;
  setBanner();
  waiting("Preparo la partita.", leave);
  try {
    const game = await createHost({ onView(seat, view) { if (session === current) receive(view); } });
    if (session !== current) return;
    current.game = game;
    current.seat = game.join("Tu").seat;
    const error = game.startSolo(difficulty);
    if (error != null) throw new Error(error);
    current.sleep = keepAwake();
  } catch (error) {
    console.error(error);
    if (session !== current) return;
    session = null;
    failure("La partita non è partita", "Ricarica la pagina e riprova.", button("Torna all'inizio", () => home()));
  }
}

// ---- who opens the room

/** Loads a new game. The views of the previous one no longer count. */
async function newHost(current) {
  const id = current.gameId = {};
  current.seat = current.early = null;
  witness = createWitness();
  let over = false;
  const game = await createFairHost({
    onView(seat, view) {
      if (session !== current || current.gameId !== id) return;
      if (view.phase === "end" && !over) {
        over = true;
        setTimeout(() => { if (session === current && current.gameId === id) prove(current, game); });
      }
      if (seat === current.seat) {
        witness.saw(view);
        receive(view);
      }
      else if (current.seat == null) current.early = view;
      else current.seats?.deliver(seat, view);
    },
  });
  return game;
}

/** Everybody receives what is needed to play the game again, this page too: it would find out our own mistakes. */
async function prove(current, game) {
  const proof = await game.proof();
  if (session !== current || current.game !== game) return;
  current.seats.prove(split(proof));
  judge(proof, current.seat);
}

/** @param proof null if it did not come. */
async function judge(proof, seat) {
  const asked = witness;
  const shown = table;
  const verdict = proof ? await asked.check(proof, seat) : { ok: null, reason: "Chi ospita non ha mandato i dati per controllare la partita." };
  if (asked === witness && shown === table) table?.setVerdict(verdict);
}

async function open(name) {
  const current = session = { host: true, name, seat: null };
  current.say = waiting("Preparo la stanza.", leave);
  try {
    const game = await newHost(current);
    if (session !== current) return;
    current.game = game;
    if (!sitDown(current)) return;
    current.seats = createSeats(game);
    const room = await openRoom({ onPeer: (peer) => current.seats.add(peer), onState: (text) => { current.state = text; current.say(text); } });
    if (session !== current) {
      room.close();
      return;
    }
    current.room = room;
    current.sleep = keepAwake();
    hostLobby(current);
  } catch (error) {
    console.error(error);
    if (session !== current) return;
    session = null;
    failure("La stanza non si è aperta", errorText(error, "Controlla la connessione a Internet e riprova."),
      button("Riprova", () => open(name), { class: "primary" }), button("Torna all'inizio", () => home()), reportButton());
  }
}

/** Who opens the room plays too. */
function sitDown(current) {
  const { seat, error } = current.game.join(current.name);
  if (error != null) {
    session = null;
    home(error);
    return false;
  }
  current.seat = seat;
  if (current.early) receive(current.early);
  return true;
}

function hostLobby(current) {
  const state = el("p", { class: "state", role: "status" }, current.state ?? "");
  const problem = el("p", { class: "notice error", role: "alert" });
  const list = el("ol", { class: "players" });
  const start = button("Comincia", async () => {
    start.disabled = true;
    problem.textContent = "";
    const error = await current.seats.start(witness.deal(current.game.commit));
    problem.textContent = error ?? "";
    start.disabled = false;
  }, { class: "primary" });
  const { link } = current.room;
  const hand = el("div", { class: "by-hand", id: "by-hand", hidden: true });
  const handButton = button("Collega a mano", () => {
    hand.hidden = !hand.hidden;
    handButton.setAttribute("aria-expanded", String(!hand.hidden));
    if (!hand.hidden && !hand.firstChild) inviteByHand(current, hand);
  }, { "aria-expanded": "false", "aria-controls": "by-hand" });
  show(title("La tua stanza"),
    el("div", { class: "lobby" },
      el("div", { class: "invite" }, el("p", {}, "Fai inquadrare il codice agli altri giocatori, oppure manda il link."),
        qrImage(link), shareRow("share-link", "Link d'invito", link, true)),
      el("div", { class: "waiting" }, el("h2", {}, "Giocatori"), list, start, problem,
        el("p", { class: "muted" }, "Se chiudi questa pagina, la partita finisce per tutti."), state,
        el("div", { class: "row" }, button("Guida", openGuide), handButton, button("Esci", leave)), hand, reportButton())));
  current.say = (text) => setText(state, text ?? "");
  lobby = (view) => {
    listPlayers(list, view, SEATS);
    start.disabled = view.players.length < 2;
  };
  if (lastView) lobby(lastView);
}

/** During the game: who lost the connection may need the link again, or another one by hand. */
function inviteAgain() {
  const current = session;
  const hand = el("div", { class: "by-hand" }, button("Collega a mano", () => inviteByHand(current, hand)));
  const dialog = openDialog("Fai rientrare un giocatore",
    el("div", { class: "dialog-top" }, el("h2", {}, "Fai rientrare un giocatore"), button("Chiudi", () => dialog.close())),
    el("p", {}, "Chi si è scollegato riprende il suo posto riaprendo il link nella stessa scheda del browser."),
    shareRow("share-link", "Link d'invito", current.room.link, true), hand);
}

async function inviteByHand(current, target) {
  target.replaceChildren(el("p", { role: "status" }, "Preparo l'invito."));
  const again = (text) => target.replaceChildren(el("p", { role: "status" }, text),
    button("Prepara un altro invito", () => inviteByHand(current, target)));
  try {
    const invite = await current.room.inviteByHand();
    const code = el("textarea", { id: "reply", rows: 3, spellcheck: "false", autocomplete: "off" });
    const problem = el("p", { class: "notice error", role: "alert" });
    const connect = async () => {
      const reply = code.value.trim();
      if (!reply) {
        problem.textContent = "Incolla il codice di risposta.";
        return;
      }
      go.disabled = true;
      problem.textContent = "";
      try {
        await invite.accept(reply);
        again("Il codice è stato accettato: il giocatore comparirà nell'elenco.");
      } catch (error) {
        go.disabled = false;
        problem.textContent = errorText(error, "Il codice non è valido: controlla di averlo copiato tutto.");
      }
    };
    const go = button("Collega", connect, { class: "primary" });
    target.replaceChildren(
      el("p", {}, "Serve quando il link d'invito non collega. Manda questo secondo link a un solo giocatore, poi incolla qui il codice che ti rimanda."),
      shareRow("share-hand", "Link per un giocatore", invite.link, true),
      el("label", { for: "reply" }, "Codice di risposta"), code, problem, go);
  } catch (error) {
    again(errorText(error, "L'invito non è stato preparato."));
  }
}

async function playAgain() {
  const current = session;
  try {
    current.game = await newHost(current);
    if (session !== current || !sitDown(current)) return;
    hostLobby(current);
    current.seats.restart(current.game);
  } catch (error) {
    console.error(error);
    setBanner("La nuova partita non è partita. Riprova.");
  }
}

// ---- who enters

async function join(name) {
  const current = session = { host: false, name, link: location.href, kind: linkKind(location.href) ?? "server" };
  witness = createWitness({ get: () => store.get("sessionStorage", "witness"), set: (text) => store.set("sessionStorage", "witness", text) });
  if (store.get("sessionStorage", "inside") !== placeOf(current)) witness.forget(); // what it remembers is of another room
  current.say = waiting("Cerco la partita.", leave);
  try {
    await connect(current);
  } catch (error) {
    console.error(error);
    if (session !== current) return;
    session = null;
    failure("Il collegamento non è riuscito",
      errorText(error, "La stanza potrebbe essere chiusa. Prova con lo stesso Wi-Fi."),
      button("Riprova", () => join(name), { class: "primary" }), button("Torna all'inizio", () => home()), reportButton());
  }
}

async function connect(current) {
  const onState = (text) => { if (session === current) current.say?.(text); };
  let peer;
  if (current.kind === "server") peer = await joinServer();
  else if (current.kind === "hand") peer = await replyByHand(current, onState);
  else peer = await joinRoom(current.link, { onState });
  if (session !== current) {
    peer?.close();
    return;
  }
  current.peer = peer;
  peer.onMessage = (message) => { if (session === current && current.peer === peer) hear(current, message); };
  peer.onClose = (reason) => {
    if (session !== current || current.peer !== peer) return;
    if (lastView?.phase === "end" && (reason === "closed" || isProgram(current))) stayAtEnd(current);
    else if (reason === "closed") roomClosed(current);
    else lost(current);
  };
  current.viewOf = viewReceiver();
  peer.send({ t: "hello", name: current.name, token: myToken(), patch: true });
}

async function replyByHand(current, onState) {
  const joining = await joinByHand(current.link, { onState });
  if (session !== current) return null;
  const state = el("p", { class: "state", role: "status" }, "Aspetto che chi ospita incolli il codice.");
  show(title("Collegamento a mano"), el("p", {}, "Manda questo codice a chi ti ha invitato."),
    shareRow("share-code", "Codice di risposta", joining.replyCode, false), state, el("div", { class: "row" }, button("Annulla", leave)));
  current.say = (text) => setText(state, text);
  return joining.peer;
}

/** The game is kept by the Java program, directly or behind a bridge: it starts by itself and then there is another one. */
const isProgram = (current) => current.kind === "server" || current.behindBridge === true;

function hear(current, message) {
  if (message?.t === "server") {
    current.behindBridge = true;
  } else if (message?.t === "deal") {
    current.peer.send({ t: "luck", number: witness.deal(message.commit) });
  } else if (message?.t === "proof") {
    const proof = (current.collect ??= collector())(message);
    if (proof) {
      clearTimeout(current.noProof);
      judge(proof, proof.by === "program" ? lastView.me : current.seat); // there the seats are the places of the game
    }
  } else if (message?.t === "welcome") {
    current.seat = message.seat;
    current.inside = true;
    current.sleep ??= keepAwake();
    store.set("sessionStorage", "inside", placeOf(current));
    setBanner();
    app.inert = false;
  } else if (message?.t === "view" || message?.t === "patch") {
    const view = wholeView(current, message);
    if (!view) return;
    if (view.phase === "lobby" && lastView?.phase !== "lobby") witness.forget(); // another game: the host asks for the number after this
    witness.saw(view);
    receive(view);
    if (view.phase === "end" && witness.isWaiting) {
      clearTimeout(current.noProof);
      current.noProof = setTimeout(() => { if (session === current) judge(null); }, PROOF_TIME);
    }
  } else if (message?.t === "refused") {
    if (current.inside && lastView?.phase === "end") {
      const { peer } = current;
      stayAtEnd(current);
      peer.close();
      return;
    }
    const text = typeof message.text === "string" ? message.text.slice(0, 200) : "Non è possibile entrare.";
    const { inside, peer } = current;
    current.sleep?.();
    session = null;
    setBanner();
    store.remove("sessionStorage", "inside");
    peer.close();
    if (inside) failure("La partita è finita per te", text, button("Torna all'inizio", leave));
    else home(text);
  }
}

/**
 * The changes put on the view of before. At each round the table is compared with the one of the host: if something was
 * lost on the way this page asks for everything again.
 * @returns null while the whole view is awaited.
 */
function wholeView(current, message) {
  if (message.t === "view") current.asked = false;
  if (current.asked) return null;
  let view = null;
  try {
    view = current.viewOf(message);
  } catch (error) {
    console.warn(error);
  }
  if (view && isTableRight(view)) return view;
  note(`tavolo diverso${view?.check ? ` al round ${view.check.round + 1}` : ""}`);
  if (message.t === "view") return view; // it is all that the host knows
  witness.doubt();
  current.asked = true;
  current.peer.send({ t: "again" });
  return null;
}

/** To enter again by itself after a reload, but only in the same game. */
const placeOf = ({ kind }) => (kind === "server" ? "server" : location.hash);

/** The game is over and so is the connection: the ranking can still be read. */
function stayAtEnd(current) {
  current.peer = null;
  current.sleep?.();
  store.remove("sessionStorage", "inside");
}

/** The other side said goodbye: the page of who opened the room is gone, and the game with it. */
function roomClosed(current) {
  session = null;
  current.sleep?.();
  setBanner();
  store.remove("sessionStorage", "inside");
  failure("La stanza è chiusa", "Chi l'ha aperta ha chiuso o ricaricato la pagina, quindi la partita è finita.",
    button("Torna all'inizio", leave));
}

/** The connection dropped: tries again for a while, then asks. */
async function lost(current) {
  current.peer = null;
  if (current.kind === "hand") {
    askNewInvite();
    return;
  }
  app.inert = true;
  for (const seconds of RETRY_SECONDS) {
    setBanner("Il collegamento si è interrotto. Provo a riprenderlo.");
    await new Promise((done) => { setTimeout(done, seconds * 1000); });
    if (session !== current) return;
    try {
      await connect(current);
      return;
    } catch (error) {
      console.warn(error);
      if (session !== current) return;
    }
  }
  setBanner("Il collegamento si è interrotto.", button("Riprova", () => lost(current)), button("Esci", leave));
}

/** Without the first contact there is no way back alone. The token is still here, so the seat is too. */
function askNewInvite() {
  session?.sleep?.();
  session = null;
  const input = el("input", { id: "invite", type: "text", autocomplete: "off", spellcheck: "false" });
  const problem = el("p", { class: "notice error", role: "alert" });
  const go = (event) => {
    event.preventDefault();
    if (!openInvite(input.value)) {
      problem.textContent = "Incolla il link per intero.";
      return;
    }
    join(cleanName(store.get("localStorage", "name")));
  };
  show(title("Il collegamento si è interrotto"),
    el("p", {}, "Per riprendere il tuo posto chiedi un altro link a chi ospita e incollalo qui."),
    el("form", { class: "name-form", onsubmit: go }, el("label", { for: "invite" }, "Nuovo link"), input, problem,
      el("button", { type: "submit", class: "primary" }, "Rientra")),
    el("div", { class: "row" }, button("Torna all'inizio", leave)));
}

/** The program on the PC opens a new game after each one. */
function enterAgain() {
  witness?.forget();
  const { name, peer, sleep } = session;
  session = null;
  peer?.close();
  sleep?.();
  lastView = null;
  store.remove("sessionStorage", "token");
  join(name);
}

// ---- the bridge

/** The program that opened this page hidden waits for the link; an empty one means that it is not possible. */
async function tellProgram(token, link) {
  if (!token) return;
  await fetch(`/invite/${token}/${encodeURIComponent(link)}`, { cache: "no-store" });
  let missing = 0;
  setInterval(async () => { // nobody can close a hidden page if the program ends badly
    missing = await findServer() ? 0 : missing + 1;
    if (missing === 3) window.close();
  }, 5000);
}

/** @param token secret given by the program when nobody sees this page, otherwise empty. */
async function bridge(token = "") {
  const current = session = { bridge: true, guests: 0 };
  current.say = waiting("Preparo l'invito.", leave);
  const state = el("p", { class: "state", role: "status" });
  const count = el("p", { class: "guests", role: "status" }, "Nessun giocatore è collegato da qui.");
  try {
    const room = await openBridge({
      page: PUBLIC_PAGE,
      onState: (text) => { current.say(text); setText(state, text); },
      onCount(guests) {
        current.guests = guests;
        setText(count, guests ? `${guests === 1 ? "Un giocatore è collegato" : `${guests} giocatori sono collegati`} da qui.` : "Nessun giocatore è collegato da qui.");
      },
    });
    if (session !== current) {
      room.close();
      return;
    }
    current.room = room;
    current.sleep = keepAwake();
    await tellProgram(token, room.link);
    const hand = el("div", { class: "by-hand" }, button("Collega a mano", () => inviteByHand(current, hand)));
    show(title("Invita da altre reti"), el("div", { class: "lobby" },
      el("div", { class: "invite" }, el("p", {}, "Fai inquadrare il codice agli altri giocatori, oppure manda il link."),
        qrImage(room.link), shareRow("share-link", "Link d'invito", room.link, true)),
      el("div", { class: "waiting" }, count,
        el("p", { class: "warning" }, "Lascia aperta questa scheda: se la chiudi, chi è entrato da qui si scollega."), state,
        server.url && shareRow("share-local", "Indirizzo per chi è sulla stessa rete Wi-Fi", server.url, true), hand)));
  } catch (error) {
    console.error(error);
    if (session !== current) return;
    session = null;
    tellProgram(token, "").catch(console.error);
    failure("L'invito non è pronto", errorText(error, "Controlla la connessione a Internet e riprova."),
      button("Riprova", () => bridge(), { class: "primary" }));
  }
}

// ---- the game

function listPlayers(list, view, seats) {
  list.replaceChildren(...view.players.map((player, index) => el("li", {},
    el("span", { class: "who" }, player.name), index === view.me && el("span", { class: "muted" }, "tu"))),
  ...(view.players.length < 2 ? [el("li", { class: "muted" }, "Aspetto altri giocatori.")] : []));
  list.setAttribute("aria-label", `${view.players.length} di ${seats}`);
}

function guestLobby() {
  const fromServer = isProgram(session);
  const state = el("p", { class: "state" });
  const list = el("ol", { class: "players" });
  // in a room of the program the first player can start before the countdown ends
  const start = button("Comincia", () => session?.peer?.send({ t: "start" }), { class: "primary", hidden: true });
  show(title("Nella stanza"), el("h2", {}, "Giocatori"), list,
    state, start,
    el("div", { class: "row" }, button("Guida", openGuide), button("Esci", leave)));
  lobby = (view) => {
    listPlayers(list, view, SEATS);
    const end = view.secondsLeft == null ? null : Date.now() + view.secondsLeft * 1000;
    const enough = fromServer && view.players.length > 1;
    start.hidden = !enough || view.me !== 0;
    const early = enough && view.me !== 0 ? ` ${view.players[0].name} può cominciare prima.` : "";
    lobbyClock = () => {
      const left = end && Math.max(0, Math.ceil((end - Date.now()) / 1000));
      if (end) setText(state, `La partita comincia fra ${left} ${left === 1 ? "secondo" : "secondi"}.${early}`);
      else setText(state, fromServer ? "La partita comincia da sola quando ci sono abbastanza giocatori."
        : "La partita comincia quando lo decide chi ha aperto la stanza.");
    };
    lobbyClock();
  };
}

function receive(view) {
  const before = lastView;
  lastView = view;
  if (view.phase === "lobby") {
    if (session.solo) return; // the game starts at once
    if (!lobby && !session.host) guestLobby();
    if (store.get("sessionStorage", "playing")) {
      store.remove("sessionStorage", "playing");
      setBanner("La partita di prima è finita. Ora sei in attesa di una nuova partita.", button("Ho capito", () => setBanner()));
    }
    lobby?.(view);
    return;
  }
  if (!session.host && !session.solo) {
    if (view.phase === "end") store.remove("sessionStorage", "playing");
    else store.set("sessionStorage", "playing", "yes");
  }
  if (!table) {
    lobby = lobbyClock = null;
    app.replaceChildren();
    document.body.classList.add("playing");
    table = createTable(app, { act, leave, hosting: session.host, again: session.solo ? soloChoice : session.host ? playAgain : isProgram(session) ? enterAgain : null,
      invite: session.host ? inviteAgain : null });
  }
  const what = changes(before, view);
  table.update(view, what);
  announce(view, what.texts);
}

function announce(view, texts) {
  const { text = "", kind } = view.notice ?? {};
  setText(alertLine, kind === "error" ? text : "");
  setText(live, [kind === "error" ? "" : text, ...texts, view.prompt].filter(Boolean).join(" "));
}

// A double touch must not choose also what has just appeared under the finger. Quick touches in other places are good.
let touched = null;
addEventListener("click", (event) => {
  if (event.detail === 0 || event.target.closest?.(".guide")) return; // from the keyboard, or turning the pages
  const twice = touched && event.timeStamp - touched.timeStamp < 350
    && Math.hypot(event.clientX - touched.clientX, event.clientY - touched.clientY) < 30;
  touched = event;
  if (!twice) return;
  event.stopPropagation();
  event.preventDefault();
}, true);
addEventListener("keydown", (event) => { // a key held down
  if (event.repeat && event.key === "Enter" && event.target.closest?.("button")) event.preventDefault();
}, true);

function act(action) {
  alertLine.textContent = "";
  const signed = { ...action, turnId: lastView.turnId }; // a late move must not count in the next turn
  witness?.sent(signed);
  if (session?.host || session?.solo) session.game.action(session.seat, signed);
  else session?.peer?.send({ t: "action", action: signed });
}

let warned = false;
setInterval(() => {
  table?.tick();
  lobbyClock?.();
  const left = table?.secondsLeft();
  const last = left != null && left <= 10 && left > 0 && lastView?.players[lastView.me]?.playing;
  if (last && !warned) setText(live, `Mancano ${left} secondi.`);
  warned = Boolean(last);
}, 250);

addEventListener("beforeunload", (event) => {
  if (session?.bridge && session.guests > 0) event.preventDefault();
  if (session?.host && lastView && lastView.phase !== "end" && lastView.players.length > 1) event.preventDefault();
  if (session?.solo && lastView && lastView.phase !== "end") event.preventDefault();
});

// Opening another invite in the same tab changes only the hash.
addEventListener("hashchange", () => { if (!session) home(); });

window.vetrataReady = true;
server = await findServer();
const place = store.get("sessionStorage", "inside");
const toBridge = /^#bridge(?:=([\w-]+))?$/.exec(location.hash);
if (server && toBridge) bridge(toBridge[1]);
else if (place && place === location.hash && linkKind(location.href) === "hand") askNewInvite(); // that invite is used
else if (place && place === (linkKind(location.href) ? location.hash : server ? "server" : "")) join(cleanName(store.get("localStorage", "name")));
else home(toBridge ? "Il programma sul PC non risponde: controlla che sia aperto e ricarica la pagina." : "");
