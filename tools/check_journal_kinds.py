#!/usr/bin/env python3
"""Tout `kind` ecrit au journal doit figurer dans `Journal.kinds`, sinon l'ecriture jette.

`Repository.append` termine par
`require(Journal.validate(...).isEmpty()) { "Donnees invalides : verifier la saisie" }`, et
`Journal.validate` refuse toute entree dont le `kind` n'appartient pas a `Journal.kinds`.
Ecrire un `kind` absent de cet ensemble ne produit donc ni entree ignoree ni message : une
`IllegalArgumentException` remonte la pile d'appel. Si l'appelant est un `scope.launch` de
composition — le cas de toutes les actions d'ecran — elle atteint le gestionnaire d'exceptions
du fil principal, et Android ferme l'application.

DEFAUT REEL SUR LEQUEL CE CONTROLE A ETE VALIDE, pas un cas construit. Le cycle 0.38 a livre
les comptes rendus de synchronisation : `AppModel.recordSyncRun` ecrit
`repo.put("sync_run", ...)`, `DataInventory` protege « sync_run » de l'effacement par
categorie, `Snapshot.syncRuns` le relit — et personne n'a ajoute « sync_run » a
`Journal.kinds`. Resultat sur la beta 0.38 physique : « Centre de synchronisation » →
« Verifier maintenant » fermait l'application a chaque pression, quel que soit l'etat de Health
Connect, autorisations accordees ou non. Aucun test JVM ne l'a vu : `data-local` n'a pas de
suite, et aucun parcours `app-ui` n'appuyait sur ce bouton.

Meme famille que `check_destinations` et `check_modal_routes` : deux listes qui doivent
coincider, un compilateur qui ne peut pas le savoir, et une chaine de caracteres entre les
deux. La difference ici : le defaut ne se contente pas de ne rien faire, il ferme
l'application.

Portee. Les litteraux seulement : `put("x", ...)` et `append("x", ...)`. Les appels dont le
`kind` est une variable (`append(kind, ...)` dans la restauration de sauvegarde, `append(it.kind
, ...)` dans la fusion) transmettent un `kind` deja present au journal ou deja valide, et ne
peuvent pas etre resolus sans analyse de flot. Le controle n'affirme donc pas couvrir
l'ensemble des ecritures — il couvre celles qu'un developpeur ecrit a la main en ajoutant une
fonctionnalite, c'est-a-dire exactement la ou le defaut est ne.
"""
from __future__ import annotations

import pathlib
import re
import sys

ROOT = pathlib.Path(__file__).resolve().parent.parent
JOURNAL = ROOT / "engine-core/src/main/kotlin/com/programmesport/Journal.kt"
MODULES = ("app-ui", "engine-core", "connectors", "data-local", "content", "domain-model")
STORE = "data-local/src/main/kotlin/com/programmesport/LocalStore.kt"

KINDS_RE = re.compile(r"\bval\s+kinds\s*=\s*setOf\s*\((.*?)\n\s*\)", re.DOTALL)
LITERAL_RE = re.compile(r'"([^"\\]*)"')
# Dans le depot, les deux fonctions qui ecrivent au journal sont `Repository.put` et le
# `Repository.append` prive. Ailleurs, `put` et `append` designent des choses entierement
# differentes — un `StringBuilder`, un objet JSON, une `Map` — et les ramasser noierait le
# controle sous des faux positifs qui lui feraient perdre toute valeur.
STORE_WRITE_RE = re.compile(r'(?<![A-Za-z0-9_.])(put|append)\s*\(\s*"([a-z][a-z0-9_]*)"')
# Hors du magasin, une ecriture passe forcement par le depot, nomme `repo` partout.
CALLER_WRITE_RE = re.compile(r'\b(?:repo|repository)\.put\s*\(\s*"([a-z][a-z0-9_]*)"')


def declared_kinds(text: str) -> set[str]:
    match = KINDS_RE.search(text)
    if not match:
        raise SystemExit("check_journal_kinds : `Journal.kinds` est introuvable.")
    body = re.sub(r"//[^\n]*", "", match.group(1))
    return set(LITERAL_RE.findall(body))


def written_kinds(sources: dict[str, str]) -> dict[str, set[str]]:
    """`kind` litteral -> fichiers qui l'ecrivent."""
    found: dict[str, set[str]] = {}
    for path, text in sources.items():
        matches = (
            [kind for _, kind in STORE_WRITE_RE.findall(text)]
            if path.replace("\\", "/") == STORE
            else CALLER_WRITE_RE.findall(text)
        )
        for kind in matches:
            found.setdefault(kind, set()).add(path)
    return found


def problems_in(declared: set[str], written: dict[str, set[str]]) -> list[str]:
    return [
        f"« {kind} » est ecrit au journal ({', '.join(sorted(written[kind]))}) mais absent de "
        "`Journal.kinds` : `append` jettera, et l'exception fermera l'application si "
        "l'appelant est une action d'ecran."
        for kind in sorted(set(written) - declared)
    ]


def sources() -> dict[str, str]:
    files: dict[str, str] = {}
    for module in MODULES:
        for path in (ROOT / module / "src/main").rglob("*.kt"):
            files[str(path.relative_to(ROOT))] = path.read_text(encoding="utf-8")
    return files


def main() -> int:
    declared = declared_kinds(JOURNAL.read_text(encoding="utf-8"))
    written = written_kinds(sources())
    problems = problems_in(declared, written)
    if problems:
        print("check_journal_kinds : ECRITURE QUI FERMERAIT L'APPLICATION", file=sys.stderr)
        for problem in problems:
            print(f"  · {problem}", file=sys.stderr)
        return 1
    print(
        f"check_journal_kinds : OK — {len(written)} `kind` ecrits en clair, "
        f"tous declares parmi les {len(declared)} du journal."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
