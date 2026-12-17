"""Draw 20 made-up gold loan certificates for the hidden reading test (Phase 4).

Every certificate is invented and says "Sample, not a real document". No real lender,
person or paper. They use four layouts, different label words, units and money formats,
some missing entries, and photo-like damage: tilt, shadow, blur and JPEG noise.

The answers (what each certificate really says) go to expected.json next to the images.
Run it again and you get the same files (fixed seed).

Usage:  python tools/make_test_certificates.py
Writes: app/src/main/assets/testset/cert01.jpg ... cert20.jpg and expected.json
Needs:  Pillow
"""
import json
import pathlib
import random

from PIL import Image, ImageDraw, ImageFilter, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
FONTS = ROOT / "design" / "fonts"
OUT = ROOT / "app" / "src" / "main" / "assets" / "testset"

FONT_FILES = {
    "hind": "hind_Hind-Regular.ttf",
    "hind-medium": "hind_Hind-Medium.ttf",
    "hind-semibold": "hind_Hind-SemiBold.ttf",
    "tiro": "tirodevanagarihindi_TiroDevanagariHindi-Regular.ttf",
    "tiro-italic": "tirodevanagarihindi_TiroDevanagariHindi-Italic.ttf",
}

PAPERS = [(244, 238, 225), (250, 248, 240), (236, 232, 214), (247, 241, 230)]
INKS = [(11, 26, 29), (20, 30, 70), (40, 30, 25)]
TABLES = [(48, 38, 30), (30, 52, 56), (70, 60, 50), (25, 25, 30)]
MUTED = (100, 104, 100)
RULE = (190, 180, 160)

FINENESS = {24: 999, 22: 916, 20: 833, 18: 750, 14: 585}
PERCENT = {24: "99.9%", 22: "91.6%", 20: "83.3%", 18: "75.0%", 14: "58.5%"}

# label words per entry, by "labels" style
LABELS = {
    "std": {"carat": "Purity", "gross": "Gross weight", "stones": "Stones", "net": "Net weight", "loan": "Loan amount"},
    "wt": {"carat": "Purity", "gross": "Gross wt", "stones": "Stone wt", "net": "Net wt", "loan": "Loan amount"},
    "karat": {"carat": "Karat", "gross": "Gross Wt.", "stones": "Deduction", "net": "Net Wt.", "loan": "Loan amount"},
    "fine": {"carat": "Fineness", "gross": "Gross weight", "stones": "Less: stones", "net": "Net weight", "loan": "Sanctioned amount"},
}

#  layout, labels, carat style, unit, money style, missing, photo, tilt, blur, shadow, title, font, extras
SPECS = [
    ("A", "std", "K", "g", "Rs", None, True, 0, 0.0, False, "Gold loan certificate", "hind", []),
    ("A", "wt", "KT", "gm", "Rs.", None, True, 2, 0.0, True, "Pledge receipt", "hind-medium", ["date"]),
    ("A", "karat", "K", "gms", "rupee", None, True, -3, 0.8, False, "Gold appraisal slip", "tiro", []),
    ("A", "fine", "fineness", "grams", "INR", None, True, 4, 1.2, True, "Ornament valuation", "hind", ["branch"]),
    ("A", "std", "carat", "g", "Rs", "stones", True, 1, 0.0, False, "Gold loan certificate", "hind-semibold", []),
    ("B", "std", "K", "g", "Rs", None, True, 0, 0.0, False, "Gold loan certificate", "hind", []),
    ("B", "std", "carat916", "gm", "rupee00", None, True, -2, 0.6, False, "Pledge receipt", "tiro", ["date"]),
    ("B", "fine", "K", "gms", "Rs", "nil", True, 3, 0.0, True, "Gold appraisal slip", "hind-medium", []),
    ("B", "wt", "KT", "g", "Rs.", None, False, 5, 1.0, False, "Gold loan certificate", "hind", []),
    ("B", "std", "percent", "g", "rupee", None, True, -4, 0.0, False, "Gold loan slip No. 4521", "hind-semibold", ["branch"]),
    ("C", "wt", "K", "g", "Rs", None, True, 0, 0.0, False, "Gold loan certificate", "hind", []),
    ("C", "karat", "KT", "gm", "Rs.", None, True, 2, 0.0, True, "Pledge receipt", "hind-medium", ["date"]),
    ("C", "wt", "K", "g", "rupee", "net", True, -3, 0.8, False, "Gold appraisal slip", "tiro", []),
    ("C", "fine", "fine916", "gms", "INR", None, True, 5, 1.2, True, "Ornament valuation", "hind", []),
    ("C", "std", "K", "grams", "Rs", None, None, -1, 0.0, False, "Gold loan certificate", "hind-semibold", []),
    ("D", "std", "K", "g", "Rs", None, True, 0, 0.0, False, "Gold loan certificate", "hind", []),
    ("D", "fine", "carat", "gms", "Rs.", None, True, 3, 0.6, False, "Pledge receipt", "hind-medium", ["date"]),
    ("D", "wt", "K", "g", "rupee", "carat", True, -2, 0.0, True, "Gold appraisal slip", "tiro", []),
    ("D", "karat", "KT", "gm", "Rs", None, True, 6, 1.4, True, "Ornament valuation", "hind", ["branch"]),
    ("D", "std", "K", "grams", "Rs", "loan", True, -5, 1.0, False, "Gold loan certificate", "hind-semibold", []),
]


def indian(n: int) -> str:
    s = str(n)
    if len(s) <= 3:
        return s
    head, tail = s[:-3], s[-3:]
    parts = []
    while len(head) > 2:
        parts.insert(0, head[-2:])
        head = head[:-2]
    if head:
        parts.insert(0, head)
    return ",".join(parts) + "," + tail


def money(n: int, style: str) -> str:
    return {
        "Rs": f"Rs {indian(n)}",
        "Rs.": f"Rs. {indian(n)}/-",
        "rupee": f"₹{indian(n)}",
        "rupee00": f"₹ {indian(n)}.00",
        "INR": f"INR {n}",
    }[style]


def grams(mg: int, decimals: int, unit: str) -> str:
    v = f"{mg / 1000:.{decimals}f}"
    return f"{v} {unit}"


def carat_text(c: int, style: str) -> str:
    return {
        "K": f"{c}K",
        "KT": f"{c} KT",
        "carat": f"{c} Carat",
        "carat916": f"{c} Carat ({FINENESS[c]})",
        "fineness": f"{FINENESS[c]}",
        "fine916": f"{FINENESS[c]}",
        "percent": PERCENT[c],
    }[style]


def photo_line(photo, rng):
    if photo is None:
        return None
    if photo is False:
        return "Photo: Not attached"
    return rng.choice(["Photo of the gold: attached", "Ornament photo: Yes", "Photo affixed: Yes"])


def font(name: str, size: int) -> ImageFont.FreeTypeFont:
    return ImageFont.truetype(str(FONTS / FONT_FILES[name]), size)


def make(i: int, spec, rng: random.Random):
    layout, labelset, cstyle, unit, mstyle, missing, photo, tilt, blur, shadow, title, fname, extras = spec
    lab = LABELS[labelset]

    carat = rng.choice([14, 18, 20, 22, 22, 22, 24])
    decimals = rng.choice([1, 2, 2])
    step = 100 if decimals == 1 else 10
    gross = rng.randrange(5000, 60000, step)
    stones = 0 if missing == "nil" else rng.randrange(100, 3000, step)
    net = gross - stones
    loan = rng.randrange(15000, 650000, 500)

    values = {
        "carat": carat_text(carat, cstyle),
        "gross": grams(gross, decimals, unit),
        "stones": "Nil" if missing == "nil" else grams(stones, decimals, unit),
        "net": grams(net, decimals, unit),
        "loan": money(loan, mstyle),
    }
    order = ["carat", "gross", "stones", "net", "loan"]
    if missing in order:
        order.remove(missing)

    W = rng.choice([1080, 1120, 1160])
    H = int(W * 1.3)
    paper_c = rng.choice(PAPERS)
    ink = rng.choice(INKS)
    img = Image.new("RGB", (W, H), paper_c)
    d = ImageDraw.Draw(img)
    big = font("tiro", 64)
    lab_f = font(fname, 46)
    val_f = font("hind-semibold" if fname != "tiro" else "tiro", 50)
    small = font("hind", 34)

    m = 80
    d.text((m, 70), title, font=big, fill=ink)
    d.text((m, 160), "Sample, not a real document", font=small, fill=MUTED)
    y = 230
    if "date" in extras:
        d.text((W - m - d.textlength("Date: 14/11/2025", font=small), 160), "Date: 14/11/2025", font=small, fill=MUTED)
    if "branch" in extras:
        d.text((m, y), "Branch code: 0042", font=small, fill=MUTED)
        y += 60
    d.line((m, y, W - m, y), fill=RULE, width=3)
    y += 50

    if layout == "A":  # label left, value right
        for k in order:
            d.text((m, y), lab[k], font=lab_f, fill=ink)
            vw = d.textlength(values[k], font=val_f)
            d.text((W - m - vw, y), values[k], font=val_f, fill=ink)
            y += 110
            d.line((m, y - 22, W - m, y - 22), fill=RULE, width=2)
    elif layout == "B":  # "Label: value"
        for k in order:
            d.text((m, y), f"{lab[k]}: {values[k]}", font=lab_f, fill=ink)
            y += 95
    elif layout == "C":  # table: labels in a header row, values below; loan on its own line
        cols = [k for k in order if k != "loan"]
        cw = (W - 2 * m) // len(cols)
        hf = font(fname, 36)
        vf = font("hind-semibold", 42)
        d.rectangle((m, y, W - m, y + 190), outline=RULE, width=2)
        d.line((m, y + 80, W - m, y + 80), fill=RULE, width=2)
        for n, k in enumerate(cols):
            x = m + n * cw
            if n:
                d.line((x, y, x, y + 190), fill=RULE, width=2)
            d.text((x + 18, y + 20), lab[k], font=hf, fill=ink)
            d.text((x + 18, y + 108), values[k], font=vf, fill=ink)
        y += 250
        if "loan" in order:
            d.text((m, y), f"{lab['loan']}: {values['loan']}", font=lab_f, fill=ink)
            y += 95
    else:  # D: form boxes, two per row: small label above a big value
        bw = (W - 2 * m - 30) // 2
        lf = font("hind", 32)
        vf = font("hind-semibold", 54)
        for n, k in enumerate(order):
            x = m + (n % 2) * (bw + 30)
            if n and n % 2 == 0:
                y += 170
            d.rounded_rectangle((x, y, x + bw, y + 145), radius=14, outline=RULE, width=2)
            d.text((x + 20, y + 14), lab[k], font=lf, fill=MUTED if ink == INKS[0] else ink)
            d.text((x + 20, y + 58), values[k], font=vf, fill=ink)
        y += 200

    pl = photo_line(photo, rng)
    if pl:
        d.text((m, y + 30), pl, font=lab_f, fill=ink)
    d.text((m, H - 110), "Made up for testing. No real lender or person.", font=small, fill=MUTED)

    # ---- photo-like damage ----
    if blur:
        img = img.filter(ImageFilter.GaussianBlur(blur))
    bg = Image.new("RGB", (W + 240, H + 300), rng.choice(TABLES))
    bg.paste(img, (120, 150))
    img = bg.rotate(tilt, resample=Image.BICUBIC, expand=False, fillcolor=bg.getpixel((5, 5)))
    if shadow:
        sh = Image.new("L", img.size, 0)
        sd = ImageDraw.Draw(sh)
        for x in range(img.size[0]):
            a = max(0, int(140 * (1 - x / (img.size[0] * 0.7))))
            sd.line((x, 0, x, img.size[1]), fill=a)
        img = Image.composite(Image.new("RGB", img.size, (0, 0, 0)), img, sh)

    name = f"cert{i:02d}.jpg"
    img.save(OUT / name, quality=rng.choice([72, 80, 88]))

    note = f"layout {layout}, labels {labelset}, tilt {tilt}, blur {blur}, shadow {shadow}"
    if missing:
        note += f", {missing} {'written as Nil' if missing == 'nil' else 'missing'}"
    return {
        "file": name,
        "carat": None if missing == "carat" else carat,
        "grossMg": gross,
        "stonesMg": None if missing == "stones" else stones,
        "netMg": None if missing == "net" else net,
        "loanRupees": None if missing == "loan" else loan,
        "photo": photo,
        "note": note,
    }


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    rng = random.Random(2025)
    answers = [make(i + 1, s, rng) for i, s in enumerate(SPECS)]
    (OUT / "expected.json").write_text(json.dumps(answers, indent=1), encoding="utf-8")
    print("wrote", len(answers), "certificates to", OUT)


if __name__ == "__main__":
    main()
