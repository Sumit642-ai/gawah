"""Makes docs/phone-test/gawah-print-test.pdf: made-up test papers to print, crease and photograph
with the app on a real phone, one per A4 page, then an answer key.

The papers come from the hidden reading-test sets (the reader was never tuned on them) plus the
two sample certificates in the app. Every paper says "Sample, not a real document".

Run from the repo root:  python tools/make_print_pack.py
"""
import json
import os

from PIL import Image, ImageDraw, ImageFont

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
OUT = os.path.join(ROOT, "docs", "phone-test", "gawah-print-test.pdf")

# Hidden papers with no drawn shadow and little tilt or blur, so the print and the phone add the damage.
ENGLISH = ["big182", "big198", "big199", "big200", "big211", "big214", "big239"]
HINDI = ["hin045", "hin061", "hin064", "hin067"]

# The app's own samples (same values in both).
SAMPLE = dict(carat=20, grossMg=21200, stonesMg=1200, netMg=20000, loanRupees=150000, photo=True)

A4 = (2480, 3508)  # 300 dpi
MARGIN = 160


def font(size, bold=False):
    for name in (["arialbd.ttf"] if bold else []) + ["arial.ttf", "DejaVuSans.ttf"]:
        try:
            return ImageFont.truetype(name, size)
        except OSError:
            pass
    return ImageFont.load_default()


def page_with(img, label):
    page = Image.new("RGB", A4, "white")
    box = (A4[0] - 2 * MARGIN, A4[1] - 2 * MARGIN - 120)
    img = img.convert("RGB")
    # Keep the paper, not the dark desk drawn around it.
    bbox = img.convert("L").point(lambda v: 255 if v > 120 else 0).getbbox()
    if bbox:
        img = img.crop(bbox)
    img.thumbnail(box, Image.LANCZOS)
    page.paste(img, ((A4[0] - img.width) // 2, MARGIN + 120))
    ImageDraw.Draw(page).text((MARGIN, MARGIN), label, fill="#555555", font=font(44))
    return page


def grams(mg):
    if mg is None:
        return "-"
    s = f"{mg / 1000:.3f}".rstrip("0")
    return (s + "0" if s.endswith(".") else s) + " g"


def rupees(n):
    if n is None:
        return "-"
    s = str(n)
    if len(s) > 3:
        head, tail = s[:-3], s[-3:]
        parts = []
        while len(head) > 2:
            parts.insert(0, head[-2:])
            head = head[:-2]
        if head:
            parts.insert(0, head)
        s = ",".join(parts) + "," + tail
    return "Rs " + s


def key_pages(rows):
    pages = []
    f, fb, small = font(46), font(46, True), font(38)
    head = ["#", "Paper", "Carat", "Gross", "Stones", "Net", "Loan", "Photo"]
    xs = [MARGIN, MARGIN + 110, MARGIN + 560, MARGIN + 790, MARGIN + 1060, MARGIN + 1330, MARGIN + 1600, MARGIN + 1980]
    per = 22
    for start in range(0, len(rows), per):
        page = Image.new("RGB", A4, "white")
        d = ImageDraw.Draw(page)
        y = MARGIN
        d.text((MARGIN, y), "Answer key (do not show the app)", fill="black", font=font(64, True))
        y += 110
        d.text((MARGIN, y), "A dash means the entry is not on the paper: the app should say Not read / Not on paper, never a number.", fill="#444444", font=small)
        y += 100
        for x, h in zip(xs, head):
            d.text((x, y), h, fill="black", font=fb)
        y += 80
        for i, r in enumerate(rows[start:start + per], start + 1):
            cells = [str(i), r["name"], "-" if r["carat"] is None else f"{r['carat']}K", grams(r["grossMg"]),
                     grams(r["stonesMg"]), grams(r["netMg"]), rupees(r["loanRupees"]),
                     "-" if r["photo"] is None else ("yes" if r["photo"] else "no")]
            for x, c in zip(xs, cells):
                d.text((x, y), c, fill="black", font=f)
            y += 78
        pages.append(page)
    return pages


def instructions():
    page = Image.new("RGB", A4, "white")
    d = ImageDraw.Draw(page)
    y = MARGIN
    d.text((MARGIN, y), "Gawah: real-phone paper test", fill="black", font=font(80, True))
    y += 160
    lines = [
        "All papers are made up and say \"Sample, not a real document\".",
        "",
        "1. Print pages 2 to 14 on plain A4 paper. Keep the answer key apart.",
        "2. Fold some pages once or twice and flatten them. Crumple one or two.",
        "3. Put the phone in airplane mode.",
        "4. In Gawah: Check a loan paper -> take a photo of each page under",
        "   normal room light (no flash first; then try one with the torch).",
        "5. On Check what was read, before changing anything, note for each",
        "   entry: right, wrong, or not read. Then press Back.",
        "6. Note the seconds from the shutter to the boxes appearing.",
        "7. Fill the table in docs/PHONE-TEST.md with the counts.",
        "",
        "Papers 1-7 and 12: English.  Papers 8-11 and 13: Hindi or Marathi",
        "(set the app to Hindi or Marathi for those).",
        "Papers 1-11 come from the hidden test sets: the reader was never",
        "tuned on them.",
    ]
    for line in lines:
        d.text((MARGIN, y), line, fill="black", font=font(52))
        y += 82
    return page


def main():
    rows, pages = [], [instructions()]
    sets = [("testset2", ENGLISH), ("testset3", HINDI)]
    n = 0
    for folder, names in sets:
        base = os.path.join(ROOT, "app", "src", "debug", "assets", folder)
        exp = {e["file"]: e for e in json.load(open(os.path.join(base, "expected.json"), encoding="utf-8"))}
        for name in names:
            n += 1
            e = exp[name + ".jpg"]
            pages.append(page_with(Image.open(os.path.join(base, name + ".jpg")), f"Paper {n}  ({name})"))
            rows.append(dict(e, name=name))
    for asset, name in [("sample_certificate.png", "sample-en"), ("sample_certificate_hi.png", "sample-hi")]:
        n += 1
        pages.append(page_with(Image.open(os.path.join(ROOT, "app", "src", "main", "assets", asset)), f"Paper {n}  ({name})"))
        rows.append(dict(SAMPLE, name=name))
    pages += key_pages(rows)
    os.makedirs(os.path.dirname(OUT), exist_ok=True)
    if os.environ.get("PREVIEW"):
        for i in (0, 1, len(pages) - 1):
            pages[i].resize((620, 877)).save(os.path.join(os.environ["PREVIEW"], f"page{i}.png"))
    pages[0].save(OUT, save_all=True, append_images=pages[1:], resolution=300, quality=85)
    print(OUT, len(pages), "pages", os.path.getsize(OUT) // 1024, "KB")


if __name__ == "__main__":
    main()
