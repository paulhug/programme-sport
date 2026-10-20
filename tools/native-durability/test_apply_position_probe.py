import difflib
import hashlib
import importlib.util
import json
import os
from pathlib import Path
import subprocess
import tempfile
import unittest

spec=importlib.util.spec_from_file_location('apply_position_probe',Path(__file__).with_name('apply_position_probe.py'))
module=importlib.util.module_from_spec(spec);spec.loader.exec_module(module)

class PositionProbeScopeTest(unittest.TestCase):
    def setUp(self):
        self.tmp=tempfile.TemporaryDirectory();self.addCleanup(self.tmp.cleanup);self.root=Path(self.tmp.name)
        self.git('init','-q');self.git('config','user.name','SYNTHETIC fixture');self.git('config','user.email','synthetic@example.invalid')
        # Les commits synthétiques ne doivent pas survivre au TemporaryDirectory par
        # un processus d'entretien détaché. Configuration locale à cette seule fixture.
        self.git('config','maintenance.auto','false');self.git('config','gc.auto','0')
        self.file=self.root/module.FILE;self.file.parent.mkdir(parents=True);self.before='// SYNTHETIC original assertions\n'
        self.after=self.before+'// SYNTHETIC boolean markers\n';self.file.write_text(self.before)
        self.prod=self.root/'app-ui/src/main/Prod.kt';self.prod.parent.mkdir(parents=True);self.prod.write_text('// SYNTHETIC product\n')
        self.patch=self.root/'probe.patch';self.patch.write_text(''.join(difflib.unified_diff(self.before.splitlines(True),self.after.splitlines(True),fromfile='a/'+module.FILE,tofile='b/'+module.FILE)))
        self.manifest=self.root/'probe.json'
        blob=lambda s:hashlib.sha1(('blob '+str(len(s.encode()))+'\0').encode()+s.encode()).hexdigest()
        self.data=dict(schema=1,classification='DIAGNOSTIC_ONLY_NOT_HEAD_QUALIFICATION',file=module.FILE,
            before_blob=blob(self.before),after_blob=blob(self.after),patch_sha256=hashlib.sha256(self.patch.read_bytes()).hexdigest())
        self.manifest.write_text(json.dumps(self.data));self.git('add','.');self.git('commit','-qm','SYNTHETIC checkpoint')
    def git(self,*args):return subprocess.check_output(['git',*args],cwd=self.root,text=True).strip()
    def apply(self):return module.apply(self.root,self.manifest,self.patch,self.root/'out/receipt.json')
    def test_fixture_commits_do_not_start_detached_maintenance(self):
        trace = self.root / 'synthetic-git-trace.json'
        subprocess.run(['git', 'commit', '--allow-empty', '-qm', 'SYNTHETIC maintenance boundary'],
            cwd=self.root, check=True, env={**os.environ, 'GIT_TRACE2_EVENT': str(trace)})
        events = [json.loads(line) for line in trace.read_text().splitlines()]
        maintenance = [event for event in events if event.get('event') == 'child_start'
            and event.get('argv', [])[:2] in (['git', 'maintenance'], ['git', 'gc'])]
        self.assertEqual([], maintenance, 'Le dépôt jetable ne doit laisser aucun entretien Git concurrent au nettoyage')
    def test_only_the_pinned_test_changes_and_never_qualifies_the_head(self):
        result=self.apply();self.assertFalse(result['qualified_head']);self.assertTrue(result['production_unchanged'])
        self.assertEqual(self.after,self.file.read_text());self.assertEqual('// SYNTHETIC product\n',self.prod.read_text())
        self.assertEqual(module.FILE,self.git('diff','--name-only'))
    def test_a_different_test_blob_is_rejected_before_mutation(self):
        self.file.write_text('SYNTHETIC other source\n');self.git('add','.');self.git('commit','-qm','SYNTHETIC changed source')
        with self.assertRaises(ValueError):self.apply()
        self.assertEqual('SYNTHETIC other source\n',self.file.read_text())
    def test_a_changed_patch_is_rejected_before_mutation(self):
        self.patch.write_text(self.patch.read_text()+'\n');self.git('add','.');self.git('commit','-qm','SYNTHETIC altered patch')
        with self.assertRaises(ValueError):self.apply()
        self.assertEqual(self.before,self.file.read_text())
    def test_another_file_or_preexisting_production_change_is_rejected(self):
        self.data['file']='app-ui/src/main/Prod.kt';self.manifest.write_text(json.dumps(self.data));self.git('add','.');self.git('commit','-qm','SYNTHETIC changed target')
        with self.assertRaises(ValueError):self.apply()
        self.data['file']=module.FILE;self.manifest.write_text(json.dumps(self.data));self.git('add','.');self.git('commit','-qm','SYNTHETIC restore target')
        self.prod.write_text('SYNTHETIC pending change')
        with self.assertRaises(ValueError):self.apply()
        self.assertEqual(self.before,self.file.read_text())
    def test_deleting_original_test_lines_is_rejected_even_with_matching_digests(self):
        self.patch.write_text(''.join(difflib.unified_diff(self.before.splitlines(True),[],fromfile='a/'+module.FILE,tofile='b/'+module.FILE)))
        self.data['patch_sha256']=hashlib.sha256(self.patch.read_bytes()).hexdigest()
        self.data['after_blob']=hashlib.sha1(b'blob 0\0').hexdigest()
        self.manifest.write_text(json.dumps(self.data));self.git('add','.');self.git('commit','-qm','SYNTHETIC deletion')
        with self.assertRaises(ValueError):self.apply()
        self.assertEqual(self.before,self.file.read_text())
    def test_a_second_modified_path_cannot_hide_inside_the_patch(self):
        extra=''.join(difflib.unified_diff(['// SYNTHETIC product\n'],['// SYNTHETIC altered\n'],fromfile='a/app-ui/src/main/Prod.kt',tofile='b/app-ui/src/main/Prod.kt'))
        self.patch.write_text(self.patch.read_text()+extra);self.data['patch_sha256']=hashlib.sha256(self.patch.read_bytes()).hexdigest()
        self.manifest.write_text(json.dumps(self.data));self.git('add','.');self.git('commit','-qm','SYNTHETIC multi-file patch')
        with self.assertRaises(ValueError):self.apply()
        self.assertEqual(self.before,self.file.read_text())

if __name__=='__main__':unittest.main()
