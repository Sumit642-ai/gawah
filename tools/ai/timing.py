"""Time cloud reads one at a time (no other load), for a fair seconds-per-paper figure.

Usage:  python -I tools/ai/timing.py [papers_per_model]
Writes: tools/ai/out/timing.json
"""
import json
import pathlib
import statistics
import sys
import time

sys.path.insert(0, str(pathlib.Path(__file__).resolve().parent))
import cloud_read  # noqa: E402
import openrouter  # noqa: E402

MODELS = ["anthropic/claude-fable-5.2", "openai/gpt-6.3-astra", "google/gemini-3.8-flash", "anthropic/claude-haiku-5.5"]


def main():
    n = int(sys.argv[1]) if len(sys.argv) > 1 else 10
    papers = [p for p, _ in cloud_read.papers() if p.name.startswith("big")][::18][:n]
    out = {}
    for m in MODELS:
        secs = []
        for p in papers:
            t0 = time.time()
            openrouter.chat(m, cloud_read.PROMPT, images=[p], max_tokens=2000)
            secs.append(round(time.time() - t0, 2))
        out[m] = {"median_s": statistics.median(secs), "secs": secs}
        print(m, "median", out[m]["median_s"], "s", flush=True)
    (cloud_read.OUT / "timing.json").write_text(json.dumps(out, indent=1), encoding="utf-8")


if __name__ == "__main__":
    main()
