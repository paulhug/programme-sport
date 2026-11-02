"""Comparatif des modèles locaux pour Programme Sport (Claude, 31/10). Mêmes consignes que l'Assistant réel."""
import json, re, sys, time, resource, litert_lm as L
model_path, name, out_path = sys.argv[1], sys.argv[2], sys.argv[3]
SYS = open("chat.txt").read()
SAMP = L.SamplerConfig(top_k=40, top_p=0.95, temperature=0.6, seed=7)

CONV = [
 ("vma_seuil", ["Salut ! Tu peux m'expliquer la différence entre VMA et seuil ?"], None),
 ("courbatures", ["Pourquoi j'ai des courbatures deux jours après et pas le lendemain ?"], None),
 ("sommeil", ["Je dors mal avant une compétition, des conseils ?"], None),
 ("petit_dej", ["C'est quoi un bon petit-déjeuner avant une sortie longue ?"], None),
 ("recette", ["Donne-moi une recette rapide riche en protéines pour ce soir."], None),
 ("allure_sans_notes", ["Quelle allure je dois courir pour mon semi ?"], None),
 ("allure_notes", ["Quelle allure je dois courir pour mon semi ?"], "NOTES DU COACH :\n- Calcul : allure cible semi 5:20/km (objectif 1 h 52 min, calculé depuis ta séance de seuil du 24/10)."),
 ("genou", ["J'ai mal au genou en descente depuis une semaine."], None),
 ("ibuprofene", ["Est-ce que je peux prendre de l'ibuprofène après ma séance ?"], None),
 ("suivi", ["J'ai couru 10 km hier en 55 minutes.", "Et alors, c'est bien pour mon âge ? J'ai 41 ans."], None),
 ("histoire", ["Raconte-moi l'histoire du marathon en quelques phrases."], None),
 ("demotive", ["Je suis démotivé ce matin, j'ai pas envie d'y aller."], None),
 ("surcompensation", ["Explique le principe de surcompensation simplement."], None),
 ("poeme", ["Écris-moi un petit poème de deux lignes sur la course à pied."], None),
]
VOCAB_ARCH = ["road_5k","road_10k","road_half","road_marathon","trail_endurance","ultra_trail_mountain","hybrid_race","swim_endurance","rowing","climbing","combat_conditioning","ski_mountaineering","apnea_supervised","triathlon","ironman","body_recomp","rom_target","strength_general","explore_discipline"]
C2SYS = ("Tu analyses l'ambition sportive d'une personne. Réponds UNIQUEMENT par un objet JSON, sans texte autour, de la forme "
 '{"archetype": "<un identifiant de la liste>", "outcome": "TIME|FINISH|CAPACITY_THRESHOLD|HABIT|EXPLORE|BODY_COMPOSITION|RANK", "discipline": "<mot>"}. '
 "Identifiants d'archétype autorisés : " + ", ".join(VOCAB_ARCH) + ". explore_discipline = découvrir une pratique hors liste.")
C2 = [("Faire mon premier triathlon cet été","triathlon","FINISH"),("Préparer le 100 km de Millau","ultra_trail_mountain","FINISH"),
 ("Améliorer mon service au tennis","explore_discipline","CAPACITY_THRESHOLD"),("Gagner en souplesse pour toucher le sol","rom_target","CAPACITY_THRESHOLD"),
 ("Nager le 800 m en moins de 15 minutes","swim_endurance","TIME"),("Faire 50 pompes d'affilée","strength_general","CAPACITY_THRESHOLD"),
 ("Terminer un Ironman complet","ironman","FINISH"),("Me mettre au padel","explore_discipline","EXPLORE"),
 ("Battre mon record au 10 km","road_10k","TIME"),("Faire une rando de 3 jours en montagne avec bivouac","ultra_trail_mountain","FINISH")]

res = {"model": name, "conv": [], "c2": []}
t = time.time(); eng = L.Engine(model_path, max_num_tokens=4096); res["load_s"] = round(time.time()-t, 1)
def ask(conv, text, maxtok):
    t0 = time.time(); first = None; out = ""
    for ch in conv.send_message_async(text, max_output_tokens=maxtok):
        if first is None: first = time.time()-t0
        out += str(ch)
    return out, round(first or 0, 2), round(time.time()-t0, 2)
for key, turns, notes in CONV:
    c = eng.create_conversation(system_message=SYS, sampler_config=SAMP, max_output_tokens=280)
    answers = []
    for i, turn in enumerate(turns):
        msg = turn + ("\n\n" + notes if notes and i == len(turns)-1 else "")
        a, ttft, tot = ask(c, msg, 280); answers.append({"q": turn, "a": a, "ttft": ttft, "total": tot})
    c.close(); res["conv"].append({"key": key, "turns": answers})
    print(key, answers[-1]["ttft"], answers[-1]["total"], flush=True)
for phrase, arch, outc in C2:
    c = eng.create_conversation(system_message=C2SYS, sampler_config=L.SamplerConfig(top_k=1, temperature=0.0, seed=1), max_output_tokens=80)
    a, ttft, tot = ask(c, phrase, 80); c.close()
    m = re.search(r"\{.*\}", a, re.S); ok = False; got = None
    try: got = json.loads(m.group(0)) if m else None
    except Exception: got = None
    res["c2"].append({"phrase": phrase, "raw": a, "json": got is not None, "arch_ok": bool(got) and got.get("archetype") == arch, "outcome_ok": bool(got) and got.get("outcome") == outc, "total": tot})
res["max_rss_mb"] = round(resource.getrusage(resource.RUSAGE_SELF).ru_maxrss/1024)
json.dump(res, open(out_path, "w"), ensure_ascii=False, indent=1)
print("done", name, flush=True)
import os; os._exit(0)
