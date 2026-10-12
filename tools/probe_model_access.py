#!/usr/bin/env python3
"""Mesure ce qu'une requete ANONYME obtient reellement des fichiers de modeles.

Pourquoi cet outil existe
-------------------------
La beta 0.40.0, installee sur l'appareil, rend un refus **HTTP 401** au telechargement du
modele. Un 401 sur un depot d'apparence publique ne designe pas une panne : il designe une
porte d'autorisation. La difference change le produit — pas une ligne de code — et elle ne
peut pas etre tranchee depuis l'environnement de developpement, dont la politique d'egress
exclut `huggingface.co`.

Cet outil ne tourne donc que dans un runner CI. Il ne suppose rien et ne verifie pas une
hypothese : il DECOUVRE. Il demande a l'organisation ce qu'elle publie aujourd'hui, releve
quels depots sont `gated`, puis va chercher les premiers octets des poids pour distinguer un
vrai telechargement d'une page de connexion rendue avec un code 200.

Ce qu'il refuse de faire
------------------------
Employer un jeton. Le produit doit installer son modele sans compte utilisateur ni jeton
personnel : mesurer avec un jeton repondrait a une autre question que celle posee.
"""

from __future__ import annotations

import json
import sys
import urllib.error
import urllib.request

API = "https://huggingface.co/api"
ORG = "litert-community"

#: Les quatre entrees installables du catalogue de l'application, telles qu'elles y figurent.
CATALOGUE = [
    ("gemma4-e4b-it", "litert-community/gemma-4-E4B-it-litert-lm", "gemma-4-E4B-it.litertlm"),
    ("gemma4-e2b-it", "litert-community/gemma-4-E2B-it-litert-lm", "gemma-4-E2B-it-gpu.litertlm"),
    ("gemma3-1b-it", "litert-community/Gemma3-1B-IT",
     "Gemma3-1B-IT_multi-prefill-seq_q4_ekv4096.litertlm"),
    ("qwen3-0-6b", "litert-community/Qwen3-0.6B", "qwen3_0.6b_q4_block32_ekv1280.litertlm"),
]

TIMEOUT = 30


def fetch(url: str, *, head: bool = False, first_bytes: int = 0) -> dict:
    """Rend un compte rendu de la requete, sans jamais lever."""
    req = urllib.request.Request(url, method="HEAD" if head else "GET")
    req.add_header("User-Agent", "programme-sport-probe/1 (+diagnostic, anonyme)")
    if first_bytes:
        req.add_header("Range", f"bytes=0-{first_bytes - 1}")
    out = {"url": url, "status": None, "error": None, "headers": {}, "body": b""}
    try:
        with urllib.request.urlopen(req, timeout=TIMEOUT) as resp:
            out["status"] = resp.status
            out["headers"] = {k.lower(): v for k, v in resp.headers.items()}
            if not head:
                out["body"] = resp.read(first_bytes or 2_000_000)
    except urllib.error.HTTPError as e:
        out["status"] = e.code
        out["headers"] = {k.lower(): v for k, v in (e.headers or {}).items()}
        try:
            out["body"] = e.read(4096)
        except Exception:
            pass
    except Exception as e:  # DNS, TLS, delai : le dire au lieu de le masquer
        out["error"] = f"{type(e).__name__}: {e}"
    return out


def as_json(r: dict):
    try:
        return json.loads(r["body"].decode("utf-8", "replace"))
    except Exception:
        return None


def verdict_poids(r: dict) -> str:
    """Un 200 ne suffit pas : il faut que le corps soit des poids, pas une page."""
    if r["error"]:
        return f"INJOIGNABLE ({r['error']})"
    s, h, b = r["status"], r["headers"], r["body"]
    ctype = h.get("content-type", "?")
    if s == 401:
        return "401 — AUTORISATION REQUISE (compte + acceptation de licence)"
    if s == 403:
        return "403 — INTERDIT (licence non acceptee, ou region)"
    if s == 404:
        return "404 — fichier ABSENT sous ce nom"
    if s in (200, 206):
        if "text/html" in ctype:
            return f"{s} mais HTML — page, PAS des poids (content-type {ctype})"
        taille = h.get("content-range") or h.get("content-length") or "?"
        magic = b[:8].hex() if b else ""
        lisible = b[:16].decode("ascii", "replace").replace("\x00", ".")
        return f"{s} TELECHARGEABLE — taille {taille}, type {ctype}, debut {magic} « {lisible} »"
    return f"{s} — inattendu (content-type {ctype})"


def section(titre: str):
    print()
    print("=" * 78)
    print(titre)
    print("=" * 78)


def main() -> int:
    section(f"1. Ce que l'organisation {ORG} publie AUJOURD'HUI")
    r = fetch(f"{API}/models?author={ORG}&limit=200&full=false")
    modeles = as_json(r) or []
    if not isinstance(modeles, list) or not modeles:
        print(f"  Liste illisible : status={r['status']} error={r['error']}")
        modeles = []
    else:
        libres, fermes = [], []
        for m in modeles:
            mid = m.get("id", "?")
            gated = m.get("gated", False)
            (fermes if gated else libres).append((mid, gated))
        print(f"  {len(modeles)} modeles publies.")
        print(f"\n  SOUS AUTORISATION ({len(fermes)}) — inutilisables sans compte :")
        for mid, g in sorted(fermes):
            print(f"    - {mid}   (gated={g})")
        print(f"\n  LIBRES ({len(libres)}) :")
        for mid, _ in sorted(libres):
            print(f"    - {mid}")

    section("2. Les quatre entrees du catalogue de l'application, une par une")
    for ident, repo, fichier in CATALOGUE:
        print(f"\n--- {ident}  ({repo})")
        meta = fetch(f"{API}/models/{repo}")
        j = as_json(meta)
        if meta["status"] != 200 or j is None:
            print(f"  page du depot        : {meta['status']} {meta['error'] or ''}")
        else:
            print(f"  page du depot        : 200, gated={j.get('gated', False)}, "
                  f"prive={j.get('private')}, licence={(j.get('cardData') or {}).get('license')}")
            noms = [s.get("rfilename", "") for s in (j.get("siblings") or [])]
            litertlm = sorted(n for n in noms if n.endswith(".litertlm"))
            autres = sorted(n for n in noms if n.endswith((".task", ".tflite", ".gguf")))
            print(f"  fichier declare la ? : {'OUI' if fichier in noms else 'NON'}  ({fichier})")
            if litertlm:
                print("  .litertlm presents   :")
                for n in litertlm:
                    print(f"      {n}")
            if autres:
                print(f"  autres formats       : {', '.join(autres[:6])}")
        poids = fetch(f"https://huggingface.co/{repo}/resolve/main/{fichier}", first_bytes=1024)
        print(f"  POIDS (anonyme)      : {verdict_poids(poids)}")

    section("3. Inventaire des candidats LIBRES portant un .litertlm, classes par taille")
    print("  Un depot libre ne sert que si ses POIDS descendent, et la taille decide de ce qui")
    print("  est installable sur un telephone. On mesure les deux.")
    lignes = []
    for m in sorted(modeles, key=lambda x: x.get("id", "")):
        if m.get("gated"):
            continue
        repo = m.get("id", "")
        j = as_json(fetch(f"{API}/models/{repo}"))
        if not j:
            continue
        licence = (j.get("cardData") or {}).get("license")
        # `?blobs=true` donne les tailles sans telecharger.
        jb = as_json(fetch(f"{API}/models/{repo}?blobs=true")) or j
        tailles = {}
        for s in (jb.get("siblings") or []):
            n = s.get("rfilename", "")
            if n.endswith(".litertlm"):
                tailles[n] = s.get("size") or 0
        if not tailles:
            continue
        # Le plus petit fichier generaliste : on ecarte les variantes materielles, qui ne
        # tournent que sur un SoC precis et transformeraient le catalogue en devinette.
        def generaliste(n: str) -> bool:
            bas = n.lower()
            return not any(k in bas for k in (
                "qualcomm", "mediatek", "mt69", "sm8", "tensor_g", "intel_", "_web", "-web",
                "qcs", "_gpu", "gpu_opt",
            ))
        gen = {n: s for n, s in tailles.items() if generaliste(n)} or tailles
        cible = min(gen, key=lambda n: gen[n] or 1 << 62)
        lignes.append((gen[cible] or 0, repo, cible, licence, len(tailles)))

    lignes.sort()
    print(f"\n  {len(lignes)} depots libres avec .litertlm. Du plus petit au plus gros :\n")
    for taille, repo, cible, licence, nb in lignes:
        mo = taille / 1_000_000 if taille else 0
        print(f"  {mo:9.0f} Mo  {repo:46s} {str(licence):14s} ({nb} fichiers)")
        print(f"             -> {cible}")

    section("4. Les poids des cinq plus petits descendent-ils vraiment ?")
    for taille, repo, cible, licence, _ in lignes[:5]:
        poids = fetch(f"https://huggingface.co/{repo}/resolve/main/{cible}", first_bytes=512)
        print(f"\n  {repo} / {cible}")
        print(f"    {verdict_poids(poids)}")

    section("5. Peut-on EXECUTER un .litertlm hors Android ? (binaires LiteRT-LM)")
    print("  Si un binaire Linux existe, le modele peut etre reellement execute en CI avec les")
    print("  instructions de production — ce qui n'est pas une mesure du Galaxy, mais c'est une")
    print("  mesure, au lieu d'une fiche produit.")
    rel = as_json(fetch("https://api.github.com/repos/google-ai-edge/LiteRT-LM/releases?per_page=4"))
    if not isinstance(rel, list):
        print(f"  Liste des versions illisible : {rel}")
    else:
        for r in rel:
            print(f"\n  == {r.get('tag_name')}  ({r.get('published_at')})")
            for a in r.get("assets", []):
                nom = a.get("name", "")
                marque = "  <== LINUX" if "linux" in nom.lower() else ""
                print(f"     {nom:52s} {a.get('size', 0):>12d}{marque}")

    section("6. Tailles EXACTES des fichiers que le catalogue va declarer")
    print("  `approximateBytes` sert au controle d'espace disque avant telechargement et guide le")
    print("  choix de fichier. Une valeur inventee ferait refuser une installation possible, ou")
    print("  accepter une impossible. On lit donc la taille reelle, fichier par fichier.")
    A_DECLARER = [
        ("litert-community/gemma-4-E2B-it-litert-lm", "gemma-4-E2B-it.litertlm"),
        ("litert-community/gemma-4-E4B-it-litert-lm", "gemma-4-E4B-it.litertlm"),
        ("litert-community/Qwen3-0.6B", "Qwen3-0.6B.litertlm"),
        ("litert-community/Qwen3-0.6B", "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"),
        ("litert-community/MiniCPM5-2B", "MiniCPM5-2B_int4.litertlm"),
        ("litert-community/Ministral-3-3B-Instruct-2512",
         "Ministral-3-3B-Instruct-2512_q4_block32_ekv4096.litertlm"),
        ("litert-community/Qwen2-1.5B-Instruct", "Qwen2_1.5B_Instruct.litertlm"),
    ]
    for repo, fichier in A_DECLARER:
        r = fetch(f"https://huggingface.co/{repo}/resolve/main/{fichier}", first_bytes=256)
        cr = r["headers"].get("content-range", "")
        total = cr.split("/")[-1] if "/" in cr else r["headers"].get("content-length", "?")
        etat = "OK " if r["status"] in (200, 206) else f"{r['status']}"
        print(f"  [{etat}] {total:>14} octets  {repo}/{fichier}")

    section("7. Le depot publie-t-il une empreinte exploitable AUTOMATIQUEMENT ?")
    print("  L'application demande aujourd'hui a la personne de comparer 64 caracteres")
    print("  hexadecimaux a ceux d'une page web, sur un telephone. Ce n'est pas une verification,")
    print("  c'est une signature en blanc. Si l'API publie l'empreinte du fichier, le controle")
    print("  devient automatique. On regarde ce qu'elle rend reellement.")
    for repo, fichier in A_DECLARER[:4]:
        j = as_json(fetch(f"{API}/models/{repo}?blobs=true"))
        trouve = None
        for s in ((j or {}).get("siblings") or []):
            if s.get("rfilename") == fichier:
                trouve = s
                break
        print(f"\n  {repo}/{fichier}")
        if not trouve:
            print("    fichier absent de la liste")
            continue
        print(f"    cles rendues : {sorted(trouve.keys())}")
        lfs = trouve.get("lfs") or {}
        if lfs:
            print(f"    lfs : {sorted(lfs.keys())}")
            oid = lfs.get("oid") or lfs.get("sha256")
            print(f"    oid : {oid}")
            print(f"    taille lfs : {lfs.get('size')}")
        else:
            print("    aucun bloc lfs : pas d'empreinte publiee par cette voie")

    section("Lecture")
    print("  Un 401 ou 403 sur les poids = le produit NE PEUT PAS installer ce modele sans")
    print("  compte utilisateur. Ce n'est pas un defaut de code : c'est un mauvais choix de")
    print("  catalogue, et il doit etre corrige dans le catalogue.")
    print("  Un 200 avec content-type text/html = une page, pas des poids. Ne jamais compter")
    print("  un tel 200 comme un telechargement possible.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
