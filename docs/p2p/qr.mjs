// QR codes in byte mode, versions 1-20, correction M (or L when the text is long).

const MAX_VERSION = 20;
const LEVELS = {
  L: {
    bits: 1,
    ecc: [7, 10, 15, 20, 26, 18, 20, 24, 30, 18, 20, 24, 26, 30, 22, 24, 28, 30, 28, 28],
    blocks: [1, 1, 1, 1, 1, 2, 2, 2, 2, 4, 4, 4, 4, 4, 6, 6, 6, 6, 7, 8],
  },
  M: {
    bits: 0,
    ecc: [10, 16, 26, 18, 24, 16, 18, 22, 22, 26, 30, 22, 22, 24, 24, 28, 28, 26, 26, 26],
    blocks: [1, 1, 1, 2, 2, 4, 4, 4, 5, 5, 5, 8, 9, 9, 10, 10, 11, 13, 14, 16],
  },
};
const MASKS = [
  (x, y) => (x + y) % 2,
  (x, y) => y % 2,
  (x) => x % 3,
  (x, y) => (x + y) % 3,
  (x, y) => (Math.floor(x / 3) + Math.floor(y / 2)) % 2,
  (x, y) => ((x * y) % 2) + ((x * y) % 3),
  (x, y) => (((x * y) % 2) + ((x * y) % 3)) % 2,
  (x, y) => (((x + y) % 2) + ((x * y) % 3)) % 2,
];

// --- Data and error correction ---

function multiply(a, b) {
  let product = 0;
  for (; b; b >>= 1) {
    if (b & 1) product ^= a;
    a = (a << 1) ^ (a & 128 ? 0x11d : 0);
  }
  return product;
}

function generator(degree) {
  let poly = [1];
  let root = 1;
  for (let i = 0; i < degree; i++) {
    const next = [...poly, 0];
    poly.forEach((c, j) => (next[j + 1] ^= multiply(c, root)));
    poly = next;
    root = multiply(root, 2);
  }
  return poly.slice(1);
}

function correction(data, divisor) {
  const rest = Array(divisor.length).fill(0);
  for (const byte of data) {
    const factor = byte ^ rest.shift();
    rest.push(0);
    divisor.forEach((c, i) => (rest[i] ^= multiply(c, factor)));
  }
  return rest;
}

function alignmentPositions(version) {
  if (version === 1) return [];
  const count = Math.floor(version / 7) + 2;
  const step = Math.ceil((version * 4 + 4) / (count * 2 - 2)) * 2;
  const last = version * 4 + 10;
  return [6, ...Array.from({ length: count - 1 }, (_, i) => last - step * (count - 2 - i))];
}

function totalBytes(version) {
  const align = version === 1 ? 0 : Math.floor(version / 7) + 2;
  const modules = (16 * version + 128) * version + 64 - (align ? (25 * align - 10) * align - 55 : 0);
  return Math.floor((modules - (version >= 7 ? 36 : 0)) / 8);
}

function dataBytes(version, level) {
  return totalBytes(version) - LEVELS[level].ecc[version - 1] * LEVELS[level].blocks[version - 1];
}

function codewords(bytes, version, level) {
  const capacity = dataBytes(version, level);
  const bits = [];
  const push = (value, length) => {
    for (let i = length - 1; i >= 0; i--) bits.push((value >> i) & 1);
  };
  push(4, 4);
  push(bytes.length, version < 10 ? 8 : 16);
  bytes.forEach((b) => push(b, 8));
  push(0, Math.min(4, capacity * 8 - bits.length));
  push(0, -bits.length & 7);
  const data = [];
  for (let i = 0; i < bits.length; i += 8) data.push(parseInt(bits.slice(i, i + 8).join(""), 2));
  for (let pad = 0xec; data.length < capacity; pad ^= 0xec ^ 0x11) data.push(pad);

  const count = LEVELS[level].blocks[version - 1];
  const eccLength = LEVELS[level].ecc[version - 1];
  const divisor = generator(eccLength);
  const shortLength = Math.floor(capacity / count);
  const shortCount = count - (capacity % count);
  const blocks = [];
  for (let i = 0, at = 0; i < count; i++) {
    const length = shortLength + (i < shortCount ? 0 : 1);
    blocks.push(data.slice(at, at + length));
    at += length;
  }
  const checks = blocks.map((block) => correction(block, divisor));
  const result = [];
  for (let i = 0; i <= shortLength; i++) for (const block of blocks) if (i < block.length) result.push(block[i]);
  for (let i = 0; i < eccLength; i++) for (const check of checks) result.push(check[i]);
  return result;
}

// --- Drawing ---

function withRemainder(value, poly, shift) {
  let rest = value << shift;
  for (let bit = 31 - Math.clz32(rest); bit >= shift; bit = 31 - Math.clz32(rest)) rest ^= poly << (bit - shift);
  return (value << shift) | rest;
}

function frame(version) {
  const size = version * 4 + 17;
  const grid = Array.from({ length: size }, () => Array(size).fill(null));
  const set = (x, y, dark) => {
    if (x >= 0 && y >= 0 && x < size && y < size) grid[y][x] = Boolean(dark);
  };
  for (let i = 0; i < size; i++) {
    set(6, i, i % 2 === 0);
    set(i, 6, i % 2 === 0);
  }
  for (const [cx, cy] of [[3, 3], [size - 4, 3], [3, size - 4]]) {
    for (let dy = -4; dy <= 4; dy++) {
      for (let dx = -4; dx <= 4; dx++) {
        const ring = Math.max(Math.abs(dx), Math.abs(dy));
        set(cx + dx, cy + dy, ring !== 2 && ring !== 4);
      }
    }
  }
  const centers = alignmentPositions(version);
  const last = size - 7;
  for (const cx of centers) {
    for (const cy of centers) {
      if ((cx === 6 && cy === 6) || (cx === 6 && cy === last) || (cx === last && cy === 6)) continue;
      for (let dy = -2; dy <= 2; dy++) {
        for (let dx = -2; dx <= 2; dx++) set(cx + dx, cy + dy, Math.max(Math.abs(dx), Math.abs(dy)) !== 1);
      }
    }
  }
  if (version >= 7) {
    const bits = withRemainder(version, 0x1f25, 12);
    for (let i = 0; i < 18; i++) {
      const a = size - 11 + (i % 3);
      const b = Math.floor(i / 3);
      set(a, b, (bits >> i) & 1);
      set(b, a, (bits >> i) & 1);
    }
  }
  drawFormat(grid, "M", 0); // Reserves the cells.
  return grid;
}

function drawFormat(grid, level, mask) {
  const size = grid.length;
  const bits = withRemainder((LEVELS[level].bits << 3) | mask, 0x537, 10) ^ 0x5412;
  const bit = (i) => Boolean((bits >> i) & 1);
  for (let i = 0; i < 15; i++) {
    if (i < 6) grid[i][8] = bit(i);
    else if (i < 8) grid[i + 1][8] = bit(i);
    else if (i === 8) grid[8][7] = bit(i);
    else grid[8][14 - i] = bit(i);
    if (i < 8) grid[8][size - 1 - i] = bit(i);
    else grid[size - 15 + i][8] = bit(i);
  }
  grid[size - 8][8] = true;
}

function fill(grid, words, mask) {
  const size = grid.length;
  const result = grid.map((row) => [...row]);
  let i = 0;
  for (let right = size - 1; right >= 1; right -= 2) {
    if (right === 6) right = 5;
    for (let step = 0; step < size; step++) {
      const y = ((right + 1) & 2) === 0 ? size - 1 - step : step;
      for (const x of [right, right - 1]) {
        if (grid[y][x] !== null) continue;
        const dark = i < words.length * 8 ? (words[i >> 3] >> (7 - (i & 7))) & 1 : 0;
        result[y][x] = Boolean(dark) !== (MASKS[mask](x, y) === 0);
        i++;
      }
    }
  }
  return result;
}

function penalty(grid) {
  const size = grid.length;
  let score = 0;
  let dark = 0;
  const columns = grid.map((_, x) => grid.map((row) => row[x]));
  for (const line of [...grid, ...columns]) {
    const word = line.map((cell) => (cell ? "1" : "0")).join("");
    for (const run of word.match(/0{5,}|1{5,}/g) ?? []) score += run.length - 2;
    for (let i = 0; i + 11 <= size; i++) {
      const part = word.slice(i, i + 11);
      if (part === "10111010000" || part === "00001011101") score += 40;
    }
  }
  for (let y = 0; y < size; y++) {
    for (let x = 0; x < size; x++) {
      if (grid[y][x]) dark++;
      if (y && x && grid[y][x] === grid[y - 1][x] && grid[y][x] === grid[y][x - 1] && grid[y][x] === grid[y - 1][x - 1]) score += 3;
    }
  }
  return score + 10 * Math.floor(Math.abs((dark * 20) / (size * size) - 10));
}

/** Rows of booleans, true for dark, without the light margin. Throws when the text is too long (858 bytes). */
export function qrMatrix(text, { level } = {}) {
  const bytes = new TextEncoder().encode(text);
  for (const candidate of level ? [level] : ["M", "L"]) {
    for (let version = 1; version <= MAX_VERSION; version++) {
      if (bytes.length + (version < 10 ? 2 : 3) > dataBytes(version, candidate)) continue;
      const words = codewords(bytes, version, candidate);
      const empty = frame(version);
      let best = null;
      let bestScore = Infinity;
      for (let mask = 0; mask < 8; mask++) {
        const grid = fill(empty, words, mask);
        drawFormat(grid, candidate, mask);
        const score = penalty(grid);
        if (score < bestScore) [best, bestScore] = [grid, score];
      }
      return best;
    }
  }
  throw new Error("Il testo è troppo lungo per un codice QR.");
}

/** An SVG that scales with its container: always dark on white, with the margin that cameras need. */
export function qrSvg(text, { level, margin = 4, label = "Codice QR dell'invito" } = {}) {
  const grid = qrMatrix(text, { level });
  const size = grid.length + margin * 2;
  const path = grid
    .flatMap((row, y) => Array.from(row.map((c) => (c ? "1" : "0")).join("").matchAll(/1+/g), (run) =>
      `M${run.index + margin} ${y + margin}h${run[0].length}v1h-${run[0].length}z`))
    .join("");
  const name = label.replace(/[&<>"]/g, (c) => `&#${c.charCodeAt(0)};`);
  return (
    `<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 ${size} ${size}" role="img" aria-label="${name}" shape-rendering="crispEdges">` +
    `<path fill="#fff" d="M0 0h${size}v${size}H0z"/><path fill="#000" d="${path}"/></svg>`
  );
}
