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

# ---------------------------------------------------------------- défauts A, B, C (PR #238, correction)
import defauts as D
import provenance as PV

class DefautsABC(unittest.TestCase):
    """Contre-exemples des trois défauts : chaque falsification doit être refusée avec le code attendu,
    chaque témoin positif doit passer sans erreur."""

def make_def(c):
    def t(self):
        errors = D.run_case(c, V.validate, DOC, EV, MATRIX, BIND, new=True)
        codes = {e.split(':')[0] for e in errors}
        if c[4]:
            for k in c[4]:
                self.assertIn(k, codes, f"{c[0]} : {errors}")
        else:
            self.assertEqual(errors, [], f"{c[0]} : {errors}")
    return t
for c in D.CASES:
    setattr(DefautsABC, f'test_{c[0].lower()}_{"positif" if not c[4] else "_".join(k.lower() for k in c[4])}', make_def(c))

class Preuves(unittest.TestCase):
    def test_lsct_hrr60_conserve(self):
        S = {s['id']: s for s in jload(os.path.join(DOC, 'sources.json'))['sources']}
        ctx = V.Ctx(S, EV)
        p = [x for x in jload(os.path.join(DOC, 'protocols.json'))['protocols'] if x['id'] == D.LSCT][0]
        self.assertEqual(p['status'], 'PROTOCOLE_REPRODUCTIBLE')
        self.assertIn(D.HRR_QUOTE, [q['text'] for q in p['fiabilite']['quotes']])
        ev = ctx.evidence('src:lamberts2024')
        att = PV.reliability_attributions(ev, PV.locate(ev, D.HRR_QUOTE))
        self.assertTrue(att and all(f == 'HRR' for _, f, _ in att), att)
        att_hrv = PV.reliability_attributions(ev, PV.locate(ev, D.HRV_FRAGMENT))
        self.assertTrue(att_hrv and all(f == 'HRV' for _, f, _ in att_hrv), att_hrv)

    def test_unites_distinctes(self):
        k = lambda t: [(q['value'], q['unit'], q['stat']) for q in PV.quantities(t)]
        self.assertEqual(k('+25%'), [('25', '%', None)])
        self.assertEqual(k('25 kg'), [('25', 'kg', None)])
        self.assertNotEqual(k('PHA 90°'), k('90 s'))
        self.assertEqual(k('ICC = 0.97'), [('0.97', None, 'ICC')])
        self.assertEqual(k('TEM% = 4.3%'), [('4.3', '%', 'TEM')])

    def test_integrite_reelle(self):
        errs = []
        S = {s['id']: s for s in jload(os.path.join(DOC, 'sources.json'))['sources']}
        V.check_integrity(DOC, EV, ROOT, S, lambda c, m: errs.append(c))
        self.assertEqual(errs, [])
        r = subprocess.run([sys.executable, os.path.join(HERE, 'build_sha256sums.py'), '--check'], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_references_reelles(self):
        S = {s['id']: s for s in jload(os.path.join(DOC, 'sources.json'))['sources']}
        errs = []
        V.check_references(V.Ctx(S, EV), lambda c, m: errs.append(f'{c}: {m}'))
        self.assertEqual(errs, [])

    def test_lacunes_non_resolues(self):
        g = jload(os.path.join(DOC, 'gaps.json'))['gaps']
        self.assertEqual(len(g), 18)
        for x in g:
            self.assertEqual(x['statut'], x['statutInitial'], x['id'])
            self.assertIsNone(x['resolution'], x['id'])

    def test_comptes(self):
        _, st = V.validate(DOC, EV, MATRIX, BIND, check_hashes=False)
        self.assertEqual((st['sources'], st['articles'], st['recherches'], st['protocols'], st['gaps']), (37, 34, 3, 33, 18))
        self.assertEqual(st['gapCounts'], {'résolue': 0, 'réduite': 8, 'bloquante': 10})

    def test_cli_reference(self):
        r = subprocess.run([sys.executable, os.path.join(HERE, 'validate_protocoles.py'), '--reference', D_REF], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

    def test_rapport_a_jour(self):
        r = subprocess.run([sys.executable, os.path.join(HERE, 'reproduire_defauts.py'), '--check'], capture_output=True, text=True)
        self.assertEqual(r.returncode, 0, r.stdout + r.stderr)

D_REF = '613e3c25a8381641bd2d6b1ab91173dfb33c83cf'

if __name__ == '__main__':
    unittest.main(verbosity=2)
