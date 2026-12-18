"""Draw the made-up Hindi sample certificate bundled in the app.

"Try a sample" shows it when the app is in Hindi or Marathi, so the on-phone Hindi reader can be
seen at work. It carries the same values as the English sample (tools/make_sample_image.py), so the
result is the same. Everything on it is invented; it says "Sample, not a real document".

Devanagari needs proper text shaping, which Pillow lacks on this computer, so headless Chrome
draws it.

Usage:  python tools/make_sample_image_hi.py [path-to-chrome]
Writes: app/src/main/assets/sample_certificate_hi.png
"""
import pathlib
import subprocess
import sys
import tempfile

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parent.parent
FONTS = (ROOT / "design" / "fonts").as_uri()
OUT = ROOT / "app" / "src" / "main" / "assets" / "sample_certificate_hi.png"
CHROME = sys.argv[1] if len(sys.argv) > 1 else \
    "C:/Users/sumit vijay raut/AppData/Local/ms-playwright/chromium-1254/chrome-win64/chrome.exe"
W, H = 1200, 1500

ROWS = [
    ("शुद्धता", "20 कैरेट"),
    ("सकल वजन", "21.2 ग्राम"),
    ("पत्थर का वजन", "1.2 ग्राम"),
    ("शुद्ध वजन", "20.0 ग्राम"),
    ("ऋण राशि", "रु. 1,50,000"),
]

rows = "".join(f'<div class="row"><span>{a}</span><b>{b}</b></div>' for a, b in ROWS)
page = f"""<!DOCTYPE html><html lang="hi"><head><meta charset="utf-8"><style>
@font-face {{ font-family: Hind; src: url('{FONTS}/hind_Hind-Regular.ttf'); font-weight: 400; }}
@font-face {{ font-family: Hind; src: url('{FONTS}/hind_Hind-SemiBold.ttf'); font-weight: 600; }}
@font-face {{ font-family: Tiro; src: url('{FONTS}/tirodevanagarihindi_TiroDevanagariHindi-Regular.ttf'); }}
html, body {{ margin: 0; }}
body {{ width: {W}px; height: {H}px; background: rgb(244,238,225); color: rgb(11,26,29); font-family: Hind; position: relative; }}
.page {{ padding: 80px 90px; }}
h1 {{ font-family: Tiro; font-weight: 400; font-size: 72px; margin: 0; line-height: 1.3; }}
.sample {{ color: rgb(90,96,92); font-size: 38px; margin: 6px 0 28px 0; }}
.rule {{ border-top: 3px solid rgb(200,190,170); margin-bottom: 40px; }}
.row {{ display: flex; justify-content: space-between; font-size: 54px; padding-bottom: 22px; margin-bottom: 40px;
        border-bottom: 2px solid rgb(200,190,170); }}
.row b {{ font-weight: 600; font-size: 56px; }}
.photo {{ font-size: 54px; margin-top: 30px; }}
.foot {{ position: absolute; left: 90px; right: 90px; bottom: 90px; color: rgb(90,96,92); font-size: 32px; }}
</style></head><body><div class="page">
<h1>स्वर्ण ऋण प्रमाणपत्र</h1>
<div class="sample">नमूना, असली दस्तावेज़ नहीं · Sample, not a real document</div>
<div class="rule"></div>
{rows}
<div class="photo">आभूषण का फोटो: संलग्न</div>
</div>
<div class="foot">परीक्षण के लिए बनाया गया। कोई असली संस्था या व्यक्ति नहीं। Made up for testing.</div>
</body></html>"""

with tempfile.TemporaryDirectory() as t:
    src = pathlib.Path(t) / "sample.html"
    png = pathlib.Path(t) / "sample.png"
    src.write_text(page, encoding="utf-8")
    subprocess.run([CHROME, "--headless=new", "--disable-gpu", "--hide-scrollbars", "--force-device-scale-factor=1",
                    "--allow-file-access-from-files", f"--window-size={W},{H}", f"--screenshot={png}", src.as_uri()],
                   check=True, capture_output=True, timeout=60)
    Image.open(png).convert("RGB").crop((0, 0, W, H)).save(OUT, optimize=True)
print("wrote", OUT)
