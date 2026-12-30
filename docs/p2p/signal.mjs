// What two browsers need to know to find each other: compact session descriptions, links, encryption.

const utf8 = new TextEncoder();
const ICE_TEXT = /^[A-Za-z0-9+/]{4,64}$/;
const MDNS = /^([0-9a-f]{8})-([0-9a-f]{4})-([0-9a-f]{4})-([0-9a-f]{4})-([0-9a-f]{12})\.local$/i;
const MAX_CANDIDATES = 16;
const ADDRESS_LENGTH = [4, 16, 16]; // IPv4, IPv6, mDNS name
const REFLEXIVE = 4;
const END = "E"; // Some apps leave a final "-" or "_" out of a link: every code ends with a letter.

// --- Codes: base64url with a checksum ---

async function checksum(bytes) {
  return new Uint8Array(await crypto.subtle.digest("SHA-256", bytes)).subarray(0, 2);
}

export async function toCode(bytes) {
  const all = new Uint8Array([...bytes, ...(await checksum(bytes))]);
  return btoa(String.fromCharCode(...all)).replaceAll("+", "-").replaceAll("/", "_").replaceAll("=", "") + END;
}

/** Returns the bytes, or null when the code is incomplete or altered. */
export async function fromCode(code) {
  if (typeof code !== "string" || code.length > 1500 || !/^[\w-]+E$/.test(code)) return null;
  let all;
  try {
    all = Uint8Array.from(atob(code.slice(0, -1).replaceAll("-", "+").replaceAll("_", "/")), (c) => c.charCodeAt(0));
  } catch {
    return null;
  }
  if (all.length < 3) return null;
  const bytes = all.slice(0, -2);
  const [a, b] = await checksum(bytes);
  return a === all.at(-2) && b === all.at(-1) ? bytes : null;
}

// --- Session descriptions: only the parts that change, about 100 bytes instead of 1000 ---

function packAddress(address) {
  const mdns = MDNS.exec(address);
  if (mdns) return [2, mdns.slice(1).join("").match(/../g).map((h) => parseInt(h, 16))];
  if (/^\d+(\.\d+){3}$/.test(address)) return [0, address.split(".").map(Number)];
  if (!/^[0-9a-f:]+$/i.test(address)) return null;
  const [head, tail] = address.split("::").map((half) => (half ? half.split(":") : []));
  const groups = tail ? [...head, ...Array(Math.max(0, 8 - head.length - tail.length)).fill("0"), ...tail] : head;
  return groups.length === 8 ? [1, groups.flatMap((g) => [parseInt(g, 16) >> 8, parseInt(g, 16) & 255])] : null;
}

function unpackAddress(family, bytes) {
  if (family === 0) return bytes.join(".");
  const hex = Array.from(bytes, (b) => b.toString(16).padStart(2, "0")).join("");
  if (family === 1) return hex.match(/.{4}/g).join(":");
  return hex.replace(/^(.{8})(.{4})(.{4})(.{4})(.{12})$/, "$1-$2-$3-$4-$5.local");
}

/** `tag` is two bytes that tie an answer to its offer in the exchange by hand. */
export function packDescription({ type, sdp }, tag = [0, 0]) {
  const field = (name) => new RegExp(`^a=${name}:(.+?)\\r?$`, "m").exec(sdp)?.[1] ?? "";
  const ufrag = field("ice-ufrag");
  const pwd = field("ice-pwd");
  const fingerprint = field("fingerprint").replace(/^sha-256 /i, "").split(":").map((h) => parseInt(h, 16));
  if (!ICE_TEXT.test(ufrag) || !ICE_TEXT.test(pwd) || fingerprint.length !== 32) throw new Error("unexpected description");
  const candidates = new Set();
  for (const [, transport, address, port, kind] of sdp.matchAll(/^a=candidate:\S+ 1 (\S+) \d+ (\S+) (\d+) typ (\S+)/gm)) {
    const packed = transport.toLowerCase() === "udp" && (kind === "host" || kind === "srflx") && packAddress(address);
    if (!packed) continue;
    candidates.add([packed[0] | (kind === "srflx" ? REFLEXIVE : 0), ...packed[1], port >> 8, port & 255].join());
  }
  const chosen = [...candidates].slice(0, MAX_CANDIDATES);
  return new Uint8Array([
    type === "offer" ? 1 : 2,
    ...tag,
    ufrag.length,
    ...utf8.encode(ufrag),
    pwd.length,
    ...utf8.encode(pwd),
    ...fingerprint,
    chosen.length,
    ...chosen.flatMap((c) => c.split(",").map(Number)),
  ]);
}

/** Returns { type, tag, sdp, candidates }, or null when the bytes are not a valid description. */
export function unpackDescription(bytes) {
  let at = 0;
  const take = (n) => {
    if (at + n > bytes.length) throw new Error("too short");
    return bytes.subarray(at, (at += n));
  };
  const takeText = () => {
    const value = String.fromCharCode(...take(take(1)[0]));
    if (!ICE_TEXT.test(value)) throw new Error("bad text");
    return value;
  };
  try {
    const type = { 1: "offer", 2: "answer" }[take(1)[0]];
    if (!type) return null;
    const tag = [...take(2)];
    const ufrag = takeText();
    const pwd = takeText();
    const fingerprint = Array.from(take(32), (b) => b.toString(16).padStart(2, "0").toUpperCase()).join(":");
    const count = take(1)[0];
    if (count > MAX_CANDIDATES) return null;
    const candidates = [];
    for (let i = 0; i < count; i++) {
      const kind = take(1)[0];
      const family = kind & 3;
      if (kind > 6 || family > 2) return null;
      const address = unpackAddress(family, take(ADDRESS_LENGTH[family]));
      const [high, low] = take(2);
      const reflexive = kind & REFLEXIVE;
      const priority = (reflexive ? 100 : 126) * 2 ** 24 + (65535 - i) * 256 + 255;
      candidates.push(
        `candidate:${i + 1} 1 udp ${priority} ${address} ${high * 256 + low} typ ` +
          (reflexive ? "srflx raddr 0.0.0.0 rport 0" : "host"),
      );
    }
    if (at !== bytes.length) return null;
    const lines = [
      "v=0",
      "o=- 1 1 IN IP4 127.0.0.1",
      "s=-",
      "t=0 0",
      "a=group:BUNDLE 0",
      "m=application 9 UDP/DTLS/SCTP webrtc-datachannel",
      "c=IN IP4 0.0.0.0",
      `a=ice-ufrag:${ufrag}`,
      `a=ice-pwd:${pwd}`,
      "a=ice-options:trickle",
      `a=fingerprint:sha-256 ${fingerprint}`,
      `a=setup:${type === "offer" ? "actpass" : "active"}`,
      "a=mid:0",
      "a=sctp-port:5000",
      "a=max-message-size:262144",
    ];
    return { type, tag, sdp: lines.join("\r\n") + "\r\n", candidates };
  } catch {
    return null;
  }
}

// --- A secret of two devices only: the other guests know the key of the room ---

/** `key` goes to the other side; `envelopeWith` takes the key received from it. */
export async function createPair() {
  const curve = { name: "ECDH", namedCurve: "P-256" };
  const pair = await crypto.subtle.generateKey(curve, false, ["deriveBits"]);
  return {
    key: await toCode(new Uint8Array(await crypto.subtle.exportKey("raw", pair.publicKey))),
    async envelopeWith(code) {
      const other = await crypto.subtle.importKey("raw", (await fromCode(code)) ?? new Uint8Array(0), curve, false, []);
      return openEnvelope(new Uint8Array(await crypto.subtle.deriveBits({ name: "ECDH", public: other }, pair.privateKey, 256)));
    },
  };
}

// --- Encryption: topic and key both come from the secret in the link ---

/**
 * `toHost` and `toGuest` are the two topics. The topic is authenticated with each message,
 * so a message copied to the other direction is refused.
 */
export async function openEnvelope(secret) {
  const master = await crypto.subtle.importKey("raw", secret, "HKDF", false, ["deriveBits", "deriveKey"]);
  const use = (info) => ({ name: "HKDF", hash: "SHA-256", salt: new Uint8Array(0), info: utf8.encode(info) });
  const key = await crypto.subtle.deriveKey(use("key"), master, { name: "AES-GCM", length: 256 }, false, ["encrypt", "decrypt"]);
  const name = new Uint8Array(await crypto.subtle.deriveBits(use("topic"), master, 128));
  const topic = Array.from(name, (b) => b.toString(16).padStart(2, "0")).join("");
  return {
    toHost: `${topic}/h`,
    toGuest: `${topic}/g`,
    seal(to, message) {
      return this.sealBytes(to, utf8.encode(JSON.stringify(message)));
    },
    async sealBytes(to, bytes) {
      const iv = crypto.getRandomValues(new Uint8Array(12));
      const algorithm = { name: "AES-GCM", iv, additionalData: utf8.encode(to) };
      const sealed = await crypto.subtle.encrypt(algorithm, key, bytes);
      return new Uint8Array([...iv, ...new Uint8Array(sealed)]);
    },
    /** Returns the message, or null when it was not written with this key for this topic. */
    async open(to, bytes) {
      try {
        const message = JSON.parse(new TextDecoder().decode((await this.openBytes(to, bytes)) ?? undefined));
        return message && typeof message === "object" ? message : null;
      } catch {
        return null;
      }
    },
    async openBytes(to, bytes) {
      if (bytes.length < 29 || bytes.length > 12000) return null;
      try {
        const algorithm = { name: "AES-GCM", iv: bytes.subarray(0, 12), additionalData: utf8.encode(to) };
        return new Uint8Array(await crypto.subtle.decrypt(algorithm, key, bytes.subarray(12)));
      } catch {
        return null;
      }
    },
  };
}
