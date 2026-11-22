"""Banc en direct de la boucle d'outils IA-2 (Claude, D-25) : formats réels de Mistral et d'Anthropic.
Mistral : secret réseau injecté par le proxy. Claude : CLAUDE_BENCH_API_KEY."""
import json, os, time, urllib.request
TOOLS = [
    ("calculer_allure", "Calcul exact du moteur entre distance, durée et allure.", {"type": "object", "properties": {"question": {"type": "string"}}, "required": ["question"]}),
    ("lire_objectifs", "Liste les objectifs de la personne avec leur identifiant.", {"type": "object", "properties": {}, "required": []}),
    ("meteo", "Prévisions météo d'un lieu nommé pour 1 à 7 jours.", {"type": "object", "properties": {"lieu": {"type": "string"}, "jours": {"type": "integer"}}, "required": ["lieu"]}),
]
def run_tool(name, args):
    return {"calculer_allure": "Calcul exact : 10 km en 50 min = 5:00/km.",
            "lire_objectifs": "Objectifs enregistrés : 1. Semi en 1 h 50 · actif. Identifiants : Semi en 1 h 50 = goal-semi (active, échéance 2027-04-12)",
            "meteo": "Météo pour Chamonix (Open-Meteo) : 2026-11-02 : ciel clair, -5 à 2 °C, pluie 0 mm."}.get(name, "Outil inconnu")
SYS = "Tu es l'assistant d'une application sportive. Tu tutoies, en français, sans Markdown. Utilise les outils quand la réponse dépend des données ou d'un calcul."
QUESTIONS = ["Quelle allure pour 10 km en 50 minutes ?", "Où en est mon objectif principal et quelle est son échéance ?", "Je peux aller courir à Chamonix demain matin, il fera quel temps ?"]

def post(url, body, headers):
    req = urllib.request.Request(url, json.dumps(body).encode(), {"Content-Type": "application/json", **headers})
    try: return json.load(urllib.request.urlopen(req, timeout=120)), None
    except urllib.error.HTTPError as e: return None, f"{e.code} {e.read().decode()[:600]}"

def mistral(q):
    h = {"Authorization": "Bearer " + os.environ["MISTRAL_API_KEY"]} if os.environ.get("MISTRAL_API_KEY") else {}
    msgs = [{"role": "system", "content": SYS}, {"role": "user", "content": q}]; calls = []
    tools = [{"type": "function", "function": {"name": n, "description": d, "parameters": p}} for n, d, p in TOOLS]
    for _ in range(4):
        r, err = post("https://api.mistral.ai/v1/chat/completions", {"model": "mistral-large-4", "messages": msgs, "tools": tools, "tool_choice": "auto",
                                                                   "max_tokens": 1600, "reasoning_effort": "low"}, h)
        if err: return {"error": err, "calls": calls}
        m = r["choices"][0]["message"]; tc = m.get("tool_calls") or []
        if not tc:
            c = m.get("content"); text = c if isinstance(c, str) else "".join(b.get("text", "") for b in c or [] if b.get("type") == "text")
            return {"text": text, "calls": calls}
        msgs.append({"role": "assistant", "content": m.get("content") or "", "tool_calls": tc})
        for t in tc:
            calls.append(t["function"]["name"])
            msgs.append({"role": "tool", "tool_call_id": t["id"], "name": t["function"]["name"], "content": run_tool(t["function"]["name"], t["function"]["arguments"])})
    return {"error": "trop de tours", "calls": calls}

def claude(q, model="claude-sonnet-5-5"):
    h = {"x-api-key": os.environ.get("CLAUDE_BENCH_API_KEY", ""), "anthropic-version": "2023-06-01"}
    msgs = [{"role": "user", "content": q}]; calls = []
    tools = [{"name": n, "description": d, "input_schema": p} for n, d, p in TOOLS]
    for _ in range(4):
        r, err = post("https://api.anthropic.com/v1/messages", {"model": model, "system": SYS, "messages": msgs, "tools": tools, "max_tokens": 1700,
                                                               "thinking": {"type": "adaptive"}, "output_config": {"effort": "low"}}, h)
        if err: return {"error": err, "calls": calls}
        uses = [b for b in r["content"] if b["type"] == "tool_use"]
        if r.get("stop_reason") != "tool_use" or not uses:
            return {"text": "".join(b.get("text", "") for b in r["content"] if b["type"] == "text"), "calls": calls,
                    "thinking_resent": any(b["type"] == "thinking" for m in msgs if m["role"] == "assistant" for b in m["content"])}
        msgs.append({"role": "assistant", "content": r["content"]})  # réflexion signée renvoyée telle quelle
        msgs.append({"role": "user", "content": [{"type": "tool_result", "tool_use_id": u["id"], "content": run_tool(u["name"], u["input"])} for u in uses]})
        calls += [u["name"] for u in uses]
    return {"error": "trop de tours", "calls": calls}

out = []
for q in QUESTIONS:
    for name, fn in [("mistral-large-4", mistral), ("claude-sonnet-5-5", claude)]:
        t = time.time(); r = fn(q); r.update({"model": name, "question": q, "s": round(time.time() - t, 1)}); out.append(r)
        print(name, "|", q, "|", r.get("calls"), "|", (r.get("text") or r.get("error", ""))[:200].replace("\n", " "), flush=True)
json.dump(out, open(os.path.join(os.path.dirname(__file__), "res-outils-live.json"), "w"), ensure_ascii=False, indent=1)
