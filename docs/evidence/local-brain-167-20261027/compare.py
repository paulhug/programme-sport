#!/usr/bin/env python3
"""Summarize recorded replay evidence; never reports model or device performance."""
import json
from pathlib import Path
root = Path(__file__).resolve().parent
for name in ('before', 'after'):
    data = json.loads((root / f'{name}.json').read_text())
    cases = data['independent']
    old = data['historical']
    print(f'{name}: independent expected outputs {sum(c["matches"] for c in cases)}/{len(cases)}; '
          f'historical outputs rejected {sum(not c["usable"] for c in old)}/{len(old)}')
    for row in data['pipeline']:
        print(f'  {row["topic"]}: backend calls={row["backendCalls"]}, proposals={row["proposedIntents"]}: {row["user"]}')
print('Synthetic and historical replay only. No fresh Gemma inference or Galaxy measurement.')
