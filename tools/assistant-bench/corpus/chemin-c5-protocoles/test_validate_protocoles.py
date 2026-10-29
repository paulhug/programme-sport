#!/usr/bin/env python3
"""Tests du validateur des fiches de protocoles C5 (unittest, sans dépendance)."""
import copy, json, os, shutil, subprocess, sys, tempfile, unittest
HERE = os.path.dirname(os.path.abspath(__file__))
sys.path.insert(0, HERE)
import validate_protocoles as V
jload = V.jload
ROOT = V.ROOT
DOC = os.path.join(ROOT, 'docs/chemin/c5/protocoles')
EV = os.path.join(ROOT, 'docs/evidence/chemin-c5-protocoles-20261029')
MATRIX = os.path.join(ROOT, 'docs/chemin/c5/preuves/MATRIX.json')
BIND = os.path.join(ROOT, 'docs/chemin/c5/preuves/protocol-bindings.json')
CASES = jload((os.path.join(HERE, 'fixtures/mutations.json')))['cases']

class RealData(unittest.TestCase):
    def test_real_data_valid(self):
        errors, stats = V.validate(DOC, EV, MATRIX, BIND)
        self.assertEqual(errors, [])
        self.assertGreater(stats['protocols'], 0)

    def test_all_rows_covered(self):
        rows = {p['rowId'] for p in jload((os.path.join(DOC, 'protocols.json')))['protocols']}
        self.assertEqual(rows, V.ROWS)

    def test_no_resolved_gap(self):
        g = jload((os.path.join(DOC, 'gaps.json')))['gaps']
        self.assertFalse([x for x in g if x['statut'] == 'résolue'])

    def test_matrix_236_not_wired(self):
        m = jload((MATRIX))
        rows = m['rows'] if 'rows' in m else m
        ids = {p['id'] for p in jload((os.path.join(DOC, 'protocols.json')))['protocols']}
        for r in rows:
            self.assertFalse(ids & set(r.get('c5ProtocolIds') or []))

class Mutations(unittest.TestCase):
    def setUp(self):
        self.tmp = tempfile.mkdtemp()
        self.doc = os.path.join(self.tmp, 'doc')
        shutil.copytree(DOC, self.doc)
    def tearDown(self):
        shutil.rmtree(self.tmp)
    def run_case(self, c):
        pp = os.path.join(self.doc, 'protocols.json'); gp = os.path.join(self.doc, 'gaps.json')
        pro = jload((pp)); gap = jload((gp))
        if 'protocol' in c or 'protocolId' in c:
            p = pro['protocols'][c['protocol']] if 'protocol' in c else [x for x in pro['protocols'] if x['id'] == c['protocolId']][0]
            p.update(copy.deepcopy(c.get('set', {})))
            p['capacityProposal'].update(copy.deepcopy(c.get('capacity', {})))
            if 'quote' in c: p['fiabilite']['quotes'].append(c['quote'])
        if 'gap' in c: gap['gaps'][c['gap']].update(c['gapSet'])
        if 'conclusion' in c: gap['conclusions'][c['conclusion']].update(c['conclusionSet'])
        for path, obj in ((pp, pro), (gp, gap)):
            with open(path, 'w', encoding='utf-8') as fh:
                json.dump(obj, fh, ensure_ascii=False)
        errors, _ = V.validate(self.doc, EV, MATRIX, BIND)
        return errors

def make(c):
    def t(self):
        errors = self.run_case(c)
        self.assertTrue(any(e.startswith(c['expect'] + ':') for e in errors), f"{c['name']} : {errors}")
    return t
for i, c in enumerate(CASES):
    setattr(Mutations, f'test_{i:02d}_{c["expect"].lower()}', make(c))

class Cli(unittest.TestCase):
    def test_cli_exit_zero(self):
        r = subprocess.run([sys.executable, os.path.join(HERE, 'validate_protocoles.py')], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

if __name__ == '__main__':
    unittest.main(verbosity=2)
