"""Makes the window patterns of the game: symmetric drawings that can be completed, with a measured difficulty.

python scripts/make-windows.py [folder]  writes them, not like the ones of the folder
python scripts/make-windows.py --extra    writes the ones for 5 and 6 players, not like the others that are there
python scripts/make-windows.py --check   measures the ones that are there
"""
import json
import random
import sys
import unicodedata
from concurrent.futures import ProcessPoolExecutor
from pathlib import Path

FOLDER = Path(__file__).parent.parent / "src/main/resources/json_window_pattern_card"
ROWS, COLUMNS = 4, 5
CELLS = [(row, column) for row in range(ROWS) for column in range(COLUMNS)]
COLORS = ["Red", "Yellow", "Green", "Blue", "Purple"]
VALUES = ["1", "2", "3", "4", "5", "6"]
FREE = "false"
NAMES = ["Alba", "Aquilone", "Autunno", "Bottega", "Brina", "Campanile", "Cometa", "Cortile", "Falò", "Faro", "Girandola",
         "Laguna", "Lanterna", "Lucciole", "Marea", "Mercato", "Mosaico", "Risaia", "Rosone", "Scogliera", "Temporale",
         "Terrazza", "Tramonto", "Vigneto"]
# how many windows for each difficulty, from the easiest
DIFFICULTIES = [3] * 5 + [4] * 7 + [5] * 7 + [6] * 5
# the windows added for 5 and 6 players, see WindowPatternCardLoader
EXTRA_NAMES = ["Abbazia", "Arcobaleno", "Bussola", "Chiostro", "Fontana", "Ghirlanda", "Giardino", "Libellula",
               "Melograno", "Nevicata", "Pergola", "Veliero"]
EXTRA_DIFFICULTIES = [3] * 2 + [4] * 4 + [5] * 4 + [6] * 2
GAMES = 250
CANDIDATES = 400
SYMMETRIES = {
    "mirror": lambda row, column: (row, COLUMNS - 1 - column),
    "turn": lambda row, column: (ROWS - 1 - row, COLUMNS - 1 - column),
    "flip": lambda row, column: (ROWS - 1 - row, column),
}


def near(row, column):
    return [(r, c) for r, c in ((row - 1, column), (row + 1, column), (row, column - 1), (row, column + 1))
            if 0 <= r < ROWS and 0 <= c < COLUMNS]


def around(row, column):
    return [(r, c) for r in range(row - 1, row + 2) for c in range(column - 1, column + 2)
            if (r, c) != (row, column) and 0 <= r < ROWS and 0 <= c < COLUMNS]


NEAR = {cell: near(*cell) for cell in CELLS}
AROUND = {cell: around(*cell) for cell in CELLS}
EDGE = [(r, c) for r, c in CELLS if r in (0, ROWS - 1) or c in (0, COLUMNS - 1)]


def draw(rng):
    """A drawing where a cell and its reflection have the same kind of restriction, often the same one."""
    reflect = SYMMETRIES[rng.choice(list(SYMMETRIES))]
    same = rng.random() < 0.6
    colors = rng.sample(COLORS, rng.choice([2, 3, 3, 4]))
    window = {}
    share = rng.uniform(0.4, 0.75)
    for cell in CELLS:
        if cell in window:
            continue
        twin = reflect(*cell)
        kind = "free" if rng.random() > share else rng.choice(["color", "value"])
        for place in dict.fromkeys((cell, twin)):
            used = {window.get(other) for other in NEAR[place]}
            choices = [c for c in (colors if kind == "color" else VALUES) if c not in used]
            if kind == "free" or not choices:
                window[place] = FREE
            elif place == twin and same and window.get(cell) in choices:
                window[place] = window[cell]
            else:
                window[place] = rng.choice(choices)
    return window


def has_completion(window, symbols):
    """The colors and the values do not depend on each other, so each one is tried alone."""
    filled = {cell: symbol for cell, symbol in window.items() if symbol in symbols}

    def fill():
        best = None
        for cell in CELLS:
            if cell in filled:
                continue
            choices = [s for s in symbols if all(filled.get(other) != s for other in NEAR[cell])]
            if best is None or len(choices) < len(best[1]):
                best = cell, choices
        if best is None:
            return True
        cell, choices = best
        for symbol in choices:
            filled[cell] = symbol
            if fill():
                return True
            del filled[cell]
        return False

    return fill()


def is_good(window):
    kinds = list(window.values())
    colored = sum(kind in COLORS for kind in kinds)
    valued = sum(kind in VALUES for kind in kinds)
    twins = any(window[cell] != FREE and window[cell] == window[other] for cell in CELLS for other in NEAR[cell])
    return (3 <= colored <= 9 and 3 <= valued <= 9 and 8 <= colored + valued <= 15 and not twins
            and has_completion(window, COLORS) and has_completion(window, VALUES))


def dice_placed(window, rng):
    """A player that takes, among the dice of a turn, the one that leaves more freedom."""
    placed = {}

    def accepts(cell, die):
        if cell in placed or window[cell] not in (FREE, *die):
            return False
        if placed and not any(other in placed for other in AROUND[cell]) or not placed and cell not in EDGE:
            return False
        return all(other not in placed or placed[other][0] != die[0] and placed[other][1] != die[1] for other in NEAR[cell])

    for turn in range(20):
        best = None
        for _ in range(4 if turn % 2 == 0 else 2):
            die = rng.choice(COLORS), rng.choice(VALUES)
            for cell in CELLS:
                if accepts(cell, die):
                    # a die where its restriction asks for it, and far from free cells that it would limit
                    cost = (window[cell] == FREE) * 2 + sum(other not in placed for other in NEAR[cell]) + rng.random()
                    if best is None or cost < best[0]:
                        best = cost, cell, die
        if best:
            placed[best[1]] = best[2]
    return len(placed)


def ease(window):
    """How many dice are placed on average in a game."""
    rng = random.Random(1)
    return sum(dice_placed(window, rng) for _ in range(GAMES)) / GAMES


def likeness(one, other):
    """The share of the restrictions that are the same, also looking at the other window in a mirror or upside down."""
    turned = [lambda r, c: (r, c), *SYMMETRIES.values()]
    asked = [cell for cell in CELLS if one[cell] != FREE]
    return max(sum(one[cell] == other[turn(*cell)] for cell in asked) for turn in turned) / len(asked)


def read(folder):
    windows = {}
    for path in sorted(folder.glob("*.json")):
        card = json.loads(path.read_text(encoding="utf-8"))
        windows[card["name"]] = card["difficult"], {(r, c): card["board"][r][c] for r, c in CELLS}
    return windows


def file_name(name):
    plain = unicodedata.normalize("NFD", name.lower())
    return "".join(letter for letter in plain if letter.isascii()).replace(" ", "_")


def write(name, difficulty, window):
    card = {"name": name, "difficult": difficulty, "board": [[window[r, c] for c in range(COLUMNS)] for r in range(ROWS)]}
    text = json.dumps(card, indent=2, ensure_ascii=False)
    (FOLDER / f"{file_name(name)}.json").write_text(text + "\n", encoding="utf-8", newline="\n")


def show(name, difficulty, window):
    print(f"{name}, {difficulty}: {ease(window):.2f} dice")
    for row in range(ROWS):
        print("   ", " ".join("." if window[row, c] == FREE else window[row, c][0] for c in range(COLUMNS)))


def make(others, easy, hard, seed=2026, count=len(NAMES)):
    """Windows not like each other nor like the others, spread between the two measures of ease."""
    rng = random.Random(seed)
    candidates = []
    while len(candidates) < CANDIDATES:
        window = draw(rng)
        if is_good(window) and all(likeness(window, other) <= 0.5 for other in others):
            candidates.append(window)
    with ProcessPoolExecutor(max_workers=6) as workers:
        measured = list(zip(workers.map(ease, candidates, chunksize=5), candidates))
    chosen = []
    for i in range(count):
        target = easy - (easy - hard) * i / (count - 1)
        different = [(value, window) for value, window in measured
                     if all(likeness(window, other) <= 0.5 for _, other in chosen)]
        chosen.append(min(different, key=lambda pair: abs(pair[0] - target)))
    return [window for _, window in sorted(chosen, key=lambda pair: -pair[0])]


if __name__ == "__main__":
    if "--check" in sys.argv:
        for name, (difficulty, window) in read(FOLDER).items():
            show(name, difficulty, window)
            assert is_good(window), name
    elif "--extra" in sys.argv:
        others = [window for name, (_, window) in read(FOLDER).items() if name not in EXTRA_NAMES]
        names = random.Random(7).sample(EXTRA_NAMES, len(EXTRA_NAMES))
        windows = make(others, 18.1, 16.9, seed=2027, count=len(names))
        for name, difficulty, window in zip(names, EXTRA_DIFFICULTIES, windows):
            write(name, difficulty, window)
            show(name, difficulty, window)
    else:
        # the measures are the ones of a balanced game; the names go around so the order says nothing
        folder = Path(sys.argv[1]) if len(sys.argv) > 1 else None
        others = [window for _, window in read(folder).values()] if folder else []
        names = random.Random(7).sample(NAMES, len(NAMES))
        for name, difficulty, window in zip(names, DIFFICULTIES, make(others, 18.1, 16.9)):
            write(name, difficulty, window)
            show(name, difficulty, window)
