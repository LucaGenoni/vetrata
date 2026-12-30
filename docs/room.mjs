const LUCK_TIME = 3000; // a page of before does not know how to answer

import { viewSender } from "./patch.mjs";

/* The room as the host sees it: which phone sits where. A phone acts only for the seat it holds. */

export const NAME_LENGTH = 20;

/** @returns the name without line breaks, control or invisible characters, or "" if nothing is left. */
export function cleanName(name) {
  if (typeof name !== "string") return "";
  const visible = name.slice(0, 200).normalize("NFC").replace(/[\p{C}\p{Zl}\p{Zp}]/gu, "").replace(/\s+/g, " ").trim();
  return [...visible].slice(0, NAME_LENGTH).join("").trim();
}

const isIndex = (value) => Number.isInteger(value) && value >= -1 && value <= 100;

/** @returns a copy with only the expected fields, or null if the message makes no sense. */
export function cleanAction(action) {
  const clean = knownFields(action);
  if (clean && Number.isSafeInteger(action.turnId)) clean.turnId = action.turnId;
  return clean;
}

function knownFields(action) {
  switch (action?.type) {
    case "window":
    case "toolCard":
      return isIndex(action.index) && action.index >= 0 ? { type: action.type, index: action.index } : null;
    case "answer":
      return Array.isArray(action.info) && action.info.length > 0 && action.info.length <= 2 && action.info.every(isIndex)
        ? { type: "answer", info: [...action.info] } : null;
    case "place":
      return action.index === undefined ? { type: "place" }
        : isIndex(action.index) && action.index >= 0 ? { type: "place", index: action.index } : null;
    case "tool":
    case "cancel":
    case "enough":
    case "pause":
    case "resume":
    case "endTurn":
      return { type: action.type };
    default:
      return null;
  }
}

const isToken = (token) => typeof token === "string" && token.length >= 16 && token.length <= 100;

/**
 * @param host the game, see game/host.mjs. The seat of who opened the room has no guest.
 */
export function createSeats(host) {
  let guests = []; // { seat, token, name, peer, view }
  let started = false;
  let dealing = null; // called when a player gives his number
  let proof = []; // messages, when the game is over

  const refuse = (peer, text) => peer.send({ t: "refused", text });

  function hello(peer, message) {
    if (guests.some((guest) => guest.peer === peer) || !isToken(message.token)) return;
    const known = guests.find((guest) => guest.token === message.token);
    if (known) {
      comeBack(known, peer, message.patch === true);
      return;
    }
    if (started || dealing) {
      refuse(peer, "La partita è già cominciata.");
      return;
    }
    const name = cleanName(message.name);
    if (!name) {
      refuse(peer, "Scrivi il tuo nome.");
      return;
    }
    // The first view can arrive before join returns the seat.
    const guest = { seat: -1, token: message.token, name, peer, view: null, show: viewSender((view) => peer.send(view), message.patch === true) };
    sit(guest);
  }

  function sit(guest) {
    const { seat, error } = host.join(guest.name);
    if (error != null || seat == null) {
      refuse(guest.peer, error ?? "Non è possibile entrare.");
      return;
    }
    guest.seat = seat;
    guests.push(guest);
    guest.peer.send({ t: "welcome", seat });
    if (early.has(seat)) deliver(seat, early.get(seat));
    early.clear();
  }

  function comeBack(guest, peer, knowsPatches) {
    const old = guest.peer;
    guest.peer = peer;
    guest.show = viewSender((view) => peer.send(view), knowsPatches);
    if (old) {
      refuse(old, "Il tuo posto è stato ripreso da un'altra pagina.");
      setTimeout(() => old.close(), 300);
    }
    peer.send({ t: "welcome", seat: guest.seat });
    if (guest.view) guest.show(guest.view);
    if (started) host.up(guest.seat);
    proof.forEach((message) => peer.send(message));
  }

  function gone(peer) {
    const guest = guests.find((one) => one.peer === peer);
    if (!guest) return;
    guest.peer = null;
    if (started) {
      host.down(guest.seat);
      return;
    }
    guests = guests.filter((one) => one !== guest);
    host.leave(guest.seat);
  }

  const early = new Map();

  function deliver(seat, view) {
    const guest = guests.find((one) => one.seat === seat);
    if (!guest) {
      early.set(seat, view);
      return;
    }
    guest.view = view;
    if (guest.peer) guest.show(view);
  }

  return {
    deliver,

    /** A new phone is connected: it has to say who it is. */
    add(peer) {
      peer.onMessage = (message) => {
        if (message?.t === "hello") hello(peer, message);
        const guest = guests.find((one) => one.peer === peer);
        if (message?.t === "luck" && guest && dealing) {
          guest.luck ??= message.number;
          dealing();
        }
        if (message?.t === "again" && guest?.view) { // it lost something: a whole view, and from there on the changes
          guest.show = viewSender((view) => peer.send(view), true);
          guest.show(guest.view);
        }
        if (message?.t !== "action") return;
        const action = cleanAction(message.action);
        if (guest && action) host.action(guest.seat, action);
      };
      peer.onClose = () => gone(peer);
    },

    /**
     * Asks everybody for a number, so that nobody alone decides cards and dice.
     * @param number of who opened the room, in the first seat.
     * @returns why the game can't start, null if it is started.
     */
    async start(number) {
      if (started || dealing) return null;
      guests.forEach((guest) => { guest.luck = null; });
      await new Promise((ready) => {
        dealing = () => { if (guests.every(({ peer, luck }) => !peer || luck)) ready(); };
        guests.forEach(({ peer }) => peer?.send({ t: "deal", commit: host.commit }));
        dealing();
        setTimeout(ready, LUCK_TIME);
      });
      const luck = [number];
      for (const guest of guests) luck[guest.seat] = guest.luck;
      const error = await host.start(luck);
      dealing = null;
      started = !error;
      return error;
    },

    /** The game is over: everybody can check it, also who comes back later. */
    prove(messages) {
      proof = messages;
      for (const { peer } of guests) messages.forEach((message) => peer?.send(message));
    },

    /** Another game with who is still here. */
    restart(newHost) {
      host = newHost;
      started = false;
      proof = [];
      early.clear();
      const here = guests.filter((guest) => guest.peer);
      guests = [];
      here.forEach((guest) => sit({ ...guest, seat: -1, view: null }));
    },

    close(text) {
      const here = guests.filter((guest) => guest.peer);
      guests = [];
      here.forEach(({ peer }) => refuse(peer, text));
    },
  };
}
