#!/usr/bin/env python3
"""Index anti-doublons global — Expérience 2027 / collecte éditoriale.

Rôle : comparer chaque citation candidate à TOUS les corpus connus (index officiel
intégré à l'application, corpus consolidé, branches des collecteurs, lots déjà admis)
et rendre une décision honnête : NEW / DUPLICATE / REVIEW_REQUIRED.

Ce qui est comparé, au-delà de l'identité stricte :
  - casse, accents, ponctuation, typographie (guillemets, apostrophes, tirets) ;
  - reformulations courtes / allongements ;
  - même réplique sous un autre ordre de mots (comparaison par ensemble de jetons) ;
  - traductions : une citation française d'un original déjà présent est signalée
    REVIEW_REQUIRED, pas comptée comme nouvelle ;
  - même auteur + même œuvre + même source : « meilleure source pour une citation
    ancienne » => DOCUMENTARY_IMPROVEMENT, jamais une nouveauté.

Utilisation :
    python3 tools/dedup.py build   --index data/dedup-index.json
    python3 tools/dedup.py check   --index data/dedup-index.json --candidates data/candidates.jsonl --out data/dedup-report.jsonl
    python3 tools/dedup.py stats   --index data/dedup-index.json
"""
from __future__ import annotations

import argparse
import difflib
import json
import re
import unicodedata
from dataclasses import dataclass, field, asdict
from pathlib import Path
from typing import Iterable, Iterator

# --------------------------------------------------------------------------- normalisation

_PUNCT_MAP = {
    "‘": "'", "’": "'", "‚": "'", "‛": "'",
    "“": '"', "”": '"', "„": '"', "‟": '"',
    "′": "'", "″": '"',
    "–": "-", "—": "-", "‒": "-", "―": "-",
    "…": "...", " ": " ", " ": " ", " ": " ",
    "…": "...",
}
_PUNCT_RE = re.compile(r"[^\w\s]", re.UNICODE)
_WS_RE = re.compile(r"\s+")
_TOKEN_RE = re.compile(r"[a-z0-9]+")


def normalize(text: str) -> str:
    """Forme canonique : sans accents, sans ponctuation, casse pliée, espaces réduits."""
    if not text:
        return ""
    t = text
    for src, dst in _PUNCT_MAP.items():
        t = t.replace(src, dst)
    t = unicodedata.normalize("NFKD", t)
    t = "".join(c for c in t if not unicodedata.combining(c))
    t = t.lower()
    t = _PUNCT_RE.sub(" ", t)
    t = _WS_RE.sub(" ", t).strip()
    return t


def tokens(text: str) -> list[str]:
    return _TOKEN_RE.findall(normalize(text))


def shingles(text: str, n: int = 3) -> frozenset[str]:
    """Shingles de jetons : la comparaison ignore l'ordre local des mots."""
    toks = tokens(text)
    if len(toks) < n:
        return frozenset([" ".join(toks)])
    return frozenset(" ".join(toks[i:i + n]) for i in range(len(toks) - n + 1))


def jaccard(a: frozenset[str], b: frozenset[str]) -> float:
    if not a or not b:
        return 0.0
    inter = len(a & b)
    if not inter:
        return 0.0
    return inter / len(a | b)


def token_set(text: str) -> frozenset[str]:
    return frozenset(tokens(text))


def bigrams(text: str) -> frozenset[str]:
    toks = tokens(text)
    if len(toks) < 2:
        return frozenset(toks)
    return frozenset(f"{toks[i]} {toks[i + 1]}" for i in range(len(toks) - 1))


def containment(a: frozenset[str], b: frozenset[str]) -> float:
    """Recouvrement du plus petit ensemble par le plus grand : détecte troncatures et ajouts."""
    if not a or not b:
        return 0.0
    return len(a & b) / min(len(a), len(b))


def probe_tset(text: str) -> frozenset[str]:
    return token_set(text)


def dice(a: frozenset[str], b: frozenset[str]) -> float:
    """Coefficient de Dice sur les ensembles de mots : tient compte des longueurs."""
    if not a or not b:
        return 0.0
    return 2 * len(a & b) / (len(a) + len(b))


def ratio(a: str, b: str) -> float:
    """Similarité de séquence sur les formes normalisées."""
    na, nb = normalize(a), normalize(b)
    if not na or not nb:
        return 0.0
    return difflib.SequenceMatcher(None, na, nb).ratio()


# --------------------------------------------------------------------------- modèle

NEW = "NEW"
DUPLICATE = "DUPLICATE"
REVIEW_REQUIRED = "REVIEW_REQUIRED"
DOCUMENTARY_IMPROVEMENT = "DOCUMENTARY_IMPROVEMENT"

# Seuils : un doublon net ; au-dessus du seuil bas, ça devient une revue à arbitrer.
THRESHOLD_DUPLICATE = 0.82
THRESHOLD_REVIEW = 0.58


@dataclass
class CorpusEntry:
    """Une citation déjà connue, avec sa provenance."""
    id: str = ""
    text: str = ""
    corpus: str = "unknown"          # ex. "official-index", "grokbot-bis", "lot-042"
    branch: str | None = None
    sha: str | None = None
    work: str | None = None
    lang: str | None = None
    author: str | None = None
    character: str | None = None
    source: str | None = None
    original: str | None = None
    norm: str = ""
    shingles: frozenset[str] = field(default_factory=frozenset, repr=False)
    tset: frozenset[str] = field(default_factory=frozenset, repr=False)
    bigram: frozenset[str] = field(default_factory=frozenset, repr=False)

    @staticmethod
    def build(**kw) -> "CorpusEntry":
        e = CorpusEntry(**{k: v for k, v in kw.items() if k in CorpusEntry.__annotations__})
        e.norm = normalize(e.text)
        e.shingles = shingles(e.text)
        e.tset = token_set(e.text)
        e.bigram = bigrams(e.text)
        return e


@dataclass
class Decision:
    candidate_id: str
    verdict: str
    matched_id: str | None = None
    matched_corpus: str | None = None
    score: float = 0.0
    reason: str = ""
    candidate: dict | None = None

    def to_json(self) -> dict:
        d = asdict(self)
        d.pop("candidate", None)
        return d


class DedupIndex:
    """Index unifié : identiques exacts + variantes + paires de traduction."""

    def __init__(self) -> None:
        self.entries: list[CorpusEntry] = []
        self.by_norm: dict[str, CorpusEntry] = {}
        self.by_norm_trim: dict[str, CorpusEntry] = {}
        self.by_key: dict[tuple, CorpusEntry] = {}
        self.by_original: dict[str, CorpusEntry] = {}
        self.by_tset: dict[frozenset[str], CorpusEntry] = {}
        self.shingle_index: dict[str, list[int]] = {}

    # -- construction ------------------------------------------------------
    def add(self, entry: CorpusEntry) -> CorpusEntry:
        self.entries.append(entry)
        if entry.norm:
            self.by_norm.setdefault(entry.norm, entry)
            trimmed = " ".join(entry.norm.split()[:-1]) if len(entry.norm.split()) > 3 else entry.norm
            self.by_norm_trim.setdefault(trimmed, entry)
            key = (entry.lang or "", entry.work or "", entry.author or "", entry.character or "", entry.source or "")
            self.by_key.setdefault(key, entry)
            if entry.tset:
                self.by_tset.setdefault(entry.tset, entry)
        if entry.original:
            onorm = normalize(entry.original)
            if onorm:
                self.by_original.setdefault(onorm, entry)
        # Une citation non française peut être stockée sans original explicite : son texte
        # fait alors office d'original pour la détection de traduction.
        if entry.lang and entry.lang != "fr" and entry.norm:
            self.by_original.setdefault(entry.norm, entry)
        for sh in entry.bigram:
            self.shingle_index.setdefault(sh, []).append(len(self.entries) - 1)
        return entry

    def add_many(self, entries: Iterable[CorpusEntry]) -> int:
        n = 0
        for e in entries:
            self.add(e)
            n += 1
        return n

    # -- recherche ---------------------------------------------------------
    def _candidates_by_shingle(self, entry: CorpusEntry) -> set[int]:
        seen: set[int] = set()
        for sh in entry.bigram:
            for idx in self.shingle_index.get(sh, ()):
                seen.add(idx)
        return seen

    def best_match(self, text: str, lang: str | None = None) -> tuple[CorpusEntry | None, float, str]:
        """Renvoie (entrée, score, motif) pour le meilleur doublon probable."""
        probe = CorpusEntry.build(id="__probe__", text=text, lang=lang)
        if not probe.norm:
            return None, 0.0, "texte vide"

        exact = self.by_norm.get(probe.norm)
        if exact:
            return exact, 1.0, "texte identique après normalisation (casse, accents, ponctuation, typographie)"

        # citation raccourcie : le texte connu est un préfixe token à token du candidat
        ptoks = probe.norm.split()
        if len(ptoks) >= 4:
            for n in (len(ptoks) - 1, len(ptoks) - 2):
                if n < 4:
                    break
                cut = self.by_norm.get(" ".join(ptoks[:n]))
                if cut:
                    return cut, 0.95, "citation raccourcie : le début du candidat figure déjà dans le corpus"

        # On classe d'abord par recouvrement lexical (rapide), puis on ne calcule la
        # similarité de séquence que sur les meilleurs : difflib est coûteux.
        scored: list[tuple[float, int]] = []
        examined = 0
        for idx in self._candidates_by_shingle(probe):
            other = self.entries[idx]
            if not (probe.bigram & other.bigram):
                continue
            examined += 1
            if examined > 400:      # garde-fou : on ne compare pas à l'infini
                break
            cont = dice(probe.tset, other.tset)
            if cont >= 0.30:
                scored.append((cont, idx))
        scored.sort(reverse=True)
        best, best_score, reason = None, 0.0, ""
        for cont, idx in scored[:8]:
            other = self.entries[idx]
            r = ratio(text, other.text) if cont < 0.80 else 0.0
            score = max(cont, r)
            if cont >= 0.85:
                score = max(score, 0.99)
            if score > best_score:
                best, best_score = other, score
                if cont >= 0.85:
                    reason = "mots presque identiques, troncature ou ajout"
                elif r >= 0.82:
                    reason = "reformulation très proche (%.2f de similarité)" % r
                else:
                    reason = "reformulation proche (%.2f de recouvrement lexical)" % cont
            if score >= THRESHOLD_DUPLICATE:
                return other, score, reason
        if best is None:
            # dernier recours : même ensemble de mots, ordre différent
            other = self.by_tset.get(probe.tset)
            if other is not None:
                return other, 0.97, "mêmes mots, ordre différent"
        return best, best_score, reason

    # -- décision ----------------------------------------------------------
    def decide(self, cand: dict) -> Decision:
        cid = str(cand.get("id", ""))
        text = cand.get("t") or cand.get("text") or ""
        original = cand.get("o")
        lang = cand.get("l") or cand.get("lang")
        work = cand.get("w") or {}
        if isinstance(work, dict):
            work_title = work.get("title")
        else:
            work_title = work
        author = cand.get("a")
        character = cand.get("c")
        source = cand.get("src")

        # 1) le texte candidat est déjà l'original d'une citation connue : même réplique
        if not original:
            hit = self.by_original.get(normalize(text))
            if hit:
                return Decision(cid, DUPLICATE, hit.id, hit.corpus, 1.0,
                                "texte identique à l'original déjà présent dans le corpus", cand)
        # 2) traduction d'une citation déjà présente
        if original:
            onorm = normalize(original)
            hit = self.by_original.get(onorm)
            if hit:
                return Decision(cid, REVIEW_REQUIRED, hit.id, hit.corpus, 1.0,
                                "l'original de la citation existe déjà dans le corpus : ce serait une traduction",
                                cand)
        # 3) même œuvre, même auteur et même localisateur précis, texte différent :
        #    c'est une amélioration documentaire, pas une citation nouvelle.
        key = (lang or "", work_title or "", author or "", character or "", source or "")
        twin = self.by_key.get(key)
        if twin is not None and source and key[1] and (key[2] or key[3]):
            tnorm = normalize(twin.text)
            cnorm = normalize(text)
            # Deux citations distinctes d'un même chapitre ne sont pas une amélioration :
            # il faut que les textes soient réellement proches.
            if tnorm != cnorm and dice(probe_tset(text), twin.tset) >= 0.55:
                return Decision(cid, DOCUMENTARY_IMPROVEMENT, twin.id, twin.corpus, 1.0,
                                "même œuvre, même auteur et même source que « %s », texte très proche : à traiter comme amélioration documentaire" % twin.id,
                                cand)

        best, score, reason = self.best_match(text, lang)
        if best is None:
            return Decision(cid, NEW, None, None, 0.0, "aucune correspondance dans l'index", cand)
        if score >= THRESHOLD_DUPLICATE:
            return Decision(cid, DUPLICATE, best.id, best.corpus, score, reason, cand)
        if score >= THRESHOLD_REVIEW:
            return Decision(cid, REVIEW_REQUIRED, best.id, best.corpus, score, reason, cand)
        return Decision(cid, NEW, best.id, best.corpus, score,
                        "correspondance faible (%.2f), sous le seuil de revue" % score, cand)

    # -- sérialisation -----------------------------------------------------
    def to_json(self) -> dict:
        return {
            "version": 2,
            "generated_at": None,
            "counts": self.stats(),
            "corpora": self.corpora_summary(),
            "entries": [
                {
                    "id": e.id, "text": e.text, "corpus": e.corpus, "branch": e.branch,
                    "sha": e.sha, "work": e.work, "lang": e.lang, "author": e.author,
                    "character": e.character, "source": e.source, "original": e.original,
                }
                for e in self.entries
            ],
        }

    def save(self, path: str | Path) -> None:
        p = Path(path)
        p.parent.mkdir(parents=True, exist_ok=True)
        p.write_text(json.dumps(self.to_json(), ensure_ascii=False, indent=1), encoding="utf-8")

    @staticmethod
    def load(path: str | Path) -> "DedupIndex":
        data = json.loads(Path(path).read_text(encoding="utf-8"))
        idx = DedupIndex()
        for raw in data.get("entries", []):
            idx.add(CorpusEntry.build(**raw))
        return idx

    def stats(self) -> dict:
        out = {}
        for e in self.entries:
            out[e.corpus] = out.get(e.corpus, 0) + 1
        return out

    def corpora_summary(self) -> dict:
        out: dict[str, dict] = {}
        for e in self.entries:
            c = out.setdefault(e.corpus, {"count": 0, "branches": set(), "shas": set()})
            c["count"] += 1
            if e.branch:
                c["branches"].add(e.branch)
            if e.sha:
                c["shas"].add(e.sha)
        return {k: {"count": v["count"], "branches": sorted(v["branches"]), "shas": sorted(v["shas"])}
                for k, v in out.items()}


# --------------------------------------------------------------------------- chargement des corpus

def _read_jsonl(path: Path) -> Iterator[dict]:
    if not path.exists():
        return
    for line in path.read_text(encoding="utf-8").splitlines():
        line = line.strip()
        if not line or line.startswith("//"):
            continue
        yield json.loads(line)


def entry_from_app_jsonl(rec: dict, corpus: str, branch: str | None, sha: str | None) -> CorpusEntry:
    work = rec.get("w") or {}
    return CorpusEntry.build(
        id=rec.get("id", ""),
        text=rec.get("t", "") or "",
        corpus=corpus,
        branch=branch,
        sha=sha,
        work=work.get("title") if isinstance(work, dict) else work,
        lang=rec.get("l"),
        author=rec.get("a"),
        character=rec.get("c"),
        source=rec.get("src"),
        original=rec.get("o"),
    )


def entry_from_candidate(rec: dict, corpus: str) -> CorpusEntry:
    work = rec.get("w") or {}
    return CorpusEntry.build(
        id=rec.get("id", ""),
        text=rec.get("t", "") or rec.get("text", "") or "",
        corpus=corpus,
        branch=rec.get("branch"),
        sha=rec.get("sha"),
        work=work.get("title") if isinstance(work, dict) else work,
        lang=rec.get("l"),
        author=rec.get("a"),
        character=rec.get("c"),
        source=rec.get("src"),
        original=rec.get("o"),
    )


def build_index(specs: list[dict]) -> DedupIndex:
    """specs : [{kind, path, corpus, branch, sha}]"""
    idx = DedupIndex()
    for spec in specs:
        path = Path(spec["path"])
        if not path.exists():
            print("  ! corpus absent :", path)
            continue
        if spec.get("kind") == "app":
            for rec in _read_jsonl(path):
                idx.add(entry_from_app_jsonl(rec, spec.get("corpus", "app"), spec.get("branch"), spec.get("sha")))
        else:
            for rec in _read_jsonl(path):
                idx.add(entry_from_candidate(rec, spec.get("corpus", "candidates")))
    return idx


# --------------------------------------------------------------------------- CLI

def main() -> None:
    ap = argparse.ArgumentParser()
    sub = ap.add_subparsers(dest="cmd", required=True)

    b = sub.add_parser("build")
    b.add_argument("--spec", required=True, help="JSON : liste de {kind,path,corpus,branch,sha}")
    b.add_argument("--index", required=True)

    c = sub.add_parser("check")
    c.add_argument("--index", required=True)
    c.add_argument("--candidates", required=True)
    c.add_argument("--out", required=True)
    c.add_argument("--admit-new", action="store_true", help="ajouter les NEW à l'index et le sauvegarder")

    s = sub.add_parser("stats")
    s.add_argument("--index", required=True)

    args = ap.parse_args()

    if args.cmd == "build":
        specs = json.loads(Path(args.spec).read_text(encoding="utf-8"))
        idx = build_index(specs)
        idx.save(args.index)
        print("index :", len(idx.entries), "fiches")
        for k, v in sorted(idx.stats().items()):
            print("   %-28s %6d" % (k, v))
        return

    if args.cmd == "check":
        idx = DedupIndex.load(args.index)
        out = Path(args.out)
        out.parent.mkdir(parents=True, exist_ok=True)
        counts = {NEW: 0, DUPLICATE: 0, REVIEW_REQUIRED: 0, DOCUMENTARY_IMPROVEMENT: 0}
        admitted = 0
        with out.open("w", encoding="utf-8") as fh:
            for rec in _read_jsonl(Path(args.candidates)):
                d = idx.decide(rec)
                counts[d.verdict] = counts.get(d.verdict, 0) + 1
                fh.write(json.dumps(d.to_json(), ensure_ascii=False) + "\n")
                if d.verdict == NEW:
                    admitted += 1
                    if args.admit_new:
                        idx.add(entry_from_candidate(rec, rec.get("corpus", "lot")))
        print("candidats :", sum(counts.values()))
        for k, v in counts.items():
            print("   %-24s %6d" % (k, v))
        print("nouveaux admis :", admitted)
        if args.admit_new:
            idx.save(args.index)
            print("index mis à jour ->", args.index)
        return

    if args.cmd == "stats":
        idx = DedupIndex.load(args.index)
        print("fiches indexées :", len(idx.entries))
        for k, v in sorted(idx.stats().items()):
            print("   %-28s %6d" % (k, v))


if __name__ == "__main__":
    main()
