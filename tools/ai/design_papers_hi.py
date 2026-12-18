"""Ask a cloud model to design made-up gold loan papers written in Hindi or Marathi (build-time only).

Like design_papers.py, the model writes only the WORDING and FORMAT. tools/ai/make_testset3.py
picks every number, so the answer key cannot be wrong because of the model.

Usage:  python -I tools/ai/design_papers_hi.py [count] [model] [file]
        Tuning set:  python -I tools/ai/design_papers_hi.py 40 anthropic/claude-opus-5.5 designs_hi.json
        Hidden set (made after the Hindi reader is frozen, by a different model):
                     python -I tools/ai/design_papers_hi.py 40 openai/gpt-6.3-astra designs_hi2.json
"""
import json
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import openrouter  # noqa: E402

MODEL = sys.argv[2] if len(sys.argv) > 2 else "anthropic/claude-opus-5.5"
OUT = pathlib.Path(__file__).resolve().parent / (sys.argv[3] if len(sys.argv) > 3 else "designs_hi.json")
BATCH = 8

PROMPT = """You design MADE-UP test documents for an offline Android app that reads Indian gold loan
papers (appraisal certificates, pledge slips, pawn receipts) with on-device OCR. These papers are written
in HINDI or MARATHI (Devanagari script), the way cooperative banks, rural branches, NBFC branches and local
pawnbrokers in Hindi- and Marathi-speaking areas write them. Never use a real lender, bank, company,
person, place or account number.

Design {n} different papers. About one in four should be in Marathi, the rest in Hindi. Return ONLY a
JSON object: {{"designs": [ ... ]}}. Each design has:

- "language": "hi" or "mr".
- "title": the heading in that language, e.g. "स्वर्ण आभूषण मूल्यांकन प्रमाणपत्र", "गिरवी रसीद",
  "सोने पर ऋण स्वीकृति पत्र", "सोने तारण कर्ज पावती". Must not contain any of the five field labels.
- "layout": one of "A" (label on the left, value on the right of the same line), "B" ("Label: value"
  lines), "C" (a table: labels in a header row, values in the row below; the loan amount on its own line
  under it), "D" (form boxes, two per row: small label above a big value), "E" (two columns of
  "Label: value" lines side by side).
- "labels": an object with exactly these keys, and the label words in that language: "carat" (purity),
  "gross" (gross weight), "stones" (stone / deduction weight), "net" (net weight of gold), "loan" (loan
  amount given). Use the words real papers use, and vary them, e.g. Hindi: "शुद्धता", "कैरेट", "टंच",
  "खरापन", "कुल वजन", "सकल वजन", "कुल भार", "पत्थर/नग का वजन", "कटौती", "शुद्ध वजन", "नेट वजन",
  "सोने का शुद्ध वजन", "ऋण राशि", "स्वीकृत ऋण", "दी गई राशि", "लोन राशि"; Marathi: "शुद्धता",
  "एकूण वजन", "खड्यांचे वजन", "घट", "निव्वळ वजन", "कर्ज रक्कम", "मंजूर कर्ज". About one design in five
  should add the English word in brackets after one or two labels, e.g. "सकल वजन (Gross Wt)".
- "digits": "latin" (0-9) for most designs; "devanagari" (०-९) for about one in four.
- "carat_format": how purity is written, with placeholders {{k}} (carat, e.g. 22), {{fine}} (e.g. 916) or
  {{pct}} (e.g. 91.6). Examples: "{{k}} कैरेट", "{{k}}K", "{{k}} कॅरेट", "{{fine}}", "{{k}} कैरेट ({{fine}})",
  "{{pct}}%". Use exactly one or two placeholders.
- "unit": the weight unit as written: one of "ग्राम", "ग्रा.", "ग्रॅम", "g", "gm", "gms".
- "weight_decimals": 1, 2 or 3.
- "money_format": the loan amount, with {{indian}} (Indian commas: 1,25,000) or {{plain}} (125000).
  Examples: "रु. {{indian}}/-", "₹ {{indian}}", "{{indian}} रुपये", "रु {{plain}}", "₹{{indian}}.00".
- "stones_zero": true for about one design in eight (no stones), else false.
- "nil_word": when stones_zero is true, how zero stones is written: "शून्य", "निल", "Nil" or "0.00". Else null.
- "missing": null for most designs; for about one in five, the one field left off the paper:
  "carat", "stones", "net" or "loan".
- "noise": 2 to 6 other made-up fields a real paper carries, as {{"label": ..., "value": ...}}, in the
  same language: loan or packet number, date, interest rate, scheme, branch code, a made-up customer name,
  ornaments ("2 चूड़ियाँ, 1 चेन"), number of items, valuer's name, tenure, rate per gram, market value,
  eligible amount, processing fee. About half the designs should include ONE tricky money or weight-like
  field a careless reader could confuse with a real one, such as "बाज़ार मूल्य: रु. 2,10,000",
  "दर प्रति ग्राम: रु. 6,350", "पात्र राशि: रु. 1,60,000" or "प्रोसेसिंग शुल्क: रु. 500". Write numbers in
  noise values with the same kind of digits as the design. Noise labels must not repeat or resemble the
  five field labels of the same design (no other weight, purity, carat, stone, net, gross or loan-amount
  words in noise labels: no "वजन", "भार", "शुद्ध", "कैरेट", "पत्थर", "नग", "कटौती", "ऋण राशि", "कर्ज रक्कम").
- "trap": one short English sentence saying what makes this design hard to read, or null.

Make the {n} designs clearly different from each other and from these earlier ones: {seen}
"""

ALLOWED_LAYOUT = {"A", "B", "C", "D", "E"}
ALLOWED_UNIT = {"ग्राम", "ग्रा.", "ग्रॅम", "g", "gm", "gms"}
FIELD_WORDS = re.compile(r"वजन|वज़न|भार|शुद्ध|कैरेट|कॅरेट|पत्थर|नग|कटौती|ऋण राशि|कर्ज रक्कम|weight|\bwt\b|purity|carat|gross|\bnet\b", re.I)


def valid(d):
    try:
        assert d["language"] in ("hi", "mr")
        assert d["layout"] in ALLOWED_LAYOUT
        assert set(d["labels"]) == {"carat", "gross", "stones", "net", "loan"}
        assert all(isinstance(v, str) and 1 < len(v) < 45 for v in d["labels"].values())
        assert d["digits"] in ("latin", "devanagari")
        cf = d["carat_format"]
        assert re.search(r"\{(k|fine|pct)\}", cf) and not re.search(r"\{(?!k\}|fine\}|pct\})", cf)
        assert d["unit"] in ALLOWED_UNIT
        assert d["weight_decimals"] in (1, 2, 3)
        mf = d["money_format"]
        assert ("{indian}" in mf) != ("{plain}" in mf)
        assert isinstance(d["stones_zero"], bool)
        if d["stones_zero"]:
            assert d["nil_word"] in ("शून्य", "निल", "Nil", "0.00")
        assert d["missing"] in (None, "carat", "stones", "net", "loan")
        assert 1 <= len(d["noise"]) <= 6
        for f in d["noise"]:
            assert not FIELD_WORDS.search(f["label"]), f["label"]
            assert isinstance(f["value"], str) and len(f["value"]) < 50
        return True
    except (AssertionError, KeyError, TypeError) as e:
        print("  dropped one design:", repr(e)[:80])
        return False


def main():
    want = int(sys.argv[1]) if len(sys.argv) > 1 else 40
    designs = json.loads(OUT.read_text(encoding="utf-8")) if OUT.exists() else []
    spent = 0.0
    tries = 0
    while len(designs) < want and tries < 12:
        tries += 1
        n = min(BATCH, want - len(designs))
        seen = "; ".join(sorted({d["title"] for d in designs}))[:1500] or "none yet"
        text, usage = openrouter.chat(MODEL, PROMPT.format(n=n, seen=seen), max_tokens=16000,
                                      temperature=1, json_mode=True, timeout=240)
        spent += float(usage.get("cost") or 0)
        text = text.strip()
        if text.startswith("```"):
            text = text.split("\n", 1)[1].rsplit("```", 1)[0]
        try:
            got = json.loads(text)["designs"]
        except (ValueError, KeyError) as e:
            print("  could not parse a batch:", e)
            continue
        ok = [d for d in got if valid(d)][: want - len(designs)]
        designs += ok
        OUT.write_text(json.dumps(designs, indent=1, ensure_ascii=False), encoding="utf-8")
        print(f"batch: {len(ok)}/{len(got)} kept, total {len(designs)}, spent ${spent:.3f}", flush=True)
    print("done:", len(designs), "designs in", OUT.name, f"(this run ${spent:.3f})")


if __name__ == "__main__":
    main()
