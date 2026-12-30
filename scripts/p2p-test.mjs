// Real browsers, local broker. Run: npm install --no-save playwright-core && node scripts/p2p-test.mjs
// Options: --public (public brokers and STUN, one short test), --firefox (guests in Firefox), --only=text.
// CHROME and FIREFOX can hold the path of the browsers; PLAYWRIGHT the path of playwright-core.
// It takes about two minutes.
import { readFile } from "node:fs/promises";
import { createServer } from "node:http";
import { extname, join, normalize } from "node:path";
import { fileURLToPath, pathToFileURL } from "node:url";
import { startBroker } from "./broker.mjs";

const { chromium, firefox } = await import(
  process.env.PLAYWRIGHT ? pathToFileURL(join(process.env.PLAYWRIGHT, "index.mjs")).href : "playwright-core"
);
const DOCS = fileURLToPath(new URL("../docs/", import.meta.url));
const TYPES = { ".mjs": "text/javascript", ".js": "text/javascript", ".html": "text/html", ".css": "text/css", ".wasm": "application/wasm" };
const PAGE = "http://localhost:8961/blank.html";
const LOCAL = "ws://localhost:8962";
const DEAD = "ws://localhost:8969";
const flag = (name) => process.argv.includes(`--${name}`);
const only = process.argv.find((a) => a.startsWith("--only="))?.slice(7) ?? "";

const site = createServer(async (request, response) => {
  const path = normalize(new URL(request.url, PAGE).pathname);
  try {
    const body = path.endsWith("blank.html") ? "<!doctype html><title>Test</title>" : await readFile(join(DOCS, path));
    response.writeHead(200, { "content-type": TYPES[extname(path)] ?? "application/octet-stream" }).end(body);
  } catch {
    response.writeHead(404).end();
  }
}).listen(8961);
const broker = startBroker(8962);

const chrome = await chromium.launch({ executablePath: process.env.CHROME });
const guests = flag("firefox") ? await firefox.launch({ executablePath: process.env.FIREFOX }) : chrome;
const problems = [];

async function open(browser, options = { brokers: [LOCAL], iceServers: [] }) {
  const context = await browser.newContext({ viewport: null });
  const page = await context.newPage();
  page.on("pageerror", (error) => problems.push(String(error)));
  await prepare(page, options);
  return page;
}

async function prepare(page, options) {
  await page.goto(PAGE);
  await page.evaluate(async (options) => {
    globalThis.p2p = await import("/p2p/p2p.mjs");
    globalThis.states = [];
    globalThis.options = { ...options, onState: (text) => states.push(text) };
    globalThis.wait = async (test, limit = 30000) => {
      for (const end = Date.now() + limit; !test(); ) {
        if (Date.now() > end) throw new Error("timeout: " + test + " " + JSON.stringify(states));
        await new Promise((resolve) => setTimeout(resolve, 20));
      }
    };
    globalThis.host = async (more) => {
      globalThis.peers = [];
      globalThis.got = [];
      globalThis.room = await p2p.openRoom({
        ...options, ...more, onState: (text) => states.push(text),
        onPeer(peer) {
          const index = peers.push(peer) - 1;
          got[index] = [];
          peer.onMessage = (m) => {
            got[index].push(m);
            if (m.echo !== undefined) peer.send(m);
          };
          peer.onClose = (reason) => (peer.closed = { reason, at: Date.now() });
        },
      });
      return room.link;
    };
    globalThis.join = async (link, more) => {
      const start = performance.now();
      try {
        globalThis.peer = await p2p.joinRoom(link, { ...globalThis.options, ...more });
      } catch (error) {
        return { error: error.message, code: error.code, ms: Math.round(performance.now() - start) };
      }
      globalThis.mine = [];
      peer.onMessage = (m) => mine.push(m);
      peer.onClose = (reason) => (peer.closed = { reason, at: Date.now() });
      return { ms: Math.round(performance.now() - start) };
    };
  }, options);
}

function check(condition, detail) {
  if (!condition) throw new Error(`check failed: ${JSON.stringify(detail)}`);
}

const tests = {
  async "three browsers, 1000 messages in order, malformed data, return after a reload"() {
    const host = await open(chrome);
    const [a, b] = [await open(guests), await open(guests)];
    const link = await host.evaluate(() => globalThis.host());
    const [ja, jb] = await Promise.all([a, b].map((g) => g.evaluate((l) => join(l), link)));
    check(!ja.error && !jb.error, [ja, jb]);
    const inOrder = await Promise.all([a, b].map((g) => g.evaluate(async () => {
      const start = performance.now();
      for (let i = 0; i < 1000; i++) peer.send({ echo: i, text: "perché " + "x".repeat(200) });
      await wait(() => mine.length === 1000);
      return mine.every((m, i) => m.echo === i) && Math.round(performance.now() - start);
    })));
    check(inOrder.every(Boolean), inOrder);

    // Damaged and hostile messages on the channel do not stop the room.
    const count = await host.evaluate(() => got[0].length + got[1].length);
    await a.evaluate(() => {
      const send = RTCDataChannel.prototype.send;
      let channel;
      RTCDataChannel.prototype.send = function (data) { channel = this; return send.call(this, data); };
      peer.send({ ok: 1 });
      for (const bad of ["", "m", "m{", "mnull", "m[1]", "m5", "zzz", "m" + '"' + "x".repeat(100000) + '"']) send.call(channel, bad);
      send.call(channel, new Uint8Array([1, 2, 3]));
      peer.send({ ok: 2 });
      try { peer.send({ big: "x".repeat(70000) }); globalThis.big = "sent"; } catch (e) { globalThis.big = e.name; }
    });
    await host.evaluate((n) => wait(() => got[0].length + got[1].length >= n + 2), count);
    check((await a.evaluate(() => big)) === "RangeError", "large message");
    check((await host.evaluate(() => got[0].length + got[1].length)) === count + 2, "only valid messages");

    // An exception in the page's handler does not close anything.
    await host.evaluate(() => { const old = peers[0].onMessage; peers[0].onMessage = () => { peers[0].onMessage = old; throw new Error("page bug"); }; });
    await Promise.all([a, b].map((g) => g.evaluate(() => { peer.send({ x: 1 }); peer.send({ echo: "alive" }); return wait(() => mine.at(-1).echo === "alive"); })));

    const before = Date.now();
    await a.reload();
    await host.evaluate(() => wait(() => peers.some((p) => p.closed)));
    const noticed = Date.now() - before;
    await prepare(a, { brokers: [LOCAL], iceServers: [] });
    const again = await a.evaluate((l) => join(l), link);
    check(!again.error, again);
    await a.evaluate(() => { peer.send({ echo: "back" }); return wait(() => mine.length === 1); });
    check((await host.evaluate(() => peers.length)) === 3, "a new peer");
    await host.evaluate(() => room.close());
    await b.evaluate(() => wait(() => peer.closed));
    check((await b.evaluate(() => peer.closed.reason)) === "closed", "reason");
    return `connected in ${ja.ms} and ${jb.ms} ms, 1000 echoes in ${inOrder} ms, reload noticed in ${noticed} ms, back in ${again.ms} ms, link ${link.length - PAGE.length} characters after the address`;
  },

  async "a full room of six: five guests arrive all together"() {
    const host = await open(chrome);
    const many = [];
    for (let i = 0; i < 5; i++) many.push(await open(guests));
    const link = await host.evaluate(() => globalThis.host());
    const joined = await Promise.all(many.map((guest) => guest.evaluate((l) => join(l), link)));
    check(joined.every((answer) => !answer.error), joined);
    await Promise.all(many.map((guest) => guest.evaluate(() => { peer.send({ echo: "here" }); return wait(() => mine.length === 1); })));
    await host.evaluate(() => room.close());
    return `connected in at most ${Math.max(...joined.map(({ ms }) => ms))} ms`;
  },

  async "a guest that disappears without closing is noticed"() {
    const host = await open(chrome);
    const a = await open(guests);
    const link = await host.evaluate(() => globalThis.host());
    await a.evaluate((l) => join(l), link);
    // No heartbeat and no answers from the guest, without closing anything.
    const start = await a.evaluate(() => { RTCDataChannel.prototype.send = () => {}; return Date.now(); });
    await host.evaluate(() => wait(() => peers[0].closed, 15000));
    const closed = await host.evaluate(() => peers[0].closed);
    check(closed.reason === "lost", closed);
    return `noticed after ${closed.at - start} ms`;
  },

  async "a page frozen in the background comes back"() {
    if (guests !== chrome) return "only in Chromium";
    const host = await open(chrome);
    const a = await open(chrome);
    const link = await host.evaluate(() => globalThis.host());
    await a.evaluate((l) => join(l), link);
    const cdp = await a.context().newCDPSession(a);
    await cdp.send("Debugger.enable");
    // The debugger stops the whole page, as a phone does with a page out of sight.
    const freeze = (state) => cdp.send(state === "frozen" ? "Debugger.pause" : "Debugger.resume");
    await freeze("frozen");
    await new Promise((resolve) => setTimeout(resolve, 4000));
    await freeze("active");
    await a.evaluate(() => { peer.send({ echo: 1 }); return wait(() => mine.length === 1); });
    await freeze("frozen");
    await host.evaluate(() => wait(() => peers[0].closed, 15000));
    await freeze("active");
    await a.evaluate(() => wait(() => peer.closed, 10000));
    const reason = await a.evaluate(() => peer.closed.reason);
    const again = await a.evaluate((l) => join(l), link);
    check(reason === "lost" && !again.error, { reason, again });
    return `4 seconds change nothing; after a long absence the guest is back in ${again.ms} ms`;
  },

  async "by hand, when the guest's first attempts found nobody"() {
    const host = await open(chrome, { brokers: [], iceServers: [] });
    const a = await open(guests, { brokers: [], iceServers: [] });
    await host.evaluate(() => globalThis.host());
    const link = await host.evaluate(async () => (globalThis.invite = await room.inviteByHand()).link);
    // The guest only knows an address where nobody answers, as behind a router before the room knows the guest.
    await a.evaluate(() => {
      const real = RTCPeerConnection.prototype.addIceCandidate;
      RTCPeerConnection.prototype.addIceCandidate = function (init) {
        globalThis.pc = this;
        return real.call(this, { ...init, candidate: init.candidate.replace(/(udp \d+) \S+ \d+/, "$1 192.0.2.7 5555") });
      };
    });
    const reply = await a.evaluate(async (l) => (globalThis.joining = await p2p.joinByHand(l, options)).replyCode, link);
    await new Promise((resolve) => setTimeout(resolve, 20000));
    const tried = await a.evaluate(async () => {
      const active = [...(await pc.getStats()).values()].filter((s) => s.type === "candidate-pair" && s.requestsSent);
      return `${pc.iceConnectionState}, ${active.length} addresses under test`;
    });
    const result = await host.evaluate((c) => invite.accept(c).then(() => "accepted", (e) => e.code), reply);
    check(result === "accepted", { result, tried });
    await a.evaluate(() => joining.peer);
    return `after 20 seconds the guest was ${tried}`;
  },

  async "by hand, with a wait of 30 seconds before the answer"() {
    const host = await open(chrome, { brokers: [], iceServers: [] });
    const a = await open(guests, { brokers: [], iceServers: [] });
    await host.evaluate(() => globalThis.host());
    const link = await host.evaluate(async () => (globalThis.invite = await room.inviteByHand()).link);
    const reply = await a.evaluate(async (l) => (globalThis.joining = await p2p.joinByHand(l, options)).replyCode, link);
    const refuse = (code) => host.evaluate((c) => invite.accept(c).then(() => "accepted", (e) => e.code), code);
    check((await refuse(reply.slice(0, -4))) === "badReply", "cut code");
    check((await refuse("ciao")) === "badReply", "wrong code");
    const other = await host.evaluate(async () => (await room.inviteByHand()).link);
    const otherReply = await a.evaluate(async (l) => (await p2p.joinByHand(l, options)).replyCode, other);
    check((await refuse(otherReply)) === "otherReply", "answer to another invitation");
    await new Promise((resolve) => setTimeout(resolve, 30000));
    const start = Date.now();
    check((await refuse(` ${reply.slice(0, 30)}\n${reply.slice(30)} `)) === "accepted", "right code with spaces");
    const ms = Date.now() - start;
    await a.evaluate(async () => { globalThis.peer = await joining.peer; peer.onMessage = (m) => (globalThis.last = m); peer.send({ echo: 1 }); await wait(() => globalThis.last); });
    check((await refuse(reply)) === "usedInvite", "second use");
    check((await a.evaluate(() => p2p.joinByHand(location.href + "#h=abcE").catch((e) => e.code))) === "badLink", "bad link");
    return `connected in ${ms} ms; invitation ${link.length - PAGE.length} characters after the address, answer ${reply.length}`;
  },

  async "a broker that does not answer: the next one is used"() {
    const host = await open(chrome, { brokers: [DEAD, LOCAL], iceServers: [] });
    const a = await open(guests, { brokers: [DEAD, LOCAL], iceServers: [] });
    const link = await host.evaluate(() => globalThis.host());
    const joined = await a.evaluate((l) => join(l), link);
    check(!joined.error, joined);
    const nobody = await open(chrome, { brokers: [DEAD], iceServers: [], brokerWait: 1500, roomTimeout: 3000 });
    const own = await nobody.evaluate(() => globalThis.host());
    check((await nobody.evaluate(() => states.at(-1))).includes("invito a mano"), "state without brokers");
    const alone = await nobody.evaluate((l) => join(l), own);
    check(alone.code === "offline", alone);
    return `connected in ${joined.ms} ms`;
  },

  async "wrong links, forged, repeated and damaged messages at the broker"() {
    const host = await open(chrome);
    const a = await open(guests);
    const link = await host.evaluate(() => globalThis.host());
    const from = broker.log.length;
    check((await a.evaluate((l) => join(l), link.slice(0, -3))).code === "badLink", "cut link");
    check((await a.evaluate((l) => join(l), link.replace(/s=./, (s) => (s === "s=A" ? "s=B" : "s=A")))).code === "badLink", "altered link");
    const stranger = await a.evaluate(async () => {
      const { toCode } = await import("/p2p/signal.mjs");
      return join(location.href + "#s=" + (await toCode(new Uint8Array(16).fill(7))), { roomTimeout: 3000 });
    });
    check(stranger.code === "silent", stranger);
    const joined = await a.evaluate((l) => join(l), link);
    check(!joined.error, joined);
    const seen = broker.log.slice(from);
    const topic = seen.at(-1).topic.split("/")[0] + "/h";
    const old = seen.filter((m) => m.topic === topic);
    check(old.length > 0, "offers seen");
    const secret = link.split("#s=")[1];
    check(seen.every((m) => !m.payload.includes("candidate") && !m.payload.includes(secret) && !m.payload.includes('"s"')), "only encrypted data");
    // Replays, changed bytes, wrong direction, noise, too large.
    for (const { payload } of old) {
      broker.publish(topic, payload);
      const changed = Buffer.from(payload);
      changed[40] ^= 1;
      broker.publish(topic, changed);
      broker.publish(topic.replace("/h", "/g"), payload);
    }
    broker.publish(topic, Buffer.from("not encrypted"));
    broker.publish(topic, Buffer.alloc(8000, 1));
    await new Promise((resolve) => setTimeout(resolve, 500));
    broker.raw([0x30, 0xff, 0xff, 0xff, 0x7f, 1]); // A packet that claims 256 MB: the client reconnects.
    await new Promise((resolve) => setTimeout(resolve, 2500));
    check((await host.evaluate(() => peers.length)) === 1, "no ghosts");
    const later = await open(guests);
    check(!(await later.evaluate((l) => join(l), link)).error, "the room still works");
    return `${seen.length} messages at the broker for one connection, the largest ${Math.max(...seen.map((m) => m.payload.length))} bytes`;
  },

  async "too many guests waiting, and a connection that never succeeds"() {
    const host = await open(chrome, { brokers: [LOCAL], iceServers: [], connectTimeout: 6000 });
    const a = await open(guests);
    const link = await host.evaluate(() => globalThis.host());
    const results = await a.evaluate(async (l) => {
      RTCPeerConnection.prototype.addIceCandidate = async () => {};
      const real = RTCPeerConnection.prototype.setRemoteDescription;
      // The channel cannot open: the answer is never applied.
      RTCPeerConnection.prototype.setRemoteDescription = async () => {};
      const all = await Promise.all(Array.from({ length: 10 }, () =>
        p2p.joinRoom(l, { ...options, connectTimeout: 3000 }).then(() => "in", (e) => e.code + ": " + e.message)));
      RTCPeerConnection.prototype.setRemoteDescription = real;
      return all;
    }, link);
    check(results.filter((r) => r.startsWith("full")).length === 2, results);
    check(results.filter((r) => r.startsWith("blocked") && r.includes("hotspot")).length === 8, results);
    await host.evaluate(() => wait(() => states.at(-1).includes("hotspot")));
    const b = await open(guests);
    check(!(await b.evaluate((l) => join(l), link)).error, "the room is free again");
    return "2 of 10 refused, 8 with the advice";
  },
  async "relay: no direct way, a broker that loses messages, long texts"() {
    const [host, a, b] = [await open(chrome), await open(guests), await open(guests)];
    for (const page of [host, a, b]) {
      await page.evaluate(() => {
        RTCPeerConnection.prototype.addIceCandidate = async () => {};
        // One message out of five is lost: 0x30 is a publication.
        const send = WebSocket.prototype.send;
        let count = 0;
        WebSocket.prototype.send = function (data) { if (data[0] !== 0x30 || ++count % 5) send.call(this, data); };
      });
    }
    const link = await host.evaluate(() => globalThis.host({ relayAfter: 2000 }));
    const joined = await Promise.all([a, b].map((g) => g.evaluate((l) => join(l, { relayAfter: 2000 }), link)));
    check(joined.every((j) => !j.error), joined);
    const times = await Promise.all([a, b].map((g, who) => g.evaluate(async (who) => {
      const start = performance.now();
      for (let i = 0; i < 40; i++) peer.send({ echo: i, who, text: "perché \"" + "x".repeat(i % 10 ? 50 : 20000) });
      await wait(() => mine.length === 40);
      return mine.every((m, i) => m.echo === i && m.who === who) && Math.round(performance.now() - start);
    }, who)));
    check(times.every(Boolean), times);
    check((await host.evaluate(() => peers.length)) === 2, "one peer for each guest");
    await a.evaluate(() => peer.close());
    await host.evaluate(() => wait(() => peers.some((p) => p.closed?.reason === "closed")));
    await host.evaluate(() => room.close());
    await b.evaluate(() => wait(() => peer.closed?.reason === "closed"));
    return `in ${joined.map((j) => j.ms)} ms, 40 messages in ${times} ms`;
  },
};

const publicTest = {
  async "public brokers and STUN"() {
    const host = await open(chrome, {});
    const a = await open(guests, {});
    const start = Date.now();
    const link = await host.evaluate(() => globalThis.host());
    const opened = Date.now() - start;
    const joined = await a.evaluate((l) => join(l), link);
    check(!joined.error, joined);
    await a.evaluate(() => { peer.send({ echo: 1 }); return wait(() => mine.length); });
    const hand = await host.evaluate(async () => (await room.inviteByHand()).link);
    const reply = await a.evaluate(async (l) => (await p2p.joinByHand(l, options)).replyCode, hand);
    const { stun, brokers } = await a.evaluate(async () => {
      const candidates = async (urls) => {
        const pc = new RTCPeerConnection({ iceServers: [{ urls }] });
        pc.createDataChannel("x");
        await pc.setLocalDescription();
        for (const end = Date.now() + 4000; pc.iceGatheringState !== "complete" && Date.now() < end; ) await new Promise((r) => setTimeout(r, 50));
        return pc.localDescription.sdp.includes("typ srflx");
      };
      const stun = {};
      for (const url of ["stun:stun.l.google.com:19302", "stun:stun.cloudflare.com:3478"]) stun[url] = await candidates(url);
      const { connectBroker } = await import("/p2p/mqtt.mjs");
      const brokers = {};
      for (const url of ["wss://broker.hivemq.com:8884/mqtt", "wss://broker.emqx.io:8084/mqtt"]) {
        const start = performance.now();
        const topic = "test/" + crypto.randomUUID();
        brokers[url] = await new Promise((resolve) => {
          const broker = connectBroker(url, topic, {
            onUp: () => broker.publish(topic, new Uint8Array(200)),
            onMessage: (bytes) => { broker.close(); resolve(`${bytes.length} bytes back in ${Math.round(performance.now() - start)} ms`); },
          });
          setTimeout(() => { broker.close(); resolve("no answer"); }, 7000);
        });
      }
      return { stun, brokers };
    });
    console.log(stun, brokers);
    return `room in ${opened} ms, guest in ${joined.ms} ms; by hand with STUN: ${hand.length - PAGE.length} and ${reply.length} characters`;
  },
};

let failed = 0;
for (const [name, test] of Object.entries(flag("public") ? publicTest : tests)) {
  if (!name.includes(only)) continue;
  try {
    console.log(`ok    ${name}: ${await test()}`);
  } catch (error) {
    failed++;
    console.log(`FAIL  ${name}: ${error.message}`);
  }
  for (const browser of new Set([chrome, guests])) for (const context of browser.contexts()) await context.close();
}
if (problems.length) console.log("page errors:", problems);
await chrome.close();
if (guests !== chrome) await guests.close();
broker.close();
site.close();
site.closeAllConnections();
process.exitCode = failed || problems.length ? 1 : 0;
