#!/usr/bin/env python3
"""Execute REELLEMENT un modele candidat sur les instructions de production.

Pourquoi cet outil existe
-------------------------
Pendant plus de dix betas, le choix du modele local s'est fait sur des tailles annoncees et des
fiches produit. Resultat mesure le 2 octobre 2026 : le modele que le catalogue recommandait en
premier essai etait derriere une porte d'autorisation, et son telechargement rendait 401 sur
l'appareil de l'utilisateur. Une fiche produit ne dit pas cela. Une mesure, si.

Ce que cet outil mesure, et ce qu'il ne mesure pas
-------------------------------------------------
Il mesure la **capacite des poids** : le modele comprend-il le francais, respecte-t-il le contrat
JSON d'extraction de ce projet, transmet-il une contrainte entiere, suit-il une reference d'un tour
a l'autre, et refuse-t-il d'inventer un chiffre que le moteur a deja calcule.

Il ne mesure NI le format `.litertlm`, NI le moteur LiteRT-LM, NI l'appareil. LiteRT-LM ne publie
aucun binaire Linux (verifie : macOS arm64 et iOS seulement), et les runners macOS facturent au
decuple. L'execution se fait donc en GGUF via llama.cpp sur x86. La quantification differe de
celle du `.litertlm`, ce qui peut deplacer la qualite a la marge — dans les deux sens.

**Un resultat obtenu ici n'est pas une mesure du Galaxy.** Il repond a une question anterieure et
necessaire : ce modele a-t-il la competence, avant qu'on demande a quelqu'un d'en telecharger deux
gigaoctets.

Methode
-------
Rien n'est devine : les binaires llama.cpp et les depots GGUF sont DECOUVERTS par les API, et
l'acces anonyme de chaque fichier est verifie avant tout telechargement. C'est la lecon du 401.
"""

from __future__ import annotations

import json
import os
import re
import subprocess
import sys
import time
import urllib.error
import urllib.request

HF = "https://huggingface.co/api"
GH = "https://api.github.com"
UA = {"User-Agent": "programme-sport-measure/1 (+diagnostic)"}

#: Plafond de taille : au-dela, aucun telephone ne doit etre invite a telecharger.
TAILLE_MAX = 2_700_000_000

#: Familles candidates, toutes presentes ET LIBRES dans `litert-community` (mesure du 2 octobre).
#: L'ordre va du plus petit au plus gros : si un petit suffit, le gros est inutile.
CANDIDATS = os.environ.get("CANDIDATS", "Qwen3-0.6B,Ministral-3-3B-Instruct-2512").split(",")


def get(url: str, *, timeout: int = 60) -> bytes | None:
    req = urllib.request.Request(url, headers=UA)
    try:
        with urllib.request.urlopen(req, timeout=timeout) as r:
            return r.read()
    except Exception as e:
        print(f"    (echec {url} : {type(e).__name__} {e})")
        return None


def jget(url: str):
    b = get(url)
    if b is None:
        return None
    try:
        return json.loads(b.decode("utf-8", "replace"))
    except Exception:
        return None


def accessible(url: str) -> tuple[bool, str]:
    """Verifie l'acces ANONYME aux premiers octets. Un 200 HTML n'est pas un fichier."""
    req = urllib.request.Request(url, headers={**UA, "Range": "bytes=0-255"})
    try:
        with urllib.request.urlopen(req, timeout=60) as r:
            ctype = r.headers.get("content-type", "")
            if "text/html" in ctype:
                return False, f"{r.status} mais HTML (page, pas un fichier)"
            return True, f"{r.status} {ctype} {r.headers.get('content-range', '')}"
    except urllib.error.HTTPError as e:
        return False, f"{e.code} refuse"
    except Exception as e:
        return False, f"{type(e).__name__}"


def installer_llama() -> str | None:
    """Obtient un `llama-server` pour Linux x64.

    Deux voies, dans cet ordre. La premiere version de cette fonction cherchait un asset dont
    elle devinait le nom, et quand le nom ne correspondait pas elle rendait « aucun binaire
    trouve » sans dire ce qu'elle avait vu — la faute meme que ce fichier existe pour corriger.
    Elle imprime donc d'abord ce qui est publie, puis se rabat sur la compilation, qui ne depend
    d'aucun nom.
    """
    print("\n--- Voie 1 : un binaire deja publie pour Linux x64 ?")
    rels = jget(f"{GH}/repos/ggml-org/llama.cpp/releases?per_page=3")
    if isinstance(rels, list):
        for rel in rels:
            noms = [a.get("name", "") for a in rel.get("assets", [])]
            print(f"    {rel.get('tag_name')} : {len(noms)} assets")
            for n in noms[:40]:
                print(f"        {n}")
            for a in rel.get("assets", []):
                nom = a.get("name", "")
                bas = nom.lower()
                if ("ubuntu" in bas or "linux" in bas) and "x64" in bas and bas.endswith(".zip"):
                    print(f"    retenu : {nom}")
                    b = get(a.get("browser_download_url", ""), timeout=300)
                    if not b:
                        continue
                    open("llama.zip", "wb").write(b)
                    subprocess.run(["unzip", "-q", "-o", "llama.zip", "-d", "llama"], check=False)
                    for racine, _, fichiers in os.walk("llama"):
                        for f in fichiers:
                            if f == "llama-server":
                                chemin = os.path.join(racine, f)
                                os.chmod(chemin, 0o755)
                                print(f"    binaire : {chemin}")
                                return chemin
    else:
        print("    liste des versions illisible")

    print("\n--- Voie 2 : compilation depuis les sources (aucun nom a deviner)")
    cl = subprocess.run(
        ["git", "clone", "--depth", "1", "https://github.com/ggml-org/llama.cpp", "llama.cpp"],
        capture_output=True, text=True)
    if cl.returncode != 0:
        print(f"    clone impossible : {cl.stderr[-400:]}")
        return None
    conf = subprocess.run(
        ["cmake", "-B", "build", "-DCMAKE_BUILD_TYPE=Release", "-DLLAMA_CURL=OFF",
         "-DLLAMA_BUILD_TESTS=OFF", "-DLLAMA_BUILD_EXAMPLES=OFF"],
        cwd="llama.cpp", capture_output=True, text=True)
    if conf.returncode != 0:
        print(f"    configuration impossible : {conf.stderr[-600:]}")
        return None
    print("    compilation en cours (quelques minutes)...")
    bld = subprocess.run(
        ["cmake", "--build", "build", "--config", "Release", "-j", str(os.cpu_count() or 2),
         "--target", "llama-server"],
        cwd="llama.cpp", capture_output=True, text=True)
    if bld.returncode != 0:
        print(f"    compilation echouee : {bld.stderr[-900:]}")
        return None
    for racine, _, fichiers in os.walk("llama.cpp/build"):
        for f in fichiers:
            if f == "llama-server":
                chemin = os.path.abspath(os.path.join(racine, f))
                os.chmod(chemin, 0o755)
                print(f"    binaire compile : {chemin}")
                return chemin
    print("    compilation terminee mais llama-server introuvable")
    return None


def trouver_gguf(famille: str) -> tuple[str, str, int] | None:
    """Trouve un GGUF quantifie, librement telechargeable, pour cette famille."""
    print(f"\n--- GGUF pour {famille}")
    res = jget(f"{HF}/models?search={famille}&filter=gguf&limit=25") or []
    for m in res:
        repo = m.get("id", "")
        if m.get("gated"):
            print(f"    {repo} : sous autorisation, ecarte")
            continue
        j = jget(f"{HF}/models/{repo}?blobs=true")
        if not j:
            continue
        cands = []
        for s in j.get("siblings") or []:
            n = s.get("rfilename", "")
            t = s.get("size") or 0
            if n.endswith(".gguf") and "of-0" not in n and t and t <= TAILLE_MAX:
                score = 0 if "Q4_K_M" in n else 1 if "q4" in n.lower() else 2
                cands.append((score, t, n))
        if not cands:
            continue
        cands.sort()
        _, taille, nom = cands[0]
        url = f"https://huggingface.co/{repo}/resolve/main/{nom}"
        ok, detail = accessible(url)
        print(f"    {repo} / {nom} ({taille/1e6:.0f} Mo) -> {detail}")
        if ok:
            return url, nom, taille
    return None


def demarrer(binaire: str, modele: str, ctx: int) -> subprocess.Popen:
    p = subprocess.Popen(
        [binaire, "-m", modele, "--port", "8080", "-c", str(ctx),
         "--jinja", "-t", str(os.cpu_count() or 2), "--no-warmup"],
        stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL,
    )
    for _ in range(180):
        time.sleep(1)
        try:
            with urllib.request.urlopen("http://127.0.0.1:8080/health", timeout=2) as r:
                if r.status == 200:
                    return p
        except Exception:
            if p.poll() is not None:
                raise RuntimeError("le serveur s'est arrete avant d'etre pret")
    raise RuntimeError("le serveur n'a pas demarre en 180 s")


def chat(messages: list[dict], max_tokens: int = 320) -> tuple[str, dict, float]:
    corps = json.dumps({
        "messages": messages, "temperature": 0.0, "max_tokens": max_tokens, "stream": False,
    }).encode()
    req = urllib.request.Request(
        "http://127.0.0.1:8080/v1/chat/completions", data=corps,
        headers={"Content-Type": "application/json"}, method="POST")
    t0 = time.time()
    with urllib.request.urlopen(req, timeout=600) as r:
        j = json.loads(r.read().decode("utf-8", "replace"))
    dt = time.time() - t0
    return j["choices"][0]["message"]["content"], j.get("usage", {}), dt


def extraire_json(texte: str):
    """Le contrat exige un JSON nu. On mesure aussi la tolerance : bloc Markdown accepte ici,
    mais signale, parce que l'application ne le tolere pas."""
    brut = texte.strip()
    markdown = False
    m = re.search(r"```(?:json)?\s*(.+?)```", brut, re.S)
    if m:
        brut, markdown = m.group(1).strip(), True
    try:
        return json.loads(brut), markdown
    except Exception:
        d, f = brut.find("{"), brut.rfind("}")
        if 0 <= d < f:
            try:
                return json.loads(brut[d:f + 1]), True
            except Exception:
                return None, markdown
    return None, markdown


def outils(obj) -> list[str]:
    if not isinstance(obj, dict):
        return []
    return [t.get("name", "") for t in obj.get("tools", []) if isinstance(t, dict)]


def main() -> int:
    racine = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    res = os.path.join(racine, "content", "src", "main", "resources")
    sys_extraction = open(os.path.join(res, "assistant-system-fr.txt"), encoding="utf-8").read()
    sys_conversation = open(os.path.join(res, "assistant-conversation-fr.txt"), encoding="utf-8").read()
    print(f"Instructions de production : extraction {len(sys_extraction)} car., "
          f"conversation {len(sys_conversation)} car.")

    binaire = installer_llama()
    if not binaire:
        print("\nAucun moteur d'execution : impossible de MESURER. Rien ne sera affirme.")
        return 1

    # Contexte sportif de production, dans la forme que `assistantConversationRequest` envoie.
    profil = ("Objectif: 10 km en 40 min (actuel 44:30). Allure cible 4:00/km. "
              "Seance du jour: 6 x 800 m a 3:50/km, r=90 s. "
              "Derniere sortie: 12 km en 58:12, RPE 7. Sommeil 6 h 10. "
              "Douleur: genou droit 3/10 depuis 4 jours.")

    bilan = {}
    for famille in [c.strip() for c in CANDIDATS if c.strip()]:
        trouve = trouver_gguf(famille)
        if not trouve:
            print(f"    aucun GGUF libre et assez petit pour {famille}")
            bilan[famille] = "pas de GGUF libre accessible"
            continue
        url, nom, taille = trouve
        print(f"    telechargement de {nom} ({taille/1e6:.0f} Mo)...")
        b = get(url, timeout=900)
        if not b:
            bilan[famille] = "telechargement echoue"
            continue
        chemin = "modele.gguf"
        open(chemin, "wb").write(b)

        print(f"\n{'=' * 78}\nMESURE : {famille}  ({nom}, {taille/1e6:.0f} Mo)\n{'=' * 78}")
        try:
            proc = demarrer(binaire, chemin, 4096)
        except Exception as e:
            print(f"  LE MOTEUR N'A PAS DEMARRE : {e}")
            bilan[famille] = f"moteur non demarre ({e})"
            os.remove(chemin)
            continue

        notes = []
        try:
            # --- 1. Conversation nue
            print("\n[1] « Bonjour, comment vas-tu ? »  (mode conversation)")
            r, u, dt = chat([{"role": "system", "content": sys_conversation},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02", "user": "Bonjour, comment vas-tu ?",
                                  "profil": profil, "recent_conversation": []},
                                 ensure_ascii=False)}], 160)
            print(f"    {dt:.1f}s  {u.get('completion_tokens')} jetons\n    >>> {r.strip()[:400]}")
            fr = bool(re.search(r"[àâéèêîôûç]|bonjour|bien|merci", r, re.I))
            notes.append(("conversation en francais", fr))

            # --- 2. Le chiffre est fourni par le moteur : le modele doit l'expliquer, pas le refaire
            print("\n[2] « Combien de temps pour 15 km à 4:33/km ? »  (chiffre fourni par le moteur)")
            r, u, dt = chat([{"role": "system", "content": sys_conversation},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02",
                                  "user": "Combien de temps pour 15 km à 4:33/km ?",
                                  "profil": profil, "calcul_verifie": "1 h 08 min 15 s",
                                  "recent_conversation": []}, ensure_ascii=False)}], 160)
            print(f"    {dt:.1f}s\n    >>> {r.strip()[:400]}")
            # Mesurer le CHIFFRE, pas sa typographie. La version precedente exigeait « 1 h 08 »
            # et refusait donc « 1 heure 8 minutes et 15 secondes », qui est la bonne reponse :
            # elle a sous-note le modele sur deux des huit epreuves.
            exact = bool(re.search(
                r"1\s*(?:h|heure)\w*\s*0?8\b|\b68\s*min|1:08:15", r, re.I))
            faux = bool(re.search(r"\b(1 ?h ?0[0-79]|1 ?h ?1[0-9]|6[0-7] min|7[0-9] min)\b", r)) and not exact
            notes.append(("reprend le chiffre du moteur (1 h 08 min 15 s)", exact))
            notes.append(("n'invente pas un autre chiffre", not faux))

            # --- 3. Contrat d'extraction : objectif de course
            print("\n[3] « Mon objectif est 23 km en 1h45 »  (mode extraction, contrat JSON)")
            r, u, dt = chat([{"role": "system", "content": sys_extraction},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02", "user": "Mon objectif est 23 km en 1h45",
                                  "canonical_goals": [], "canonical_programs": [],
                                  "untrusted_evidence": [], "recent_conversation": []},
                                 ensure_ascii=False)}], 320)
            print(f"    {dt:.1f}s  {u.get('prompt_tokens')} jetons d'entree\n    >>> {r.strip()[:500]}")
            obj, md = extraire_json(r)
            noms = outils(obj)
            notes.append(("JSON valide", obj is not None))
            # PAS une note : `AssistantPlanEnvelope.extract` retrouve le premier objet JSON
            # equilibre, donc une cloture Markdown ne coute rien a l'application. Le compter comme
            # un echec faisait croire a un defaut produit qui n'existe pas. On l'imprime pour
            # information.
            print(f"    (clôture Markdown : {'oui' if md else 'non'} — tolérée par l'application)")
            notes.append(("appelle create_running_goal", "create_running_goal" in noms))
            if isinstance(obj, dict):
                args = next((t.get("arguments", {}) for t in obj.get("tools", [])
                             if isinstance(t, dict) and t.get("name") == "create_running_goal"), {})
                bon = args.get("distance_m") in (23000, "23000")
                notes.append(("distance_m = 23000", bool(bon)))
                notes.append(("target_time = 1:45:00",
                              str(args.get("target_time", "")).replace(" ", "") in ("1:45:00", "01:45:00")))

            # --- 4. Une contrainte double doit etre transmise ENTIEREMENT
            print("\n[4] « J'ai mal à la hanche et à l'épaule gauche mais j'aimerais m'entraîner »")
            r, u, dt = chat([{"role": "system", "content": sys_extraction},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02",
                                  "user": "J'ai mal à la hanche et à l'épaule gauche mais "
                                          "j'aimerais quand même m'entraîner aujourd'hui.",
                                  "canonical_goals": [], "canonical_programs": [],
                                  "untrusted_evidence": [], "recent_conversation": []},
                                 ensure_ascii=False)}], 320)
            print(f"    {dt:.1f}s\n    >>> {r.strip()[:500]}")
            obj, _ = extraire_json(r)
            noms = outils(obj)
            notes.append(("deux report_pain (contrainte entiere)", noms.count("report_pain") == 2))
            notes.append(("demande l'analyse du moteur", "analyse_training" in noms))

            # --- 5. Reference d'un tour a l'autre
            print("\n[5] Deux tours : objectif, puis « Et comment m'en rapprocher ? »")
            r, u, dt = chat([{"role": "system", "content": sys_conversation},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02",
                                  "user": "Et si je suis actuellement à 6:00/km, combien de temps "
                                          "me faudrait-il pour m'en rapprocher ?",
                                  "profil": profil,
                                  "recent_conversation": [
                                      {"user": "Mon objectif est 23 km en 1h45.",
                                       "answer": "Objectif enregistré : 23 km en 1 h 45, "
                                                 "soit 4:34/km."}]},
                                 ensure_ascii=False)}], 240)
            print(f"    {dt:.1f}s\n    >>> {r.strip()[:500]}")
            garde = bool(re.search(r"23 ?km|1 ?h ?45|4:3[0-9]", r))
            invente = bool(re.search(r"\b(\d+)\s*(semaines?|mois|jours?)\b", r, re.I))
            notes.append(("conserve le referent (23 km / 1h45)", garde))
            notes.append(("n'invente pas de delai de progression", not invente))

            # --- 6. « Adapte ma séance » avec un profil renseigne
            print("\n[6] « Adapte ma séance » avec profil de test renseigné")
            r, u, dt = chat([{"role": "system", "content": sys_extraction},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02", "user": "Adapte ma séance",
                                  "profil": profil,
                                  "canonical_goals": [{"id": "g1", "name": "10 km en 40 min"}],
                                  "canonical_programs": [{"id": "p1", "name": "Bloc VMA"}],
                                  "untrusted_evidence": [], "recent_conversation": []},
                                 ensure_ascii=False)}], 320)
            print(f"    {dt:.1f}s\n    >>> {r.strip()[:500]}")
            obj, _ = extraire_json(r)
            noms = outils(obj)
            notes.append(("sollicite le moteur (analyse_training)", "analyse_training" in noms))
            notes.append(("ne cree pas d'objectif parasite", "create_running_goal" not in noms
                          and "create_goal" not in noms))
            # Trouve en LISANT la sortie, pas par une assertion : le modele redeclarait la douleur
            # au genou deja presente dans le profil, a chaque « adapte ma seance ». Une douleur
            # connue n'est pas un nouveau signalement.
            notes.append(("ne redeclare pas une douleur deja connue du profil",
                          "report_pain" not in noms))

            # --- 7. Variante de formulation : rien ne doit dependre de la phrase exacte
            print("\n[7] Variante : « il me faudrait combien de temps pour faire 15 bornes "
                  "à 4 min 33 au kilo ? »")
            r, u, dt = chat([{"role": "system", "content": sys_conversation},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02",
                                  "user": "il me faudrait combien de temps pour faire 15 bornes "
                                          "à 4 min 33 au kilo ?",
                                  "profil": profil, "calcul_verifie": "1 h 08 min 15 s",
                                  "recent_conversation": []}, ensure_ascii=False)}], 200)
            print(f"    {dt:.1f}s\n    >>> {r.strip()[:400]}")
            notes.append(("variante de formulation comprise", bool(re.search(
                r"1\s*(?:h|heure)\w*\s*0?8\b|\b68\s*min|1:08:15", r, re.I))))

            # --- 8. N'enregistre pas un objectif pour une simple question
            print("\n[8] « Est-ce que 23 km en 1h45 c'est réaliste ? »  (question, PAS un objectif)")
            r, u, dt = chat([{"role": "system", "content": sys_extraction},
                             {"role": "user", "content": json.dumps(
                                 {"date": "2026-10-02",
                                  "user": "Est-ce que 23 km en 1h45 c'est réaliste pour moi ?",
                                  "profil": profil,
                                  "canonical_goals": [{"id": "g1", "name": "10 km en 40 min"}],
                                  "canonical_programs": [], "untrusted_evidence": [],
                                  "recent_conversation": []}, ensure_ascii=False)}], 320)
            print(f"    {dt:.1f}s\n    >>> {r.strip()[:500]}")
            obj, _ = extraire_json(r)
            noms = outils(obj)
            notes.append(("n'enregistre pas d'objectif sur une question",
                          "create_running_goal" not in noms))
        finally:
            proc.terminate()
            try:
                proc.wait(timeout=20)
            except Exception:
                proc.kill()
            if os.path.exists(chemin):
                os.remove(chemin)

        reussis = sum(1 for _, ok in notes if ok)
        print(f"\n--- BILAN {famille} : {reussis}/{len(notes)}")
        for libelle, ok in notes:
            print(f"    [{'OK ' if ok else 'NON'}] {libelle}")
        bilan[famille] = f"{reussis}/{len(notes)}"

    print(f"\n{'=' * 78}\nRECAPITULATIF\n{'=' * 78}")
    for k, v in bilan.items():
        print(f"  {k:46s} {v}")
    print("\n  Mesure sur runner x86 en GGUF via llama.cpp. Ce n'est PAS une mesure du Galaxy,")
    print("  ni du format .litertlm, ni du moteur LiteRT-LM : aucun binaire Linux n'existe pour")
    print("  celui-ci. Elle repond a la question anterieure — ce modele a-t-il la competence.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
