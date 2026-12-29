/* The game kept by the Java program on a PC: the same messages of the other phones, through a WebSocket. */

const PING = 5000;
const SILENCE = 15000;
const OPENING = 8000;

/** @returns { name, url } if this page comes from the Java program, otherwise null. */
export async function findServer() {
  if (location.protocol !== "http:") return null; // the program has no https, and elsewhere the file is missing
  try {
    const response = await fetch("/server.json", { cache: "no-store", signal: AbortSignal.timeout(3000) });
    if (!response.ok) return null;
    const { name, url } = await response.json();
    return { name: typeof name === "string" ? name : "", url: /^http:\/\//.test(url) ? url : null };
  } catch {
    return null;
  }
}

/**
 * @returns a promise of a peer like the ones of p2p.mjs: send, onMessage, onClose, close.
 *   onClose receives "left" if it was closed here, otherwise "lost": a silent phone is closed politely too.
 */
export function joinServer(address = new URL("/play", location.href)) {
  address.protocol = "ws:";
  const socket = new WebSocket(address);
  let heard = Date.now();
  let ended = false;
  let timer = null;

  const peer = {
    onMessage: null,
    onClose: null,
    send(object) {
      if (ended || socket.readyState !== WebSocket.OPEN) return false;
      socket.send(JSON.stringify(object));
      return true;
    },
    close: () => end("left"),
  };

  function end(reason) {
    if (ended) return;
    ended = true;
    clearInterval(timer);
    document.removeEventListener("visibilitychange", beat);
    socket.close();
    peer.onClose?.(reason);
  }

  function beat() {
    if (Date.now() - heard > SILENCE) end("lost");
    else peer.send({ t: "ping" });
  }

  return new Promise((resolve, reject) => {
    const fail = () => {
      end("lost");
      reject(Object.assign(new Error("Il programma sul PC non risponde. Controlla che sia aperto e che i dispositivi siano sulla stessa rete."), { code: "server" }));
    };
    const opening = setTimeout(fail, OPENING);
    socket.onopen = () => {
      clearTimeout(opening);
      heard = Date.now();
      timer = setInterval(beat, PING);
      document.addEventListener("visibilitychange", beat);
      resolve(peer);
    };
    socket.onclose = () => {
      clearTimeout(opening);
      fail();
    };
    socket.onmessage = ({ data }) => {
      heard = Date.now();
      let message;
      try {
        message = JSON.parse(data);
      } catch {
        return;
      }
      if (message && typeof message === "object" && message.t !== "ping") peer.onMessage?.(message);
    };
  });
}
