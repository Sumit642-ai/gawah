"""Translate the app's screen text into more Indian languages (build-time only).

Step 1: a strong model translates every translatable string in values/strings.xml, with the
        existing Hindi as a reference for tone.
Step 2: a model from a different company translates each result back into English, and a
        third pass flags any line whose meaning changed. Flags go to tools/ai/out/ for a
        person to look at. Nothing is shipped until a native speaker has checked it.

Placeholders (%1$s, %2$d), the name Gawah and the address cms.rbi.org.in are kept as is.

Usage:  python -I tools/ai/translate.py ta [te kn ml mr bn ...]
        python -I tools/ai/translate.py --fix te ml bn   (translate only the flagged lines again)
Writes: app/src/main/res/values-<lang>/strings.xml and tools/ai/out/check-<lang>.json
"""
import json
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import openrouter  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
RES = ROOT / "app/src/main/res"
OUT = pathlib.Path(__file__).resolve().parent / "out"
TRANSLATOR = "anthropic/claude-fable-5.2"
CHECKER = "openai/gpt-6.3-astra"

NAMES = {"ta": "Tamil", "te": "Telugu", "kn": "Kannada", "ml": "Malayalam", "mr": "Marathi",
         "bn": "Bengali", "gu": "Gujarati", "pa": "Punjabi", "or": "Odia"}


def strings(path):
    out = {}
    for el in ET.parse(path).getroot().findall("string"):
        if el.get("translatable") == "false":
            continue
        out[el.get("name")] = "".join(el.itertext())
    return out


def android_unescape(s):
    return s.replace("\\'", "'").replace('\\"', '"').replace("\\n", "\n")


def android_escape(s):
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"').replace("\n", "\\n")
    return s


def placeholders(s):
    return sorted(re.findall(r"%\d\$[sd]", s))


PROMPT = """Translate the screen text of an Android app into {lang} for people in India.

The app is called Gawah ("witness"). It helps families who pledge gold for a loan: they record their
gold at home, scan the lender's paper, and the app compares the two. Readers may have little schooling,
so use simple, everyday spoken {lang}, the way a helpful relative would say it, not formal or legal
language. Common English loan words that people really use (loan, carat, gram, hallmark, Rs) may stay
in English or in {lang} script, whichever is more natural.

Rules:
- The app never accuses the lender. Keep every sentence polite and neutral, as in the English.
- Keep placeholders exactly as written (%1$s, %2$d and so on) and keep their meaning in the sentence.
- Keep "Gawah" as a name (you may write it in {lang} script). Keep "cms.rbi.org.in" and "RBI" unchanged.
- Keep it short: these are button and screen labels. Do not add explanations.
- The Hindi version is given as a reference for tone and meaning.

Return ONLY a JSON object mapping each key to its {lang} text.

Strings (key: English | Hindi):
{items}
"""

CHECK = """Below are app strings in {lang}. Translate each back into plain English, literally.
Return ONLY a JSON object mapping each key to the English back-translation.

{items}
"""

JUDGE = """Compare each original English app string with a back-translation from {lang}.
Flag a key only if the MEANING changed in a way that could mislead a borrower: a different number,
amount, direction (who owes whom), an accusation that was not in the original, a missing "not", a
missing or changed placeholder meaning, or a different action for a button. Ignore wording and style.
Return ONLY a JSON object: {{"flags": [{{"key": ..., "problem": ...}}]}} (empty list if none).

{items}
"""


def ask_json(model, prompt):
    text, usage = openrouter.chat(model, prompt, max_tokens=32000, temperature=0)
    m = re.search(r"\{.*\}", text, re.S)
    return json.loads(m.group() if m else text), float(usage.get("cost") or 0)


def run(code):
    lang = NAMES[code]
    en = strings(RES / "values/strings.xml")
    hi = strings(RES / "values-hi/strings.xml")
    items = "\n".join(f"{k}: {android_unescape(v)} | {android_unescape(hi.get(k, ''))}" for k, v in en.items())
    tr, c1 = ask_json(TRANSLATOR, PROMPT.format(lang=lang, items=items))

    problems = []
    for k, v in en.items():
        t = tr.get(k)
        if not isinstance(t, str) or not t.strip():
            problems.append({"key": k, "problem": "missing translation"})
            tr.pop(k, None)
        elif placeholders(t) != placeholders(android_unescape(v)):
            problems.append({"key": k, "problem": f"placeholders changed: {t}"})
            tr.pop(k, None)

    back, c2 = ask_json(CHECKER, CHECK.format(lang=lang, items="\n".join(f"{k}: {t}" for k, t in tr.items())))
    pairs = "\n".join(f"{k}\n  original: {android_unescape(en[k])}\n  back: {back.get(k, '')}" for k in tr)
    judged, c3 = ask_json(CHECKER, JUDGE.format(lang=lang, items=pairs))
    problems += judged.get("flags", [])

    flagged = {p["key"] for p in problems}
    d = RES / f"values-{code}"
    d.mkdir(exist_ok=True)
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             f"<!-- {lang}: machine translated by {TRANSLATOR}, back-checked by {CHECKER}.",
             "     Must be checked by a native speaker before release. Missing keys fall back to English. -->",
             "<resources>"]
    for k in en:
        if k in tr and k not in flagged:
            lines.append(f'    <string name="{k}">{android_escape(tr[k])}</string>')
    lines.append("</resources>\n")
    (d / "strings.xml").write_text("\n".join(lines), encoding="utf-8")

    OUT.mkdir(exist_ok=True)
    report = {"lang": lang, "translated": len(tr) - len(flagged & set(tr)), "of": len(en),
              "flags": problems, "back": back, "cost": round(c1 + c2 + c3, 4)}
    (OUT / f"check-{code}.json").write_text(json.dumps(report, indent=1, ensure_ascii=False), encoding="utf-8")
    print(f"{lang}: {report['translated']}/{len(en)} strings kept, {len(problems)} flagged, ${report['cost']}")




FIX = """Translate these Android app strings into {lang}. An earlier translation of each was rejected
by a reviewer for the reason given. Keep the exact meaning of the English, keep placeholders
(%1$s, %2$s, %1$d) exactly, use simple everyday {lang}, and stay polite and neutral.
Return ONLY a JSON object mapping each key to its {lang} text.

{items}
"""


def fix(code):
    """Translate again only the strings missing from values-<code> (the flagged ones)."""
    lang = NAMES[code]
    en = strings(RES / "values/strings.xml")
    path = RES / f"values-{code}/strings.xml"
    have = strings(path)
    report = json.loads((OUT / f"check-{code}.json").read_text(encoding="utf-8"))
    why = {f["key"]: f["problem"] for f in report["flags"]}
    todo = [k for k in en if k not in have]
    if not todo:
        print(f"{lang}: nothing to fix")
        return
    items = "\n".join(f"{k}: {android_unescape(en[k])}\n  rejected because: {why.get(k, 'missing')}" for k in todo)
    tr, c1 = ask_json(TRANSLATOR, FIX.format(lang=lang, items=items))
    tr = {k: v for k, v in tr.items() if k in todo and isinstance(v, str)
          and placeholders(v) == placeholders(android_unescape(en[k]))}
    back, c2 = ask_json(CHECKER, CHECK.format(lang=lang, items="\n".join(f"{k}: {t}" for k, t in tr.items())))
    pairs = "\n".join(f"{k}\n  original: {android_unescape(en[k])}\n  back: {back.get(k, '')}" for k in tr)
    judged, c3 = ask_json(CHECKER, JUDGE.format(lang=lang, items=pairs))
    bad = {f["key"] for f in judged.get("flags", [])}
    good = {k: v for k, v in tr.items() if k not in bad}
    text = path.read_text(encoding="utf-8")
    add = "".join(f'    <string name="{k}">{android_escape(v)}</string>\n' for k, v in good.items())
    path.write_text(text.replace("</resources>", add + "</resources>"), encoding="utf-8")
    report["fixed"] = {k: {"text": v, "back": back.get(k)} for k, v in good.items()}
    report["still_flagged"] = sorted(bad)
    (OUT / f"check-{code}.json").write_text(json.dumps(report, indent=1, ensure_ascii=False), encoding="utf-8")
    print(f"{lang}: fixed {len(good)}/{len(todo)}, still flagged {sorted(bad)}, ${c1 + c2 + c3:.3f}")


if __name__ == "__main__":
    args = sys.argv[1:]
    if args and args[0] == "--fix":
        for c in args[1:]:
            fix(c)
    else:
        for c in args:
            run(c)
