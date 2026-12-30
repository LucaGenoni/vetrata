// The room of a game: runs the Java controller compiled by "mvn -Pweb process-classes".
// Here there is only the bridge, the rules are all in Java.

const browserClock = {
  now: () => Date.now(),
  schedule: (task, milliseconds) => setTimeout(task, milliseconds),
  cancel: (scheduled) => clearTimeout(scheduled),
};

const engines = {
  async wasm() {
    const { load } = await import("./vetrata-runtime.mjs");
    const response = await fetch(new URL("./vetrata.wasm", import.meta.url));
    if (!response.ok) throw new Error(`vetrata.wasm: ${response.status}`);
    return (await load(await response.arrayBuffer())).exports;
  },
  js: () => import("./vetrata.mjs"),
};

// The JavaScript version is for the browsers without WebAssembly GC.
async function loadEngine(name) {
  if (name) return engines[name]();
  try {
    return await engines.wasm();
  } catch (error) {
    console.warn("WebAssembly non disponibile, si usa JavaScript.", error);
    return engines.js();
  }
}

function toJson(action) {
  try {
    return JSON.stringify(action) ?? "";
  } catch {
    return "";
  }
}

/**
 * @param onView called with (seat, view) for every seat at every change.
 * @param clock  replaces the clock of the browser in the tests.
 * @param times  milliseconds of a turn and of the wait for who is missing, if they are not the ones of the game.
 * @param engine "wasm" or "js", by default the best one that works.
 */
export async function createHost({ onView, clock = browserClock, engine, times: [turn, comeBack] = [0, 0] }) {
  const { createRoom } = await loadEngine(engine);
  const room = createRoom(clock, (seat, json) => {
    try {
      onView(seat, JSON.parse(json));
    } catch (error) {
      console.error(error); // a page that fails must not stop the game of the others
    }
  }, turn, comeBack);
  // in Java a missing seat would become the number 0
  const withSeat = (call) => (seat, ...values) => {
    if (Number.isInteger(seat)) call(seat, ...values);
  };
  return {
    join(name) {
      const answer = room.join(String(name ?? ""));
      return /^\d+$/.test(answer) ? { seat: Number(answer) } : { error: answer };
    },
    /** @param seed 32 bytes in hexadecimal that decide cards and dice; without it nobody can play the same game again. */
    start: (seed = "") => room.start(seed),
    /** The solo mode, after one player has joined. @param difficulty from 1, the hardest, to 5: the tool cards. */
    startSolo: (difficulty, seed = "") => room.startSolo(Number.isInteger(difficulty) ? difficulty : 0, seed),
    leave: withSeat((seat) => room.leave(seat)),
    action: withSeat((seat, action) => room.action(seat, toJson(action))),
    down: withSeat((seat) => room.down(seat)),
    up: withSeat((seat) => room.up(seat)),
  };
}
