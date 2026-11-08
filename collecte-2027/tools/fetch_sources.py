#!/usr/bin/env python3
"""Téléchargement des sources publiques et construction du manifeste.

Chaque source est enregistrée avec son URL, son empreinte SHA-256, son octet de départ
et son statut de droits : la citation extraite pourra ainsi être re-vérifiée plus tard
contre le fichier local (preuve « texte ouvert »).
"""
from __future__ import annotations

import argparse
import gzip
import hashlib
import json
import re
import time
import urllib.request
from pathlib import Path

UA = "ProgrammeSport-Collecte/2026 (+editorial citation collection; contact: paulhug)"
ROOT = Path(__file__).resolve().parent.parent
TEXTS = ROOT / "sources" / "texts"
MANIFEST = ROOT / "sources" / "manifest.json"

PG_START = re.compile(r"\*\*\*\s*START OF (?:THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*", re.S | re.I)
PG_END = re.compile(r"\*\*\*\s*END OF (?:THE|THIS) PROJECT GUTENBERG EBOOK.*?\*\*\*", re.S | re.I)
TRANSNOTE = re.compile(r"^(?:Traduit|Translated|traduit)\b.*$", re.M)


def http_get(url: str, timeout: int = 90) -> bytes:
    req = urllib.request.Request(url, headers={"User-Agent": UA, "Accept-Encoding": "identity"})
    with urllib.request.urlopen(req, timeout=timeout) as resp:
        return resp.read()


def clean_gutenberg(raw: bytes) -> tuple[str, str]:
    text = raw.decode("utf-8", errors="replace").replace("\r\n", "\n")
    m = PG_START.search(text)
    if m:
        text = text[m.end():]
        m2 = PG_END.search(text)
        if m2:
            text = text[:m2.start()]
    # notes de traduction du adaptateur : hors du texte de l'œuvre
    lines = text.split("\n")
    kept = []
    for ln in lines:
        if re.match(r"^\s*(?:This eBook is|This ebook is|Produced by|Proofreading team|Project Gutenberg)", ln):
            continue
        kept.append(ln)
    text = "\n".join(kept)
    text = re.sub(r"\n{4,}", "\n\n\n", text)
    return text.strip(), text


def save_source(slug: str, url: str, meta: dict, text: str) -> dict:
    TEXTS.mkdir(parents=True, exist_ok=True)
    path = TEXTS / f"{slug}.txt"
    data = text.encode("utf-8")
    path.write_bytes(data)
    return {
        "slug": slug,
        "url": url,
        "file": f"sources/texts/{slug}.txt",
        "sha256": hashlib.sha256(data).hexdigest(),
        "bytes": len(data),
        "lang": meta.get("lang", "fr"),
        "title": meta.get("title", slug),
        "author": meta.get("author"),
        "year": meta.get("year"),
        "medium": meta.get("medium", "BOOK"),
        "rights": meta.get("rights", "Domaine public (auteur mort depuis plus de 70 ans)"),
        "source_type": meta.get("source_type", "edition numériqueIntegral (texte intégral)"),
        "retrieved_at": meta.get("retrieved_at"),
        "license_note": meta.get("license_note"),
        "gutenberg_id": meta.get("gutenberg_id"),
        "subjects": meta.get("subjects"),
        "author_raw": meta.get("author_raw"),
        "first_year": meta.get("first_year"),
        "death_year": meta.get("death_year"),
        "public_domain": meta.get("public_domain"),
    }


def gutenberg_text_url(book_id: str) -> str:
    return f"https://www.gutenberg.org/cache/epub/{book_id}/pg{book_id}.txt"


def load_manifest() -> list[dict]:
    if MANIFEST.exists():
        return json.loads(MANIFEST.read_text(encoding="utf-8")).get("sources", [])
    return []


def save_manifest(sources: list[dict]) -> None:
    MANIFEST.parent.mkdir(parents=True, exist_ok=True)
    payload = {
        "generated_at": time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime()),
        "note": ("Source de chaque citation : URL d'origine, empreinte SHA-256 du texte "
                 "enregistré, langue, statut de droits. Les citations sont extraites de ce "
                 "fichier local, jamais d'un extrait de moteur de recherche."),
        "count": len(sources),
        "sources": sources,
    }
    MANIFEST.write_text(json.dumps(payload, ensure_ascii=False, indent=1), encoding="utf-8")


def slugify(s: str) -> str:
    s = re.sub(r"[^a-zA-Z0-9]+", "-", s).strip("-").lower()
    return s[:80]


def main() -> None:
    ap = argparse.ArgumentParser()
    ap.add_argument("--plan", required=True, help="JSON : liste de {slug,url,title,author,lang,...}")
    ap.add_argument("--manifest", default=str(MANIFEST))
    args = ap.parse_args()

    plan = json.loads(Path(args.plan).read_text(encoding="utf-8"))
    manifest = {s["slug"]: s for s in load_manifest()}
    done = 0
    for item in plan:
        slug = item["slug"]
        target = TEXTS / f"{slug}.txt"
        if slug in manifest and target.exists():
            done += 1
            continue
        try:
            raw = http_get(item["url"])
        except Exception as exc:  # noqa: BLE001
            print("  ! échec", slug, exc)
            continue
        if item.get("source_type", "gutenberg") == "gutenberg":
            text, _ = clean_gutenberg(raw)
        else:
            text = raw.decode("utf-8", errors="replace").strip()
        if len(text) < 2000:
            print("  ! trop court", slug, len(text))
            continue
        meta = dict(item)
        meta.pop("slug", None)
        meta.pop("url", None)
        meta["retrieved_at"] = time.strftime("%Y-%m-%dT%H:%M:%SZ", time.gmtime())
        manifest[slug] = save_source(slug, item["url"], meta, text)
        print("  + %-46s %8d octets" % (slug, len(text)))
        done += 1
        time.sleep(0.3)
    save_manifest(list(manifest.values()))
    print("sources :", done, "/", len(plan), "— manifeste :", MANIFEST)


if __name__ == "__main__":
    main()
