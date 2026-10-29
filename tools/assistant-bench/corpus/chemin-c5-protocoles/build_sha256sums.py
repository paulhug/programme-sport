#!/usr/bin/env python3
"""Génère (ou vérifie avec --check) docs/evidence/chemin-c5-protocoles-20261029/SHA256SUMS.

Couvre de façon déterministe tous les fichiers des trois répertoires du livrable :
docs/chemin/c5/protocoles/, docs/evidence/chemin-c5-protocoles-20261029/ (hors SHA256SUMS lui-même)
et tools/assistant-bench/corpus/chemin-c5-protocoles/ (hors __pycache__). Chemins relatifs à la racine du dépôt.
À lancer en dernier, après toute régénération des données."""
import hashlib, os, sys
HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.abspath(os.path.join(HERE, '../../../..'))
DIRS = ['docs/chemin/c5/protocoles', 'docs/evidence/chemin-c5-protocoles-20261029', 'tools/assistant-bench/corpus/chemin-c5-protocoles']
OUT = os.path.join(ROOT, 'docs/evidence/chemin-c5-protocoles-20261029/SHA256SUMS')

def files():
    out = []
    for d in DIRS:
        for dp, dn, fn in os.walk(os.path.join(ROOT, d)):
            dn[:] = sorted(x for x in dn if x != '__pycache__')
            for f in fn:
                rel = os.path.relpath(os.path.join(dp, f), ROOT).replace(os.sep, '/')
                if rel.endswith('.pyc') or os.path.join(ROOT, rel) == OUT:
                    continue
                out.append(rel)
    return sorted(out)

def render():
    lines = []
    for rel in files():
        with open(os.path.join(ROOT, rel), 'rb') as fh:
            lines.append(f'{hashlib.sha256(fh.read()).hexdigest()}  {rel}')
    return '\n'.join(lines) + '\n'

if __name__ == '__main__':
    txt = render()
    if '--check' in sys.argv:
        cur = open(OUT, encoding='utf-8').read() if os.path.exists(OUT) else ''
        if cur != txt:
            print('SHA256SUMS périmé : relancer build_sha256sums.py'); sys.exit(1)
        print(f'SHA256SUMS à jour ({len(txt.splitlines())} fichiers)'); sys.exit(0)
    open(OUT, 'w', encoding='utf-8').write(txt)
    print(f'SHA256SUMS écrit ({len(txt.splitlines())} fichiers)')
