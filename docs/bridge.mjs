/* The bridge: this page, on the PC of the Java program, lets in the phones of other networks. */
import { openRoom } from "./p2p/p2p.mjs";
import { viewSender } from "./patch.mjs";
import { joinServer } from "./ws.mjs";

const RETRY_SECONDS = [0, 1, 3, 6];
const MAX_MESSAGE = 300; // characters, less than the 1000 bytes that the program reads

/**
 * Opens a room where every guest gets a line of its own to the Java program. If the line falls the bridge opens another
 * one and introduces the guest again.
 * @param onCount called with the number of guests connected.
 */
export function openBridge({ page, onState, onCount }) {
  let count = 0;
  const change = (step) => onCount(count += step);

  async function link(guest) {
    let line = null;
    let hello = null;
    let refused = false;
    let show = null;
    let last = null;
    let gone = false;
    guest.onClose = () => {
      if (line) change(-1);
      gone = true;
      line?.close();
    };
    guest.send({ t: "server" }); // the game behind the bridge starts by itself, the page of the guest says so

    async function open() {
      const next = await openLine();
      if (gone || !next) {
        next?.close();
        if (!gone) guest.close();
        return;
      }
      if (!line) change(1);
      line = next;
      line.onMessage = (message) => {
        refused = message.t === "refused";
        if (message.t === "view" && show) show(last = message.view);
        else guest.send(message);
      };
      line.onClose = () => {
        if (gone) return;
        if (refused) guest.close(); // the place is of another page
        else open();
      };
      if (hello) line.send(hello);
      guest.onMessage = (message) => { // what arrived before is delivered now
        // the program would close the line, and the new one would get the same message again
        if (JSON.stringify(message).length > MAX_MESSAGE) return;
        if (message?.t === "hello" || message?.t === "again") show = viewSender((view) => guest.send(view), message.t === "again" || message.patch === true);
        if (message?.t === "hello") hello = message;
        if (message?.t === "again") {
          if (last) show(last);
          return;
        }
        line.send(message);
      };
    }

    await open();
  }

  /** @returns the line, null if the program does not answer. */
  async function openLine() {
    for (const seconds of RETRY_SECONDS) {
      await new Promise((done) => { setTimeout(done, seconds * 1000); });
      try {
        return await joinServer();
      } catch (error) {
        console.warn(error);
      }
    }
    return null;
  }

  return openRoom({ page, onState, onPeer: link });
}
