"""Banc en direct de l'arbitre IA-3 et de la recherche web (Claude, D-25). Clés : proxy (Mistral), CLAUDE_BENCH_API_KEY (Claude)."""
import json, os, re, sys, time, urllib.request
ROOT = os.path.join(os.path.dirname(__file__), '..', '..')
src = open(os.path.join(ROOT, 'engine-core/src/main/kotlin/com/programmesport/IntentArbiter.kt')).read()
block = src[src.index('const val SYSTEM ='):src.index('/** Le message envoyé')]
SYSTEM = ''.join(re.findall(r'"((?:[^"\\]|\\.)*)"', block)).replace('\\"', '"')
CASES = [  # (phrase, attendu)
    ("Comment améliorer ma foulée ?", "QUESTION"), ("Je m'en fiche du 10 km, je parle de ma foulée en général", "QUESTION"),
    ("Quelle est la capitale de l'Irlande ?", "QUESTION"), ("Fais-moi un programme de 90 min de renfo", "ACTION"),
    ("Prépare-moi un plan pour un semi en 1h45", "ACTION"), ("C'est quoi un plan d'entraînement polarisé ?", "QUESTION"),
    ("Salut, ça va ?", "CHAT"), ("Merci beaucoup !", "CHAT"), ("Mets mon objectif marathon en pause", "ACTION"),
    ("J'ai couru 12 km ce matin en 1h05", "ACTION"), ("Pourquoi j'ai mal aux mollets après le fractionné ?", "QUESTION"),
    ("Des conseils pour le camping sauvage en montagne ?", "QUESTION"), ("Adapte ma séance, je suis crevé", "ACTION"),
    ("Le trail, c'est mieux avec ou sans bâtons ?", "QUESTION"), ("Ouvre mes objectifs", "ACTION"),
]
WEB = [("Quel temps fera-t-il demain à Chamonix ?", True), ("Le GR20 est-il ouvert en ce moment ?", True), ("Explique la VMA", False)]

def mistral(user):
    body = {"model": "mistral-small-latest", "messages": [{"role": "system", "content": SYSTEM}, {"role": "user", "content": user}],
            "max_tokens": 40, "temperature": 0, "top_p": 1, "response_format": {"type": "json_object"}}
    h = {"Content-Type": "application/json"}
    if os.environ.get("MISTRAL_API_KEY"): h["Authorization"] = "Bearer " + os.environ["MISTRAL_API_KEY"]
    r = json.load(urllib.request.urlopen(urllib.request.Request("https://api.mistral.ai/v1/chat/completions", json.dumps(body).encode(), h), timeout=30))
    return r["choices"][0]["message"]["content"]

def claude(body):
    h = {"Content-Type": "application/json", "x-api-key": os.environ.get("CLAUDE_BENCH_API_KEY", ""), "anthropic-version": "2023-06-01"}
    return json.load(urllib.request.urlopen(urllib.request.Request("https://api.anthropic.com/v1/messages", json.dumps(body).encode(), h), timeout=90))

def haiku(user):
    r = claude({"model": "claude-haiku-5-5", "system": SYSTEM, "messages": [{"role": "user", "content": user}], "max_tokens": 60, "thinking": {"type": "disabled"}})
    return "".join(b.get("text", "") for b in r["content"])

out = {"arbiter": [], "web": []}
for name, fn in [("mistral-small", mistral), ("claude-haiku", haiku)]:
    ok = 0
    for phrase, want in CASES + [(p, None) for p, _ in WEB]:
        t = time.time()
        try: raw = fn("Message : « %s »" % phrase)
        except Exception as e: raw = "ERREUR %s" % e
        m = re.search(r"\{.*\}", raw, re.S); got = json.loads(m.group(0)) if m else {}
        kind = str(got.get("kind", "")).upper(); web = got.get("web")
        if want: ok += kind == want
        out["arbiter"].append({"model": name, "phrase": phrase, "want": want, "kind": kind, "web": web, "s": round(time.time() - t, 2)})
    print(name, "justes", ok, "/", len(CASES), flush=True)
t = time.time()
try:
    r = claude({"model": "claude-sonnet-5-5", "system": "Tu es l'assistant d'une application sportive. Tu tutoies, en français, sans Markdown.",
                "messages": [{"role": "user", "content": "Quel temps fera-t-il demain à Chamonix ?"}], "max_tokens": 1500,
                "thinking": {"type": "adaptive"}, "output_config": {"effort": "low"},
                "tools": [{"type": "web_search_20250305", "name": "web_search", "max_uses": 3}]})
    text = "".join(b.get("text", "") for b in r["content"] if b.get("type") == "text")
    out["web"].append({"ok": True, "text": text, "usage": r.get("usage"), "s": round(time.time() - t, 1)})
except urllib.error.HTTPError as e:
    out["web"].append({"ok": False, "error": e.read().decode()[:800]})
json.dump(out, open(os.path.join(os.path.dirname(__file__), "res-arbitre-live.json"), "w"), ensure_ascii=False, indent=1)
print("web", out["web"][0].get("ok"), out["web"][0].get("text", out["web"][0].get("error", ""))[:300])
