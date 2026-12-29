#!/usr/bin/env python3
"""Membuat gambar dan YAML HUD BetterHud ke src/main/resources/betterhud/. Butuh Pillow."""
from pathlib import Path
from PIL import Image, ImageDraw

OUT = Path(__file__).resolve().parent.parent / "src/main/resources/betterhud"
ASSETS = OUT / "assets/silverite"
SLOTS = 40

FONT = {
    "A": "01110 10001 10001 11111 10001 10001 10001", "B": "11110 10001 10001 11110 10001 10001 11110",
    "D": "11110 10001 10001 10001 10001 10001 11110", "E": "11111 10000 10000 11110 10000 10000 11111",
    "G": "01110 10001 10000 10111 10001 10001 01110", "H": "10001 10001 10001 11111 10001 10001 10001",
    "I": "11111 00100 00100 00100 00100 00100 11111", "J": "00111 00010 00010 00010 00010 10010 01100",
    "K": "10001 10010 10100 11000 10100 10010 10001", "L": "10000 10000 10000 10000 10000 10000 11111",
    "M": "10001 11011 10101 10101 10001 10001 10001", "N": "10001 11001 11001 10101 10011 10011 10001",
    "O": "01110 10001 10001 10001 10001 10001 01110", "R": "11110 10001 10001 11110 10100 10010 10001",
    "S": "01111 10000 10000 01110 00001 00001 11110", "T": "11111 00100 00100 00100 00100 00100 00100",
    "U": "10001 10001 10001 10001 10001 10001 01110", "W": "10001 10001 10001 10101 10101 11011 10001",
    "Z": "11111 00001 00010 00100 01000 10000 11111", "!": "00100 00100 00100 00100 00100 00000 00100",
    " ": "00000 00000 00000 00000 00000 00000 00000", "s": "00000 00000 01111 10000 01110 00001 11110",
    "|": "00100 00100 00100 00100 00100 00100 00100",
    "0": "01110 10001 10011 10101 11001 10001 01110", "1": "00100 01100 00100 00100 00100 00100 01110",
    "2": "01110 10001 00001 00010 00100 01000 11111", "3": "11110 00001 00001 01110 00001 00001 11110",
    "4": "00010 00110 01010 10010 11111 00010 00010", "5": "11111 10000 11110 00001 00001 10001 01110",
    "6": "00110 01000 10000 11110 10001 10001 01110", "7": "11111 00001 00010 00100 01000 01000 01000",
    "8": "01110 10001 10001 01110 10001 10001 01110", "9": "01110 10001 10001 01111 00001 00010 01100",
}

def text(name, value, color, scale):
    width = len(value) * 6 - 1
    img = Image.new("RGBA", (width + 1, 8), (0, 0, 0, 0))
    for shadow, dx in ((True, 1), (False, 0)):
        for i, ch in enumerate(value):
            for y, row in enumerate(FONT[ch].split()):
                for x, bit in enumerate(row):
                    if bit == "1":
                        img.putpixel((i * 6 + x + dx, y + dx), (40, 30, 20, 220) if shadow else color)
    img = img.resize((img.width * scale, img.height * scale), Image.NEAREST)
    img.save(ASSETS / f"{name}.png")
    return img.width

def save(name, size, paint):
    img = Image.new("RGBA", size, (0, 0, 0, 0))
    paint(ImageDraw.Draw(img))
    img.save(ASSETS / f"{name}.png")

def bar(d):
    d.rectangle((0, 0, 201, 10), fill=(235, 240, 250, 255), outline=(10, 10, 15, 255))
    d.rectangle((1, 2, 200, 8), fill=(27, 42, 74, 255))

def zone(d):
    d.rectangle((0, 0, 4, 6), fill=(59, 130, 246, 255))
    d.line((0, 0, 4, 0), fill=(147, 197, 253, 255))

def pointer(d):
    d.rectangle((0, 0, 4, 1), fill=(255, 70, 70, 255))
    d.rectangle((1, 2, 3, 14), fill=(230, 30, 30, 255))
    d.line((2, 2, 2, 14), fill=(255, 140, 140, 255))
    d.rectangle((0, 15, 4, 16), fill=(255, 70, 70, 255))

def diamond(color):
    return lambda d: d.polygon([(3, 0), (6, 3), (3, 6), (0, 3)], fill=color, outline=(20, 20, 20, 255))

def main():
    ASSETS.mkdir(parents=True, exist_ok=True)
    images, layout = [], []

    def image(name):
        images.append(f'sm_{name}:\n  type: single\n  file: "silverite/{name}.png"\n')

    def place(name, x, y, *conditions):
        lines = [f"    {len(layout) + 1}:", f"      name: sm_{name}", f"      x: {x}", f"      y: {y}", "      conditions:"]
        for i, (key, op, value) in enumerate(conditions, 1):
            lines.append(f"        {i}:")
            lines.append(f'          first: "(number)papi:silverite_{key}"')
            lines.append(f"          second: {value}")
            lines.append(f'          operation: "{op}"')
            if i > 1:
                lines.append("          gate: and")
        layout.append("\n".join(lines))

    playing = ("phase", "==", 1)
    save("bar", (202, 11), bar); image("bar"); place("bar", 0, 0, playing)
    save("zone", (5, 7), zone); image("zone")
    for i in range(SLOTS):
        place("zone", 1 + i * 5, 2, ("zone_start", "<=", i), ("zone_end", ">=", i))
    save("pointer", (5, 17), pointer); image("pointer")
    for i in range(SLOTS):
        place("pointer", 1 + i * 5, -3, ("pointer", "==", i))

    orange, cyan, white = (255, 168, 0, 255), (85, 240, 255, 255), (245, 245, 245, 255)
    for mode, name, word, color in ((1, "mining", "MINING", orange), (2, "washing", "WASHING", cyan),
                                    (3, "smelting", "SMELTING", orange)):
        width = text(f"title_{name}", word, color, 2); image(f"title_{name}")
        place(f"title_{name}", 106 - width, -24, ("mode", "==", mode), playing)
    text("sep", "|", (130, 130, 130, 255), 2); image("sep"); place("sep", 112, -24, playing)
    for digit in range(10):
        text(f"digit_{digit}", str(digit), white, 2); image(f"digit_{digit}")
        if digit:
            place(f"digit_{digit}", 128, -24, ("time_tens", "==", digit), playing)
        place(f"digit_{digit}", 140, -24, ("time_ones", "==", digit), playing)
    text("seconds", "s", white, 2); image("seconds"); place("seconds", 152, -24, playing)

    save("hit_on", (7, 7), diamond((255, 215, 60, 255))); image("hit_on")
    save("hit_off", (7, 7), diamond((110, 110, 120, 255))); image("hit_off")
    for i in range(5):
        x = 88 + i * 9
        place("hit_on", x, 16, ("hits", ">=", i + 1), playing)
        place("hit_off", x, 16, ("hits", "<=", i), ("need", ">=", i + 1), playing)

    width = text("hint", "KLIK KIRI DI ZONA BIRU", white, 1); image("hint")
    place("hint", (202 - width) // 2, 27, playing)

    channel = ("phase", "==", 2)
    width = text("still", "JANGAN BERGERAK", (200, 200, 200, 255), 1); image("still")
    place("still", (202 - width) // 2, -12, channel)
    save("progress_bg", (142, 7), lambda d: d.rectangle((0, 0, 141, 6), fill=(12, 16, 28, 230), outline=(0, 0, 0, 255)))
    image("progress_bg"); place("progress_bg", 30, 1, channel)
    save("progress", (140, 5), lambda d: d.rectangle((0, 0, 139, 4), fill=(59, 130, 246, 255)))
    images.append('sm_progress:\n  type: listener\n  file: "silverite/progress.png"\n  split: 20\n'
                  '  split-type: left\n  setting:\n    listener:\n      class: placeholder\n'
                  '      value: "(number)papi:silverite_progress"\n      max: 100\n')
    place("progress", 31, 2, channel)

    for code, name, word, color in ((1, "success", "BERHASIL!", (90, 255, 120, 255)),
                                    (2, "failed", "GAGAL!", (255, 80, 100, 255))):
        width = text(name, word, color, 2); image(name)
        place(name, (202 - width) // 2, -10, ("result", "==", code))

    for folder in ("images", "layouts", "huds"):
        (OUT / folder).mkdir(parents=True, exist_ok=True)
    header = "# Dibuat oleh tools/make_hud.py\n"
    (OUT / "images/silverite.yml").write_text(header + "".join(images))
    (OUT / "layouts/silverite.yml").write_text(header + "silverite_layout:\n  images:\n" + "\n".join(layout) + "\n")
    (OUT / "huds/silverite.yml").write_text(header + "silverite_hud:\n  default: true\n  layouts:\n    1:\n"
        "      name: silverite_layout\n      gui:\n        x: 50\n        y: 50\n      pixel:\n        x: -101\n        y: -45\n")

    files = sorted(str(p.relative_to(OUT)).replace("\\", "/") for p in OUT.rglob("*") if p.is_file() and p.name != "files.txt")
    # huds/ disalin terakhir: file itu penanda bahwa paket lengkap.
    files.sort(key=lambda f: f.startswith("huds/"))
    (OUT / "files.txt").write_text("\n".join(files) + "\n")
    print(len(files), "file,", len(layout), "elemen layout")

def preview(path):
    """Gambar contoh susunan HUD (bukan screenshot game)."""
    canvas = Image.new("RGBA", (240, 70), (70, 90, 70, 255))
    def put(name, x, y):
        img = Image.open(ASSETS / f"{name}.png").convert("RGBA")
        canvas.alpha_composite(img, (x + 20, y + 28))
    put("bar", 0, 0)
    for i in range(22, 28):
        put("zone", 1 + i * 5, 2)
    put("pointer", 1 + 10 * 5, -3)
    put("title_mining", 106 - Image.open(ASSETS / "title_mining.png").width, -24)
    put("sep", 112, -24); put("digit_1", 128, -24); put("digit_3", 140, -24); put("seconds", 152, -24)
    put("hit_on", 88, 16); put("hit_off", 97, 16); put("hit_off", 106, 16)
    put("hint", (202 - Image.open(ASSETS / "hint.png").width) // 2, 27)
    canvas.resize((960, 280), Image.NEAREST).save(path)

if __name__ == "__main__":
    main()
    preview("/tmp/hud_preview.png")
