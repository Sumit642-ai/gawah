"""Draw the made-up sample certificate bundled in the app for the Phase 0 OCR test.

Everything on it is invented. It is marked "Sample, not a real document".

Usage:  python tools/make_sample_image.py
Writes: app/src/main/assets/sample_certificate.png
"""
import pathlib

from PIL import Image, ImageDraw, ImageFont

ROOT = pathlib.Path(__file__).resolve().parent.parent
FONTS = ROOT / "design" / "fonts"
OUT = ROOT / "app" / "src" / "main" / "assets" / "sample_certificate.png"

W, H = 1200, 1500
PAPER = (244, 238, 225)
INK = (11, 26, 29)
MUTED = (90, 96, 92)
RULE = (200, 190, 170)

title = ImageFont.truetype(str(FONTS / "tirodevanagarihindi_TiroDevanagariHindi-Regular.ttf"), 72)
body = ImageFont.truetype(str(FONTS / "hind_Hind-Regular.ttf"), 54)
bold = ImageFont.truetype(str(FONTS / "hind_Hind-SemiBold.ttf"), 56)
small = ImageFont.truetype(str(FONTS / "hind_Hind-Regular.ttf"), 40)

img = Image.new("RGB", (W, H), PAPER)
d = ImageDraw.Draw(img)
d.text((90, 90), "Gold loan certificate", font=title, fill=INK)
d.text((90, 190), "Sample, not a real document", font=small, fill=MUTED)
d.line((90, 270, W - 90, 270), fill=RULE, width=3)

rows = [
    ("Purity", "20K"),
    ("Gross weight", "21.2 g"),
    ("Stones", "1.2 g"),
    ("Net weight", "20.0 g"),
    ("Loan amount", "Rs 1,50,000"),
]
y = 320
for label, value in rows:
    d.text((90, y), label, font=body, fill=INK)
    vw = d.textlength(value, font=bold)
    d.text((W - 90 - vw, y), value, font=bold, fill=INK)
    y += 120
    d.line((90, y - 20, W - 90, y - 20), fill=RULE, width=2)

d.text((90, y + 60), "Photo of the gold: attached", font=body, fill=INK)
d.text((90, H - 150), "Made up for testing. No real lender or person.", font=small, fill=MUTED)

OUT.parent.mkdir(parents=True, exist_ok=True)
img.save(OUT, optimize=True)
print("wrote", OUT)
