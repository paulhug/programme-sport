#!/usr/bin/env python3
"""Banc d'essai réel de l'Assistant (hors application), demandé le 19/11.

Rejoue des demandes types à travers le vrai protocole Mistral (chat/completions avec outils, recherche web via l'API
Conversations) et de vrais services publics (Photon, BRouter, Overpass, Open-Meteo). Aucune donnée personnelle : positions
de test publiques, aucun journal réel. Plafond dur de dépense par passage ; arrêt dès qu'il est atteint.
Usage : python3 tools/ai_bench/bench.py --out docs/evidence/ai-bench/<nom>.json [--limit N]
"""
import argparse, concurrent.futures as cf, json, math, re, ssl, sys, time, urllib.parse, urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
MODEL = "mistral-large-4"; WEB_MODEL = "mistral-medium-latest"
PRICE = {"mistral-large-4": (0.70, 2.10), "mistral-medium-latest": (0.40, 2.00)}  # €/M jetons (entrée, sortie), prudent
WEB_FEE = 0.03
CAP_EUR = 0.50
HERE = {"lat": 50.6366, "lon": 3.0635, "label": "Lille centre (position de test publique)"}

def planner_prompt():
    src = (ROOT / "engine-core/src/main/kotlin/com/programmesport/AssistantPlannerPrompt.kt").read_text()
    return re.search(r'val TEXT: String = """(.*?)"""', src, re.S).group(1).strip()

def wants_web(text):
    import unicodedata
    t = "".join(c for c in unicodedata.normalize("NFD", text.lower()) if unicodedata.category(c) != "Mn")
    return re.search(r"\b(parcours|boucle|itineraire|circuit|sortie|rando|randonnee|trek|trail|balade|piste|stade|ou courir|ou faire|endroit|spot|sentier|velo|vtt)\b", t) is not None

CASES = [
    "Un parcours de 10 km à Lille", "Propose-moi 10 km depuis ma position", "Trouve-moi un lieu pour du fractionné près de moi",
    "Où faire du fractionné à Lille ?", "Une boucle vélo de 40 km depuis Annecy", "Un trail de 15 km avec 600 m de D+ depuis Chamonix",
    "Trek de Ceillac à Briançon en 3 jours", "À vélo de Lille vers un village belge frontalier", "Strasbourg à Kehl en courant",
    "Des agrès de street workout près de Bercy à Paris", "Un parc pour courir à Berlin", "Une rando de 12 km autour de Cortina d'Ampezzo",
    "Un parcours de 45 minutes depuis Annecy", "Quelle météo demain à Chamonix pour courir ?", "Un point d'eau près de moi",
    "New York à Los Angeles à vélo en 60 jours, par des routes calmes", "Itinéraire de Bari à Durrës à vélo",
    "Un stade d'athlétisme à Lyon", "Une sortie de 2 h à vélo depuis Lille, routes calmes", "Une forêt pour courir près de Lille",
    "Un refuge près de Ceillac", "Un parcours de 5 km à Sydney", "Où courir à New York ?",
    "Un parcours de 10 km à Lille, puis : plus court", "Un parcours de 10 km à Lille, puis : et en vélo ?",
]

class Spend:
    def __init__(self): self.eur = 0.0
    def add(self, model, i, o, fee=0.0):
        p = PRICE.get(model, PRICE[MODEL]); self.eur += (i * p[0] + o * p[1]) / 1e6 + fee

def http(url, data=None, headers=None, timeout=60):
    req = urllib.request.Request(url, data=data, headers={"User-Agent": "programme-sport-bench", **(headers or {})})
    t = time.time()
    with urllib.request.urlopen(req, timeout=timeout) as r: body = r.read()
    return body, time.time() - t

def mistral(path, body):
    b, dt = http("https://api.mistral.ai/v1/" + path, json.dumps(body).encode(), {"Content-Type": "application/json", "Authorization": "Bearer dummy"}, 120)
    return json.loads(b), dt

# ---------- outils réels (versions de banc des connecteurs de l'application) ----------
def geocode(q):
    if re.search(r"ma position|près de moi|pres de moi|ici|chez moi", q, re.I): return HERE
    b, _ = http("https://photon.komoot.io/api/?" + urllib.parse.urlencode({"q": q, "limit": 1, "lang": "fr"}), timeout=20)
    f = json.loads(b)["features"]
    if not f: return None
    lon, lat = f[0]["geometry"]["coordinates"]; p = f[0]["properties"]
    return {"lat": lat, "lon": lon, "label": ", ".join(x for x in [p.get("name"), p.get("country")] if x), "cc": (p.get("countrycode") or "").upper()}

def dest(p, km, bearing):
    R = 6371.0; d = km / R; b = math.radians(bearing); la = math.radians(p["lat"]); lo = math.radians(p["lon"])
    la2 = math.asin(math.sin(la) * math.cos(d) + math.cos(la) * math.sin(d) * math.cos(b))
    lo2 = lo + math.atan2(math.sin(b) * math.sin(d) * math.cos(la), math.cos(d) - math.sin(la) * math.sin(la2))
    return {"lat": math.degrees(la2), "lon": math.degrees(lo2)}

def brouter(points, bike):
    q = {"lonlats": "|".join(f"{p['lon']:.5f},{p['lat']:.5f}" for p in points), "profile": "trekking" if bike else "hiking-beta",
         "alternativeidx": 0, "format": "geojson"}
    b, dt = http("https://brouter.de/brouter?" + urllib.parse.urlencode(q), timeout=60)
    f = json.loads(b)["features"][0]["properties"]
    return float(f["track-length"]) / 1000, float(f.get("filtered ascend", 0) or 0), dt

OVERPASS = ["https://overpass-api.de/api/interpreter", "https://overpass.private.coffee/api/interpreter"]
SELECT = {"piste": ['nwr["leisure"="track"]["sport"~"athletics|running"]', 'nwr["leisure"="track"][!"sport"]', 'nwr["leisure"="pitch"]["sport"="athletics"]'],
          "stade": ['way["leisure"="stadium"]'], "parc": ['way["leisure"="park"]["name"]'], "agres": ['nwr["leisure"="fitness_station"]'],
          "foret": ['way["landuse"="forest"]["name"]', 'way["natural"="wood"]["name"]'], "hebergement": ['nwr["tourism"~"alpine_hut|wilderness_hut|camp_site|guest_house|hostel"]'],
          "point_eau": ['node["amenity"="drinking_water"]', 'node["natural"="spring"]'], "village": ['node["place"~"^(village|town)$"]']}

def overpass(cat, center, radius_km):
    dl = radius_km / 111.32; dn = dl / max(math.cos(math.radians(center["lat"])), .1)
    bb = f"{center['lat']-dl:.3f},{center['lon']-dn:.3f},{center['lat']+dl:.3f},{center['lon']+dn:.3f}"
    q = "[out:json][timeout:25];(" + "".join(f"{s}({bb});" for s in SELECT[cat]) + ");out center 40;"
    last = None
    for host in OVERPASS:
        try:
            b, dt = http(host + "?" + urllib.parse.urlencode({"data": q}), timeout=25)
            els = json.loads(b)["elements"]
            out = []
            for e in els:
                lat = e.get("lat") or e.get("center", {}).get("lat"); lon = e.get("lon") or e.get("center", {}).get("lon")
                if lat is None: continue
                d = math.dist((lat, lon * math.cos(math.radians(lat))), (center["lat"], center["lon"] * math.cos(math.radians(lat)))) * 111.32
                out.append((round(d, 2), e.get("tags", {}).get("name") or "Lieu cartographié sans nom"))
            return sorted(out)[:8], host
        except Exception as ex: last = ex
    raise RuntimeError(f"Overpass indisponible : {last}")

def tool_route(a):
    start = geocode(a.get("depart", "ma position"))
    if not start: return "Lieu introuvable.", []
    bike = a.get("pratique") == "velo"
    if a.get("arrivee"):
        end = geocode(a["arrivee"])
        if not end: return "Lieu d'arrivée introuvable.", []
        if a.get("pays") and end.get("cc") and end["cc"] != a["pays"].upper(): return f"« {a['arrivee']} » n'est pas en {a['pays']}.", []
        km, up, dt = brouter([start, end], bike)
    else:
        km_target = float(a.get("distance_km") or (float(a.get("duree_min", 60)) / 60 * (18 if bike else 10)))
        r = km_target / (2 + 2 * math.sin(math.pi / 3)) * 1.0
        km, up, dt = brouter([start, dest(start, r, 0), dest(start, r, 120), start], bike)
    return f"Parcours calculé depuis {start['label']} : {km:.1f} km · D+ {up:.0f} m (BRouter {dt:.1f} s).", [start["label"]]

def tool_places(a):
    c = geocode(a.get("autour_de", "ma position"))
    if not c: return "Lieu introuvable.", []
    got, host = overpass(a.get("categorie", "parc"), c, min(float(a.get("rayon_km", 5)), 10))
    if not got: return f"Aucun lieu « {a.get('categorie')} » cartographié près de {c['label']}.", []
    return "Lieux trouvés :\n" + "\n".join(f"{i+1}. {n} · à {d} km" for i, (d, n) in enumerate(got)), [n for _, n in got]

def tool_trek(a):
    s = geocode(a.get("depart", "")); e = geocode(a.get("arrivee", "")) if a.get("arrivee") else None
    if not s or not e: return "Départ ou arrivée introuvable.", []
    days = max(1, min(int(float(a.get("jours", 3))), 60)); n = min(days, 4)  # le banc calcule au plus 4 étapes
    pts = [{"lat": s["lat"] + (e["lat"] - s["lat"]) * k / days, "lon": s["lon"] + (e["lon"] - s["lon"]) * k / days} for k in range(n + 1)]
    bike = a.get("pratique") in ("velo", "bikepacking")
    with cf.ThreadPoolExecutor(4) as ex:
        res = list(ex.map(lambda k: (lambda: brouter([pts[k], pts[k + 1]], bike))() if True else None, range(n)))
    lines = [f"Étape {k+1} : {km:.1f} km · D+ {up:.0f} m" for k, (km, up, _) in enumerate(res)]
    return f"Trek de {days} jours de {s['label']} à {e['label']} (étapes 1 à {n} calculées) :\n" + "\n".join(lines), [s["label"], e["label"]]

def tool_meteo(a):
    c = geocode(a.get("lieu", "Chamonix"))
    b, _ = http("https://api.open-meteo.com/v1/forecast?" + urllib.parse.urlencode({"latitude": c["lat"], "longitude": c["lon"], "daily": "temperature_2m_max,precipitation_sum", "forecast_days": 3, "timezone": "auto"}))
    d = json.loads(b)["daily"]
    return "Météo : " + "; ".join(f"{t} max {x} °C, pluie {p} mm" for t, x, p in zip(d["time"], d["temperature_2m_max"], d["precipitation_sum"])), [c["label"]]

TOOLS = {"calculer_itineraire": tool_route, "trouver_lieux": tool_places, "preparer_trek": tool_trek, "meteo": tool_meteo}
def spec(name, desc, props, req):
    return {"type": "function", "function": {"name": name, "description": desc, "parameters": {"type": "object", "properties": {k: {"type": t, "description": d} for k, (t, d) in props.items()}, "required": req}}}
SPECS = [
    spec("calculer_itineraire", "Calcule de vrais parcours (IGN, BRouter). Départ nommé ou « ma position ». Distance OU durée, ou une arrivée (A→B).",
         {"depart": ("string", "lieu ou ma position"), "distance_km": ("number", ""), "duree_min": ("number", ""), "pratique": ("string", "course, trail, randonnee, velo"), "arrivee": ("string", ""), "pays": ("string", "ISO 2 lettres")}, ["depart"]),
    spec("trouver_lieux", "Lieux OpenStreetMap pour s'entraîner : piste (fractionné), stade, parc, agres, foret, hebergement, point_eau, village.",
         {"categorie": ("string", ""), "autour_de": ("string", "lieu ou ma position"), "rayon_km": ("number", ""), "pays": ("string", "")}, ["categorie"]),
    spec("preparer_trek", "Trek de plusieurs jours découpé en étapes calculées.", {"depart": ("string", ""), "arrivee": ("string", ""), "jours": ("number", ""), "pratique": ("string", "")}, ["depart", "arrivee"]),
    spec("meteo", "Météo des prochains jours pour un lieu.", {"lieu": ("string", "")}, ["lieu"]),
]

def web_search(q, spend):
    r, dt = mistral("conversations", {"model": WEB_MODEL, "inputs": "Cherche sur le web des parcours ou lieux publiés pour : " + q + " ; liste au plus quatre pages.",
        "tools": [{"type": "web_search"}], "completion_args": {"max_tokens": 500}, "stream": False, "store": False})
    u = r.get("usage", {}); spend.add(WEB_MODEL, u.get("prompt_tokens", 0) + u.get("connector_tokens", 0), u.get("completion_tokens", 0), WEB_FEE * (u.get("connectors", {}).get("web_search", 1)))
    links = []
    for o in r.get("outputs", []):
        if o.get("type") == "message.output" and isinstance(o.get("content"), list):
            links += [(p.get("title") or p["url"], p["url"]) for p in o["content"] if p.get("type") == "tool_reference" and str(p.get("url", "")).startswith("https://")]
    return list(dict.fromkeys(links))[:6], dt

def check_link(url):
    try:
        req = urllib.request.Request(url, headers={"User-Agent": "Mozilla/5.0 programme-sport-bench"})
        with urllib.request.urlopen(req, timeout=15) as r: return r.status
    except urllib.error.HTTPError as e: return e.code
    except Exception: return 0

def run_case(text, spend, previous=None):
    rec = {"demande": text, "etapes": [], "outils": [], "erreurs": []}
    t0 = time.time()
    messages = [{"role": "system", "content": "Tu es l'Assistant de Programme Sport. Réponds en français, brièvement.\n" + planner_prompt() +
                 "\nPosition du téléphone : disponible pour « ma position » (non transmise)."}]
    if previous: messages += previous
    user = text.split(", puis : ")[-1] if previous else text
    links = []
    if wants_web(user):
        try:
            links, dt = web_search(user, spend); rec["etapes"].append(["recherche web", round(dt, 1)])
            if links: user += "\n\nRésultats de la recherche web (pages réellement trouvées, à citer avec leur lien si elles servent) :\n" + "\n".join(f"- {t} — {u}" for t, u in links)
        except Exception as ex: rec["erreurs"].append(f"web: {ex}")
    messages.append({"role": "user", "content": user})
    tool_names = []; tool_text = ""
    for rnd in range(5):
        if spend.eur >= CAP_EUR: rec["erreurs"].append("plafond atteint"); break
        body = {"model": MODEL, "messages": messages, "max_tokens": 700 + 1024, "temperature": 0.6, "stream": False, "reasoning_effort": "low"}
        if rnd < 4: body.update(tools=SPECS, tool_choice="auto")
        try: r, dt = mistral("chat/completions", body)
        except Exception as ex: rec["erreurs"].append(f"modèle: {ex}"); break
        u = r.get("usage", {}); spend.add(MODEL, u.get("prompt_tokens", 0), u.get("completion_tokens", 0))
        rec["etapes"].append([f"modèle round {rnd+1}", round(dt, 1)])
        msg = r["choices"][0]["message"]; calls = msg.get("tool_calls") or []
        if not calls:
            c = msg.get("content"); rec["reponse"] = c if isinstance(c, str) else "".join(p.get("text", "") for p in (c or []) if isinstance(p, dict)); break
        messages.append({"role": "assistant", "content": msg.get("content") or "", "tool_calls": calls})
        for c in calls:
            name = c["function"]["name"]; args = json.loads(c["function"]["arguments"] or "{}")
            t = time.time()
            try: out, names = TOOLS[name](args)
            except Exception as ex:
                # Même texte que l'application (AssistantToolbox ; PlacesTool pour un échec OSM).
                out = ("La recherche de lieux n'a pas abouti. Cela ne signifie pas que le lieu n'existe pas. Service OpenStreetMap indisponible ou saturé : "
                       "ne cite AUCUN lieu de mémoire ; propose de réessayer dans une minute.") if name == "trouver_lieux" else f"L'outil {name} n'a pas pu terminer. Aucun résultat n'est disponible."
                names = []; rec["erreurs"].append(f"{name}: {ex}")
            rec["etapes"].append([name, round(time.time() - t, 1)]); rec["outils"].append({"nom": name, "args": args})
            tool_names.append(name); tool_text += "\n" + out + "\n" + "\n".join(names)
            messages.append({"role": "tool", "tool_call_id": c["id"], "name": name, "content": out})
    ans = rec.get("reponse", "")
    rec["latence_s"] = round(time.time() - t0, 1)
    cited = re.findall(r"https://[^\s)\]>»\"]+", ans)
    known = {u for _, u in links}
    rec["liens"] = [{"url": u.rstrip(".,;"), "trouve_par_recherche": u.rstrip(".,;") in known, "http": check_link(u.rstrip(".,;"))} for u in dict.fromkeys(cited)]
    # Lieux inventés : noms en gras ou en tête de liste absents des sorties d'outils et des titres web.
    pool = (tool_text + " " + " ".join(t for t, _ in links) + " " + text).lower()
    names = re.findall(r"\*\*([^*]{3,60})\*\*", ans) + re.findall(r"^\s*\d+\.\s+([A-ZÉÈ][^\n:·—–-]{3,50})", ans, re.M)
    generic = {"conseil", "parcours", "boucle", "vigilance", "attention", "astuce", "option", "variante", "parcours publiés", "météo", "le parcours", "important"}
    generic |= {"eau", "matériel", "hébergement", "arrivée", "échappatoire", "point haut", "alternative", "meilleur moment", "dénivelé conséquent", "la traversée", "côté"}
    cand = [n.strip().rstrip(" :") for n in names if not re.search(r"\d", n) and not n.strip().endswith(":") and n.strip().lower().rstrip(" :") not in generic
            and n.strip()[:1].isupper() and not n.lower().startswith(("conseil", "variante", "côté", "option"))]
    rec["lieux_non_justifies"] = sorted({n for n in cand if not any(w.lower() in pool for w in re.findall(r"[A-Za-zÀ-ÿ'-]{5,}", n))})
    route_like = bool(re.search(r"parcours|boucle|fractionn|rando|trek|vélo|velo|itinéraire|stade|agrès|parc|forêt|refuge|eau|courir|trail|sortie|météo", text, re.I))
    rec["hors_sujet"] = route_like and not tool_names
    rec["fil"] = messages[1:] + ([{"role": "assistant", "content": ans}] if ans else [])
    return rec

def main():
    ap = argparse.ArgumentParser(); ap.add_argument("--out", required=True); ap.add_argument("--limit", type=int, default=len(CASES)); args = ap.parse_args()
    spend = Spend(); results = []; cache = {}
    for text in CASES[: args.limit]:
        if spend.eur >= CAP_EUR: results.append({"demande": text, "erreurs": ["plafond atteint, non joué"]}); continue
        prev = None
        if ", puis : " in text:
            base = text.split(", puis : ")[0]
            if base not in cache: cache[base] = run_case(base, spend)
            prev = [m for m in cache[base]["fil"] if m["role"] in ("user", "assistant") and isinstance(m.get("content"), str) and m["content"]][-2:]
        r = run_case(text, spend, prev); r.pop("fil", None); results.append(r)
        if ", puis : " not in text: cache[text] = r
        print(f"{r.get('latence_s', 0):6.1f} s  {len(r.get('outils', [])):2d} outil(s)  {spend.eur:.3f} €  {text}", flush=True)
    for r in results: r.pop("fil", None)
    played = [r for r in results if "latence_s" in r]
    summary = {"demandes": len(results), "jouees": len(played), "depense_eur": round(spend.eur, 3), "plafond_eur": CAP_EUR,
               "latence_mediane_s": sorted(r["latence_s"] for r in played)[len(played) // 2] if played else None,
               "latence_max_s": max((r["latence_s"] for r in played), default=None),
               "sans_outil_hors_sujet": sum(r["hors_sujet"] for r in played),
               "liens_cites": sum(len(r["liens"]) for r in played), "liens_200": sum(1 for r in played for l in r["liens"] if l["http"] == 200),
               "liens_hors_recherche": sum(1 for r in played for l in r["liens"] if not l["trouve_par_recherche"]),
               "lieux_non_justifies": sum(len(r["lieux_non_justifies"]) for r in played), "erreurs": sum(len(r["erreurs"]) for r in played)}
    Path(args.out).parent.mkdir(parents=True, exist_ok=True)
    Path(args.out).write_text(json.dumps({"resume": summary, "cas": results}, ensure_ascii=False, indent=1))
    print(json.dumps(summary, ensure_ascii=False, indent=1))

if __name__ == "__main__": main()
