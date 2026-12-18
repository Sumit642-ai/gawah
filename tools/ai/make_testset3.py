"""Draw the Hindi/Marathi reading test: one made-up paper per design (build-time only).

Designs come from tools/ai/designs_hi.json (tuning set, papers hin001-040) and, when it exists,
tools/ai/designs_hi2.json (hidden set, designed by a different model after the Hindi reader was
frozen, papers hin041 onward). The model wrote only wording and format; this script picks every
number, so the answer key is always right. Names, places and product names are replaced.
Every paper says "Sample, not a real document" in Hindi and English.

Devanagari needs proper text shaping (joined letters, vowel signs), which this computer's
Pillow lacks, so each paper is drawn as a web page by headless Chrome, then photo-like damage
(tilt, blur, shadow, JPEG) is added with Pillow.

Usage:  python -I tools/ai/make_testset3.py [path-to-chrome]
Writes: app/src/debug/assets/testset3/ (debug builds only, so the release APK stays small)
"""
import html
import json
import pathlib
import random
import re
import subprocess
import sys
import tempfile
import zlib

from PIL import Image, ImageDraw, ImageFilter

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parents[1]
sys.path.insert(0, str(ROOT / "tools"))
from make_test_certificates import FINENESS, INKS, MUTED, PAPERS, RULE, TABLES, indian  # noqa: E402

CHROME = sys.argv[1] if len(sys.argv) > 1 else \
    "C:/Users/sumit vijay raut/AppData/Local/ms-playwright/chromium-1254/chrome-win64/chrome.exe"
OUT = ROOT / "app" / "src" / "debug" / "assets" / "testset3"
FONTS = ROOT / "design" / "fonts"
PCT = {24: "99.9", 22: "91.6", 20: "83.3", 18: "75.0", 14: "58.5"}
DEV = str.maketrans("0123456789", "०१२३४५६७८९")

PERSON = re.compile(r"नाम|नाव|ग्राहक|मूल्यांकनकर्ता|मूल्यांकक|गिरवीदार|कर्जदार|उधारकर्ता|अधिकारी|प्रबंधक|व्यवस्थापक|"
                    r"हस्ताक्षर|सही|सदस्य का|सभासदाचे|नामिनी|वारस|जमानतदार|name|customer|valuer|officer", re.I)
PLACE = re.compile(r"शाखा|पता|पत्ता|गाँव|गांव|गाव|शहर|जिला|जिल्हा|स्थान|ठिकाण|तहसील|तालुका|branch|address|village", re.I)
PRODUCT = re.compile(r"योजना|स्कीम|प्लान|scheme|plan", re.I)
DIGIT = re.compile(r"[0-9०-९]")


def clean_noise(noise, dev):
    out = []
    for f in noise:
        label, value = f["label"].strip(), f["value"].strip()
        side = random.Random(zlib.crc32((label + "|" + value).encode("utf-8")))
        if PERSON.search(label):
            value = "नमूना नाम"
        elif PLACE.search(label):
            value = f"कोड {side.randrange(10, 999):03d}"
        elif PRODUCT.search(label):
            value = f"योजना {side.choice('ABCDEFGH')}{side.randrange(1, 9)}"
        elif not DIGIT.search(value):
            # A word-only value under any other label could be a real name or place: keep it generic.
            value = "नमूना"
        if dev:
            value = value.translate(DEV)
        out.append((label, value))
    return out


CSS = """
@font-face { font-family: Hind; src: url('{fonts}/hind_Hind-Regular.ttf'); font-weight: 400; }
@font-face { font-family: Hind; src: url('{fonts}/hind_Hind-Medium.ttf'); font-weight: 500; }
@font-face { font-family: Hind; src: url('{fonts}/hind_Hind-SemiBold.ttf'); font-weight: 600; }
@font-face { font-family: Tiro; src: url('{fonts}/tirodevanagarihindi_TiroDevanagariHindi-Regular.ttf'); }
html, body { margin: 0; padding: 0; }
body { width: {W}px; height: {H}px; background: {paper}; color: {ink}; font-family: {face}; overflow: hidden; }
.page { padding: {m}px; }
h1 { font-family: Tiro; font-weight: 400; font-size: {t}px; margin: 0 0 6px 0; line-height: 1.3; }
.sample { color: {muted}; font-family: Hind; font-size: {sm}px; margin-bottom: 18px; }
.rule { border-top: 3px solid {rule}; margin: 10px 0 30px 0; }
.row { font-size: {lab}px; line-height: 1.5; margin-bottom: {gap}px; }
.a { display: flex; justify-content: space-between; border-bottom: 2px solid {rule}; padding-bottom: 8px; }
.v { font-weight: 600; font-size: {val}px; }
.small { font-size: {sm}px; font-family: Hind; margin-bottom: 14px; }
table { border-collapse: collapse; width: 100%; margin: 10px 0 30px 0; }
td { border: 2px solid {rule}; padding: 14px; vertical-align: top; }
td.h { font-size: {hd}px; } td.d { font-size: {tv}px; font-weight: 600; }
.cols { display: flex; gap: 30px; } .cols > div { flex: 1; } .cols .row { font-size: {ec}px; }
.boxes { display: grid; grid-template-columns: 1fr 1fr; gap: 26px; margin: 10px 0 30px 0; }
.box { border: 2px solid {rule}; border-radius: 14px; padding: 12px 18px; }
.box .l { color: {muted}; font-size: {bl}px; font-family: Hind; } .box .b { font-size: {bv}px; font-weight: 600; }
.foot { position: absolute; left: {m}px; bottom: 60px; color: {muted}; font-family: Hind; font-size: {sm}px; }
"""


def rgb(c):
    return f"rgb({c[0]},{c[1]},{c[2]})"


def make(i, d, rng, tmp):
    carat = rng.choice([14, 18, 20, 22, 22, 22, 24])
    dec = d["weight_decimals"]
    step = {1: 100, 2: 10, 3: 1}[dec]
    gross = rng.randrange(4000, 80000, step)
    zero = d["stones_zero"] and d["missing"] != "stones"
    stones = 0 if zero else rng.randrange(step * 2, min(4000, gross // 3), step)
    net = gross - stones
    loan = rng.randrange(10000, 700000, 500)
    dev = d["digits"] == "devanagari"

    def num(s):
        return s.translate(DEV) if dev else s

    def w(mg):
        return num(f"{mg / 1000:.{dec}f}") + f" {d['unit']}"

    values = {
        "carat": num(d["carat_format"].format(k=carat, fine=FINENESS[carat], pct=PCT[carat])),
        "gross": w(gross),
        "stones": d["nil_word"] if zero else w(stones),
        "net": w(net),
        "loan": num(d["money_format"].format(indian=indian(loan), plain=loan)),
    }
    fields = [k for k in ["carat", "gross", "stones", "net", "loan"] if k != d["missing"]]
    lab = d["labels"]
    noise = clean_noise(d["noise"], dev)
    photo = rng.choice([True, True, True, False, None])

    W = rng.choice([980, 1080, 1160])
    H = int(W * 1.35)
    s = W / 1080
    # Hind draws Devanagari digits (३८२) with 0-9 shapes, so papers with Devanagari digits use a
    # face with real ones: Tiro, or Windows' Nirmala UI (used only to draw these test papers).
    face = rng.choice(["Hind", "Hind", "Tiro"]) if not dev else rng.choice(["Tiro", "'Nirmala UI'"])
    css = CSS if not dev else CSS.replace("; font-family: Hind", "; font-family: {face}")
    for k, v in {"fonts": FONTS.as_uri(), "W": W, "H": H, "paper": rgb(rng.choice(PAPERS)), "ink": rgb(rng.choice(INKS)),
                 "face": face, "m": int(70 * s), "t": int(54 * s), "sm": int(29 * s), "muted": rgb(MUTED), "rule": rgb(RULE),
                 "lab": int(40 * s), "val": int(42 * s), "gap": int(26 * s), "hd": int(30 * s), "tv": int(36 * s),
                 "ec": int(32 * s), "bl": int(29 * s), "bv": int(44 * s)}.items():
        css = css.replace("{" + k + "}", str(v))
    e = html.escape
    body = [f"<h1>{e(d['title'])}</h1>",
            '<div class="sample">नमूना, असली दस्तावेज़ नहीं · Sample, not a real document</div>', '<div class="rule"></div>']
    layout = d["layout"]
    if layout in ("A", "B"):
        mixed = [("f", k) for k in fields]
        for n in noise:
            mixed.insert(rng.randrange(0, len(mixed) + 1), ("n", n))
        for kind, item in mixed:
            label, value = (lab[item], values[item]) if kind == "f" else item
            if layout == "A":
                body.append(f'<div class="row a"><span>{e(label)}</span><span class="v">{e(value)}</span></div>')
            else:
                body.append(f'<div class="row">{e(label)}: {e(value)}</div>')
    elif layout == "E":
        left = [(lab[k], values[k]) for k in fields[:3]] + noise[: len(noise) // 2]
        right = [(lab[k], values[k]) for k in fields[3:]] + noise[len(noise) // 2:]
        body.append('<div class="cols">' + "".join(
            "<div>" + "".join(f'<div class="row">{e(a)}: {e(b)}</div>' for a, b in col) + "</div>" for col in (left, right)
        ) + "</div>")
    elif layout == "C":
        body += [f'<div class="small">{e(a)}: {e(b)}</div>' for a, b in noise[: len(noise) // 2]]
        cols = [k for k in fields if k != "loan"]
        body.append("<table><tr>" + "".join(f'<td class="h">{e(lab[k])}</td>' for k in cols) + "</tr><tr>" +
                    "".join(f'<td class="d">{e(values[k])}</td>' for k in cols) + "</tr></table>")
        if "loan" in fields:
            body.append(f'<div class="row">{e(lab["loan"])}: {e(values["loan"])}</div>')
        body += [f'<div class="small">{e(a)}: {e(b)}</div>' for a, b in noise[len(noise) // 2:]]
    else:  # D: form boxes
        body += [f'<div class="small">{e(a)}: {e(b)}</div>' for a, b in noise[: len(noise) // 2]]
        body.append('<div class="boxes">' + "".join(
            f'<div class="box"><div class="l">{e(lab[k])}</div><div class="b">{e(values[k])}</div></div>' for k in fields
        ) + "</div>")
        body += [f'<div class="small">{e(a)}: {e(b)}</div>' for a, b in noise[len(noise) // 2:]]
    if photo is not None:
        body.append(f'<div class="row">{"आभूषण का फोटो: संलग्न" if photo else "फोटो: संलग्न नहीं"}</div>')
    body.append('<div class="foot">परीक्षण के लिए बनाया गया। कोई असली संस्था या व्यक्ति नहीं। Made up for testing.</div>')
    page = f'<!DOCTYPE html><html lang="hi"><head><meta charset="utf-8"><style>{css}</style></head>' \
           f'<body><div class="page">{"".join(body)}</div></body></html>'
    src = tmp / f"p{i}.html"
    png = tmp / f"p{i}.png"
    src.write_text(page, encoding="utf-8")
    subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                    "--allow-file-access-from-files", f"--window-size={W},{H}", f"--screenshot={png}", src.as_uri()],
                   check=True, capture_output=True, timeout=60)
    img = Image.open(png).convert("RGB").crop((0, 0, W, H))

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
            sd.line((x, 0, x, img.size[1]), fill=max(0, int(130 * (1 - x / (img.size[0] * 0.7)))))
        img = Image.composite(Image.new("RGB", img.size, (0, 0, 0)), img, sh)

    name = f"hin{i:03d}.jpg"
    img.save(OUT / name, quality=rng.choice([65, 72, 80, 86]))
    note = f"{d['language']}, layout {layout}, {d['digits']} digits, tilt {tilt}, blur {blur}, shadow {shadow}"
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
    OUT.mkdir(parents=True, exist_ok=True)
    for old in OUT.glob("hin*.jpg"):
        old.unlink()
    answers = []
    with tempfile.TemporaryDirectory() as t:
        tmp = pathlib.Path(t)
        # Each set has its own random stream, so adding the hidden set never changes the tuning set.
        for fname, seed in (("designs_hi.json", 3031), ("designs_hi2.json", 3032)):
            f = HERE / fname
            if not f.exists():
                continue
            rng = random.Random(seed)
            start = len(answers)
            for n, d in enumerate(json.loads(f.read_text(encoding="utf-8"))):
                answers.append(make(start + n + 1, d, rng, tmp))
                print(answers[-1]["file"], flush=True)
    (OUT / "expected.json").write_text(json.dumps(answers, indent=1, ensure_ascii=False), encoding="utf-8")
    size = sum(p.stat().st_size for p in OUT.glob("*.jpg")) / 1e6
    print(f"wrote {len(answers)} papers, {size:.1f} MB, to {OUT}")


if __name__ == "__main__":
    main()
