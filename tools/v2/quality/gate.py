#!/usr/bin/env python3
"""Controle de qualite visuelle V2 (chantier D de docs/CLAUDE-PARALLEL-V2.md).

Garde-fous ETROITS contre le retour de vestiges V1 dans `app-ui`, lus sur l'arbre de travail
ou, en lecture seule, sur n'importe quel commit (`--ref`), sans jamais rien ecrire dans le depot.

Chaque regle a ete calibree sur du code reel de Work, pas sur des cas construits
(voir test_gate.py et docs/contracts/VISUAL-QUALITY-V2.md) :

  figures.stick         bonhomme baton : traits droits entre articulations d'une pose
                        (b771707 : ExerciseDetails.kt et BodyMap.kt ; b8f60a3 : aucun)
  motion.ungated        animation hors de l'interrupteur unique `rememberSportMotion`
                        (b8f60a3 : AdaptiveRoadmapScreen, CoachScreen, ProductHomeScreens x2)
  buttons.fake          action principale vide annoncee comme activable
  buttons.empty-primary appui long seul derriere un `onClick = {}` (b8f60a3 : AssistantScreen)
  drilldown.fake        tuile de metrique dont la destination est vide
  drilldown.no-value    tuile de metrique dont la « valeur » est une fleche (b8f60a3 : ProductHomeScreens x2)
  placeholders.text     texte provisoire visible (lorem, TODO, « bientot disponible »...)
  placeholders.asset    ressource au nom provisoire
  legacy.deprecated     appel d'un composable annote @Deprecated
  legacy.registry       appel d'un composant declare obsolete dans registry.json
  states.missing        ecran inscrit dans registry.json sans preuve d'un etat exige

et un inventaire factuel (jamais bloquant) des fichiers d'interface par generation de composants.

Ce n'est PAS un linter general : il ne juge ni l'esthetique ni la mise en page, et il prefere
se taire plutot que de signaler a tort. Work l'execute en mode strict dans build-preview.yml.

Usage :
  python3 tools/v2/quality/gate.py                      # arbre de travail
  python3 tools/v2/quality/gate.py --ref b8f60a3        # un commit, en lecture seule
  python3 tools/v2/quality/gate.py --ref X --since Y --markdown rapport.md --json rapport.json
Code de sortie : 1 s'il y a une erreur (ou un avertissement avec --strict), 0 sinon.
"""
from __future__ import annotations

import argparse
import dataclasses
import hashlib
import json
import pathlib
import re
import subprocess
import sys
from typing import Iterable

HERE = pathlib.Path(__file__).resolve().parent
ROOT = HERE.parent.parent.parent
REGISTRY = HERE / "registry.json"

ERROR, WARNING, INFO = "error", "warning", "info"


# --------------------------------------------------------------------------------------------
# Sources : arbre de travail ou commit git (lecture seule)
# --------------------------------------------------------------------------------------------

class Tree:
    """Fichiers d'un arbre. `ref=None` : le disque ; sinon `git ls-tree` / `git cat-file`."""

    def __init__(self, root: pathlib.Path = ROOT, ref: str | None = None):
        self.root = root
        self.ref = ref
        self._cache: dict[str, str] = {}
        if ref is not None:
            self.sha = self._git("rev-parse", "--verify", f"{ref}^{{commit}}").strip()
        else:
            self.sha = None

    def _git(self, *args: str, data: bytes | None = None) -> str:
        out = subprocess.run(["git", "-C", str(self.root), *args], input=data,
                             capture_output=True, check=False)
        if out.returncode != 0:
            raise SystemExit(f"gate : git {' '.join(args)} a echoue : {out.stderr.decode(errors='replace').strip()}")
        return out.stdout.decode("utf-8", errors="replace")

    def files(self, prefix: str) -> list[str]:
        prefix = prefix.rstrip("/")
        if self.ref is None:
            base = self.root / prefix
            if not base.exists():
                return []
            return sorted(str(p.relative_to(self.root)) for p in base.rglob("*") if p.is_file())
        listed = self._git("ls-tree", "-r", "--name-only", self.sha, "--", prefix)
        return sorted(line for line in listed.splitlines() if line)

    def read(self, path: str) -> str:
        if path not in self._cache:
            if self.ref is None:
                self._cache[path] = (self.root / path).read_text(encoding="utf-8", errors="replace")
            else:
                self._cache[path] = self._git("show", f"{self.sha}:{path}")
        return self._cache[path]

    def changed_since(self, base: str, prefix: str) -> set[str]:
        """Fichiers modifies entre `base` et cet arbre (git uniquement)."""
        target = self.sha if self.sha else None
        args = ["diff", "--name-only", base] + ([target] if target else []) + ["--", prefix]
        return set(line for line in self._git(*args).splitlines() if line)

    def label(self) -> str:
        return self.sha[:7] if self.sha else "arbre de travail"


# --------------------------------------------------------------------------------------------
# Lecture du Kotlin : commentaires et litteraux masques, numeros de ligne preserves
# --------------------------------------------------------------------------------------------

@dataclasses.dataclass
class Literal:
    line: int
    text: str


class KotlinSource:
    """Deux vues du meme fichier, a positions identiques :

    - `code`  : commentaires ET contenu des chaines remplaces par des espaces ;
    - `strs`  : commentaires seuls masques (chaines intactes, pour les preuves `testTag("...")`).

    Les expressions `${...}` des gabarits restent visibles : c'est du code.
    """

    def __init__(self, path: str, text: str):
        self.path = path
        self.text = text
        self.code, self.strs, self.literals = self._mask(text)
        self._line_starts = [0] + [i + 1 for i, c in enumerate(text) if c == "\n"]
        self._functions: list[Function] | None = None

    @staticmethod
    def _mask(text: str) -> tuple[str, str, list[Literal]]:
        code = list(text)
        strs = list(text)
        literals: list[Literal] = []
        n = len(text)
        i = 0
        line = 1
        # Pile de contextes : "code" (profondeur d'accolades d'un gabarit) ou chaine.
        stack: list[list] = [["code", 0]]
        current: list[str] = []
        current_line = 0

        def blank(a: int, b: int, both: bool) -> None:
            for k in range(a, b):
                if text[k] != "\n":
                    code[k] = " "
                    if both:
                        strs[k] = " "

        while i < n:
            top = stack[-1]
            c = text[i]
            if top[0] == "code":
                if text.startswith("//", i):
                    end = text.find("\n", i)
                    end = n if end < 0 else end
                    blank(i, end, True)
                    i = end
                    continue
                if text.startswith("/*", i):
                    depth, k = 1, i + 2
                    while k < n and depth:
                        if text.startswith("/*", k):
                            depth, k = depth + 1, k + 2
                        elif text.startswith("*/", k):
                            depth, k = depth - 1, k + 2
                        else:
                            k += 1
                    line += text.count("\n", i, k)
                    blank(i, k, True)
                    i = k
                    continue
                if text.startswith('"""', i):
                    stack.append(["raw"])
                    current, current_line = [], line
                    i += 3
                    continue
                if c == '"':
                    stack.append(["str"])
                    current, current_line = [], line
                    i += 1
                    continue
                if c == "'":
                    k = i + 1
                    if k < n and text[k] == "\\":
                        k += 2
                        while k < n and text[k] != "'":
                            k += 1
                    else:
                        k += 1
                    if k < n and text[k] == "'":
                        blank(i + 1, k, False)
                        i = k + 1
                        continue
                if c == "{":
                    top[1] += 1
                elif c == "}":
                    if len(stack) > 1 and top[1] == 0:
                        stack.pop()  # fin d'un gabarit ${...} : retour dans la chaine
                        i += 1
                        continue
                    top[1] -= 1
                if c == "\n":
                    line += 1
                i += 1
                continue
            # Dans une chaine
            raw = top[0] == "raw"
            if raw and text.startswith('"""', i):
                k = i + 3
                while k < n and text[k] == '"':  # """a"""" : les guillemets en trop font partie du texte
                    k += 1
                literals.append(Literal(current_line, "".join(current) + '"' * (k - i - 3)))
                stack.pop()
                i = k
                continue
            if not raw and c == '"':
                literals.append(Literal(current_line, "".join(current)))
                stack.pop()
                i += 1
                continue
            if not raw and c == "\\" and i + 1 < n:
                current.append(text[i:i + 2])
                blank(i, i + 2, False)
                i += 2
                continue
            if text.startswith("${", i):
                stack.append(["code", 0])
                current.append("…")
                i += 2
                continue
            if c == "\n":
                line += 1
            current.append(c)
            if c != "\n":
                code[i] = " "
            i += 1
        return "".join(code), "".join(strs), literals

    def line_of(self, offset: int) -> int:
        lo, hi = 0, len(self._line_starts) - 1
        while lo < hi:
            mid = (lo + hi + 1) // 2
            if self._line_starts[mid] <= offset:
                lo = mid
            else:
                hi = mid - 1
        return lo + 1

    def line_text(self, line: int) -> str:
        start = self._line_starts[line - 1]
        end = self.text.find("\n", start)
        return self.text[start:end if end >= 0 else len(self.text)].strip()

    def line_span(self, offset: int) -> tuple[int, int]:
        start = self.code.rfind("\n", 0, offset) + 1
        end = self.code.find("\n", offset)
        return start, (end if end >= 0 else len(self.code))

    @property
    def functions(self) -> list["Function"]:
        if self._functions is None:
            self._functions = list(_functions(self))
        return self._functions

    def enclosing_function(self, offset: int) -> "Function | None":
        best = None
        for f in self.functions:
            if f.body_start <= offset < f.body_end and (best is None or f.body_start > best.body_start):
                best = f
        return best

    def enclosing_block_headers(self, offset: int) -> list[str]:
        """Texte qui precede chaque accolade ouvrante englobant `offset` (de l'interieur vers l'exterieur)."""
        headers = []
        depth = 0
        k = offset - 1
        code = self.code
        while k >= 0:
            c = code[k]
            if c == "}":
                depth += 1
            elif c == "{":
                if depth == 0:
                    start = max(code.rfind("\n", 0, k), code.rfind(";", 0, k)) + 1
                    headers.append(code[start:k])
                else:
                    depth -= 1
            k -= 1
        return headers


@dataclasses.dataclass
class Function:
    name: str
    params: str
    body_start: int
    body_end: int
    decl: int


FUN_RE = re.compile(r"\bfun\s+(?:<[^>{}]*>\s*)?(?:[\w.]+\.)?(\w+)\s*\(")


def _matching(code: str, open_index: int) -> int:
    """Indice de la parenthese/accolade/crochet fermant celle ouverte en `open_index` (ou -1)."""
    pairs = {"(": ")", "{": "}", "[": "]"}
    closing = set(pairs.values())
    stack = []
    for k in range(open_index, len(code)):
        c = code[k]
        if c in pairs:
            stack.append(pairs[c])
        elif c in closing:
            if not stack or stack.pop() != c:
                return -1
            if not stack:
                return k
    return -1


def _functions(src: KotlinSource) -> Iterable[Function]:
    code = src.code
    for m in FUN_RE.finditer(code):
        open_paren = m.end() - 1
        close = _matching(code, open_paren)
        if close < 0:
            continue
        k = close + 1
        # Type de retour eventuel, puis corps `{` ; les corps `=` expression sont ignores.
        while k < len(code) and code[k] not in "{=\n;" :
            k += 1
        while k < len(code) and code[k] == "\n":
            k += 1
            while k < len(code) and code[k] in " \t":
                k += 1
        if k < len(code) and code[k] == "{":
            end = _matching(code, k)
            if end > 0:
                yield Function(m.group(1), code[open_paren + 1:close], k, end, m.start())


@dataclasses.dataclass
class Arg:
    name: str | None
    value: str
    start: int
    end: int


@dataclasses.dataclass
class Call:
    name: str
    start: int
    args: list[Arg]
    close: int
    trailing: tuple[int, int] | None


def parse_call(src: KotlinSource, name_start: int, name: str, open_index: int | None) -> Call | None:
    """Arguments d'un appel (nommes ou positionnels) et lambda finale eventuelle."""
    code = src.code
    args: list[Arg] = []
    close = name_start + len(name) - 1
    if open_index is not None:
        close = _matching(code, open_index)
        if close < 0:
            return None
        depth = 0
        start = open_index + 1
        for k in range(open_index + 1, close + 1):
            c = code[k]
            if c in "([{":
                depth += 1
            elif c in ")]}" and k != close:
                depth -= 1
            if (c == "," and depth == 0) or k == close:
                piece = code[start:k]
                if piece.strip():
                    named = re.match(r"\s*(\w+)\s*=(?!=)", piece)
                    value_start = start + (named.end() if named else 0)
                    raw = src.strs[value_start:k]
                    lead = len(raw) - len(raw.lstrip())
                    args.append(Arg(named.group(1) if named else None, raw.strip(),
                                    value_start + lead, value_start + lead + len(raw.strip())))
                start = k + 1
    trailing = None
    k = close + 1
    while k < len(code) and code[k] in " \t":
        k += 1
    if k < len(code) and code[k] == "{":
        end = _matching(code, k)
        if end > 0:
            trailing = (k, end)
    return Call(name, name_start, args, close, trailing)


def arg(call: Call, name: str, position: int | None) -> Arg | None:
    for a in call.args:
        if a.name == name:
            return a
    if position is not None:
        positional = [a for a in call.args if a.name is None]
        if position < len(positional) and all(a.name is None for a in call.args[:position + 1]):
            return positional[position]
    return None


def is_empty_lambda(src: KotlinSource, start: int, end: int) -> bool:
    """`{}`, `{ }`, `{ /* rien */ }`, `{ Unit }` : la vue `code` a deja efface les commentaires."""
    inner = src.code[start + 1:end].strip()
    return inner in ("", "Unit")


# --------------------------------------------------------------------------------------------
# Resultats
# --------------------------------------------------------------------------------------------

@dataclasses.dataclass
class Finding:
    rule: str
    severity: str
    path: str
    line: int
    message: str
    evidence: str

    def key(self) -> tuple:
        return (self.path, self.line, self.rule)


def finding(rule: str, severity: str, src: KotlinSource, offset: int, message: str) -> Finding:
    line = src.line_of(offset)
    return Finding(rule, severity, src.path, line, message, src.line_text(line)[:160])


# --------------------------------------------------------------------------------------------
# Regle : bonhommes batons (directive V2 §26 « aucun bonhomme baton »)
# --------------------------------------------------------------------------------------------

KEYPOINT_RE = re.compile(r"(?i)^(?:left|right|other|far|near)?(head|neck|shoulder|elbow|hand|wrist|hip|knee|foot|ankle)s?$")
SOLID_DRAWING_RE = re.compile(r"\bpath\s*\{|\bPath\s*\(|\bdrawPath\s*\(|\bdrawOval\s*\(|\bdrawRoundRect\s*\(|\bcubicTo\s*\(|\bquadraticTo\s*\(|\bdrawArc\s*\(")
STICK_HELPER_NAMES = re.compile(r"(?i)^(limb|bone|stick|member)s?$")
LIMB_THRESHOLD = 4


def _keypoint(expression: str) -> bool:
    """`body.elbow`, `b.otherKnee`, `leftShoulder`, `at(body.hip)` — jamais une expression calculee."""
    e = expression.strip()
    wrapped = re.fullmatch(r"\w+\((.*)\)", e)
    if wrapped and "(" not in wrapped.group(1):
        e = wrapped.group(1).strip()
    if not re.fullmatch(r"[A-Za-z_][\w.]*", e):
        return False
    return KEYPOINT_RE.match(e.split(".")[-1]) is not None


def _line_helpers(src: KotlinSource) -> tuple[set[str], set[str]]:
    """Aides de dessin qui ne tracent QUE des traits droits : par points (Offset) ou nommees « membre »."""
    by_points, by_name = set(), set()
    for f in src.functions:
        body = src.code[f.body_start:f.body_end]
        if "drawLine(" not in body.replace(" ", "") or SOLID_DRAWING_RE.search(body):
            continue
        if len(re.findall(r"\w+\s*:\s*Offset\b", f.params)) >= 2:
            by_points.add(f.name)
        if STICK_HELPER_NAMES.match(f.name) and "StrokeCap.Round" in body:
            by_name.add(f.name)
    return by_points, by_name


def check_stick_figures(sources: list[KotlinSource], registry: dict) -> list[Finding]:
    found: list[Finding] = []
    for src in sources:
        by_points, by_name = _line_helpers(src)
        names = by_points | by_name | {"drawLine"}
        pattern = re.compile(r"(?<![\w.])(" + "|".join(sorted(map(re.escape, names))) + r")\s*\(")
        groups: dict[int, list[int]] = {}
        for m in pattern.finditer(src.code):
            if src.code[max(0, m.start() - 4):m.start()].endswith("fun "):
                continue
            call = parse_call(src, m.start(), m.group(1), m.end() - 1)
            if call is None:
                continue
            name = m.group(1)
            if name in by_name:
                limb = True
            else:
                points = call.args[1:3] if name == "drawLine" else call.args[:2]
                limb = len(points) == 2 and all(_keypoint(a.value) for a in points)
            if limb:
                owner = src.enclosing_function(m.start())
                groups.setdefault(owner.decl if owner else -1, []).append(m.start())
        for owner, offsets in groups.items():
            if len(offsets) >= LIMB_THRESHOLD:
                lines = sorted({src.line_of(o) for o in offsets})
                fn = next((f.name for f in src.functions if f.decl == owner), "?")
                found.append(finding(
                    "figures.stick", ERROR, src, offsets[0],
                    f"{len(offsets)} traits droits entre articulations dans `{fn}` (lignes "
                    f"{', '.join(map(str, lines))}) : bonhomme baton, proscrit par la directive V2 §26. "
                    "Remplacer par des segments volumiques (contours effiles) ou par une figure posee."))
    return found


# --------------------------------------------------------------------------------------------
# Regle : mouvement reduit (un seul interrupteur, cf. SignatureV2.kt)
# --------------------------------------------------------------------------------------------

COMPOSE_ANIMATIONS = re.compile(
    r"(?<![\w])(AnimatedVisibility|AnimatedContent|Crossfade|animate\w*AsState|rememberInfiniteTransition"
    r"|updateTransition)\s*\(|\.(animateContentSize|animateTo|animateDecay|animateItem)\s*\(")
NATIVE_ANIMATIONS = re.compile(
    r"\.(easeCamera|animateCamera|flyTo)\s*\(|\b(ObjectAnimator|ValueAnimator|AnimatorSet)\.(?:of\w*)\s*\(|\.animate\(\)")


def _motion_tokens(src: KotlinSource, registry: dict) -> set[str]:
    gates = registry["motion"]["gate_functions"]
    tokens = set(gates)
    for gate in gates:
        for m in re.finditer(r"\b(?:val|var)\s+(\w+)\s*(?:=|by)\s*(?:[\w.]+\.)?" + re.escape(gate) + r"\s*\(", src.code):
            tokens.add(m.group(1))
    for m in re.finditer(r"\b(" + registry["motion"]["parameter_pattern"] + r")\s*:\s*Boolean\b", src.code):
        tokens.add(m.group(1))
    return tokens


def _positive_motion(condition: str, tokens: set[str]) -> bool:
    # A gate in an OR, its negation, or an unrelated argument proves nothing.
    return "||" not in condition and any(term.strip(" ()\t\n") in tokens for term in condition.split("&&"))


def _motion_guarded_read(src: KotlinSource, offset: int, tokens: set[str]) -> bool:
    for header in src.enclosing_block_headers(offset):
        condition = re.search(r"\bif\s*\((.*)\)\s*$", header)
        if condition and _positive_motion(condition.group(1), tokens):
            return True
    line_start, line_end = src.line_span(offset)
    prefix = src.code[line_start:offset]
    if '->' in prefix and _positive_motion(prefix.split('->', 1)[0], tokens):
        return True
    previous_start = src.code.rfind('\n', 0, max(0, line_start - 1)) + 1
    previous_if = re.fullmatch(r'\s*if\s*\((.*)\)\s*', src.code[previous_start:line_start])
    if previous_if and ';' not in src.code[line_start:line_end] and _positive_motion(previous_if.group(1), tokens):
        return True
    for condition in re.finditer(r"\bif\s*\(", src.code[line_start:offset]):
        opening = line_start + condition.end() - 1
        close = _matching(src.code, opening)
        if close < 0 or not _positive_motion(src.code[opening + 1:close], tokens):
            continue
        if offset <= close:
            return True
        # Only the true branch qualifies. Skip balanced calls/lambdas while locating else.
        cursor = close + 1
        while cursor < len(src.code):
            if re.match(r"else\b", src.code[cursor:]):
                if offset < cursor:
                    return True
                break
            if src.code[cursor] in "([{":
                end = _matching(src.code, cursor)
                if end < 0:
                    break
                cursor = end + 1
                continue
            if src.code[cursor] in ";\n":
                following = cursor + 1
                while following < len(src.code) and src.code[following].isspace():
                    following += 1
                if not re.match(r"else\b", src.code[following:]):
                    break
                cursor = following
                continue
            cursor += 1
    return False


def _motion_owner(src: KotlinSource, offset: int, registry: dict) -> tuple[Function | None, set[str]]:
    owner = src.enclosing_function(offset)
    if owner is None:
        return None, set()
    # A gate declared by another function must not bless this function's values.
    local = KotlinSource(src.path, owner.params + src.code[owner.body_start:owner.body_end])
    return owner, _motion_tokens(local, registry)


def _private_motion_flags(src: KotlinSource, owner: Function, registry: dict) -> set[str]:
    """A private default-false flag is safe only when every local call gates it."""
    line_start, _ = src.line_span(owner.decl)
    if not re.search(r'\bprivate\s*$', src.code[line_start:owner.decl]):
        return set()
    if re.search(r'[<>(){}\[\]]', owner.params) or sum(f.name == owner.name for f in src.functions) != 1:
        return set()  # Complex parameter positions and overloads need a real resolver.
    parameters = owner.params.split(',')
    flags = [(match.group(1), index) for index, parameter in enumerate(parameters)
             for match in [re.search(r'\b(\w+)\s*:\s*Boolean\s*=\s*false\b', parameter)] if match]
    references = list(re.finditer(r'\b' + re.escape(owner.name) + r'\b', src.code))
    calls = []
    for reference in references:
        if owner.decl <= reference.start() < owner.body_start:
            continue
        opening = re.match(r'\s*\(', src.code[reference.end():])
        if opening is None or (reference.start() > 0 and src.code[reference.start() - 1] in '.:'):
            return set()  # Unresolved references/receivers can escape this file's proof.
        call = parse_call(src, reference.start(), owner.name, reference.end() + opening.end() - 1)
        caller, tokens = _motion_owner(src, reference.start(), registry)
        if call is None or caller is None or caller.decl == owner.decl:
            return set()
        named = False
        for value in call.args:
            if value.name is not None:
                named = True
            elif named:
                return set()  # Do not infer omitted defaults from reordered arguments.
        calls.append((call, tokens))
    if not calls:
        return set()
    return {name for name, index in flags if all(
        (value := arg(call, name, index)) is None or value.value == 'false' or _positive_motion(value.value, tokens)
        for call, tokens in calls)}


def _frozen_scalar(src: KotlinSource, owner: Function, name: str, tokens: set[str], trail: frozenset[str]) -> bool:
    """Bounded local scalar copies, never object aliases or arbitrary function results."""
    if name in trail:
        return True  # Still check all other leaves of this local clock-state cycle.
    if len(trail) >= 8:
        return False
    body = src.code[owner.body_start:owner.body_end]
    declarations = list(re.finditer(r'\b(?:val|var)\s+(' + re.escape(name) + r')\b', body))
    if len(declarations) != 1:
        return False
    declared = owner.body_start + declarations[0].start(1)
    reads = {owner.body_start + match.start() for match in re.finditer(r'\b' + re.escape(name) + r'\b', body)}
    reads |= {owner.body_start + match.start() + 1 for match in re.finditer(r'\$' + re.escape(name) + r'\b', src.strs[owner.body_start:owner.body_end])}
    for read in reads - {declared}:
        if re.match(r'\s*=(?!=)', src.code[read + len(name):]):
            continue
        if _motion_guarded_read(src, read, tokens):
            continue
        if _safe_clock_effect_key(src, owner, read, tokens, trail | {name}):
            continue
        start, end = src.line_span(read)
        line = src.code[start:end]
        alias = re.match(r'\s*val\s+(\w+)\s*=\s*(.*)', line)
        if alias:
            expression = alias.group(2)
            calls = re.findall(r'\b(\w+)\s*\(', expression)
            if any(call not in {'if'} for call in calls) or any(c in expression for c in '{};'):
                return False
        else:
            alias = re.match(r'\s*var\s+(\w+)\s+by\s+remember\([^\n]*\)\s*\{\s*mutableStateOf\(', line)
            if alias is None:
                alias = re.match(r'\s*(\w+)\s*=(?!=)\s*' + re.escape(name) + r'\s*$', line)
        if alias is None or not _frozen_scalar(src, owner, alias.group(1), tokens, trail | {name}):
            return False
    return True


def _safe_clock_effect_key(src: KotlinSource, owner: Function, offset: int, tokens: set[str], trail: frozenset[str]) -> bool:
    for effect in re.finditer(r'\bLaunchedEffect\s*\(', src.code[owner.body_start:offset]):
        start = owner.body_start + effect.start()
        opening = owner.body_start + effect.end() - 1
        close = _matching(src.code, opening)
        if not opening < offset < close:
            continue
        call = parse_call(src, start, 'LaunchedEffect', opening)
        if call is None or call.trailing is None:
            return False
        begin, end = call.trailing
        body = src.code[begin + 1:end]
        if re.search(r'\+\+|--|\+=|-=|\.[A-Za-z_]\w*\s*=|\b(?:return|throw|try)\b', body):
            return False
        for operation in re.finditer(r'(?<![\w.])(?:\w+\.)*(\w+)\s*\(', body):
            if operation.group(1) != 'if' and not _motion_guarded_read(src, begin + 1 + operation.start(), tokens):
                return False
        for assignment in re.finditer(r'(?<![\w.])(\w+)\s*=(?!=)', body):
            if not _frozen_scalar(src, owner, assignment.group(1), tokens, trail):
                return False
        return True
    return False


def _frozen_chained_output(src: KotlinSource, offset: int, owner: Function, registry: dict, tokens: set[str]) -> bool:
    line_start, _ = src.line_span(offset)
    binding = re.search(r'\bval\s+(\w+)\s+by\s*(?:\w+\.)*$', src.code[line_start:offset])
    if binding is None:
        return False
    opening = src.code.find('(', offset)
    close = _matching(src.code, opening)
    if close < 0 or re.match(r'\s*\.animate(?:Float|Color|Value)\s*\(', src.code[close + 1:]) is None:
        return False
    tokens = tokens | _private_motion_flags(src, owner, registry)
    return _frozen_scalar(src, owner, binding.group(1), tokens, frozenset())


def _frozen_transition_children(src: KotlinSource, offset: int, registry: dict) -> bool:
    owner, tokens = _motion_owner(src, offset, registry)
    if owner is None:
        return False
    line_start, _ = src.line_span(offset)
    binding = re.search(r"\bval\s+(\w+)\s*=\s*(?:[\w]+\.)*$", src.code[line_start:offset])
    if binding is None:
        return _frozen_chained_output(src, offset, owner, registry, tokens)
    manager = binding.group(1)
    references = list(re.finditer(r"\b" + re.escape(manager) + r"\b", src.code[offset:owner.body_end]))
    if not references:
        return False
    for reference in references:
        use = offset + reference.start()
        child = re.match(re.escape(manager) + r"\.animate(?:Float|Color|Value)\s*\(", src.code[use:])
        if child is None:
            return False
        if _motion_guarded_read(src, use, tokens):
            continue
        start, _ = src.line_span(use)
        value = re.search(r"\bval\s+(\w+)\s+by\s*$", src.code[start:use])
        if value is None:
            return False
        name = value.group(1)
        declaration = start + value.start(1)
        reads = [owner.body_start + item.start() for item in re.finditer(r"\b" + re.escape(name) + r"\b", src.code[owner.body_start:owner.body_end])
                 if owner.body_start + item.start() != declaration]
        # Short Kotlin string templates are masked in code, but still display the value.
        reads += [owner.body_start + item.start() + 1 for item in re.finditer(r"\$" + re.escape(name) + r"\b", src.strs[owner.body_start:owner.body_end])]
        if not reads or any(not _motion_guarded_read(src, read, tokens) for read in reads):
            return False
    return True


def _frozen_animatable_value(src: KotlinSource, offset: int, registry: dict) -> bool:
    owner, tokens = _motion_owner(src, offset, registry)
    receiver = re.search(r"(?<![\w.])(\w+)\s*$", src.code[:offset])
    if owner is None or receiver is None:
        return False
    name = receiver.group(1)
    body = src.code[owner.body_start:owner.body_end]
    if re.search(r"\$" + re.escape(name) + r"\b", src.strs[owner.body_start:owner.body_end]):
        return False
    declaration = re.search(r"\bval\s+(" + re.escape(name) + r")\s*=\s*[^\n;]*\bAnimatable\s*\(", body)
    if declaration is None:
        return False
    for reference in re.finditer(r"\b" + re.escape(name) + r"\b", body):
        if reference.start() == declaration.start(1):
            continue
        tail = body[reference.end():]
        if re.match(r"\s*\.\s*(?:snapTo|animateTo|animateDecay)\s*\(", tail):
            continue
        if re.match(r"\s*\.\s*value\b", tail) and _motion_guarded_read(src, owner.body_start + reference.start(), tokens):
            continue
        # Aliases, arguments, returns and templates can display another unguarded value.
        return False
    reads = [owner.body_start + item.start() for item in re.finditer(r"\b" + re.escape(name) + r"\s*\.\s*value\b", body)]
    return bool(reads) and all(_motion_guarded_read(src, read, tokens) for read in reads)


def check_motion(sources: list[KotlinSource], registry: dict) -> list[Finding]:
    found: list[Finding] = []
    for src in sources:
        tokens = _motion_tokens(src, registry)
        token_re = re.compile(r"\b(" + "|".join(map(re.escape, sorted(tokens))) + r")\b") if tokens else None
        for pattern, severity in ((COMPOSE_ANIMATIONS, WARNING), (NATIVE_ANIMATIONS, ERROR)):
            for m in pattern.finditer(src.code):
                name = next(g for g in m.groups() if g)
                if src.code[max(0, m.start() - 4):m.start()].endswith("fun "):
                    continue
                start = m.start() if m.group(0)[0] != "." else m.start() + 1
                close = _matching(src.code, m.end() - 1)
                line_start, line_end = src.line_span(m.start())
                window = src.code[line_start:max(line_end, close + 1)]
                # Conditionnee : l'interrupteur figure dans l'appel lui-meme, ou dans la condition
                # d'un `if` englobant (la signature de la fonction ne compte pas).
                gated = token_re is not None and (
                    token_re.search(window) is not None
                    or any(token_re.search(cond.group(1))
                           for h in src.enclosing_block_headers(m.start())
                           for cond in [re.search(r"\bif\s*\((.*)\)\s*$", h)] if cond))
                if gated:
                    continue
                # Constructing Animatable does not animate anything (only its operations do).
                # A transition/clock is also not visual movement when every output is frozen.
                if severity == WARNING and (
                    name == "rememberInfiniteTransition" and _frozen_transition_children(src, m.start(), registry)
                    or name in {"animateTo", "animateDecay"} and _frozen_animatable_value(src, m.start(), registry)
                ):
                    continue
                if severity == ERROR:
                    why = ("animation hors Compose : elle ignore l'echelle d'animation du systeme ; "
                           "la conditionner a `rememberSportMotion()` (deplacement immediat sinon)")
                else:
                    why = ("non conditionnee a `rememberSportMotion()`. Compose applique deja l'echelle "
                           "systeme (« Supprimer les animations ») a cette primitive : l'ecart porte sur la "
                           "regle de Work « un seul interrupteur », pas sur un mouvement force")
                item = finding("motion.ungated", severity, src, start, f"`{name}` {why}.")
                if severity == WARNING:
                    for deferred in registry.get('d56_v2_motion', []):
                        if (src.path == deferred.get('path') and item.line == deferred.get('line')
                                and name == deferred.get('primitive')
                                and hashlib.sha256(src.text.encode('utf-8')).hexdigest() == deferred.get('source_sha256')
                                and all(deferred.get(key) for key in ('reason', 'basis', 'review_url'))):
                            item = dataclasses.replace(item, severity=INFO,
                                message=item.message + ' REPORT : ' + deferred['reason'] + ' ' + deferred['review_url'])
                            break
                found.append(item)
    return found


# --------------------------------------------------------------------------------------------
# Regle : faux boutons
# --------------------------------------------------------------------------------------------

CLICKABLE_COMPONENTS = {
    # composant -> position de onClick quand il est passe sans nom
    "Button": 0, "OutlinedButton": 0, "TextButton": 0, "ElevatedButton": 0, "FilledTonalButton": 0,
    "IconButton": 0, "FilledIconButton": 0, "FilledTonalIconButton": 0, "OutlinedIconButton": 0,
    "FloatingActionButton": 0, "SmallFloatingActionButton": 0, "LargeFloatingActionButton": 0,
    "ExtendedFloatingActionButton": None, "AssistChip": 0, "SuggestionChip": 0, "ElevatedAssistChip": 0,
    "FilterChip": 1, "InputChip": 1, "Tab": 1, "NavigationBarItem": 1, "NavigationRailItem": 1,
    "DropdownMenuItem": 1, "Card": 0, "ElevatedCard": 0, "OutlinedCard": 0,
}
COMPONENT_RE = re.compile(r"(?<![\w.])(" + "|".join(CLICKABLE_COMPONENTS) + r")\s*\(")
MODIFIER_CLICK_RE = re.compile(r"\.(clickable|combinedClickable)\s*(\(|\{)")


def _disabled(call: Call) -> bool:
    enabled = arg(call, "enabled", None)
    return enabled is not None and enabled.value == "false"


def check_fake_buttons(sources: list[KotlinSource], registry: dict) -> list[Finding]:
    found: list[Finding] = []
    for src in sources:
        for m in COMPONENT_RE.finditer(src.code):
            name = m.group(1)
            if src.code[max(0, m.start() - 4):m.start()].endswith("fun "):
                continue
            call = parse_call(src, m.start(), name, m.end() - 1)
            if call is None or _disabled(call):
                continue
            target = arg(call, "onClick", CLICKABLE_COMPONENTS[name])
            if target is not None and target.value.startswith("{") and \
                    is_empty_lambda(src, target.start, _matching(src.code, target.start)):
                item = finding("buttons.fake", ERROR, src, m.start(),
                               f"`{name}` sans action (`onClick` vide) : annonce comme activable, ne fait rien. "
                               "Retirer le composant, le desactiver avec la raison, ou brancher l'action.")
                # One existing, reviewed current-source indicator is a documented
                # nonblocking beta reservation, not a repaired button. Keep the
                # finding visible. Any other call/site/bytes remain an ERROR.
                deferred = registry.get("beta_deferred_selected_source", {})
                selected = arg(call, "selected", 0)
                if (name == "FilterChip" and selected is not None and selected.value == "true"
                        and src.path == deferred.get("path") and item.line == deferred.get("line")
                        and hashlib.sha256(src.text.encode("utf-8")).hexdigest() == deferred.get("source_sha256")):
                    item = dataclasses.replace(item, severity=INFO,
                                               message=item.message + " REPORT BÊTA : " + deferred["reason"])
                found.append(item)
        for m in MODIFIER_CLICK_RE.finditer(src.code):
            name = m.group(1)
            if m.group(2) == "{":
                call = Call(name, m.start(), [], m.end() - 2, (m.end() - 1, _matching(src.code, m.end() - 1)))
            else:
                call = parse_call(src, m.start(), name, m.end() - 1)
            if call is None or _disabled(call):
                continue
            click = arg(call, "onClick", None)
            if click is not None and click.value.startswith("{"):
                empty = is_empty_lambda(src, click.start, _matching(src.code, click.start))
            elif call.trailing is not None:
                empty = is_empty_lambda(src, *call.trailing)
            else:
                continue
            if not empty:
                continue
            others = [a for a in call.args if a.name in ("onLongClick", "onDoubleClick")
                      and a.value.startswith("{") and not is_empty_lambda(src, a.start, _matching(src.code, a.start))]
            if name == "combinedClickable" and others:
                found.append(finding(
                    "buttons.empty-primary", WARNING, src, m.start() + 1,
                    f"`combinedClickable(onClick = {{}})` : TalkBack annonce « appuyer deux fois pour activer » sans "
                    f"effet, et l'action reelle ({', '.join(a.name for a in others)}) reste cachee. Donner a "
                    "`onClick` la meme action (ou un `onLongClickLabel` et une action d'accessibilite)."))
            else:
                found.append(finding("buttons.fake", ERROR, src, m.start() + 1,
                                     f"`Modifier.{name}` avec une action vide : surface annoncee comme activable qui ne fait rien."))
    return found


# --------------------------------------------------------------------------------------------
# Regle : contrat commun des tuiles de metrique (drill-down)
# --------------------------------------------------------------------------------------------

ARROWS_ONLY = re.compile(r"^[\s→›»➜➔⟶←‹«<>\-=]+$")


def check_drilldown(sources: list[KotlinSource], registry: dict) -> list[Finding]:
    found: list[Finding] = []
    tiles = {t["name"]: t for t in registry["metric_tiles"]}
    if not tiles:
        return found
    tile_re = re.compile(r"(?<![\w.])(" + "|".join(map(re.escape, tiles)) + r")\s*\(")
    for src in sources:
        for m in tile_re.finditer(src.code):
            if src.code[max(0, m.start() - 4):m.start()].endswith("fun "):
                continue
            spec = tiles[m.group(1)]
            call = parse_call(src, m.start(), m.group(1), m.end() - 1)
            if call is None:
                continue
            click = arg(call, spec["click_param"], None)
            if click is not None and click.value.startswith("{"):
                empty = is_empty_lambda(src, click.start, _matching(src.code, click.start))
            elif call.trailing is not None:
                empty = is_empty_lambda(src, *call.trailing)
            else:
                empty = False
            if empty:
                found.append(finding("drilldown.fake", ERROR, src, m.start(),
                                     f"`{m.group(1)}` sans destination : une tuile de metrique ouvre toujours son detail."))
            value = arg(call, spec["value_param"], spec["value_position"])
            if value is not None and re.fullmatch(r'"[^"$]*"', value.value):
                literal = value.value[1:-1]
                if ARROWS_ONLY.match(literal):
                    found.append(finding(
                        "drilldown.no-value", WARNING, src, m.start(),
                        f"`{m.group(1)}` affiche « {literal} » a la place d'une valeur : un raccourci de navigation "
                        "habille en metrique (TalkBack lit le signe). Utiliser une ligne de navigation (`ListRow`) "
                        "ou une vraie valeur avec son unite."))
    return found


# --------------------------------------------------------------------------------------------
# Regles : textes et ressources provisoires
# --------------------------------------------------------------------------------------------

PLACEHOLDER_TEXT = [
    (re.compile(r"(?i)\blorem\b|\bipsum\b"), "faux texte"),
    (re.compile(r"\b(TODO|FIXME|TBD)\b"), "marque de travail en cours"),
    (re.compile(r"(?i)bient[oô]t disponible|prochainement disponible|fonctionnalit[eé] [aà] venir|coming soon"), "promesse sans fonction"),
    (re.compile(r"(?i)\bnot implemented\b|\bnon impl[eé]ment[eé]e?s?\b|pas encore impl[eé]ment[eé]e?s?"), "fonction absente annoncee"),
    (re.compile(r"(?i)\bplaceholder\b|\bdummy\b"), "contenu de remplissage"),
]
PLACEHOLDER_ASSET = re.compile(r"(?i)(^|[_\-. ])(placeholder|dummy|lorem|tmp|temp|todo|wip|draft|fake|untitled|copy)([_\-. ]|$)")


def check_placeholders(sources: list[KotlinSource], tree: Tree, registry: dict) -> list[Finding]:
    found: list[Finding] = []
    for src in sources:
        for literal in src.literals:
            for pattern, kind in PLACEHOLDER_TEXT:
                hit = pattern.search(literal.text)
                if hit:
                    found.append(Finding("placeholders.text", ERROR, src.path, literal.line,
                                         f"Texte provisoire visible ({kind}) : « {hit.group(0)} ».",
                                         src.line_text(literal.line)[:160]))
                    break
    for root in registry["asset_roots"]:
        for path in tree.files(root):
            name = path.rsplit("/", 1)[-1]
            if PLACEHOLDER_ASSET.search(name.rsplit(".", 1)[0]):
                found.append(Finding("placeholders.asset", ERROR, path, 0,
                                     "Ressource au nom provisoire embarquee dans l'application.", name))
    return found


# --------------------------------------------------------------------------------------------
# Regles : composants obsoletes
# --------------------------------------------------------------------------------------------

def check_legacy(sources: list[KotlinSource], registry: dict) -> list[Finding]:
    found: list[Finding] = []
    deprecated: dict[str, str] = {}
    for src in sources:
        for m in re.finditer(r"@Deprecated\b[^\n]*(?:\n\s*@\w+[^\n]*)*\n?\s*(?:@\w+\s*)*(?:(?:internal|private|public)\s+)?fun\s+(\w+)", src.code):
            deprecated[m.group(1)] = src.path
    declared = {c["name"]: c for c in registry["legacy_components"]}
    names = set(deprecated) | set(declared)
    if not names:
        return found
    call_re = re.compile(r"(?<![\w.])(" + "|".join(map(re.escape, sorted(names))) + r")\s*\(")
    for src in sources:
        for m in call_re.finditer(src.code):
            if src.code[max(0, m.start() - 4):m.start()].endswith("fun "):
                continue
            name = m.group(1)
            if name in declared:
                replacement = declared[name].get("replacement")
                found.append(finding("legacy.registry", ERROR, src, m.start(),
                                     f"`{name}` est declare obsolete par Work" + (f" ; remplacer par `{replacement}`." if replacement else ".")))
            else:
                found.append(finding("legacy.deprecated", ERROR, src, m.start(),
                                     f"`{name}` est annote @Deprecated ({deprecated[name]})."))
    return found


# --------------------------------------------------------------------------------------------
# Regle : etats exiges (sur inscription seulement)
# --------------------------------------------------------------------------------------------

def _evidence(text: str, registry: dict) -> dict[str, bool]:
    return {state: any(re.search(p, text) for p in patterns)
            for state, patterns in registry["state_evidence"].items()}


def check_states(sources: list[KotlinSource], registry: dict) -> list[Finding]:
    found: list[Finding] = []
    for entry in registry["screens_with_states"]:
        name = entry["composable"]
        located = [(src, f) for src in sources for f in src.functions if f.name == name]
        if not located:
            found.append(Finding("states.missing", ERROR, entry.get("file", "?"), 0,
                                 f"Ecran inscrit `{name}` introuvable : registre a mettre a jour.", name))
            continue
        for src, f in located:
            evidence = _evidence(src.strs[f.body_start:f.body_end], registry)
            missing = [s for s in entry["states"] if not evidence.get(s)]
            if missing:
                found.append(finding("states.missing", ERROR, src, f.decl,
                                     f"`{name}` doit montrer les etats {', '.join(entry['states'])} ; "
                                     f"aucune preuve pour : {', '.join(missing)}."))
    return found


# --------------------------------------------------------------------------------------------
# Inventaire (jamais bloquant)
# --------------------------------------------------------------------------------------------

@dataclasses.dataclass
class InventoryRow:
    path: str
    composables: int
    counts: dict[str, int]
    states: dict[str, bool]
    tier: str
    changed: bool | None


def inventory(sources: list[KotlinSource], registry: dict, changed: set[str] | None) -> list[InventoryRow]:
    generations = registry["generations"]
    rows = []
    for src in sources:
        composables = len(re.findall(r"@Composable\b[\s\w]*?\bfun\b", src.code))
        if not composables:
            continue
        counts = {}
        for tier, names in generations.items():
            counts[tier] = sum(len(re.findall(r"(?<![\w.])" + re.escape(n) + r"\s*[({]", src.code))
                               - len(re.findall(r"\bfun\s+" + re.escape(n) + r"\s*\(", src.code)) for n in names)
        if counts.get("signature_v2"):
            tier = "signature V2"
        elif counts.get("product"):
            tier = "produit (Run52)"
        elif counts.get("design_system"):
            tier = "systeme de conception"
        elif counts.get("containers"):
            tier = "conteneurs seuls"
        else:
            tier = "aucun composant partage"
        rows.append(InventoryRow(src.path, composables, counts, _evidence(src.strs, registry), tier,
                                 None if changed is None else src.path in changed))
    return rows


# --------------------------------------------------------------------------------------------
# Execution et rapports
# --------------------------------------------------------------------------------------------

RULES = ("figures", "motion", "buttons", "drilldown", "placeholders", "legacy", "states")


def load_registry(path: pathlib.Path = REGISTRY) -> dict:
    return json.loads(path.read_text(encoding="utf-8"))


def load_sources(tree: Tree, registry: dict) -> list[KotlinSource]:
    sources = []
    for root in registry["source_roots"]:
        for path in tree.files(root):
            if path.endswith(".kt"):
                sources.append(KotlinSource(path, tree.read(path)))
    return sources


def run(tree: Tree, registry: dict, rules: Iterable[str] = RULES,
        sources: list[KotlinSource] | None = None) -> list[Finding]:
    sources = load_sources(tree, registry) if sources is None else sources
    rules = set(rules)
    found: list[Finding] = []
    if "figures" in rules:
        found += check_stick_figures(sources, registry)
    if "motion" in rules:
        found += check_motion(sources, registry)
    if "buttons" in rules:
        found += check_fake_buttons(sources, registry)
    if "drilldown" in rules:
        found += check_drilldown(sources, registry)
    if "placeholders" in rules:
        found += check_placeholders(sources, tree, registry)
    if "legacy" in rules:
        found += check_legacy(sources, registry)
    if "states" in rules:
        found += check_states(sources, registry)
    unique = {f.key(): f for f in found}
    order = {ERROR: 0, WARNING: 1, INFO: 2}
    return sorted(unique.values(), key=lambda f: (order[f.severity], f.rule, f.path, f.line))


def to_markdown(tree: Tree, findings: list[Finding], rows: list[InventoryRow], since: str | None) -> str:
    out = [f"# Controle de qualite visuelle V2 — {tree.label()}", ""]
    errors = sum(f.severity == ERROR for f in findings)
    warnings = sum(f.severity == WARNING for f in findings)
    out += [f"**{errors} erreur(s), {warnings} avertissement(s).** Genere par `tools/v2/quality/gate.py`.", ""]
    out += ["## Signalements", ""]
    if findings:
        out += ["| Gravite | Regle | Fichier:ligne | Constat |", "| --- | --- | --- | --- |"]
        for f in findings:
            short = f.path.split("/")[-1]
            out.append(f"| {f.severity} | `{f.rule}` | `{short}:{f.line}` | {f.message.replace('|', '/')} |")
    else:
        out.append("Aucun.")
    out += ["", "## Inventaire des fichiers d'interface", "",
            "Generation la plus recente des composants partages appeles par chaque fichier. **Indicatif** : "
            "un fichier « conteneurs seuls » n'est pas fautif, il n'a simplement encore aucun composant de "
            "generation produit ou V2." + (f" Colonne « retouche » : modifie depuis `{since}`." if since else ""), ""]
    header = "| Fichier | Generation | V2 | Produit | Systeme | Conteneurs | Chargement | Vide | Erreur |"
    if since:
        header += " Retouche |"
    out += [header, "|" + " --- |" * (header.count("|") - 1)]
    tier_order = {"signature V2": 0, "produit (Run52)": 1, "systeme de conception": 2, "conteneurs seuls": 3, "aucun composant partage": 4}
    for r in sorted(rows, key=lambda r: (tier_order[r.tier], r.path)):
        c = r.counts
        line = (f"| `{r.path.split('/')[-1]}` | {r.tier} | {c.get('signature_v2', 0)} | {c.get('product', 0)} | "
                f"{c.get('design_system', 0)} | {c.get('containers', 0)} | "
                + " | ".join("oui" if r.states.get(s) else "—" for s in ("loading", "empty", "error")) + " |")
        if since:
            line += f" {'oui' if r.changed else 'non'} |"
        out.append(line)
    tiers: dict[str, int] = {}
    for r in rows:
        tiers[r.tier] = tiers.get(r.tier, 0) + 1
    out += ["", "Repartition : " + ", ".join(f"{k} {v}" for k, v in sorted(tiers.items(), key=lambda kv: tier_order[kv[0]])) + "."]
    return "\n".join(out) + "\n"


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__.split("\n")[0])
    parser.add_argument("--ref", help="commit a lire (lecture seule) ; par defaut l'arbre de travail")
    parser.add_argument("--since", help="reference pour la colonne « retouche » de l'inventaire")
    parser.add_argument("--rules", default=",".join(RULES), help="regles a executer, separees par des virgules")
    parser.add_argument("--registry", type=pathlib.Path, default=REGISTRY)
    parser.add_argument("--json", type=pathlib.Path, help="ecrire les resultats en JSON")
    parser.add_argument("--markdown", type=pathlib.Path, help="ecrire le rapport lisible")
    parser.add_argument("--strict", action="store_true", help="les avertissements font aussi echouer")
    args = parser.parse_args(argv)

    registry = load_registry(args.registry)
    tree = Tree(ROOT, args.ref)
    rules = [r.strip() for r in args.rules.split(",") if r.strip()]
    unknown = set(rules) - set(RULES)
    if unknown:
        parser.error(f"regles inconnues : {', '.join(sorted(unknown))}")
    sources = load_sources(tree, registry)
    findings = run(tree, registry, rules, sources)
    changed = None
    if args.since:
        changed = tree.changed_since(args.since, registry["source_roots"][0])
    rows = inventory(sources, registry, changed)

    for f in findings:
        print(f"{f.severity.upper():7} {f.rule:22} {f.path}:{f.line}  {f.message}")
    errors = sum(f.severity == ERROR for f in findings)
    warnings = sum(f.severity == WARNING for f in findings)
    print(f"gate V2 ({tree.label()}) : {errors} erreur(s), {warnings} avertissement(s), {len(rows)} fichiers d'interface inventories")

    if args.json:
        args.json.write_text(json.dumps({
            "tree": tree.label(), "sha": tree.sha, "since": args.since,
            "findings": [dataclasses.asdict(f) for f in findings],
            "inventory": [dataclasses.asdict(r) for r in rows],
        }, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")
    if args.markdown:
        args.markdown.write_text(to_markdown(tree, findings, rows, args.since), encoding="utf-8")
    return 1 if errors or (args.strict and warnings) else 0


if __name__ == "__main__":
    sys.exit(main())
