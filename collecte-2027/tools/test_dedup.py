#!/usr/bin/env python3
"""Tests de l'outil de dédoublonnage global (python3 tools/test_dedup.py)."""
from __future__ import annotations

import json
import sys
import tempfile
from pathlib import Path

sys.path.insert(0, str(Path(__file__).parent))
import dedup  # noqa: E402

FAILURES: list[str] = []


def check(name: str, cond: bool, detail: str = "") -> None:
    if cond:
        print("  ok   %s" % name)
    else:
        print("  FAIL %s %s" % (name, detail))
        FAILURES.append(name)


def make_index() -> dedup.DedupIndex:
    idx = dedup.DedupIndex()
    idx.add(dedup.CorpusEntry.build(
        id="montaigne-que-sais-je", text="Que sais-je ?", corpus="official-index",
        work="Essais", lang="fr", author="Montaigne"))
    idx.add(dedup.CorpusEntry.build(
        id="seneque-tempus", text="Le temps fuit.", corpus="official-index",
        work="Lettres à Lucilius", lang="fr", author="Sénèque",
        source="Lettres à Lucilius, 1, 3"))
    idx.add(dedup.CorpusEntry.build(
        id="yoda-fear", text="La peur est le chemin vers le côté obscur.",
        original="Fear is the path to the dark side.", corpus="official-index",
        work="Star Wars", lang="en", character="Yoda"))
    idx.add(dedup.CorpusEntry.build(
        id="got-winter", text="L'hiver approche.", original="Winter is coming.",
        corpus="official-index",
        work="Game of Thrones", lang="en", character="Eddard Stark"))
    return idx


def test_normalisation() -> None:
    print("normalisation")
    check("accents et casse", dedup.normalize("Ésaïe 6:8") == "esaie 6 8")
    check("typographie", dedup.normalize("« L’amour »") == "l amour")
    check("tirets", dedup.normalize("a—b") == "a b")
    check("espaces", dedup.normalize("  a   b\n") == "a b")


def test_identiques() -> None:
    print("doublons stricts")
    idx = make_index()
    d = idx.decide({"id": "x1", "t": "Que sais-je ?"})
    check("identique après normalisation", d.verdict == dedup.DUPLICATE, d.verdict)
    d = idx.decide({"id": "x2", "t": "que sais je"})
    check("ponctuation différente", d.verdict == dedup.DUPLICATE, d.verdict)
    d = idx.decide({"id": "x3", "t": "QUE SAIS-JE ?"})
    check("casse différente", d.verdict == dedup.DUPLICATE, d.verdict)


def test_variantes() -> None:
    print("variantes")
    idx = make_index()
    d = idx.decide({"id": "v1", "t": "Que sais-je."})
    check("ponctuation finale", d.verdict == dedup.DUPLICATE, d.verdict)
    d = idx.decide({"id": "v2", "t": "Le temps fuit !"})
    check("ponctuation exclamative", d.verdict == dedup.DUPLICATE, d.verdict)


def test_nouvelles() -> None:
    print("nouvelles")
    idx = make_index()
    d = idx.decide({"id": "n1", "t": "Le café est un petit déjeuner qui ne connaît pas de midi."})
    check("texte inédit", d.verdict == dedup.NEW, d.verdict)
    d = idx.decide({"id": "n2", "t": "Winter is coming!"})
    check("même texte ponctuation notable", d.verdict == dedup.DUPLICATE, d.verdict)


def test_traduction() -> None:
    print("traductions")
    idx = make_index()
    d = idx.decide({"id": "t1", "t": "La peur est le chemin vers le côté obscur.",
                    "o": "Fear is the path to the dark side.", "l": "en",
                    "c": "Yoda", "w": {"title": "Star Wars"}})
    check("traduction repérée", d.verdict == dedup.REVIEW_REQUIRED, d.verdict)
    check("motif explicite", "traduction" in d.reason, d.reason)


def test_amelioration_documentaire() -> None:
    print("amélioration documentaire")
    idx = make_index()
    d = idx.decide({"id": "m1", "t": "Le temps passe et fuit sans cesse.",
                    "l": "fr", "a": "Sénèque", "w": {"title": "Lettres à Lucilius"},
                    "src": "Lettres à Lucilius, 1, 3"})
    check("même œuvre et auteur", d.verdict == dedup.DOCUMENTARY_IMPROVEMENT, d.verdict)


def test_revue() -> None:
    print("revue requise")
    idx = make_index()
    d = idx.decide({"id": "r1", "t": "Le temps fuit et ne revient jamais."})
    check("reformulation proche", d.verdict == dedup.REVIEW_REQUIRED, d.verdict)


def test_serialisation() -> None:
    print("sérialisation")
    idx = make_index()
    with tempfile.TemporaryDirectory() as tmp:
        p = Path(tmp) / "index.json"
        idx.save(p)
        idx2 = dedup.DedupIndex.load(p)
        check("aller-retour", len(idx2.entries) == len(idx.entries))
        d = idx2.decide({"id": "z", "t": "Que sais-je ?"})
        check("index rechargé opérationnel", d.verdict == dedup.DUPLICATE, d.verdict)


def test_performance() -> None:
    print("performance (5000 fiches)")
    import time
    idx = dedup.DedupIndex()
    base = "La phrase numéro %d contient une idée qui mérite d'être retenue par le lecteur."
    t0 = time.time()
    for i in range(5000):
        idx.add(dedup.CorpusEntry.build(id="e%d" % i, text=base % i, corpus="perf"))
    t1 = time.time()
    probes = [base % i for i in range(0, 5000, 50)]
    t2 = time.time()
    for p in probes:
        idx.decide({"id": "p", "t": p})
    t3 = time.time()
    print("   construction %.2fs, %d décisions en %.2fs" % (t1 - t0, len(probes), t3 - t2))
    check("construction sous 20s", (t1 - t0) < 20)
    check("décision moyenne sous 20ms", ((t3 - t2) / max(1, len(probes))) < 0.02)


def main() -> int:
    for fn in (test_normalisation, test_identiques, test_variantes, test_nouvelles,
               test_traduction, test_amelioration_documentaire, test_revue,
               test_serialisation, test_performance):
        fn()
    print()
    if FAILURES:
        print("ÉCHEC : %d test(s) en échec : %s" % (len(FAILURES), ", ".join(FAILURES)))
        return 1
    print("Tous les tests passent.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
