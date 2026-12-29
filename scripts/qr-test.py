"""Decodes the codes of docs/p2p/qr.mjs with OpenCV. Run: python scripts/qr-test.py (needs opencv-python and node)."""
import json
import subprocess
from pathlib import Path

import cv2
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
JS = """
import { qrMatrix } from "./docs/p2p/qr.mjs";
const out = [];
const chars = "abcXYZ019-_#/:.";
let seed = 7;
const random = (n) => (seed = (seed * 48271) % 2147483647) % n;
for (const level of ["L", "M"]) {
  for (let length = 1, version = 0; true; length++) {
    const text = Array.from({ length }, () => chars[random(chars.length)]).join("");
    let grid;
    try { grid = qrMatrix(text, { level }); } catch { break; }
    if (grid.length !== version) { version = grid.length; out.push({ level, text, grid: grid.map((r) => r.map(Number)) }); }
    if (grid.length === 97 && length % 40 === 0) out.push({ level, text, grid: grid.map((r) => r.map(Number)) });
    if (length > 900) break;
  }
}
console.log(JSON.stringify(out));
"""
result = subprocess.run(["node", "--input-type=module", "-e", JS],
                        cwd=ROOT, capture_output=True, text=True, check=True)
detectors = [cv2.QRCodeDetector(), cv2.QRCodeDetectorAruco()]
failed = 0
seen = {}
for case in json.loads(result.stdout):
    grid = np.pad(np.array(case["grid"], dtype=np.uint8), 4)
    image = np.kron(255 - grid * 255, np.ones((8, 8), dtype=np.uint8))
    version = (len(case["grid"]) - 17) // 4
    ok = any(d.detectAndDecode(image)[0] == case["text"] for d in detectors)
    seen.setdefault(case["level"], []).append(version)
    if not ok:
        failed += 1
        print("NOT READ", case["level"], "version", version, "length", len(case["text"]))
print({level: f"{len(v)} codes, versions {min(v)}-{max(v)}" for level, v in seen.items()}, "failed:", failed)
raise SystemExit(failed > 0)
