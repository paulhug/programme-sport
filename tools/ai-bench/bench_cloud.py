"""Banc cloud (Mistral, Anthropic) avec les mêmes prompts que le banc local. Clés lues dans l'environnement, jamais écrites.
Usage : python3 bench_cloud.py <fournisseur> <modèle> <sortie.json>   (fournisseur = mistral | anthropic)"""
import json, os, re, sys, time, urllib.request
sys.path.insert(0, os.path.dirname(__file__))
from prompts import CONV, C2, C2SYS
provider, model, out = sys.argv[1], sys.argv[2], sys.argv[3]
SYS = open(os.path.join(os.path.dirname(__file__), '..', '..', 'content', 'src', 'main', 'resources', 'assistant-chat-fr.txt')).read()

def call(system, messages, max_tokens, temperature):
    t0 = time.time()
    if provider == 'mistral':
        body = {"model": model, "messages": [{"role": "system", "content": system}] + messages, "max_tokens": max_tokens, "temperature": temperature}
        if os.environ.get("BENCH_REASONING_EFFORT"):  # facultatif : modèles à raisonnement (low|medium|high)
            body["reasoning_effort"] = os.environ["BENCH_REASONING_EFFORT"]
            body["max_tokens"] = max_tokens + int(os.environ.get("BENCH_REASONING_TOKENS", "1000"))
        if temperature == 0: body["top_p"] = 1  # exigé par les modèles Mistral à raisonnement (Large 4)
        req = urllib.request.Request("https://api.mistral.ai/v1/chat/completions", json.dumps(body).encode(),
            {"Content-Type": "application/json", "Authorization": "Bearer " + os.environ.get("MISTRAL_API_KEY", "")})
    else:
        body = {"model": model, "system": system, "messages": messages, "max_tokens": max_tokens, "temperature": temperature}
        if os.environ.get("BENCH_NO_TEMPERATURE"): del body["temperature"]  # Claude 5.5 : « temperature is deprecated » (400)
        if os.environ.get("BENCH_ANTHROPIC_THINKING") == "disabled":  # Claude 5.5 raisonne par défaut et consomme le budget max_tokens
            body["thinking"] = {"type": "disabled"}  # accepté par Haiku 5.5 seulement (Sonnet/Opus : 400)
        if os.environ.get("BENCH_REASONING_EFFORT"):  # low|medium|high, + marge de jetons pour la réflexion (comme Mistral Large 4)
            body["thinking"] = {"type": "adaptive"}; body["output_config"] = {"effort": os.environ["BENCH_REASONING_EFFORT"]}
            body["max_tokens"] = max_tokens + int(os.environ.get("BENCH_REASONING_TOKENS", "1000"))
        req = urllib.request.Request("https://api.anthropic.com/v1/messages", json.dumps(body).encode(),
            {"Content-Type": "application/json", "x-api-key": (os.environ.get("ANTHROPIC_API_KEY") or os.environ.get("CLAUDE_BENCH_API_KEY") or os.environ.get("ANTHROPIC_KEY") or ""), "anthropic-version": "2023-06-01"})
    r = json.load(urllib.request.urlopen(req, timeout=120))
    dt = round(time.time() - t0, 2)
    if provider == 'mistral':
        c = r["choices"][0]["message"]["content"]
        if isinstance(c, list):  # modèles à raisonnement : blocs "thinking" + "text", on ne garde que le texte
            c = "".join(b.get("text", "") for b in c if b.get("type") == "text")
        return c, dt, r.get("usage", {})
    return "".join(b.get("text", "") for b in r["content"]), dt, r.get("usage", {})

res = {"model": f"{provider}:{model}", "conv": [], "c2": [], "usage": []}
for key, turns, notes in CONV:
    msgs = []; answers = []
    for i, turn in enumerate(turns):
        content = turn + ("\n\n" + notes if notes and i == len(turns) - 1 else "")
        msgs.append({"role": "user", "content": content})
        a, dt, u = call(SYS, msgs, 600, 0.6); msgs.append({"role": "assistant", "content": a or "(réponse vide)"})
        answers.append({"q": turn, "a": a, "ttft": None, "total": dt}); res["usage"].append(u)
    res["conv"].append({"key": key, "turns": answers}); print(key, answers[-1]["total"], flush=True)
for phrase, arch, outc in C2:
    a, dt, u = call(C2SYS, [{"role": "user", "content": phrase}], 120, 0.0); res["usage"].append(u)
    m = re.search(r"\{.*\}", a, re.S)
    try: got = json.loads(m.group(0)) if m else None
    except Exception: got = None
    res["c2"].append({"phrase": phrase, "raw": a, "json": got is not None, "arch_ok": bool(got) and got.get("archetype") == arch,
                      "outcome_ok": bool(got) and got.get("outcome") == outc, "total": dt})
json.dump(res, open(out, "w"), ensure_ascii=False, indent=1); print("done", model)
