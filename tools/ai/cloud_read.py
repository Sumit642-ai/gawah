"""Read the made-up test papers with a cloud model, scored with the app's own rules.

This is a benchmark for the README and the pitch: how the free on-device reader
compares with large cloud models on the same papers. Nothing here ships in the app.

Scoring is the same as core/ReadTest.kt: Correct = the right value, or nothing when the
paper has nothing; Wrong = any other value; Not read = nothing when the paper has one.

Usage:  python -I tools/ai/cloud_read.py MODEL [limit]
Writes: tools/ai/out/<model>.jsonl (one line per paper; reruns skip papers already done)
"""
import concurrent.futures as cf
import json
import pathlib
import re
import sys
import threading
import time

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import openrouter  # noqa: E402

ROOT = pathlib.Path(__file__).resolve().parents[2]
SETS = [ROOT / "app/src/main/assets/testset", ROOT / "app/src/debug/assets/testset2"]
OUT = pathlib.Path(__file__).resolve().parent / "out"
ITEMS = ["carat", "gross", "stones", "net", "loan", "photo"]

PROMPT = """This is a photo of a made-up Indian gold loan paper. Read it and return ONLY a JSON object:
{"carat": integer or null, "gross_g": string or null, "stones_g": string or null,
 "net_g": string or null, "loan_rupees": integer or null, "photo": true, false or null}

Rules:
- carat: the purity as a carat number (14, 18, 20, 22 or 24). Convert fineness (916 -> 22, 750 -> 18,
  999 -> 24, 833 -> 20, 585 -> 14) and percent (91.6% -> 22).
- gross_g, stones_g, net_g: the gross weight, the stone (deduction) weight and the net weight in grams,
  as decimal numbers exactly as printed, without the unit (for example "23.45"). Stones written as
  Nil or None means "0".
- loan_rupees: the loan amount actually given (sanctioned / principal), as a whole number of rupees.
  Not the market value, the eligible amount, a rate per gram or a fee.
- photo: true if the paper says a photo of the gold is attached, false if it says it is not, null if it
  does not say.
- Use null for anything not printed on the paper or not readable. Never work out a missing value
  from the others (for example, do not compute net = gross - stones).
"""


def mg(v):
    if v is None:
        return None
    m = re.search(r"\d+(?:\.\d+)?", str(v).replace(",", ""))
    return None if not m else round(float(m.group()) * 1000)


def score(expected, read):
    if read is None:
        return "Correct" if expected is None else "NotRead"
    return "Correct" if read == expected else "Wrong"


def parse(text):
    text = text.strip()
    m = re.search(r"\{.*\}", text, re.S)
    j = json.loads(m.group() if m else text)

    def num(k):
        v = j.get(k)
        if v is None or v == "":
            return None
        try:
            return int(round(float(str(v).replace(",", ""))))
        except ValueError:
            return None

    photo = j.get("photo")
    return {
        "carat": num("carat"),
        "gross": mg(j.get("gross_g")),
        "stones": mg(j.get("stones_g")),
        "net": mg(j.get("net_g")),
        "loan": num("loan_rupees"),
        "photo": photo if isinstance(photo, bool) else None,
    }


def papers():
    for d in SETS:
        if not (d / "expected.json").exists():
            continue
        for e in json.loads((d / "expected.json").read_text(encoding="utf-8")):
            yield d / e["file"], {
                "carat": e["carat"], "gross": e["grossMg"], "stones": e["stonesMg"],
                "net": e["netMg"], "loan": e["loanRupees"], "photo": e["photo"],
            }


def main():
    model = sys.argv[1]
    limit = int(sys.argv[2]) if len(sys.argv) > 2 else None
    OUT.mkdir(exist_ok=True)
    out = OUT / (model.replace("/", "__") + ".jsonl")
    done = set()
    if out.exists():
        done = {json.loads(l)["file"] for l in out.read_text(encoding="utf-8").splitlines() if l.strip()}
    todo = [(p, e) for p, e in papers() if p.name not in done][:limit]
    lock = threading.Lock()
    spent = [0.0]

    def one(item):
        path, exp = item
        t0 = time.time()
        try:
            text, usage = openrouter.chat(model, PROMPT, images=[path], max_tokens=2000, json_mode=False)
            read = parse(text)
            err = None
        except (SystemExit, Exception) as e:  # keep going; a failed paper counts as not read
            read, usage, err = {k: None for k in ITEMS}, {}, str(e)[:200]
        row = {
            "file": path.name, "model": model, "secs": round(time.time() - t0, 2),
            "cost": float(usage.get("cost") or 0), "error": err,
            "read": read, "expected": exp,
            "scores": {k: score(exp[k], read[k]) for k in ITEMS},
        }
        with lock:
            spent[0] += row["cost"]
            with out.open("a", encoding="utf-8") as f:
                f.write(json.dumps(row) + "\n")
        return row

    with cf.ThreadPoolExecutor(2) as pool:  # gentle on the connection: two papers at a time
        for n, row in enumerate(pool.map(one, todo), 1):
            if n % 20 == 0 or n == len(todo):
                print(f"{model}: {n}/{len(todo)} papers, ${spent[0]:.3f} so far", flush=True)
    print(f"{model}: done, this run ${spent[0]:.3f}")


if __name__ == "__main__":
    main()
