"""Rapport de diversité du corpus éditorial (EDITORIAL-2027 §12) : un instrument d'observation, jamais un quota.

    python3 -I tools/editorial/diversity.py            # écrit docs/generated/editorial/DIVERSITY.md et diversity.json
    python3 -I tools/editorial/diversity.py --stdout   # affiche seulement

Le rapport décrit ; il ne fixe aucune cible. Il sert au curateur à remarquer qu'une famille domine parce que
sa source était facile, qu'un auteur ou une œuvre est déjà assez présent, ou qu'un territoire reste vide.
"""
import collections
import json
import os
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import themes  # noqa: E402
import verify  # noqa: E402

ROOT = os.path.dirname(os.path.dirname(HERE))
OUT = os.path.join(ROOT, "docs", "generated", "editorial")

# Aires d'origine (ISO 3166-1 alpha-2) → continent. Une aire absente de la table est comptée « autre ».
CONTINENT = {}
for cont, codes in {
    "Europe": "FR BE CH LU MC GB IE DE AT NL DK NO SE FI IS IT ES PT GR PL CZ SK HU RO BG RS HR SI BA ME MK AL UA BY RU LT LV EE MD VA SM MT CY",
    "Amériques": "US CA MX GT CU JM HT DO PR BR AR CL PE CO VE EC BO UY PY CR PA NI HN SV TT BB MQ GP GF",
    "Asie": "CN JP KR KP TW HK MN IN PK BD LK NP BT VN TH KH LA MM MY SG ID PH IR IQ IL PS LB SY JO SA YE OM AE QA KW BH TR AF UZ KZ KG TJ TM GE AM AZ",
    "Afrique": "EG LY TN DZ MA SD SS ET ER DJ SO KE UG TZ RW BI CD CG CF CM NG NE ML BF SN GM GN GW SL LR CI GH TG BJ MR AO ZM ZW MW MZ BW NA ZA LS SZ MG MU RE CV ST GQ GA TD",
    "Océanie": "AU NZ FJ PG WS TO",
}.items():
    for c in codes.split():
        CONTINENT[c] = cont

ERAS = [(-10000, 499, "Antiquité (avant 500)"), (500, 1499, "500–1499"), (1500, 1799, "1500–1799"), (1800, 1899, "XIXe siècle"),
        (1900, 1959, "1900–1959"), (1960, 1999, "1960–1999"), (2000, 3000, "depuis 2000")]


INVENTED = ("ORIGINAL", "FICTIONAL_DIALOGUE")

# Ce que la phrase fait ressentir, d'après son ton principal ; et de quelle culture elle vient, d'après son registre principal.
SERIOUSNESS = {"FUNNY": "léger", "ABSURD": "léger", "IRONIC": "léger", "OFFBEAT": "léger", "DOUBLE_MEANING": "léger",
               "DARK": "grave", "MELANCHOLIC": "grave", "PHILOSOPHICAL": "grave", "CONTEMPLATIVE": "grave",
               "MOTIVATING": "élan", "WARRIOR": "élan", "TENDER": "tendre", "STRANGE": "étrange", "CULTURAL": "culturel"}
FUNCTION = {"FUNNY": "faire rire", "ABSURD": "faire rire", "IRONIC": "piquer (ironie)", "OFFBEAT": "décaler", "DOUBLE_MEANING": "jouer sur les mots",
            "DARK": "assombrir", "MELANCHOLIC": "émouvoir", "TENDER": "émouvoir", "PHILOSOPHICAL": "faire réfléchir",
            "CONTEMPLATIVE": "contempler", "MOTIVATING": "pousser à agir", "WARRIOR": "pousser à agir", "STRANGE": "intriguer",
            "CULTURAL": "faire connaître"}
CULTURE = {"CINEMA": "culture populaire", "SERIES": "culture populaire", "VIDEO_GAMES": "culture populaire", "COMICS": "culture populaire",
           "ANIMATION": "culture populaire", "POP_CULTURE": "culture populaire", "MUSIC": "culture populaire", "HUMOR": "culture populaire",
           "LITERATURE": "culture savante", "PHILOSOPHY": "culture savante", "SCIENCE": "culture savante", "HISTORY": "culture savante",
           "POLITICS": "culture savante", "SCRIPTURE": "textes sacrés et spiritualité", "SPIRITUALITY": "textes sacrés et spiritualité",
           "PROVERBS": "tradition orale", "SPORT": "sport", "BODYBUILDING": "sport", "COMBAT": "sport", "MILITARY": "culture savante"}
# Forme de leçon ou de maxime (« Celui qui… », « Il faut… », impératif) : une phrase peut aussi ne rien enseigner du tout.
LESSON = __import__("re").compile(r"^(celui|celle|ceux) qui|^qui |\bil faut\b|^on ne |\bil ne faut\b|\bne .{1,30} jamais\b|\bdoit\b|"
                                  r"\bdevons\b|^(sois|fais|ne |n'|aie|apprends|souviens|garde|cherche|crois|travaille|ose|deviens|reste)\b")


def era_of(e):
    if e["k"] in INVENTED:
        return "texte Programme Sport"
    y = e.get("y") or (e.get("w") or {}).get("year")
    if y is None:
        return "non renseignée"
    return next(label for lo, hi, label in ERAS if lo <= y <= hi)


def report():
    entries = [e for _, e in verify.corpus().values()]
    proofs = collections.defaultdict(set)
    for r in verify.manifest():
        proofs[r["id"]].add(("secondaire " if r.get("secondary") else "") + (r.get("src") or "wikisource"))
    C = collections.Counter
    n = len(entries)

    def top(counter, k=None):
        items = counter.most_common(k)
        return [{"valeur": v, "entrées": c, "part": round(c / n, 4)} for v, c in items]

    def domain(e):
        p = proofs.get(e["id"])
        if p:
            return " + ".join(sorted(p))
        return {"SOURCED": "référence précise, sans preuve rejouable", "ATTRIBUTED": "attribution courante",
                "UNCERTAIN": "attribution incertaine", "ORIGINAL": "texte Programme Sport"}[e["r"]]

    data = {
        "total": n,
        "nature": top(C(e["k"] for e in entries)),
        "fiabilité": top(C(e["r"] for e in entries)),
        "usage": top(C(e["use"] for e in entries)),
        "preuve": top(C(domain(e) for e in entries)),
        "catégorie principale": top(C(e["cat"][0] for e in entries)),
        "catégories (toutes)": top(C(c for e in entries for c in e["cat"])),
        "ton principal": top(C(e["tone"][0] for e in entries)),
        "langue d'origine": top(C(e.get("l", "fr") for e in entries)),
        "époque": top(C(era_of(e) for e in entries)),
        "aire d'origine": top(C("texte Programme Sport" if e["k"] in INVENTED else e.get("geo") or "non renseignée" for e in entries)),
        "continent": top(C("texte Programme Sport" if e["k"] in INVENTED else CONTINENT.get(e.get("geo"), "autre") if e.get("geo")
                           else "non renseigné" for e in entries)),
        "média de l'œuvre": top(C((e.get("w") or {}).get("medium", "—") for e in entries)),
        "auteurs les plus présents": top(C(e["a"] for e in entries if e.get("a")), 30),
        "personnages les plus présents": top(C(e["c"] for e in entries if e.get("c")), 20),
        "œuvres les plus présentes": top(C(e["w"]["title"] for e in entries if e.get("w")), 30),
        "univers les plus présents": top(C(e["u"] for e in entries if e.get("u")), 30),
        "fichiers": top(C(s for s, _ in verify.corpus().values())),
    }
    # Ce que disent les entrées (themes.py) : thèmes, idées récurrentes, registre émotionnel, fonction, culture.
    real = [e for e in entries if e["k"] not in INVENTED]
    th = C(t for e in entries for t in themes.themes_of(e))
    th["(aucun thème reconnu)"] = sum(1 for e in entries if not themes.themes_of(e))
    data["thèmes (lexique themes.py, plusieurs par entrée)"] = top(th)
    idx = themes.Index(entries)
    data["motifs : idées récurrentes (seuil de saturation)"] = [
        {"valeur": f"{m} (seuil {limit}){' — SATURÉ' if len(idx.motif_members.get(m, ())) >= limit else ''}",
         "entrées": len(idx.motif_members.get(m, ())), "part": round(len(idx.motif_members.get(m, ())) / n, 4)}
        for m, (_, limit) in sorted(themes.MOTIFS.items(), key=lambda kv: -len(idx.motif_members.get(kv[0], ())))]
    data["tons (tous)"] = top(C(t for e in entries for t in e["tone"]))
    data["degré de sérieux (ton principal)"] = top(C(SERIOUSNESS.get(e["tone"][0], "autre") for e in entries))
    data["fonction de la phrase (ton principal)"] = top(C(FUNCTION.get(e["tone"][0], "autre") for e in entries))
    data["forme"] = top(C("leçon ou maxime" if LESSON.search(themes.fold(e["t"])) else "observation, réplique, image, trait"
                          for e in entries))
    data["culture d'origine (registre principal)"] = top(C("texte Programme Sport" if e["k"] in INVENTED else
                                                           CULTURE.get(e["cat"][0], "autre") for e in entries))
    data["œuvres distinctes"] = [{"valeur": "œuvres", "entrées": len({e["w"]["title"] for e in real if e.get("w")}), "part": 0},
                                 {"valeur": "auteurs", "entrées": len({e["a"] for e in real if e.get("a")}), "part": 0}]
    return data


def markdown(d):
    out = [f"# Rapport de diversité éditoriale", "",
           "Instrument d'observation (EDITORIAL-2027 §12) : aucune ligne n'est une cible. Généré par "
           "`python3 -I tools/editorial/diversity.py`.", "", f"**Total : {d['total']} entrées.**", ""]
    for key, rows in d.items():
        if key == "total":
            continue
        out += [f"## {key[0].upper() + key[1:]}", "", "| valeur | entrées | part |", "| --- | ---: | ---: |"]
        out += [f"| {r['valeur']} | {r['entrées']} | {r['part'] * 100:.1f} % |" for r in rows]
        out.append("")
    return "\n".join(out)


def main(argv):
    d = report()
    if "--stdout" in argv:
        print(markdown(d))
        return 0
    os.makedirs(OUT, exist_ok=True)
    with open(os.path.join(OUT, "DIVERSITY.md"), "w", encoding="utf-8") as f:
        f.write(markdown(d) + "\n")
    with open(os.path.join(OUT, "diversity.json"), "w", encoding="utf-8") as f:
        json.dump(d, f, ensure_ascii=False, indent=1)
        f.write("\n")
    print(f"{d['total']} entrées → docs/generated/editorial/DIVERSITY.md")
    return 0


if __name__ == "__main__":
    sys.exit(main(sys.argv[1:]))
