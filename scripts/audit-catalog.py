#!/usr/bin/env python3
"""05.01-05.03 / 03.04: audit ModelCatalog built-ins against Hugging Face metadata (independent of the app).

Usage: python3 -I scripts/audit-catalog.py [out.json]
Reads the catalogue entries from ModelCatalog.java, queries the public HF API for each repository at its current
revision, and reports revision, exact file size, LFS SHA-256, licence and GGUF architecture.
"""
import json, re, sys, urllib.request, pathlib

SRC = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/java/dev/vision/mobile/ModelCatalog.java"

def entries():
    text = SRC.read_text()
    out = []
    # Qwen2.5-Coder shorthand constructor: new Entry("0.5B",bytes,ram,avail,"sha"[, "lic"])
    for m in re.finditer(r'new Entry\("([0-9.]+B)",([0-9_]+)L,[^"]*"([0-9a-f]{64})"', text):
        size = m.group(1)
        repo = f"Qwen/Qwen2.5-Coder-{size}-Instruct-GGUF"
        out.append(dict(id=f"Qwen2.5-Coder-{size}-Instruct-GGUF", repo=repo,
                        file=f"qwen2.5-coder-{size.lower()}-instruct-q4_k_m.gguf",
                        bytes=int(m.group(2).replace("_", "")), sha256=m.group(3)))
    for m in re.finditer(r'new Entry\("([^"]+)","[^"]+","https://huggingface\.co/([^"]+)","https://huggingface\.co/[^"]+/resolve/[^/]+/([^"]+)",([0-9_]+)L,[^"]*?"([0-9a-f]{64})"', text):
        out.append(dict(id=m.group(1), repo=m.group(2), file=m.group(3), bytes=int(m.group(4).replace("_", "")), sha256=m.group(5)))
    return out

def api(repo):
    with urllib.request.urlopen(f"https://huggingface.co/api/models/{repo}/revision/main?blobs=true", timeout=30) as r:
        return json.load(r)

def main():
    report = []
    for e in entries():
        d = api(e["repo"])
        sib = next((s for s in d.get("siblings", []) if s["rfilename"] == e["file"]), None)
        card = d.get("cardData") or {}
        gguf = d.get("gguf") or {}
        row = dict(id=e["id"], repo=e["repo"], file=e["file"], revision=d.get("sha"),
                   upstream_size=sib and sib.get("size"), catalog_bytes=e["bytes"],
                   upstream_sha256=sib and (sib.get("lfs") or {}).get("sha256"), catalog_sha256=e["sha256"],
                   license=card.get("license"), license_name=card.get("license_name"),
                   architecture=gguf.get("architecture"), context_length=gguf.get("context_length"))
        row["file_found"] = sib is not None
        row["sha_match"] = row["upstream_sha256"] == e["sha256"]
        row["size_exact"] = row["upstream_size"] == e["bytes"]
        report.append(row)
        print(f'{e["id"]}: found={row["file_found"]} sha={row["sha_match"]} size_exact={row["size_exact"]} '
              f'({e["bytes"]} vs {row["upstream_size"]}) rev={row["revision"]} lic={row["license"]} arch={row["architecture"]}')
    if len(sys.argv) > 1:
        pathlib.Path(sys.argv[1]).write_text(json.dumps(report, indent=1) + "\n")

if __name__ == "__main__":
    main()
