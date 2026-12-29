// Compact descriptions and codes, without a browser. Run: node scripts/signal-test.mjs
import assert from "node:assert/strict";
import { deflateRawSync } from "node:zlib";
import { fromCode, packDescription, toCode, unpackDescription } from "../docs/p2p/signal.mjs";

const print = Array.from({ length: 32 }, (_, i) => ((i * 73 + 5) % 256).toString(16).padStart(2, "0").toUpperCase()).join(":");
const candidate = (address, kind, transport = "udp") =>
  `a=candidate:1 1 ${transport} 2113937151 ${address} 54321 typ ${kind}${kind === "srflx" ? " raddr 0.0.0.0 rport 0" : ""}`;
const sdp = [
  "v=0", "a=ice-ufrag:aB+/", "a=ice-pwd:abcdefghijklmnopqrstuv+/", `a=fingerprint:sha-256 ${print}`,
  candidate("e78b7d2b-ab99-4fcd-b54c-dd87c5a86d11.local", "host"),
  candidate("203.0.113.9", "srflx"), candidate("203.0.113.9", "srflx"),
  candidate("2001:db8::1:2", "srflx"), candidate("::1", "host"),
  candidate("192.168.1.2", "host", "tcp"), candidate("nonsense!", "host"), "",
].join("\r\n");

const bytes = packDescription({ type: "offer", sdp }, [7, 9]);
const back = unpackDescription(bytes);
assert.equal(back.type, "offer");
assert.deepEqual(back.tag, [7, 9]);
assert.ok(back.sdp.includes(print) && back.sdp.includes("a=ice-pwd:abcdefghijklmnopqrstuv+/\r\n"));
assert.deepEqual(back.candidates.map((c) => c.split(" ").slice(4, 8).join(" ")), [
  "e78b7d2b-ab99-4fcd-b54c-dd87c5a86d11.local 54321 typ host",
  "203.0.113.9 54321 typ srflx",
  "2001:0db8:0000:0000:0000:0000:0001:0002 54321 typ srflx",
  "0000:0000:0000:0000:0000:0000:0000:0001 54321 typ host",
]);

const code = await toCode(bytes);
assert.deepEqual(await fromCode(code), bytes);
for (let i = 0; i < code.length; i++) {
  assert.equal(await fromCode(code.slice(0, i)), null);
  const changed = code.slice(0, i) + (code[i] === "A" ? "B" : "A") + code.slice(i + 1);
  assert.notDeepEqual(await fromCode(changed), bytes);
}
// Random bytes never throw and never add lines to the description.
for (let i = 0; i < 50000; i++) {
  const noise = new Uint8Array(bytes);
  for (let j = 0; j < 1 + (i % 4); j++) noise[Math.floor(Math.random() * noise.length)] = Math.random() * 256;
  const read = unpackDescription(noise.subarray(0, i % 3 ? noise.length : Math.random() * noise.length));
  if (read) assert.equal(read.sdp.split("\r\n").length, back.sdp.split("\r\n").length);
}
console.log(`ok: ${sdp.length} characters of SDP, ${bytes.length} bytes packed, ${deflateRawSync(bytes).length} if also compressed, code of ${code.length}`);
