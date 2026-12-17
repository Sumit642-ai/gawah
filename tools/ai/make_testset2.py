"""Draw the big reading test: one made-up paper per design in tools/ai/designs.json.

A cloud model wrote the designs (wording and format only). This script picks every
number, so the answer key in expected.json is always right. Names and places the model
wrote are replaced, so no real person or place can appear. Every paper says
"Sample, not a real document".

The papers go into the DEBUG build only (app/src/debug/assets/testset2), so the
release APK stays small.

Papers big181 onward come from tools/ai/designs3.json (a second hidden test, designed by a
different model), when that file exists.

Usage:  python -I tools/ai/make_testset2.py
Needs:  Pillow
"""
import json
import pathlib
import random
import re
import sys
import zlib

from PIL import Image, ImageDraw, ImageFilter

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from make_test_certificates import (  # noqa: E402
    FINENESS, INKS, MUTED, PAPERS, RULE, TABLES, font, indian,
)

OUT = ROOT / "app" / "src" / "debug" / "assets" / "testset2"
PCT = {24: "99.9", 22: "91.6", 20: "83.3", 18: "75.0", 14: "58.5"}
PERSON = re.compile(r"name|customer|borrower|valuer|appraiser|officer|manager|nominee|signature|signed", re.I)
PLACE = re.compile(r"branch|address|place|city|village|town|district|location", re.I)
# A second pass, added later, for names the first pass missed. It draws no numbers from the
# paper's random stream, so every value and answer stays as it was.
MORE_PEOPLE = re.compile(r"naam|assayer|pawner|pawnbroker|pledger|pledgor|party|member|surety|clerk|cashier|"
                         r"secretary|agent|witness|guarantor|depositor|holder|grahak|centre|center|lab|group|shg|"
                         r"society|firm|shop", re.I)
MORE_PLACES = re.compile(r"camp", re.I)
PRODUCT = re.compile(r"scheme|offer|plan|product|yojana", re.I)
WORDS_ONLY = re.compile(r"[A-Za-z .'&-]+")
FONTS = ["hind", "hind-medium", "hind-semibold", "tiro"]


def clean_noise(noise, rng):
    out = []
    for f in noise:
        label, value = f["label"].strip(), f["value"].strip()
        side = random.Random(zlib.crc32((label + "|" + value).encode("utf-8")))
        if PERSON.search(label):
            value = "Sample Name"
        elif PLACE.search(label):
            value = f"Code {rng.randrange(10, 999):03d}"
        elif MORE_PEOPLE.search(label) and WORDS_ONLY.fullmatch(value):
            value = "Sample Name"
        elif MORE_PLACES.search(label) and WORDS_ONLY.fullmatch(value):
            value = f"Code {side.randrange(10, 999):03d}"
        elif PRODUCT.search(label) and WORDS_ONLY.fullmatch(value):
            value = f"Plan {side.choice('ABCDEFGH')}{side.randrange(1, 9)}"
        out.append((label, value))
    return out


def make(i, d, rng):
    carat = rng.choice([14, 18, 20, 22, 22, 22, 24])
    dec = d["weight_decimals"]
    step = {1: 100, 2: 10, 3: 1}[dec]
    gross = rng.randrange(4000, 80000, step)
    zero = d["stones_zero"] and d["missing"] != "stones"
    stones = 0 if zero else rng.randrange(step * 2, min(4000, gross // 3), step)
    net = gross - stones
    loan = rng.randrange(10000, 700000, 500)

    def w(mg):
        return f"{mg / 1000:.{dec}f} {d['unit']}"

    carat_txt = d["carat_format"].format(k=carat, fine=FINENESS[carat], pct=PCT[carat])
    money_txt = d["money_format"].format(indian=indian(loan), plain=loan)
    values = {
        "carat": carat_txt,
        "gross": w(gross),
        "stones": d["nil_word"] if zero else w(stones),
        "net": w(net),
        "loan": money_txt,
    }
    fields = [k for k in ["carat", "gross", "stones", "net", "loan"] if k != d["missing"]]
    lab = d["labels"]
    noise = clean_noise(d["noise"], rng)
    photo = rng.choice([True, True, True, False, None])

    W = rng.choice([980, 1080, 1160])
    H = int(W * 1.35)
    ink = rng.choice(INKS)
    img = Image.new("RGB", (W, H), rng.choice(PAPERS))
    g = ImageDraw.Draw(img)
    fname = rng.choice(FONTS)
    s = W / 1080
    title_f = font("tiro", int(58 * s))
    lab_f = font(fname, int(42 * s))
    val_f = font("hind-semibold" if fname != "tiro" else "tiro", int(46 * s))
    small = font("hind", int(31 * s))
    m = int(70 * s)

    g.text((m, int(60 * s)), d["title"], font=title_f, fill=ink)
    g.text((m, int(140 * s)), "Sample, not a real document", font=small, fill=MUTED)
    y = int(200 * s)
    g.line((m, y, W - m, y), fill=RULE, width=3)
    y += int(40 * s)
    gap = int(82 * s)

    def line(text, f=lab_f, x=None):
        nonlocal y
        g.text((x if x is not None else m, y), text, font=f, fill=ink)
        y += gap

    layout = d["layout"]
    if layout in ("A", "B"):
        rows = [("f", k) for k in fields] + [("n", n) for n in noise]
        # keep the five fields in order, mix the extra fields in between
        fr = [r for r in rows if r[0] == "f"]
        nr = [r for r in rows if r[0] == "n"]
        mixed = list(fr)
        for r in nr:
            mixed.insert(rng.randrange(0, len(mixed) + 1), r)
        for kind, item in mixed:
            label, value = (lab[item], values[item]) if kind == "f" else item
            if layout == "A":
                g.text((m, y), label, font=lab_f, fill=ink)
                vw = g.textlength(value, font=val_f)
                g.text((W - m - vw, y), value, font=val_f, fill=ink)
                y += gap + int(14 * s)
                g.line((m, y - int(22 * s), W - m, y - int(22 * s)), fill=RULE, width=2)
            else:
                line(f"{label}: {value}")
    elif layout == "E":
        half = (W - 2 * m) // 2
        sf = font(fname, int(34 * s))
        left = [(lab[k], values[k]) for k in fields[:3]] + noise[: len(noise) // 2]
        right = [(lab[k], values[k]) for k in fields[3:]] + noise[len(noise) // 2:]
        y0 = y
        for col, items in ((0, left), (1, right)):
            yy = y0
            for label, value in items:
                g.text((m + col * (half + int(20 * s)), yy), f"{label}: {value}", font=sf, fill=ink)
                yy += int(70 * s)
            y = max(y, yy)
    elif layout == "C":
        for label, value in noise[: len(noise) // 2]:
            line(f"{label}: {value}", small)
        cols = [k for k in fields if k != "loan"]
        cw = (W - 2 * m) // max(1, len(cols))
        hf = font(fname, int(32 * s))
        vf = font("hind-semibold", int(38 * s))
        g.rectangle((m, y, W - m, y + int(180 * s)), outline=RULE, width=2)
        g.line((m, y + int(80 * s), W - m, y + int(80 * s)), fill=RULE, width=2)
        for n, k in enumerate(cols):
            x = m + n * cw
            if n:
                g.line((x, y, x, y + int(180 * s)), fill=RULE, width=2)
            g.text((x + int(14 * s), y + int(20 * s)), lab[k], font=hf, fill=ink)
            g.text((x + int(14 * s), y + int(104 * s)), values[k], font=vf, fill=ink)
        y += int(230 * s)
        if "loan" in fields:
            line(f"{lab['loan']}: {values['loan']}")
        for label, value in noise[len(noise) // 2:]:
            line(f"{label}: {value}", small)
    else:  # D: form boxes
        for label, value in noise[: len(noise) // 2]:
            line(f"{label}: {value}", small)
        bw = (W - 2 * m - int(30 * s)) // 2
        lf = font("hind", int(30 * s))
        vf = font("hind-semibold", int(48 * s))
        for n, k in enumerate(fields):
            x = m + (n % 2) * (bw + int(30 * s))
            if n and n % 2 == 0:
                y += int(160 * s)
            g.rounded_rectangle((x, y, x + bw, y + int(135 * s)), radius=14, outline=RULE, width=2)
            g.text((x + int(18 * s), y + int(12 * s)), lab[k], font=lf, fill=MUTED)
            g.text((x + int(18 * s), y + int(54 * s)), values[k], font=vf, fill=ink)
        y += int(190 * s)
        for label, value in noise[len(noise) // 2:]:
            line(f"{label}: {value}", small)

    if photo is not None:
        y += int(20 * s)
        line("Photo of ornaments: attached" if photo else "Photo: Not attached")
    g.text((m, H - int(100 * s)), "Made up for testing. No real lender or person.", font=small, fill=MUTED)

    # ---- photo-like damage ----
    blur = rng.choice([0, 0, 0, 0.6, 1.0, 1.4])
    tilt = rng.randint(-7, 7)
    shadow = rng.random() < 0.3
    if blur:
        img = img.filter(ImageFilter.GaussianBlur(blur))
    bg = Image.new("RGB", (W + 220, H + 280), rng.choice(TABLES))
    bg.paste(img, (110, 140))
    img = bg.rotate(tilt, resample=Image.BICUBIC, expand=False, fillcolor=bg.getpixel((5, 5)))
    if shadow:
        sh = Image.new("L", img.size, 0)
        sd = ImageDraw.Draw(sh)
        for x in range(img.size[0]):
            a = max(0, int(130 * (1 - x / (img.size[0] * 0.7))))
            sd.line((x, 0, x, img.size[1]), fill=a)
        img = Image.composite(Image.new("RGB", img.size, (0, 0, 0)), img, sh)

    name = f"big{i:03d}.jpg"
    img.save(OUT / name, quality=rng.choice([65, 72, 80, 86]))
    note = f"layout {layout}, tilt {tilt}, blur {blur}, shadow {shadow}"
    if d["missing"]:
        note += f", {d['missing']} missing"
    if zero:
        note += f", stones written as {d['nil_word']}"
    if d.get("trap"):
        note += f". Trap: {d['trap']}"
    return {
        "file": name,
        "carat": None if d["missing"] == "carat" else carat,
        "grossMg": gross,
        "stonesMg": None if d["missing"] == "stones" else stones,
        "netMg": None if d["missing"] == "net" else net,
        "loanRupees": None if d["missing"] == "loan" else loan,
        "photo": photo,
        "note": note,
    }


def main():
    designs = json.loads((HERE / "designs.json").read_text(encoding="utf-8"))
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("big*.jpg"):
        old.unlink()
    rng = random.Random(2026)
    answers = [make(i + 1, d, rng) for i, d in enumerate(designs)]
    # The second hidden test: designs by a different model, drawn with their own random
    # stream so papers 1-180 stay exactly as they were.
    more = HERE / "designs3.json"
    if more.exists():
        rng3 = random.Random(2027)
        start = len(answers)
        answers += [make(start + i + 1, d, rng3) for i, d in enumerate(json.loads(more.read_text(encoding="utf-8")))]
    (OUT / "expected.json").write_text(json.dumps(answers, indent=1, ensure_ascii=False), encoding="utf-8")
    size = sum(p.stat().st_size for p in OUT.glob("*.jpg")) / 1e6
    print(f"wrote {len(answers)} papers, {size:.1f} MB, to {OUT}")


if __name__ == "__main__":
    main()
