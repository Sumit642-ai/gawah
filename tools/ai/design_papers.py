"""Ask a cloud model to design varied, made-up gold loan papers (build-time only).

The model writes only the WORDING and FORMAT of each paper: titles, label words,
how purity, weight and money are written, and distracting extra fields. It never
writes the numbers that are checked: tools/ai/make_testset2.py picks those, so the
answer key cannot be wrong because of the model.

Usage:  python -I tools/ai/design_papers.py [count] [model] [file]
Writes: tools/ai/designs.json (default), or the file given.
The second hidden test (papers big181-big240) was designed by a different model:
        python -I tools/ai/design_papers.py 60 openai/gpt-6.3-astra designs3.json
"""
import json
import pathlib
import re
import sys

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import openrouter  # noqa: E402

MODEL = sys.argv[2] if len(sys.argv) > 2 else "anthropic/claude-opus-5.5"
OUT = pathlib.Path(__file__).resolve().parent / (sys.argv[3] if len(sys.argv) > 3 else "designs.json")
BATCH = 8

PROMPT = """You design MADE-UP test documents for an offline Android app that reads Indian gold loan
papers (appraisal certificates, pledge slips, pawn receipts) with on-device OCR. We need variety that
matches what borrowers really receive from banks, NBFCs, cooperative banks and local pawnbrokers, so the
reader is tested fairly. Never use a real lender, bank, company, person, place or account number.

Design {n} different papers. Return ONLY a JSON object: {{"designs": [ ... ]}}. Each design has:

- "title": the paper's heading, e.g. "Gold Ornament Appraisal Certificate", "Pledge Receipt", "Gold Loan
  Sanction Slip". Must not contain any of the five field labels below.
- "layout": one of "A" (label on the left, value on the right of the same line), "B" ("Label: value" lines),
  "C" (a table: labels in a header row, values in the row below; the loan amount on its own line under it),
  "D" (form boxes, two per row: small label above a big value), "E" (two columns of "Label: value" lines
  side by side).
- "labels": an object with exactly these keys and realistic label words for each: "carat" (purity),
  "gross" (gross weight), "stones" (stone / deduction weight), "net" (net weight), "loan" (loan amount
  given). Vary them: "Purity", "Fineness", "Karat", "Caratage", "Gross Wt.", "Total Wt", "Stone Wt",
  "Less: Stones & Dirt", "Deduction", "Net Wt (Gold)", "Loan Amount", "Amount Sanctioned", "Loan Amt.",
  "Principal", and so on. About one in six designs should use a bilingual label for one or two fields,
  English followed by Hindi, e.g. "Gross Wt / सकल वजन".
- "carat_format": how purity is written, using placeholders: {{k}} (carat number, e.g. 22),
  {{fine}} (fineness, e.g. 916) or {{pct}} (percent, e.g. 91.6). Examples: "{{k}}K", "{{k}} KT", "{{k}} Carat",
  "{{fine}}", "{{k}}K ({{fine}})", "{{pct}}%", "{{k}}ct". Use exactly one or two placeholders.
- "unit": the weight unit as written: one of "g", "gm", "gms", "grams", "Grams", "GMS", "Gm".
- "weight_decimals": 1, 2 or 3.
- "money_format": how the loan amount is written, with {{indian}} (Indian commas: 1,25,000) or {{plain}}
  (125000). Examples: "Rs. {{indian}}/-", "₹{{indian}}.00", "INR {{plain}}", "Rs {{indian}}", "₹ {{indian}}".
- "stones_zero": true for about one design in eight (no stones), else false.
- "nil_word": when stones_zero is true, how zero stones is written: "Nil", "NIL", "None" or "0.00". Else null.
- "missing": null for most designs; for about one in five, the one field left off the paper:
  "carat", "stones", "net" or "loan".
- "noise": 2 to 6 other made-up fields a real paper carries, as {{"label": ..., "value": ...}}. Use things
  like a loan or packet number, dates, interest rate, scheme name, branch code, a made-up customer name,
  an ornament description ("2 bangles, 1 chain"), number of items, valuer's name, tenure, rate per gram,
  market value, eligible amount, processing fee. About half the designs should include ONE tricky
  money or weight-like field that a careless reader could confuse with a real one, such as
  "Market Value: Rs 2,10,000", "Rate per gram: Rs 6,350", "Eligible Amount: Rs 1,60,000" or
  "Processing fee: Rs 500". Noise labels must not repeat or resemble the five field labels of the same
  design (no other "weight", "purity", "carat", "karat", "fineness", "stone", "net", "gross" or
  "loan amount" words in noise labels).
- "trap": one short sentence saying what makes this design hard to read, or null.

Make the {n} designs clearly different from each other and from these earlier ones: {seen}
"""

ALLOWED_LAYOUT = {"A", "B", "C", "D", "E"}
ALLOWED_UNIT = {"g", "gm", "gms", "grams", "Grams", "GMS", "Gm"}
FIELD_WORDS = re.compile(r"weight|\bwt\b|purity|carat|karat|fineness|stone|\bnet\b|gross|loan amount", re.I)


def valid(d):
    try:
        assert d["layout"] in ALLOWED_LAYOUT
        assert set(d["labels"]) == {"carat", "gross", "stones", "net", "loan"}
        assert all(isinstance(v, str) and 1 < len(v) < 40 for v in d["labels"].values())
        cf = d["carat_format"]
        assert re.search(r"\{(k|fine|pct)\}", cf) and not re.search(r"\{(?!k\}|fine\}|pct\})", cf)
        assert d["unit"] in ALLOWED_UNIT
        assert d["weight_decimals"] in (1, 2, 3)
        mf = d["money_format"]
        assert ("{indian}" in mf) != ("{plain}" in mf)
        assert isinstance(d["stones_zero"], bool)
        if d["stones_zero"]:
            assert d["nil_word"] in ("Nil", "NIL", "None", "0.00")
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
    want = int(sys.argv[1]) if len(sys.argv) > 1 else 180
    designs = json.loads(OUT.read_text(encoding="utf-8")) if OUT.exists() else []
    spent = 0.0
    while len(designs) < want:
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
        ok = [d for d in got if valid(d)]
        designs += ok
        OUT.write_text(json.dumps(designs, indent=1, ensure_ascii=False), encoding="utf-8")
        print(f"batch: {len(ok)}/{len(got)} kept, total {len(designs)}, spent ${spent:.3f}", flush=True)
    print("done:", len(designs), "designs in", OUT.name, f"(this run ${spent:.3f})")


if __name__ == "__main__":
    main()
