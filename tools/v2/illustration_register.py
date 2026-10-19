#!/usr/bin/env python3
"""Registre de revue des illustrations et inventaire 0.47 (L-CL-22).

À partir des verdicts de la revue visuelle (relecteur puis contradicteur) des illustrations livrées en 0.47, et des
verdicts des deux relecteurs indépendants des postures rédigées, écrit :
  - exercise-visual-2027/src/main/resources/illustration-review-2027.json (ce que l'app montre, et pourquoi) ;
  - l'inventaire lisible (Markdown) des démonstrations incorrectes, trompeuses ou invérifiables de 0.47.

    python3 tools/v2/illustration_register.py <revues.json> <redaction.json> <pack.json> <registre.json> <inventaire.md> <date> [url de la planche]
        [--guides <guides.json> --lot <L-CL-xx>]

Règle de décision, dans l'ordre : posture rédigée admise par les deux relecteurs → AUTHORED ; guide corrigé admis par
deux relecteurs indépendants (--guides) → GUIDE ; guide admis → GUIDE ; planche d'origine jugée CORRECT ou MINOR par le
contradicteur → LEGACY ; sinon NONE (aucune image, consignes seules).
Sans passage du contradicteur, rien de ce que montrait la bêta 0.47 n'est admis.

`guides.json` (L-CL-23) : pour chaque guide corrigé puis relu, {"status": "ACCEPTED" | "REJECTED", "round": n,
"verdicts": ["MINOR", "CORRECT"], "lot": "L-CL-23"} ; ACCEPTED exige deux verdicts CORRECT ou MINOR au même tour.
Un "reasonFr" remplace la phrase par défaut (guide relu après une correction à la source, L-CL-24).

`redaction.json` : pour une posture de l'atelier (L-CL-24), {"status": "ACCEPTED", "lot": "L-CL-24", "round": n,
"verdicts": [...], "family": "..."} ; ACCEPTED avec un lot exige aussi deux verdicts CORRECT ou MINOR.
"""
import json
import sys

OK = {"CORRECT", "MINOR"}
LABEL = {"guide": "guide 2027", "rig": "figure 2027 convertie", "legacy": "planche d'origine"}
VERDICT_FR = {"CORRECT": "correcte", "MINOR": "défauts mineurs", "MISLEADING": "trompeuse", "INCORRECT": "incorrecte",
              "UNVERIFIABLE": "invérifiable", "MISSING": "absente"}


def variant(entry, name):
    return next((v for v in entry.get("variants", []) if v.get("variant") == name), None)


def issues_of(v, limit=6):
    out = []
    for p in v.get("phases", []):
        for i in p.get("issues", []):
            if not p.get("ok", True):
                out.append(f"{p.get('phase')} : {i}")
    if not out and v.get("verdict") not in OK:
        out.append(v.get("summary", ""))
    return [o for o in out if o][:limit]


def option(args, name):
    if name not in args:
        return None
    i = args.index(name)
    value = args[i + 1]
    del args[i:i + 2]
    return value


def main():
    args = sys.argv[1:]
    guides_p, lot = option(args, "--guides"), option(args, "--lot") or "L-CL-22"
    reviews_p, authoring_p, pack_p, register_p, inventory_p, date = args[0:6]
    sheet_url = args[6] if len(args) > 6 else None
    corrected = json.load(open(guides_p, encoding="utf-8")) if guides_p else {}
    for gid, g in corrected.items():
        ok = [v for v in g.get("verdicts", []) if v in OK]
        assert g.get("status") != "ACCEPTED" or len(ok) >= 2, f"{gid} : ACCEPTED sans deux verdicts favorables"
    reviews = json.load(open(reviews_p, encoding="utf-8"))
    authoring = json.load(open(authoring_p, encoding="utf-8"))
    for aid, a in authoring.items():
        if a.get("status") == "ACCEPTED" and a.get("lot"):
            # Niveau 1 (machines guidées simples, décision du propriétaire du 18 octobre 2026) : un relecteur et son contradicteur.
            need = 1 if a.get("level") == 1 else 2
            assert len([v for v in a.get("verdicts", []) if v in OK]) >= need, f"{aid} : ACCEPTED sans {need} verdict(s) favorable(s)"
    pack = json.load(open(pack_p, encoding="utf-8"))
    names = {e["id"]: e["fr"] for e in pack["exercises"]}
    entries, rows = {}, []
    for tid in sorted(names):
        r = reviews.get(tid)
        a = authoring.get(tid)
        shipped = (r or {}).get("shipped", "legacy")
        sv = variant(r, shipped) if r else None
        legacy = variant(r, "legacy") if r else None
        guide = variant(r, "guide") if r else None
        verdict047 = sv.get("verdict") if sv else "UNVERIFIABLE"
        skeptic = bool((r or {}).get("skeptic"))
        ok047 = (shipped == "guide" and guide and guide.get("verdict") in OK) or (legacy and legacy.get("verdict") in OK)
        issues047 = issues_of(sv) if sv else ["non relu"]
        g = corrected.get(tid)
        if a and a.get("status") == "ACCEPTED" and a.get("lot"):
            given = [VERDICT_FR[v] for v in a["verdicts"]]
            if a.get("level") == 1:
                show, reason = "AUTHORED", (f"Machine guidée dessinée simplement (atelier {a['lot']}, niveau 1) : placement, réglage essentiel et amplitude "
                                            f"admis par un relecteur et son contradicteur au tour {a.get('round', 1)} ({given[0]}).")
            else:
                verdicts = f"tous deux : {given[0]}" if len(set(given)) == 1 else " et ".join(given)
                show, reason = "AUTHORED", (f"Posture rédigée en angles articulaires avec son matériel (atelier {a['lot']}), admise par deux relecteurs "
                                            f"indépendants et leur contradicteur au tour {a.get('round', 1)} ({verdicts}), étape par étape.")
        elif a and a.get("status") == "ACCEPTED":
            show, reason = "AUTHORED", "Posture rédigée en angles articulaires, admise par deux relecteurs indépendants, étape par étape."
        elif g and g.get("status") == "ACCEPTED" and g.get("reasonFr"):
            show, reason = "GUIDE", g["reasonFr"]
        elif g and g.get("status") == "ACCEPTED":
            given = [VERDICT_FR[v] for v in g["verdicts"]]
            verdicts = f"tous deux : {given[0]}" if len(set(given)) == 1 else " et ".join(given)
            show, reason = "GUIDE", (f"Guide 2027 corrigé ({g.get('lot', lot)}) après la revue 0.47, admis par deux relecteurs indépendants et leur contradicteur "
                                     f"au tour {g.get('round', 1)} ({verdicts}) : étapes, erreurs dessinées et 3D.")
        elif ok047 and not skeptic:
            show, reason = "NONE", "Démonstration retirée : le verdict favorable de la revue n'a pas encore été soumis au contradicteur."
        elif shipped == "guide" and guide and guide.get("verdict") in OK:
            show, reason = "GUIDE", f"Guide 2027 jugé {VERDICT_FR[guide['verdict']]} par la revue et son contradicteur."
        elif legacy and legacy.get("verdict") in OK:
            show, reason = "LEGACY", f"Planche d'origine jugée {VERDICT_FR[legacy['verdict']]} par la revue et son contradicteur."
        else:
            why = []
            if a and a.get("status") == "CANNOT":
                why.append("pas montrable de profil sans matériel : " + (a.get("reason") or ""))
            elif a and a.get("status") == "REJECTED":
                why.append("posture rédigée encore refusée par la relecture")
            why.append("aucune illustration existante n'est fidèle")
            show, reason = "NONE", "Démonstration retirée : " + " ; ".join(w.strip() for w in why if w) + "."
        entries[tid] = {"show": show, "reasonFr": reason, "issuesFr": issues047, "shipped047": shipped,
                        "verdict047": verdict047, "reviewed": date}
        rows.append((tid, names[tid], shipped, verdict047, show + (f" (corrigé, {g.get('lot', lot)})" if g and g.get("status") == "ACCEPTED" else ""),
                     issues047, skeptic or not ok047))
    register = {"version": f"{lot} · {date}",
                "methodFr": "Revue visuelle de chaque étape (Départ, Geste, Retour) contre le nom, les consignes écrites, la vue et les muscles : "
                            "un relecteur pour ce que montrait la bêta 0.47, puis un contradicteur pour chaque verdict favorable ; deux relecteurs indépendants pour chaque "
                            "posture rédigée" + (" et pour chaque guide corrigé" if corrected else "") + ". Ce n'est pas une validation biomécanique professionnelle.",
                "entries": entries}
    json.dump(register, open(register_p, "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    count = lambda pred: sum(1 for row in rows if pred(row))
    with open(inventory_p, "w", encoding="utf-8") as md:
        md.write("# Inventaire des illustrations de la bêta 0.47.0 (L-CL-22)\n\n")
        md.write("Revue visuelle, étape par étape, de ce que la bêta 0.47 montrait pour chacun des 201 exercices.\n")
        md.write("La revue confronte chaque étape au nom, aux consignes écrites, à la vue annoncée et aux muscles.\n")
        md.write("Pour chaque exercice : un relecteur ; chaque verdict favorable (correcte, défauts mineurs) passe ensuite par un contradicteur qui cherche à le réfuter.\n")
        md.write("**Revue visuelle, pas une validation biomécanique professionnelle.**\n\n")
        if sheet_url:
            md.write("## Planche de contrôle\n\n")
            md.write(f"Planche publiée (images synthétiques, privée au propriétaire jusqu'à partage) : <{sheet_url}>.\n")
            md.write("Pour chaque exercice, on y voit chaque étape de ce que montrait la bêta 0.47 et chaque étape de ce que l'app montre\n")
            md.write("désormais (rendu natif Android, Robolectric), avec le verdict et les défauts. Une intégration qui affiche autre chose\n")
            md.write("que cette planche est en défaut.\n\n")
            md.write("Régénérer : `IllustrationAudit2027Capture` (AUDIT_DIR), puis le registre (`tools/v2/illustration_register.py`).\n\n")
        md.write("## Synthèse\n\n| | Nombre |\n| --- | --- |\n")
        for v in ["CORRECT", "MINOR", "MISLEADING", "INCORRECT", "UNVERIFIABLE"]:
            md.write(f"| Verdict sur la bêta 0.47 : {VERDICT_FR[v]} | {count(lambda r: r[3] == v)} |\n")
        for s in ["AUTHORED", "GUIDE", "LEGACY", "NONE"]:
            md.write(f"| Montré désormais : {s} | {count(lambda r: r[4].split(' ')[0] == s)} |\n")
        md.write(f"| Verdict favorable non soumis au contradicteur | {count(lambda r: not r[6])} |\n")
        md.write("\n## Exercice par exercice\n\n| Exercice | Livré 0.47 | Verdict 0.47 | Défauts relevés | Montré désormais |\n| --- | --- | --- | --- | --- |\n")
        for tid, fr, shipped, v, show, issues, skeptic in rows:
            cell = "<br>".join(i.replace("|", "/") for i in issues) if v not in OK or issues else "—"
            seen = "" if skeptic else " (contradicteur non passé)"
            md.write(f"| {fr} (`{tid}`) | {LABEL.get(shipped, shipped)} | {VERDICT_FR.get(v, v)}{seen} | {cell or '—'} | {show} |\n")
    print(f"{len(entries)} entrées → {register_p} ; inventaire → {inventory_p}")


if __name__ == "__main__":
    main()
