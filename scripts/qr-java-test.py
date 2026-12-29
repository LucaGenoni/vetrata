"""Decodes the QR codes of the Java program with OpenCV and compares them with the ones of docs/p2p/qr.mjs.

Run after "mvn compile": python scripts/qr-java-test.py (needs java, node and opencv-python).
Another command for Java can be given as arguments.
"""
import json
import random
import string
import subprocess
import sys
from pathlib import Path

import cv2
import numpy as np

ROOT = Path(__file__).resolve().parent.parent
JAVA = sys.argv[1:] or ["java", "-cp", "target/classes", "scripts/QrDump.java"]
JS = """
import { qrMatrix } from "./docs/p2p/qr.mjs";
const texts = JSON.parse(process.argv[1]);
for (const text of texts) console.log(qrMatrix(text, { level: "M" }).flat().map(Number).join(""));
"""
random.seed(1)
texts = ["http://192.168.1.23:8080", "http://10.0.0.7:8081", "http://192.168.100.200:65535", "\u00e8 una prova"]
texts += ["".join(random.choices(string.ascii_letters + string.digits + ":/.-#", k=n)) for n in range(1, 107)]


def run(command, text=None):
    done = subprocess.run(command, cwd=ROOT, input=text, capture_output=True, encoding="utf-8", check=True)
    return done.stdout.split()


java = run(JAVA, "\n".join(texts) + "\n")
page = run(["node", "--input-type=module", "-e", JS, json.dumps(texts)])
detectors = [cv2.QRCodeDetector(), cv2.QRCodeDetectorAruco()]
different = unread = 0
assert len(java) == len(page) == len(texts)
for text, squares, expected in zip(texts, java, page):
    different += squares != expected
    size = int(len(squares) ** 0.5)
    grid = np.pad(np.array(list(squares), dtype=np.uint8).reshape(size, size), 4)
    image = np.kron(255 - grid * 255, np.ones((8, 8), dtype=np.uint8))
    if not any(detector.detectAndDecode(image)[0] == text for detector in detectors):
        unread += 1
        print("NOT READ", text)
print(len(texts), "codes, different from the page:", different, "not read:", unread)
raise SystemExit(different + unread > 0)
