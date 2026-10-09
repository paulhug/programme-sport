#!/usr/bin/env python3
"""Extrait, EN LECTURE SEULE, la fonction de style MapLibre de Work pour la valider hors appareil.

Lit `routeMapStyle` et ses aides JSON dans `MapLibreRouteRenderer.kt`, l'énumération `MapLayer`
de `NativeMap.kt` et `offlinePoiLayers` de `OfflineMapPanel.kt` à une référence Git donnée
(`git show`, aucun fichier de Work n'est modifié ni copié dans le dépôt), puis écrit dans un dossier
de travail un programme Kotlin qui imprime le style JSON pour quelques scénarios. Les fonctions
Android (bitmaps de libellés) sont exclues : elles n'entrent pas dans le JSON.

    python3 tools/v2/maplibre-lab/extract_work_style.py --ref origin/chatgpt/samsung-health-android-043 --out /tmp/x
"""
from __future__ import annotations

import argparse
import pathlib
import re
import subprocess
import sys

ROOT = pathlib.Path(__file__).resolve().parents[3]
BASE = "app-ui/src/main/kotlin/com/programmesport/adaptive/"


def show(ref: str, path: str) -> str:
    return subprocess.check_output(["git", "show", f"{ref}:{path}"], cwd=ROOT, text=True)


def block(text: str, start_pattern: str) -> str:
    """Le bloc qui commence au motif et se termine à l'accolade fermante correspondante."""
    m = re.search(start_pattern, text)
    if not m:
        raise SystemExit(f"motif introuvable : {start_pattern}")
    i = text.index("{", m.end() - 1 if text[m.end() - 1] == "{" else m.end())
    depth = 0
    for j in range(i, len(text)):
        if text[j] == "{":
            depth += 1
        elif text[j] == "}":
            depth -= 1
            if depth == 0:
                return text[m.start():j + 1]
    raise SystemExit("accolades déséquilibrées")


def function(text: str, name: str) -> str:
    """Une fonction de premier niveau, corps à accolades ou expression `= …` jusqu'à la suivante."""
    m = re.search(rf"^(private |internal )?fun {name}\b", text, re.M)
    if not m:
        raise SystemExit(f"fonction {name} introuvable")
    nxt = re.search(r"^(private |internal |@Composable|/\*\*|fun |object |class )", text[m.end():], re.M)
    return text[m.start(): m.end() + (nxt.start() if nxt else len(text))].rstrip() + "\n"


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--ref", default="origin/chatgpt/samsung-health-android-043")
    parser.add_argument("--out", type=pathlib.Path, required=True)
    args = parser.parse_args()
    renderer = show(args.ref, BASE + "MapLibreRouteRenderer.kt")
    native = show(args.ref, BASE + "NativeMap.kt")
    panel = show(args.ref, BASE + "OfflineMapPanel.kt")
    layer_enum = block(native, r"enum class MapLayer\(")
    poi = re.search(r"internal val offlinePoiLayers\s*=\s*setOf\([^)]*\)", panel, re.S).group(0)
    funcs = [function(renderer, n) for n in ("mapLabels", "mapLabelJson", "jsonArrayOf", "mapPointsJson", "mapRouteJson",
                                             "polygonCoordinates", "offlineFeatureJson", "routeMapStyle")]
    src = "\n".join([
        "package com.programmesport.adaptive",
        "import com.programmesport.*",
        "import kotlinx.serialization.json.*",
        "import kotlin.math.*",
        "// Extrait automatique, lecture seule, de la référence " + args.ref + " — ne pas committer.",
        layer_enum, poi, *funcs,
        WORK_MAIN,
    ])
    args.out.mkdir(parents=True, exist_ok=True)
    (args.out / "WorkStyle.kt").write_text(src, encoding="utf-8")
    print(f"{args.out / 'WorkStyle.kt'} : MapLayer + {len(funcs)} fonctions extraites de {args.ref}")
    return 0


WORK_MAIN = r'''
object WorkStyleDump {
    @JvmStatic fun main(args: Array<String>) {
        val out = java.io.File(args[0]); out.mkdirs()
        val route = com.programmesport.map.PublicTrek.route
        out.resolve("work-online-ign.json").writeText(routeMapStyle(listOf(MapLayer.IGN), route, emptyList(), route.origin, null, emptyList(), null, false))
        out.resolve("work-online-all.json").writeText(routeMapStyle(MapLayer.entries.toList(), route, emptyList(), route.origin, null, emptyList(), null, false))
        out.resolve("work-local.json").writeText(routeMapStyle(emptyList(), route, emptyList(), route.origin, null, emptyList(),
            MapBounds(6.6, 44.6, 6.9, 44.75), true))
        println("styles de Work écrits dans $out")
    }
}
'''

if __name__ == "__main__":
    sys.exit(main())
