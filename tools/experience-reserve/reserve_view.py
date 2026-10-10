#!/usr/bin/env python3
"""Verify the executed export and produce an offline technical inspector, not a product mockup."""
import argparse
import hashlib
import json
from pathlib import Path

ROOT=Path(__file__).resolve().parents[2]


def digest(path): return hashlib.sha256(path.read_bytes()).hexdigest()


def verify(directory, root=ROOT):
    receipt=json.loads((directory/'export-receipt.json').read_text())
    if receipt['schema']!=1 or receipt['synthetic'] is not True or set(receipt['artifacts'])!={'scenarios.json','anatomy-links.json','source-manifest.json'}:
        raise ValueError('Invalid export receipt')
    for name,sha in receipt['artifacts'].items():
        if digest(directory/name)!=sha: raise ValueError('Changed exported artifact: '+name)
    manifest=json.loads((directory/'source-manifest.json').read_text())
    for path,sha in manifest.items():
        file=(root/path).resolve()
        if root.resolve() not in file.parents or not file.is_file() or digest(file)!=sha:
            raise ValueError('Stale or missing export source: '+path)
    scenarios=json.loads((directory/'scenarios.json').read_text())
    anatomy=json.loads((directory/'anatomy-links.json').read_text())
    if scenarios['synthetic'] is not True or scenarios['schema']!=1:
        raise ValueError('Only synthetic scenarios accepted')
    # This inspector must not inadvertently become a way to package a private journal.
    personal=scenarios['programs']+scenarios['goals']+scenarios['history']+[scenarios['sessions']['initial'],scenarios['outdoor']['route']]
    if not all(row['id'].startswith('SYNTHETIC-') for row in personal): raise ValueError('Non-synthetic identity refused')
    raw=scenarios['health']['initial']+scenarios['health']['providerRevisions']
    if not all(r['key']['externalId'].startswith('SYNTHETIC-') and r['provenance']['application'].startswith('synthetic.') for r in raw):
        raise ValueError('Non-synthetic health source refused')
    if not all(turn['question'].startswith('SYNTHÉTIQUE') and turn['answer'].startswith('SYNTHÉTIQUE') for turn in scenarios['conversation']['replay']):
        raise ValueError('Non-synthetic conversation refused')
    return scenarios,anatomy


def render(scenarios, anatomy):
    # Script-data escape, then DOM textContent. No HTML fragments from source content are used.
    data=json.dumps({'scenarios':scenarios,'anatomy':anatomy},ensure_ascii=False,separators=(',',':'),allow_nan=False)
    data=data.replace('<','\\u003c').replace('>','\\u003e').replace('&','\\u0026')
    return (Path(__file__).with_name('inspector.html').read_text().replace('__RESERVE_DATA__',data))


def main():
    p=argparse.ArgumentParser(description=__doc__)
    p.add_argument('--data',type=Path,default=ROOT/'docs/generated/experience-reserve')
    p.add_argument('--output',type=Path)
    p.add_argument('--check-preview',type=Path)
    a=p.parse_args();scenarios,anatomy=verify(a.data)
    html=render(scenarios,anatomy)
    if a.check_preview and a.check_preview.read_text()!=html: raise ValueError('Stale technical preview')
    if a.output:
        if '/src/main/' in str(a.output.resolve()): raise ValueError('Product output refused')
        a.output.parent.mkdir(parents=True,exist_ok=True);a.output.write_text(html)
    print(json.dumps({'synthetic':True,'canonical_anatomy_links':len(anatomy['exercises']),
                      'health_initial_records':len(scenarios['health']['initial']),'native_validation':False}))


if __name__=='__main__': main()
