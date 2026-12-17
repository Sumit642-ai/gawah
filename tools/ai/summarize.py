"""Sum up tools/ai/out/*.jsonl: correct / wrong / not read per model, split by test set.

Usage:  python -I tools/ai/summarize.py [phone_log]
phone_log: readtest lines from the emulator (readtest.txt / readtest2.txt), to add the phone.
"""
import collections
import glob
import json
import pathlib
import re
import statistics
import sys

OUT = pathlib.Path(__file__).resolve().parent / "out"
ITEMS = ["carat", "gross", "stones", "net", "loan", "photo"]


def table(rows):
    """rows: {name: list of per-paper dicts with scores, secs, cost, file}"""
    lines = ["| Reader | Papers | Correct | Wrong | Not read | Correct % | Sec / paper | Cost / paper |",
             "|---|---|---|---|---|---|---|---|"]
    for name, papers in rows.items():
        t = collections.Counter(s for p in papers for s in p["scores"].values())
        n = sum(t.values())
        secs = statistics.median(p["secs"] for p in papers) if papers else 0
        cost = sum(p.get("cost", 0) for p in papers) / max(1, len(papers))
        lines.append(f"| {name} | {len(papers)} | {t['Correct']} | {t['Wrong']} | {t['NotRead']} | "
                     f"{100 * t['Correct'] / max(1, n):.1f}% | {secs:.1f} | "
                     + ("₹0 (on the phone)" if p_is_phone(name) else f"${cost:.4f}") + " |")
    return "\n".join(lines)


def p_is_phone(name):
    return name.startswith("Phone")


def phone(log_paths):
    papers = []
    for path in log_paths:
        for line in pathlib.Path(path).read_text(encoding="utf-8", errors="replace").splitlines():
            m = re.match(r"\S*?readtest2? (\S+\.jpg) (\d+)ms (.*)$", line.strip())
            if not m:
                continue
            scores = {k.lower(): v for k, v in re.findall(r"(\w+)=(Correct|Wrong|NotRead)\(", m.group(3))}
            papers.append({"file": m.group(1), "secs": int(m.group(2)) / 1000, "scores": scores})
    return papers


def main():
    rows = {}
    if len(sys.argv) > 1:
        rows["Phone (ML Kit, offline)"] = phone(sys.argv[1:])
    for f in sorted(glob.glob(str(OUT / "*.jsonl"))):
        papers = [json.loads(l) for l in open(f, encoding="utf-8") if l.strip()]
        rows[papers[0]["model"]] = papers
    print("## All papers\n")
    print(table(rows))
    def num(f):
        return int(re.search(r"\d+", f).group())

    splits = (
        ("Original 20 (cert*)", lambda f: f.startswith("cert")),
        ("New 180 (big001-big180)", lambda f: f.startswith("big") and num(f) <= 180),
        ("Hidden 60 (big121-big180, never used to tune the phone reader)", lambda f: f.startswith("big") and 120 < num(f) <= 180),
        ("Second hidden 60 (big181-big240, designed by a different model)", lambda f: f.startswith("big") and num(f) > 180),
    )
    for label, pick in splits:
        print(f"\n## {label}\n")
        print(table({k: [p for p in v if pick(p["file"])] for k, v in rows.items()}))
    print("\n## Wrong reads by entry\n")
    for k, v in rows.items():
        w = collections.Counter(i for p in v for i, s in p["scores"].items() if s == "Wrong")
        print(f"- {k}: " + ", ".join(f"{i} {w[i]}" for i in ITEMS if w[i]))
    errs = {k: sum(1 for p in v if p.get("error")) for k, v in rows.items()}
    print("\nFailed calls:", errs)


if __name__ == "__main__":
    main()
