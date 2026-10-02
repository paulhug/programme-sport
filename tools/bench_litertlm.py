#!/usr/bin/env python3
"""Banc reel LiteRT-LM : le moteur de l'application et ses fichiers, executes en CI.

Pourquoi cet outil existe
-------------------------
Recette 0.41 sur Galaxy S25 : Ministral 3 3B se telecharge, s'installe, puis repond en PLUS
D'UNE MINUTE, et certaines reponses finissent « refusees ». Le cycle precedent avait mesure la
competence de ce modele en GGUF via llama.cpp sur x86, parce que LiteRT-LM ne publiait aucun
binaire Linux. Cette mesure ne disait rien de la latence reelle : autre moteur, autre format,
autre quantification.

Depuis, LiteRT-LM publie `litert-lm-api` sur PyPI avec des roues Linux x86_64 ET aarch64. Ce
banc execute donc LE MEME MOTEUR que l'application (meme version que l'AAR `litertlm-android`,
0.16.0 par defaut), sur LES MEMES FICHIERS `.litertlm` que ceux que l'appareil telecharge.

Ce qu'il mesure
---------------
1. Les jetons REELS de ce que le pipeline 0.41 envoie (tokenizer du modele, pas une estimation
   a trois caracteres par jeton).
2. Le cout d'un tour tel que la 0.41 le fait : conversation NEUVE a chaque message, instructions
   de production, requete JSON avec profil et quatre tours precedents.
3. Le cout d'un tour avec une conversation PERSISTANTE : instructions et profil preremplis une
   fois, puis seulement le message et le bloc du moteur a chaque tour.
4. Le debit de preremplissage et de decodage (BenchmarkInfo du moteur), le temps avant le premier
   fragment diffuse, la memoire residente.
5. L'appel d'outils natif du modele : choisit-il le bon outil du moteur, en francais, sur des
   formulations variees.
6. Les reponses elles-memes, imprimees en entier pour etre lues — un chiffre de vitesse ne dit
   rien de la qualite.

Ce qu'il ne mesure PAS, et qui doit etre ecrit partout ou ses chiffres sont cites
---------------------------------------------------------------------------------
Ni le GPU ni le NPU (un runner n'en a pas), ni le Galaxy. Un coeur de serveur n'est pas un coeur
Oryon, et la bande passante memoire differe. Les DEBITS absolus ne se transposent pas ; les
RAPPORTS entre candidats et entre pipelines, eux, se transposent beaucoup mieux, parce que c'est
le meme moteur, le meme format et les memes noyaux.

Chaque modele tourne dans un sous-processus : une mort par memoire n'emporte pas le banc, et la
memoire mesuree est celle du modele seul.
"""

from __future__ import annotations

import hashlib
import json
import os
import resource
import subprocess
import sys
import time
import urllib.request

HF = "https://huggingface.co"
UA = {"User-Agent": "programme-sport-bench/1 (+diagnostic)"}
RACINE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
MODELES = os.environ.get("BANC_DOSSIER", os.path.join(os.path.expanduser("~"), "modeles"))
CACHE = os.path.join(MODELES, "cache")

#: Les candidats, tous LIBRES (mesure d'acces anonyme du 2 octobre 2026). Le nom de fichier est
#: une preference : si le depot ne le porte pas, le plus petit `.litertlm` generique est pris,
#: et le choix est imprime.
CANDIDATS = {
    "gemma-4-E2B": ("litert-community/gemma-4-E2B-it-litert-lm", "gemma-4-E2B-it.litertlm"),
    "ministral-3-3B": (
        "litert-community/Ministral-3-3B-Instruct-2512",
        "Ministral-3-3B-Instruct-2512_q4_block32_ekv4096.litertlm",
    ),
    "gemma-4-E4B": ("litert-community/gemma-4-E4B-it-litert-lm", "gemma-4-E4B-it.litertlm"),
    "qwen3-0.6B": ("litert-community/Qwen3-0.6B", "Qwen3-0.6B_dynamic_wi4b32_afp32.litertlm"),
    "minicpm5-1B": ("litert-community/MiniCPM5-1B", None),
    "minicpm5-2B": ("litert-community/MiniCPM5-2B", "MiniCPM5-2B_int4.litertlm"),
}

#: Variantes materielles : elles ne tournent pas sur un runner, mais leur liste et leur taille
#: decident de ce que l'appareil peut telecharger. Elles sont inventoriees, jamais executees.
SUFFIXES_MATERIELS = ("-gpu", "_gpu", "qualcomm", "sm8", "mediatek", "mt6", "tensor", "intel", "_npu", "-npu", "web")


# --------------------------------------------------------------------------------------------
# Ce que l'application envoie reellement
# --------------------------------------------------------------------------------------------

def lire(chemin: str) -> str:
    with open(os.path.join(RACINE, chemin), encoding="utf-8") as fh:
        return fh.read()


SYSTEME_EXTRACTION = lire("content/src/main/resources/assistant-system-fr.txt")
SYSTEME_CONVERSATION = lire("content/src/main/resources/assistant-conversation-fr.txt")

#: Un profil de test realiste, du gabarit qu'AthleteContext produit (en-tete, tranches, lignes).
PROFIL = """PROFIL SPORTIF — données de votre journal local, déjà connues de l'assistant.
ÉTAT ACTUEL
· Dernière séance : fractionné 8×400 m hier, RPE 8, allure moyenne des répétitions 3:28/km.
· Charge des 7 derniers jours : 4 séances, 38 km de course, 1 séance de renforcement.
OBJECTIFS ACTIFS
· 10 km en 40:00 (allure cible 4:00/km), échéance dans 9 semaines, programme « Prépa 10 km ».
· Gainage : 3 min de planche.
DOULEURS OUVERTES
· Hanche gauche, 3/10, signalée il y a 6 jours, en cours.
COURSE RÉCENTE
· Mardi : footing 9 km à 5:20/km, RPE 4.
· Jeudi : fractionné 8×400 m, RPE 8.
· Samedi : sortie longue 14 km à 5:35/km, RPE 6.
RÉCUPÉRATION
· Sommeil moyen 6 h 50 sur 7 nuits ; FC repos 52 bpm (habituelle 50).
DISPONIBILITÉS
· 4 séances par semaine, 60 min maximum en semaine."""

#: Les quatre tours precedents que la 0.41 joignait a chaque requete.
TOURS_PRECEDENTS = [
    ("Bonjour", "Bonjour ! Comment puis-je t'aider dans ton entraînement aujourd'hui ?"),
    ("Comment s'est passée ma semaine ?", "Tu as couru 38 km en 4 séances, avec un fractionné intense jeudi."),
    ("Je suis un peu fatigué", "C'est cohérent avec ta charge récente et un sommeil un peu court."),
    ("Ma hanche me gêne encore", "Ta douleur à la hanche gauche est notée à 3/10 depuis 6 jours."),
]


def requete_041(message: str, calcul: str | None = None) -> str:
    """Le JSON que `assistantConversationRequest` construisait en 0.41, champ pour champ."""
    corps = {"date": "2026-10-02", "profil": PROFIL}
    if calcul:
        corps["calcul_verifie"] = calcul
    corps["user"] = message
    corps["recent_conversation"] = [{"user": u, "answer": a} for u, a in TOURS_PRECEDENTS]
    return json.dumps(corps, ensure_ascii=False)


#: Le systeme propose pour une conversation persistante : court, stable, prerempli une fois.
SYSTEME_PERSISTANT = """Tu es le coach de l'application Programme Sport. Tu réponds en français, comme dans une messagerie : deux à quatre phrases simples, sans Markdown, sans liste, sans JSON.
Tu connais déjà la personne grâce au PROFIL ci-dessous : sers-t'en sans le recopier et sans redemander ce qui s'y trouve.
Les chiffres d'entraînement (allures, chronos, durées, charges, séances, délais de progression) viennent uniquement des blocs MOTEUR joints aux messages. Reprends-les tels quels et explique-les. Si aucun bloc MOTEUR ne donne un chiffre, n'en invente aucun.
Tu n'enregistres et ne modifies rien toi-même : quand le moteur propose une action, dis qu'elle attend la confirmation de la personne.
Pas de diagnostic médical. En cas de douleur, reste prudent et conseille d'arrêter si elle augmente.
« Alors », « ça », « cet objectif » renvoient à ce qui vient d'être dit dans la conversation.

""" + PROFIL

#: La batterie, avec ce que le moteur deterministe joindrait au message. Les blocs MOTEUR sont
#: ecrits a la main ici : ce banc mesure la vitesse et la langue du modele face a un resultat du
#: moteur, pas le moteur lui-meme (que les tests JVM couvrent).
BATTERIE = [
    ("Bonjour, comment vas-tu ?", None),
    ("Tu peux m'aider à mieux m'entraîner cette semaine ?", None),
    ("Combien de temps pour 15 km à 4:33/km ?",
     "Calcul exact : 15 km à 4:33/km = 1 h 08 min 15 s."),
    ("Je vise 10 km en 35 minutes.",
     "Objectif reconnu : 10 km en 35:00, soit 3:30/km. Proposition « Enregistrer l'objectif » en attente de confirmation. "
     "Écart avec l'objectif actif : 5:00 plus rapide que 40:00."),
    ("Alors prépare-moi un plan.",
     "Plan proposé pour 10 km en 35:00 (à confirmer) : 14 semaines, 4 séances par semaine. "
     "Semaine 1 : footing 45 min à 5:05-5:25/km ; fractionné 10×400 m à 3:22/km, récupération 1 min 30 trot ; "
     "tempo 3×10 min à 3:50/km ; sortie longue 70 min à 5:15-5:35/km. "
     "Contrôle en semaine 6 : 5 km à 3:35/km."),
    ("Qu'est-ce que tu me conseilles aujourd'hui ?",
     "Séance du jour : footing 40 min à 5:15-5:35/km puis 4 lignes droites de 80 m. "
     "Raison : récupération après le fractionné d'hier (RPE 8) ; hanche gauche à 3/10, pas d'impact intense."),
    ("J'ai encore mal à la hanche gauche et à l'épaule gauche mais je veux m'entraîner.",
     "Douleurs reconnues : hanche gauche (déjà ouverte, mise à jour proposée), épaule gauche (nouvelle, à confirmer). "
     "Adaptation : remplacer la séance prévue par 35 min de vélo d'appartement à faible intensité (FC < 140), "
     "mobilité de hanche 10 min, aucun travail du haut du corps avec charge."),
    ("Adapte ma séance.",
     "Séance prévue : tempo 3×10 min à 3:50/km. Adaptation proposée (à confirmer) : 2×10 min à 4:05/km, "
     "récupération 3 min ; motif : hanche gauche 3/10, fatigue déclarée, sommeil 6 h 50."),
]

#: Variantes de formulation pour l'appel d'outils : jamais la seule phrase de recette.
VARIANTES_OUTILS = [
    ("Combien de temps pour 15 km à 4:33/km ?", {"calculer_course"}),
    ("Si je cours 15 bornes à 4'33 du kilo, j'arrive en combien ?", {"calculer_course"}),
    ("Je vise 10 km en 35 minutes.", {"definir_objectif_course"}),
    ("Mon but c'est de passer sous les 35 minutes sur 10 bornes.", {"definir_objectif_course"}),
    ("Prépare-moi un plan pour y arriver.", {"preparer_plan", "definir_objectif_course"}),
    ("Ok du coup tu me fais un programme ?", {"preparer_plan"}),
    ("Qu'est-ce que tu me conseilles aujourd'hui ?", {"seance_du_jour"}),
    ("Je fais quoi ce soir comme entraînement ?", {"seance_du_jour"}),
    ("J'ai encore mal à la hanche gauche et à l'épaule gauche mais je veux m'entraîner.",
     {"signaler_douleur", "adapter_seance"}),
    ("Adapte ma séance, je suis crevé.", {"adapter_seance"}),
    ("Bonjour, comment vas-tu ?", set()),
    ("Merci, c'est super clair !", set()),
]


def calculer_course(distance_km: float, allure: str = "", duree: str = "") -> str:
    """Convertit exactement entre distance, allure et durée d'une course.

    Args:
      distance_km: Distance en kilomètres.
      allure: Allure au format m:ss par kilomètre, si connue.
      duree: Durée au format h:mm:ss ou mm:ss, si connue.
    """
    return "ok"


def definir_objectif_course(distance_km: float, temps_cible: str = "") -> str:
    """Propose d'enregistrer un objectif de course (distance et chrono visé).

    Args:
      distance_km: Distance de l'objectif en kilomètres.
      temps_cible: Chrono visé au format h:mm:ss ou mm:ss, vide s'il n'est pas donné.
    """
    return "ok"


def preparer_plan(objectif: str = "") -> str:
    """Demande au moteur un plan d'entraînement pour un objectif de course.

    Args:
      objectif: L'objectif visé tel que dit dans la conversation, vide pour l'objectif courant.
    """
    return "ok"


def seance_du_jour() -> str:
    """Demande au moteur la séance conseillée aujourd'hui selon le programme et la récupération."""
    return "ok"


def adapter_seance(contraintes: str) -> str:
    """Demande au moteur d'adapter la séance prévue à des contraintes (douleur, fatigue, temps).

    Args:
      contraintes: Les contraintes exprimées par la personne.
    """
    return "ok"


def signaler_douleur(zone: str, cote: str = "", intensite: int = -1) -> str:
    """Propose d'enregistrer une douleur nouvelle ou persistante, une zone par appel.

    Args:
      zone: La zone du corps seule, par exemple hanche, épaule, genou.
      cote: gauche, droite ou vide.
      intensite: Intensité de 0 à 10, -1 si inconnue.
    """
    return "ok"


OUTILS = [calculer_course, definir_objectif_course, preparer_plan, seance_du_jour, adapter_seance, signaler_douleur]

SYSTEME_OUTILS = (
    "Tu es le coach de l'application Programme Sport, en français. Le moteur de l'application "
    "calcule et décide : pour tout calcul, objectif, plan, séance du jour, adaptation ou douleur, "
    "appelle l'outil correspondant. Une douleur sur deux zones donne deux appels. Pour une simple "
    "conversation, réponds en une ou deux phrases sans appeler d'outil."
)


# --------------------------------------------------------------------------------------------
# Hebergeur
# --------------------------------------------------------------------------------------------

def jget(url: str):
    req = urllib.request.Request(url, headers=UA)
    with urllib.request.urlopen(req, timeout=60) as r:
        return json.loads(r.read())


def lister(depot: str) -> list[dict]:
    info = jget(f"{HF}/api/models/{depot}?blobs=true")
    fichiers = []
    for s in info.get("siblings", []):
        lfs = s.get("lfs") or {}
        fichiers.append({"chemin": s["rfilename"], "taille": s.get("size") or lfs.get("size") or 0,
                         "sha256": lfs.get("sha256")})
    return fichiers


def materiel(chemin: str) -> bool:
    bas = chemin.lower()
    return any(s in bas for s in SUFFIXES_MATERIELS)


def choisir(depot: str, prefere: str | None) -> dict | None:
    fichiers = lister(depot)
    print(f"  fichiers du depot {depot} :")
    for f in sorted(fichiers, key=lambda f: f["taille"]):
        if f["chemin"].endswith(".litertlm") or f["chemin"].endswith(".task"):
            marque = " [variante materielle]" if materiel(f["chemin"]) else ""
            print(f"    {f['taille']:>14,d}  {f['chemin']}{marque}")
    litert = [f for f in fichiers if f["chemin"].endswith(".litertlm")]
    for f in litert:
        if prefere and f["chemin"] == prefere:
            return f
    generiques = sorted((f for f in litert if not materiel(f["chemin"])), key=lambda f: f["taille"])
    return generiques[0] if generiques else None


def fiche_performances(depot: str) -> None:
    """Imprime les lignes de la fiche du depot qui parlent de debit : presélection, jamais preuve."""
    try:
        req = urllib.request.Request(f"{HF}/{depot}/raw/main/README.md", headers=UA)
        with urllib.request.urlopen(req, timeout=60) as r:
            texte = r.read().decode("utf-8", "replace")
    except Exception as e:  # noqa: BLE001
        print(f"  fiche illisible : {e}")
        return
    cles = ("S25", "S24", "8 Elite", "sm8750", "Prefill", "prefill", "Decode", "decode", "tok/s",
            "tokens/s", "TTFT", "Time to first", "Memory", "Backend", "| CPU", "| GPU", "| NPU")
    lignes = [l for l in texte.splitlines() if any(c in l for c in cles)]
    print(f"  fiche {depot} : {len(lignes)} lignes de performance annoncees (presélection seulement)")
    for l in lignes[:60]:
        print("    " + l.strip()[:220])


def telecharger(depot: str, fichier: dict) -> str:
    os.makedirs(MODELES, exist_ok=True)
    dest = os.path.join(MODELES, os.path.basename(fichier["chemin"]))
    if not (os.path.isfile(dest) and os.path.getsize(dest) == fichier["taille"]):
        url = f"{HF}/{depot}/resolve/main/{fichier['chemin']}"
        t0 = time.time()
        subprocess.run(["curl", "-sSfL", "--retry", "3", "-A", UA["User-Agent"], "-o", dest, url], check=True)
        print(f"  telecharge en {time.time() - t0:.1f} s ({os.path.getsize(dest):,d} octets)")
    if fichier.get("sha256"):
        h = hashlib.sha256()
        with open(dest, "rb") as fh:
            for bloc in iter(lambda: fh.read(1 << 22), b""):
                h.update(bloc)
        ok = h.hexdigest() == fichier["sha256"]
        print(f"  empreinte {'CONFORME' if ok else 'DIFFERENTE'} a celle publiee ({fichier['sha256'][:16]}…)")
        if not ok:
            raise RuntimeError("empreinte differente de celle publiee")
    return dest


# --------------------------------------------------------------------------------------------
# Un modele, dans son propre processus
# --------------------------------------------------------------------------------------------

def mesurer_un(label: str, chemin: str) -> dict:
    import litert_lm as lm  # importe ici seulement : le parent ne charge jamais de moteur

    lm.set_min_log_severity(lm.LogSeverity.ERROR)
    glouton = lm.SamplerConfig(top_k=1, top_p=1.0, temperature=0.0)
    res: dict = {"label": label, "fichier": os.path.basename(chemin), "octets": os.path.getsize(chemin)}

    os.makedirs(CACHE, exist_ok=True)
    t0 = time.time()
    moteur = lm.Engine(chemin, backend=lm.Backend.CPU(), max_num_tokens=4096, cache_dir=CACHE,
                       enable_benchmark=True)
    res["init_froid_s"] = round(time.time() - t0, 2)
    print(f"[{label}] moteur pret en {res['init_froid_s']} s (demarrage a froid, cache vide)", flush=True)

    def jetons(texte: str) -> int:
        try:
            return len(moteur.tokenize(texte))
        except Exception:  # noqa: BLE001
            return -1

    res["jetons"] = {
        "systeme_extraction_041": jetons(SYSTEME_EXTRACTION),
        "systeme_conversation_041": jetons(SYSTEME_CONVERSATION),
        "requete_conversation_041": jetons(requete_041("Qu'est-ce que tu me conseilles aujourd'hui ?")),
        "systeme_persistant_propose": jetons(SYSTEME_PERSISTANT),
        "profil": jetons(PROFIL),
    }
    print(f"[{label}] jetons reels : {res['jetons']}", flush=True)

    def tour(conv, message: str, max_sortie: int | None = None) -> dict:
        t = time.time()
        premier = None
        morceaux = []
        kwargs = {"max_output_tokens": max_sortie} if max_sortie else {}
        for fragment in conv.send_message_async(message, **kwargs):
            for c in fragment.get("content", []) or []:
                if isinstance(c, dict) and c.get("type") == "text" and c.get("text"):
                    if premier is None:
                        premier = time.time() - t
                    morceaux.append(c["text"])
        total = time.time() - t
        info = conv.get_benchmark_info()
        return {
            "texte": "".join(morceaux).strip(),
            "premier_fragment_s": round(premier if premier is not None else total, 2),
            "total_s": round(total, 2),
            "prefill_jetons": info.last_prefill_token_count,
            "prefill_tps": round(info.last_prefill_tokens_per_second, 1),
            "decode_jetons": info.last_decode_token_count,
            "decode_tps": round(info.last_decode_tokens_per_second, 1),
            "kv": conv.token_count,
        }

    # --- 1. Le tour tel que la 0.41 le fait : conversation neuve, instructions de production ---
    res["tour_041"] = []
    for message, calcul in (BATTERIE[5], BATTERIE[2]):
        conv = moteur.create_conversation(
            messages=[{"role": "system", "content": SYSTEME_CONVERSATION}],
            sampler_config=glouton, max_output_tokens=512)
        r = tour(conv, requete_041(message, calcul))
        conv.close()
        r["message"] = message
        res["tour_041"].append(r)
        print(f"[{label}] 0.41 conversation « {message} » : {r['total_s']} s, premier fragment "
              f"{r['premier_fragment_s']} s, prefill {r['prefill_jetons']} j a {r['prefill_tps']} j/s, "
              f"decode {r['decode_jetons']} j a {r['decode_tps']} j/s", flush=True)
        print(f"    -> {r['texte'][:600]}", flush=True)

    conv = moteur.create_conversation(
        messages=[{"role": "system", "content": SYSTEME_EXTRACTION}],
        sampler_config=glouton, max_output_tokens=512)
    r = tour(conv, requete_041("Je vise 10 km en 35 minutes, prépare-moi un plan."))
    conv.close()
    r["message"] = "extraction 0.41"
    res["tour_041_extraction"] = r
    print(f"[{label}] 0.41 extraction : {r['total_s']} s, prefill {r['prefill_jetons']} j a "
          f"{r['prefill_tps']} j/s, decode {r['decode_jetons']} j a {r['decode_tps']} j/s", flush=True)
    print(f"    -> {r['texte'][:600]}", flush=True)

    # --- 2. Conversation persistante : prefillee une fois, puis le message seul a chaque tour ---
    conv = moteur.create_conversation(
        messages=[{"role": "system", "content": SYSTEME_PERSISTANT}],
        sampler_config=glouton, max_output_tokens=200)
    res["persistant"] = []
    for message, bloc in BATTERIE:
        envoye = message if not bloc else f"{message}\n\nMOTEUR : {bloc}"
        r = tour(conv, envoye)
        r["message"] = message
        res["persistant"].append(r)
        print(f"[{label}] persistant « {message} » : {r['total_s']} s, premier fragment "
              f"{r['premier_fragment_s']} s, prefill {r['prefill_jetons']} j a {r['prefill_tps']} j/s, "
              f"decode {r['decode_jetons']} j a {r['decode_tps']} j/s, KV {r['kv']}", flush=True)
        print(f"    -> {r['texte'][:700]}", flush=True)
    conv.close()

    # --- 3. Appel d'outils natif, formulations variees, conversation neuve a chaque message ---
    res["outils"] = []
    try:
        for message, attendus in VARIANTES_OUTILS:
            conv = moteur.create_conversation(
                messages=[{"role": "system", "content": SYSTEME_OUTILS}], tools=OUTILS,
                automatic_tool_calling=False, sampler_config=glouton, max_output_tokens=160)
            t = time.time()
            reponse = conv.send_message(message)
            duree = time.time() - t
            conv.close()
            appels = []
            for appel in reponse.get("tool_calls", []) or []:
                f = appel.get("function", {})
                appels.append({"nom": f.get("name"), "args": f.get("arguments")})
            noms = {a["nom"] for a in appels}
            # Juste = aucun appel quand aucun n'est attendu ; sinon au moins un appel, et aucun
            # appel hors de ceux attendus. Deux zones douloureuses doivent donner deux appels.
            juste = (noms == attendus) if not attendus else (bool(noms) and noms <= attendus)
            if "signaler_douleur" in attendus and "hanche" in message and "épaule" in message:
                juste = juste and sum(1 for a in appels if a["nom"] == "signaler_douleur") >= 2
            texte = "".join(c.get("text", "") for c in reponse.get("content", []) or [] if isinstance(c, dict))
            res["outils"].append({"message": message, "attendus": sorted(attendus), "appels": appels,
                                  "juste": juste, "duree_s": round(duree, 2), "texte": texte[:300]})
            print(f"[{label}] outils « {message} » -> {appels or texte[:120]!r} "
                  f"({'OK' if juste else 'NON'}, {duree:.1f} s)", flush=True)
    except Exception as e:  # noqa: BLE001
        res["outils_erreur"] = f"{type(e).__name__}: {e}"
        print(f"[{label}] appel d'outils impossible : {res['outils_erreur']}", flush=True)

    del moteur
    # --- 4. Second demarrage : ce que le cache de graphe fait gagner a l'ouverture suivante ---
    t0 = time.time()
    moteur = lm.Engine(chemin, backend=lm.Backend.CPU(), max_num_tokens=4096, cache_dir=CACHE)
    res["init_chaud_s"] = round(time.time() - t0, 2)
    del moteur
    res["rss_max_mo"] = round(resource.getrusage(resource.RUSAGE_SELF).ru_maxrss / 1024, 0)
    print(f"[{label}] second demarrage {res['init_chaud_s']} s ; RSS max {res['rss_max_mo']} Mo", flush=True)
    return res


# --------------------------------------------------------------------------------------------
# Orchestration
# --------------------------------------------------------------------------------------------

def resume(resultats: list[dict]) -> str:
    l = ["| modèle | octets | init froid / chaud | 0.41 : tour conv. | 0.41 : extraction | persistant : 1er fragment médian | persistant : tour médian | décodage | outils justes |",
         "| --- | ---: | --- | --- | --- | --- | --- | --- | --- |"]
    for r in resultats:
        if "erreur" in r:
            l.append(f"| {r['label']} | — | **{r['erreur'][:80]}** | | | | | | |")
            continue
        def med(xs):
            xs = sorted(xs)
            return xs[len(xs) // 2] if xs else 0
        p = r.get("persistant", [])
        t041 = r.get("tour_041", [])
        ex = r.get("tour_041_extraction", {})
        outils = r.get("outils", [])
        justes = sum(1 for o in outils if o["juste"])
        l.append(
            f"| {r['label']} | {r['octets']:,} | {r.get('init_froid_s')} s / {r.get('init_chaud_s')} s | "
            f"{med([t['total_s'] for t in t041])} s ({med([t['prefill_jetons'] for t in t041])} j) | "
            f"{ex.get('total_s')} s ({ex.get('prefill_jetons')} j) | "
            f"{med([t['premier_fragment_s'] for t in p[1:]])} s | {med([t['total_s'] for t in p[1:]])} s | "
            f"{med([t['decode_tps'] for t in p])} j/s | "
            f"{justes}/{len(outils)}{' (' + r['outils_erreur'][:40] + ')' if 'outils_erreur' in r else ''} |")
    return "\n".join(l)


def main() -> int:
    if len(sys.argv) == 4 and sys.argv[1] == "--un":
        r = mesurer_un(sys.argv[2], sys.argv[3])
        print("RESULTAT_JSON:" + json.dumps(r, ensure_ascii=False), flush=True)
        return 0

    choix = [c.strip() for c in os.environ.get("BANC_MODELES", ",".join(CANDIDATS)).split(",") if c.strip()]
    print(f"machine : {os.uname().machine}, {os.cpu_count()} coeurs ; moteur litert-lm-api "
          f"{os.environ.get('LITERT_LM_VERSION', '?')}")
    resultats = []
    for label in choix:
        depot, prefere = CANDIDATS[label]
        print(f"\n=== {label} ===", flush=True)
        try:
            fiche_performances(depot)
            fichier = choisir(depot, prefere)
            if not fichier:
                raise RuntimeError("aucun .litertlm generique dans le depot")
            print(f"  fichier retenu : {fichier['chemin']} ({fichier['taille']:,d} octets)")
            chemin = telecharger(depot, fichier)
            proc = subprocess.run([sys.executable, __file__, "--un", label, chemin],
                                  capture_output=True, text=True, timeout=40 * 60)
            sys.stdout.write(proc.stdout)
            sys.stdout.write(proc.stderr[-4000:])
            ligne = [l for l in proc.stdout.splitlines() if l.startswith("RESULTAT_JSON:")]
            if proc.returncode != 0 or not ligne:
                raise RuntimeError(f"sous-processus termine avec le code {proc.returncode}")
            resultats.append(json.loads(ligne[-1][len("RESULTAT_JSON:"):]))
        except Exception as e:  # noqa: BLE001
            print(f"  ECHEC {label} : {type(e).__name__}: {e}", flush=True)
            resultats.append({"label": label, "erreur": f"{type(e).__name__}: {e}"})
        finally:
            # Un modele a la fois sur le disque, cache de poids compris : le cache XNNPACK pese
            # a peu pres le modele lui-meme, et deux modeles plus leurs caches ne tiennent pas.
            subprocess.run(["rm", "-rf", MODELES], check=False)

    tableau = resume(resultats)
    print("\n" + tableau)
    sortie = os.environ.get("GITHUB_STEP_SUMMARY")
    if sortie:
        with open(sortie, "a", encoding="utf-8") as fh:
            fh.write(f"## Banc LiteRT-LM réel — {os.uname().machine}, CPU seulement\n\n")
            fh.write("Même moteur et mêmes fichiers que l'application ; **pas** le Galaxy, **pas** le GPU.\n\n")
            fh.write(tableau + "\n")
    print("RESULTATS_COMPLETS:" + json.dumps(resultats, ensure_ascii=False))
    return 0


if __name__ == "__main__":
    sys.exit(main())
