#!/usr/bin/env python3
"""Reads a GGUF file's metadata straight from Hugging Face with HTTP range requests (no full download) and prints what the
catalogue needs: pinned commit, size, SHA-256 (from the LFS pointer), architecture, layers, KV-cache bytes per token (f16,
attention layers only) and vocabulary size.  Usage: gguf-shape.py OWNER/REPO FILE [FILE...]"""
import json, struct, sys, urllib.request

def get(url, rng=None):
    req = urllib.request.Request(url, headers={"User-Agent": "vision-catalog"})
    if rng: req.add_header("Range", "bytes=%d-%d" % rng)
    with urllib.request.urlopen(req, timeout=60) as r: return r.read()

class Remote:
    def __init__(self, url): self.url, self.buf, self.base = url, b"", 0
    def need(self, end):
        while self.base + len(self.buf) < end:
            start = self.base + len(self.buf); chunk = get(self.url, (start, start + max(4 << 20, end - start)))
            if not chunk: raise EOFError
            self.buf += chunk
    def read(self, pos, n): self.need(pos + n); return self.buf[pos - self.base:pos - self.base + n]

SIZES = {0: 1, 1: 1, 2: 2, 3: 2, 4: 4, 5: 4, 6: 4, 7: 1, 10: 8, 11: 8, 12: 8}
FMT = {0: "<B", 1: "<b", 2: "<H", 3: "<h", 4: "<I", 5: "<i", 6: "<f", 7: "<?", 10: "<Q", 11: "<q", 12: "<d"}

def meta(url):
    r = Remote(url); pos = 0
    magic = r.read(0, 4)
    if magic != b"GGUF": raise ValueError("not GGUF")
    version, n_tensors, n_kv = struct.unpack("<IQQ", r.read(4, 20)); pos = 24; out = {}
    def string(p):
        n = struct.unpack("<Q", r.read(p, 8))[0]; return r.read(p + 8, n).decode("utf-8", "replace"), p + 8 + n
    def value(t, p, keep):
        if t == 8: s, p = string(p); return s, p
        if t == 9:
            et, n = struct.unpack("<IQ", r.read(p, 12)); p += 12
            if et == 8:
                for _ in range(n): _, p = string(p)
                return ("array", n), p
            if keep and n <= 4096: return [struct.unpack(FMT[et], r.read(p + i * SIZES[et], SIZES[et]))[0] for i in range(n)], p + n * SIZES[et]
            return ("array", n), p + n * SIZES[et]
        return struct.unpack(FMT[t], r.read(p, SIZES[t]))[0], p + SIZES[t]
    for _ in range(n_kv):
        k, pos = string(pos); t = struct.unpack("<I", r.read(pos, 4))[0]; pos += 4
        v, pos = value(t, pos, True); out[k] = v
    return out

def shape(m):
    a = m["general.architecture"]; layers = m[a + ".block_count"]; heads = m.get(a + ".attention.head_count")
    kv = m.get(a + ".attention.head_count_kv", heads); emb = m[a + ".embedding_length"]
    hh = heads if isinstance(heads, int) else max(heads)
    kl = m.get(a + ".attention.key_length", emb // hh); vl = m.get(a + ".attention.value_length", kl)
    kvs = kv if isinstance(kv, list) else [kv] * layers
    if a in ("qwen35", "qwen35moe", "qwen3next") and not isinstance(kv, list):
        interval = m.get(a + ".full_attention_interval", 4); kvs = [kv if (i + 1) % interval == 0 else 0 for i in range(layers)]
    per_token = sum(k * (kl + vl) * 2 for k in kvs)
    tok = m.get("tokenizer.ggml.tokens"); vocab = tok[1] if isinstance(tok, tuple) else m.get(a + ".vocab_size")
    return a, layers, per_token, vocab

def main():
    repo, files = sys.argv[1], sys.argv[2:]
    info = json.loads(get("https://huggingface.co/api/models/%s" % repo)); sha = info["sha"]
    tree = {f["path"]: f for f in json.loads(get("https://huggingface.co/api/models/%s/tree/%s?recursive=1" % (repo, sha)))}
    lic = (info.get("cardData") or {}).get("license", "")
    for f in files:
        t = tree[f]; lfs = t.get("lfs") or {}
        url = "https://huggingface.co/%s/resolve/%s/%s" % (repo, sha, f)
        a, layers, kvb, vocab = shape(meta(url))
        print(json.dumps({"repo": repo, "file": f, "commit": sha, "url": url, "bytes": lfs.get("size", t.get("size")),
                          "sha256": lfs.get("oid"), "license": lic, "arch": a, "layers": layers, "kvBytesPerToken": kvb, "vocab": vocab}))

if __name__ == "__main__": main()
