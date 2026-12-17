"""Small OpenRouter client for build-time tools. Nothing here ships in the app.

The key is read from the project's .env file (ignored by git) or from the
OPENROUTER_API_KEY environment variable. It is never printed or written out.
Only made-up sample certificates and the app's own text are ever sent.
"""
import base64
import json
import os
import pathlib
import time
import urllib.error
import urllib.request

ROOT = pathlib.Path(__file__).resolve().parents[2]
API = "https://openrouter.ai/api/v1"


def key():
    k = os.environ.get("OPENROUTER_API_KEY", "").strip()
    if not k:
        env = ROOT / ".env"
        if env.exists():
            for line in env.read_text(encoding="utf-8").splitlines():
                line = line.strip()
                if line.startswith("OPENROUTER_API_KEY="):
                    k = line.split("=", 1)[1].strip().strip('"').strip("'")
    if not k.startswith("sk-or-"):
        raise SystemExit("No OpenRouter key found. Paste it into .env after OPENROUTER_API_KEY=")
    return k


def _call(method, path, body=None, timeout=600):
    data = None if body is None else json.dumps(body).encode()
    req = urllib.request.Request(API + path, data=data, method=method, headers={
        "Authorization": "Bearer " + key(),
        "Content-Type": "application/json",
        "X-Title": "Gawah build tools",
    })
    for attempt in range(4):
        try:
            with urllib.request.urlopen(req, timeout=timeout) as r:
                return json.loads(r.read())
        except urllib.error.HTTPError as e:
            msg = e.read().decode("utf-8", "replace")[:500]
            if e.code in (429, 500, 502, 503, 504) and attempt < 3:
                time.sleep(5 * (attempt + 1))
                continue
            raise SystemExit(f"OpenRouter error {e.code}: {msg}")
        except OSError:  # connection reset, timeout, DNS: send again (HTTP errors are handled above)
            # A request that hangs is dropped and sent again (at most 3 more times).
            if attempt < 3:
                time.sleep(5 * (attempt + 1))
                continue
            raise


def key_info():
    return _call("GET", "/key")["data"]


def chat(model, prompt, images=(), max_tokens=4000, temperature=0, json_mode=False, timeout=600):
    """One chat call. images: paths of local JPG/PNG files. Returns (text, usage)."""
    content = [{"type": "text", "text": prompt}]
    for p in images:
        p = pathlib.Path(p)
        mime = "image/png" if p.suffix.lower() == ".png" else "image/jpeg"
        b64 = base64.b64encode(p.read_bytes()).decode()
        content.append({"type": "image_url", "image_url": {"url": f"data:{mime};base64,{b64}"}})
    body = {
        "model": model,
        "messages": [{"role": "user", "content": content}],
        "max_tokens": max_tokens,
        "temperature": temperature,
        "usage": {"include": True},
        # Only providers that do not keep or train on the data.
        "provider": {"data_collection": "deny"},
    }
    if json_mode:
        body["response_format"] = {"type": "json_object"}
    r = _call("POST", "/chat/completions", body, timeout=timeout)
    text = r["choices"][0]["message"]["content"] or ""
    return text, r.get("usage", {})


if __name__ == "__main__":
    info = key_info()
    keep = ("limit", "limit_remaining", "usage", "limit_reset", "is_free_tier", "expires_at")
    print(json.dumps({k: info.get(k) for k in keep}, indent=1))
