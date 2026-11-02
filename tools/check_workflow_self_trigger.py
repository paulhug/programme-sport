#!/usr/bin/env python3
"""Interdit a un workflow de pouvoir se declencher lui-meme sans borne.

Pourquoi cet outil existe
-------------------------
Le 1er octobre 2026, une sonde de diagnostic des droits CI a produit 196 runs en
six minutes. Elle etait declenchee par `on: push` avec un filtre `paths`, et son
travail consistait a creer des references de tag pour mesurer un droit d'ecriture.

Creer une reference de tag EST un evenement `push`. Chaque essai relancait donc la
sonde, qui relancait des essais.

Le filtre `paths` n'a rien retenu, et c'est le point qui avait ete raisonne au lieu
d'etre mesure : sur un push de tag, `paths` est evalue sur les fichiers du commit
pointe, pas sur ceux du push. Le fichier de la sonde faisait partie de ce commit,
donc le filtre passait a chaque tour.

Deux faits mesures pendant l'incident, et qui expliquent pourquoi ce controle ne
peut pas se reposer sur les protections de la plateforme :

1. La protection anti-boucle de GitHub ne couvre PAS les jetons personnels. Les
   references creees par le jeton d'Actions ne declenchaient rien ; celles creees
   par un PAT declenchaient un run. La protection doit donc venir de la FORME du
   declencheur, jamais du jeton employe.
2. Une mesure prise pendant sa propre inondation ne vaut rien : a 23:03 la sonde
   rendait 201/403 selon le commit, a 23:07 elle rendait 403 partout, temoin
   compris. Un instrument qui multiplie les runs detruit ce qu'il mesure.

Ce que ce controle impose
-------------------------
1. Tout declencheur `push` doit borner les REFERENCES, pas seulement les chemins :
   `branches`, `branches-ignore`, `tags` ou `tags-ignore`. Un `push` nu, ou filtre
   par `paths` seul, est refuse — c'est exactement la forme qui a boucle.
2. Un workflow qui peut ECRIRE dans le depot (`contents: write`) et qui est
   declenche par `push` doit declarer un bloc `concurrency`, pour que le nombre de
   runs simultanes reste borne meme si une voie de recursion subsiste.
3. Un tel workflow doit borner ses branches par une liste d'autorisation
   (`branches`), pas par une liste d'exclusion (`branches-ignore`) : une exclusion
   laisse passer toute branche future, y compris celles qu'un agent creera.
4. Un chemin `issue_comment` utilisant un secret autre que GITHUB_TOKEN ou une
   affectation d'agent exige `types: [created]`, un auteur litteral et une commande
   exacte dans le `if` DU JOB. `pull_request_target` et la fusion automatique sont
   refuses. Une affectation Copilot exige une base litterale hors `main`, reliee
   au payload de l'API (contrat github-script de #308).

`cancel-in-progress` n'est pas exige : il est pertinent pour une sonde idempotente,
nuisible pour une publication qu'on ne veut pas interrompre a mi-chemin. Le choix
reste au workflow ; c'est l'existence de la borne qui est verifiee.

Methode
-------
Pas d'analyseur YAML : aucune dependance n'est installee sur le banc local, et les
autres controles de ce dossier suivent la meme regle. Lecture ligne a ligne, ce qui
suffit pour des blocs de tete aussi stables.

Le controle des commentaires est volontairement conservateur : mappings YAML en
bloc, listes simples et conditions composees uniquement d'egalites conjointes.
Les alias, mappings en ligne et formes privilegiees non reconnues sont refuses,
pas interpretes comme des garanties. Il ne prouve ni l'idempotence d'un programme
JavaScript, ni le contenu d'une action externe, ni les permissions reelles d'un PAT.
Les appels dynamiques/indirects et les jetons construits hors `secrets` ne peuvent
pas etre identifies exhaustivement par cet analyseur statique.
"""

from __future__ import annotations

import os
import re
import sys
from dataclasses import dataclass, field

WORKFLOW_DIR = os.path.join(".github", "workflows")

#: Cles qui bornent reellement les references atteintes par un `push`.
REF_FILTERS = ("branches", "branches-ignore", "tags", "tags-ignore")

TOP_KEY_RE = re.compile(r"^([A-Za-z_][A-Za-z0-9_-]*):\s*(.*?)\s*$")
SUB_KEY_RE = re.compile(r"^(\s+)([A-Za-z_][A-Za-z0-9_-]*):\s*(.*?)\s*$")
CONTENTS_WRITE_RE = re.compile(r"^\s*contents:\s*(['\"]?)write\1\s*$")


@dataclass
class CommentField:
    key: str
    value: str
    children: list = field(default_factory=list)


def comment_fields(raw_lines: list[str]) -> list[CommentField]:
    """Lecture bornee du sous-ensemble YAML utile, sans lire les scripts en YAML."""
    root = CommentField("", "")
    stack = [(-1, root)]
    i = 0
    while i < len(raw_lines):
        raw = raw_lines[i]
        i += 1
        text = strip_comment(raw).strip()
        if not text:
            continue
        indent = len(raw) - len(raw.lstrip())
        while stack[-1][0] >= indent:
            stack.pop()
        match = re.fullmatch(r"""(?:-\s+)?(['"]?)([\w-]+|<<)\1:\s*(.*)""", text)
        node = CommentField(match[2], match[3]) if match else CommentField("", text)
        stack[-1][1].children.append(node)
        if re.fullmatch(r"[|>][-+]?[1-9]?", node.value):
            folded = node.value.startswith(">")
            body = []
            while i < len(raw_lines):
                line = raw_lines[i]
                if line.strip() and len(line) - len(line.lstrip()) <= indent:
                    break
                body.append(line)
                i += 1
            node.value = (" " if folded else "\n").join(s.strip() for s in body)
        stack.append((indent, node))
    return root.children


def walk_fields(nodes: list[CommentField]):
    for node in nodes:
        yield node
        yield from walk_fields(node.children)


def scalar(value: str) -> str:
    if len(value) >= 2 and value[0] == value[-1] and value[0] in "'\"":
        return value[1:-1]
    return value


def conjuncts(expression: str) -> list[tuple[str, str]]:
    """Accepte uniquement des egalites &&, avec parentheses et wrapper facultatif."""
    expression = expression.strip()
    if expression.startswith("${{") and expression.endswith("}}"):
        expression = expression[3:-2].strip()
    token = re.compile(
        r"\s*(?:(github\.[\w.]+)\s*==\s*('[^'\n]*'|null|true|false|\d+)|(&&|[()]))"
    )
    atoms = []
    depth, pos, need_atom = 0, 0, True
    while pos < len(expression):
        match = token.match(expression, pos)
        if not match:
            return []
        pos = match.end()
        left, right, operator = match.groups()
        if left and need_atom:
            atoms.append((left, right))
            need_atom = False
        elif operator == "(" and need_atom:
            depth += 1
        elif operator == ")" and not need_atom and depth:
            depth -= 1
        elif operator == "&&" and not need_atom:
            need_atom = True
        else:
            return []
    return atoms if not need_atom and depth == 0 else []


JS_TOKEN_RE = re.compile(
    r"""//[^\n]*|/\*[\s\S]*?\*/|'(?:\\.|[^'\\])*'|"(?:\\.|[^"\\])*"|"""
    r"""`(?:\\.|[^`\\])*`|[A-Za-z_$][\w$]*|[^\s]"""
)


def js_tokens(script: str) -> list[str]:
    return [t for t in JS_TOKEN_RE.findall(script) if not t.startswith(("//", "/*"))]


def copilot_base_checked(tokens: list[str]) -> bool:
    """Reconnaissance du payload direct de #308, pas execution/interpretation de JS."""
    parents, pairs, stack = {}, {}, []
    for i, token in enumerate(tokens):
        if token in ("{", "[", "("):
            parents[i] = stack[-1] if stack else None
            stack.append(i)
        elif token in ("}", "]", ")"):
            if not stack or tokens[stack[-1]] != {"}": "{", "]": "[", ")": "("}[token]:
                return False
            pairs[stack.pop()] = i
    if stack:
        return False

    def properties(start):
        end = pairs[start]
        props = []
        i = start + 1
        while i < end:
            props.append((scalar(tokens[i]), i))
            i += 1
            while i < end and tokens[i] != ",":
                i = pairs[i] + 1 if i in pairs else i + 1
            i += 1
        return props

    def branch(value):
        value = scalar(value)
        return (
            re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9._/-]*", value) is not None
            and value.removeprefix("refs/heads/") != "main"
            and ".." not in value and "//" not in value
            and not value.endswith(("/", ".", ".lock"))
        )

    assignments = [i for i, t in enumerate(tokens)
                   if scalar(t) == "agent_assignment" and tokens[i + 1:i + 2] == [":"]]
    calls = [i for i, t in enumerate(tokens)
             if scalar(t) == "assignees" and tokens[i + 1:i + 2] == [":"]]
    if not assignments or len(calls) != len(assignments):
        return False
    for index in assignments:
        obj = index + 2
        if tokens[obj:obj + 1] != ["{"] or obj not in pairs:
            return False
        payload = parents[obj]
        if payload is None or tokens[payload] != "{":
            return False
        # L'objet doit etre le second argument du POST, pas un exemple/objet inutilise.
        prefix = tokens[max(0, payload - 6):payload]
        if prefix != ["github", ".", "request", "(",
                      "'POST /repos/{owner}/{repo}/issues/{issue_number}/assignees'", ","]:
            return False
        props = properties(payload)
        if len({key for key, _ in props}) != len(props):
            return False
        if any(key in (".", "[") for key, _ in props):
            return False
        if next((p for key, p in props if key == "agent_assignment"), None) != index:
            return False
        assignee = next((p for key, p in props if key == "assignees"), None)
        if assignee is None or tokens[assignee + 1:assignee + 6] != [
            ":", "[", "'copilot-swe-agent[bot]'", "]", ","
        ]:
            return False
        bases = [p for key, p in properties(obj) if key == "base_branch"]
        if len(bases) != 1 or any(key in (".", "[") for key, _ in properties(obj)):
            return False
        pos = bases[0] + 1
        if tokens[pos] == ":":
            literal = tokens[pos + 1]
            if literal[:1] not in ("'", '"') or tokens[pos + 2] not in (",", "}"):
                return False
        elif tokens[pos] in (",", "}"):
            # Une seule declaration const, au niveau racine du script.
            declarations = [i for i, t in enumerate(tokens)
                            if t == "const" and tokens[i + 1:i + 3] == ["base_branch", "="]]
            if len(declarations) != 1:
                return False
            declaration = declarations[0]
            if declaration + 4 >= len(tokens):
                return False
            if any(start < declaration < end for start, end in pairs.items()
                   if tokens[start] == "{"):
                return False
            literal = tokens[declaration + 3]
            if literal[:1] not in ("'", '"') or tokens[declaration + 4] != ";":
                return False
        else:
            return False
        if not branch(literal):
            return False
    return True


def comment_failures(raw_lines: list[str]) -> list[str]:
    fields = comment_fields(raw_lines)
    triggers = [n for n in fields if n.key == "on"]
    if not any("issue_comment" in n.value or any(c.key == "issue_comment" for c in n.children)
               for n in triggers):
        return []
    jobs = [job for n in fields if n.key == "jobs"
            for job in ([n] if n.value else n.children)]
    global_fields = [n for n in fields if n.key not in ("jobs", "on")]

    def privileged(nodes):
        for node in walk_fields(nodes):
            # Tout secret non standard peut etre un PAT, quel que soit son nom.
            if re.search(r"\bsecrets\b", node.value):
                rest = re.sub(r"\bsecrets(?:\.GITHUB_TOKEN\b|\[\s*'GITHUB_TOKEN'\s*\])",
                              "", node.value)
                if re.search(r"\bsecrets\b", rest):
                    return True
            if assignment(node):
                return True
        return False

    def assignment(node):
        if node.key == "uses":
            return "copilot" in node.value.lower()
        if node.key not in ("script", "run") and not node.value.startswith(("{", "[")):
            return False
        tokens = js_tokens(node.value)
        return any(re.search(r"copilot|agent_assignment|assignees|add-assignee", t, re.I)
                   for t in tokens)

    guarded = [job for job in jobs if privileged([job]) or privileged(global_fields)]
    if not guarded:
        return []
    out = []

    def fail(rule, detail):
        out.append(f"issue_comment [{rule}] : {detail}")

    comments = [c for n in triggers for c in n.children if c.key == "issue_comment"]
    types = comments[0].children if len(comments) == 1 else []
    created = len(types) == 1 and types[0].key == "types" and (
        re.fullmatch(r"\[\s*(['\"]?)created\1\s*\]", types[0].value)
        or (not types[0].value and len(types[0].children) == 1
            and scalar(types[0].children[0].value.removeprefix("- ")) == "created")
    )
    if not created:
        fail("types", "exiger uniquement `types: [created]` (pas de wildcard/edited).")
    if any("pull_request_target" in n.value
           or any(c.key == "pull_request_target" for c in n.children) for n in triggers):
        fail("source", "`pull_request_target` interdit sur ce chemin privilegie.")
    # Refus explicite des syntaxes dont la resolution exigerait un analyseur YAML.
    structural = [n for n in walk_fields(fields) if n.key not in ("run", "script")]
    if (len(triggers) != 1 or any(
        n.key == "<<" or n.value.startswith(("&", "*", "{")) for n in structural
    )):
        fail("syntaxe", "alias/mapping en ligne ou declencheur ambigu non verifiable.")
    for job in guarded:
        conditions = [n.value for n in job.children if n.key == "if"]
        atoms = conjuncts(conditions[0]) if len(conditions) == 1 else []
        identities = [value for key, value in atoms
                      if key in ("github.event.comment.user.login", "github.actor")]
        if not any(re.fullmatch(r"'[A-Za-z0-9-]+'", value) for value in identities):
            fail("auteur", f"job {job.key} : exiger une identite litterale dans le `if` du job.")
        commands = [value for key, value in atoms if key == "github.event.comment.body"]
        if len(commands) != 1 or not re.fullmatch(r"'/[A-Za-z0-9_-]+'", commands[0]):
            fail("commande", f"job {job.key} : exiger une commande unique exacte avec `==` et `&&`.")
        for node in walk_fields([job]):
            if assignment(node) and (node.key != "script" or not copilot_base_checked(js_tokens(node.value))):
                fail("base", f"job {job.key} : payload Copilot non verifiable ; exiger une "
                     "`base_branch` constante, explicite et differente de `main` (#308).")
    for node in walk_fields(fields):
        if node.key in ("script", "run"):
            code = " ".join(js_tokens(node.value))
            if re.search(r"enablePullRequestAutoMerge|pulls\s*\.\s*merge|"
                         r"gh\s+pr\s+merge|/pulls/[^'\"\s]+/merge", code):
                fail("fusion", "fusion automatique interdite dans ce workflow privilegie.")
        if node.key == "uses" and re.search(r"auto.?merge|merge.?pull", node.value, re.I):
            fail("fusion", "action de fusion automatique interdite dans ce workflow privilegie.")
    return out


def strip_comment(line: str) -> str:
    """Retire un commentaire de fin de ligne, sans casser une valeur entre quotes."""
    out = []
    quote = None
    for ch in line:
        if quote:
            out.append(ch)
            if ch == quote:
                quote = None
            continue
        if ch in "'\"":
            quote = ch
            out.append(ch)
            continue
        if ch == "#":
            break
        out.append(ch)
    return "".join(out).rstrip()


def parse(path: str) -> dict:
    """Rend les quelques proprietes de tete dont ce controle a besoin."""
    with open(path, encoding="utf-8") as fh:
        raw_lines = fh.read().splitlines()
    lines = []
    for raw in raw_lines:
        text = strip_comment(raw)
        if text.strip():
            lines.append(text)

    info = {
        "has_push": False,
        "push_inline": False,
        "push_filters": set(),
        "can_write": False,
        "has_concurrency": False,
        "comment_failures": comment_failures(raw_lines),
    }

    # `contents: write` a n'importe quelle profondeur : au niveau du workflow comme
    # au niveau d'un job. Sur-detecter est le bon sens de l'erreur pour un garde-fou.
    for text in lines:
        if CONTENTS_WRITE_RE.match(text):
            info["can_write"] = True

    i = 0
    while i < len(lines):
        text = lines[i]
        top = TOP_KEY_RE.match(text)
        if not top:
            i += 1
            continue
        key, value = top.group(1), top.group(2)

        if key == "concurrency":
            info["has_concurrency"] = True
            i += 1
            continue

        if key != "on":
            i += 1
            continue

        # Forme en ligne : `on: push` ou `on: [push, pull_request]`.
        if value:
            events = value.strip("[] ").split(",")
            if any(e.strip().strip("'\"") == "push" for e in events):
                info["has_push"] = True
                info["push_inline"] = True
            i += 1
            continue

        # Forme en bloc. On descend dans `push:` et on releve ses filtres.
        i += 1
        in_push = False
        push_indent = None
        while i < len(lines):
            sub = SUB_KEY_RE.match(lines[i])
            if not sub:
                if TOP_KEY_RE.match(lines[i]):
                    break
                i += 1
                continue
            indent, name = len(sub.group(1)), sub.group(2)

            if in_push and indent > push_indent:
                if name in REF_FILTERS:
                    info["push_filters"].add(name)
                i += 1
                continue

            if in_push and indent <= push_indent:
                in_push = False

            if name == "push":
                info["has_push"] = True
                in_push = True
                push_indent = indent
            i += 1
        continue

    return info


def failures(name: str, info: dict) -> list[str]:
    out = [f"{name} : {message}" for message in info.get("comment_failures", [])]
    if not info["has_push"]:
        return out

    bounded = bool(info["push_filters"])
    if not bounded:
        detail = "`on: push` en ligne" if info["push_inline"] else "aucun filtre de reference"
        out.append(
            f"{name} : declencheur `push` non borne ({detail}). "
            "Un filtre `paths` seul n'exclut PAS les pushes de tags : une ecriture de "
            "reference par le workflow le relance. Declarer `branches`, `branches-ignore`, "
            "`tags` ou `tags-ignore`."
        )

    if info["can_write"]:
        if not info["has_concurrency"]:
            out.append(
                f"{name} : accorde `contents: write` et se declenche sur `push` sans bloc "
                "`concurrency`. Le nombre de runs simultanes doit rester borne meme si une "
                "voie de recursion subsiste."
            )
        if bounded and "branches" not in info["push_filters"]:
            out.append(
                f"{name} : accorde `contents: write` et borne ses references par exclusion "
                "seulement. Utiliser une liste d'autorisation `branches` : une exclusion "
                "laisse passer toute branche future."
            )
    return out


def main() -> int:
    if not os.path.isdir(WORKFLOW_DIR):
        print(f"check_workflow_self_trigger : repertoire {WORKFLOW_DIR} absent.", file=sys.stderr)
        return 1

    names = sorted(n for n in os.listdir(WORKFLOW_DIR) if n.endswith((".yml", ".yaml")))
    problems = []
    pushers = 0
    for name in names:
        info = parse(os.path.join(WORKFLOW_DIR, name))
        if info["has_push"]:
            pushers += 1
        problems.extend(failures(name, info))

    if problems:
        print("check_workflow_self_trigger : un workflow peut se declencher lui-meme.", file=sys.stderr)
        for p in problems:
            print(f"  - {p}", file=sys.stderr)
        return 1

    print(
        f"check_workflow_self_trigger : OK — {len(names)} workflows, "
        f"{pushers} declenches sur push, tous bornes."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
