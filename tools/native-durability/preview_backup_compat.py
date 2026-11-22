"""Synthetic backup UI phases for the owned preview_upgrade_smoke CI AVD.

No CLI, adb binary, artifact downloader, installation or pilot APK. The admitted runner
passes its device/call closures, AVD name, package, certificate and report directory.
Call prepare_old() before its install -r, restore_upgraded() afterwards. UI execution
still requires qualification; this module never upgrades a claim into phone evidence.
"""
import hashlib
import os
from pathlib import Path
import re
from subprocess import CalledProcessError, TimeoutExpired
import time
import xml.etree.ElementTree as ET

PACKAGE = 'com.programmesport.adaptive.preview'
CERT = 'df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f'
EAA = 'eaa99df1581ff53c330272ed6ce73743764cc882'
LEGACY_SUBSTITUTE = '3db6a509198ddea989389c81756fdb3413b28d0f'
SEED = Path(__file__).resolve().parent/'fixtures/SYNTHETIC-HEALTH-v1.pshealth'
SEED_SHA256 = '6209c6f2901b6f9821de0d024847e42f14f2dab0f1073ba4fa4074a316a9e6a7'
PHRASE = 'SYNTHETIC health recovery phrase'
PIN = '246813'  # Disposable CI AVD only; never supplied by a phone owner.
JOURNAL = 'ProgrammeSport-SYNTHETIC-OLD-JOURNAL.psbackup'
HEALTH = 'ProgrammeSport-SYNTHETIC-OLD-HEALTH.pshealth'
CURRENT = 'ProgrammeSport-SYNTHETIC-CURRENT.psbackup'
DOWNLOAD = '/sdcard/Download/'


class UiIncomplete(RuntimeError):
    """UI evidence failed; admission and source integrity remain ValueError stops."""


def _hash(path):
    with path.open('rb') as stream:
        return hashlib.file_digest(stream, 'sha256').hexdigest()


class PreviewBackupCompat:
    def __init__(self, device, call, avd, *, package, certificate, output):
        if not callable(device) or not callable(call):
            raise ValueError('admitted runner closures required')
        self.device, self.call, self.avd = device, call, avd
        self.package, self.certificate = package, certificate
        self.output = Path(output)
        self.old = None
        self._guard()
        allowed = (Path.cwd() / 'build/reports/preview-upgrade-smoke').resolve()
        if not self.output.is_dir() or self.output.is_symlink() or not self.output.resolve().is_relative_to(allowed):
            raise ValueError('owned smoke report directory required')

    def _guard(self):
        def observe(*args):
            try:
                return self.device(*args)
            except (CalledProcessError, TimeoutExpired, OSError) as error:
                raise ValueError('backup device admission unavailable') from error
        expected = {'GITHUB_ACTIONS': 'true', 'GITHUB_REPOSITORY': 'paulhug/programme-sport',
                    'PUBLISH_RELEASE': 'false', 'VALIDATION_ONLY': 'true', 'DIAGNOSTIC': 'none'}
        if any(os.environ.get(key) != value for key, value in expected.items()):
            raise ValueError('repository validation CI only')
        if self.avd != 'preview-upgrade' or self.package != PACKAGE or self.certificate != CERT:
            raise ValueError('runner-admitted Preview and AVD required')
        if observe('shell', 'getprop', 'ro.kernel.qemu').strip() != '1':
            raise ValueError('emulator only; phones prohibited')
        name = [line.strip() for line in observe('emu', 'avd', 'name').splitlines() if line.strip() not in ('', 'OK')]
        if name != ['preview-upgrade']:
            raise ValueError('runner-owned preview-upgrade AVD required')
        installed = observe('shell', 'pm', 'path', PACKAGE).strip().splitlines()
        if len(installed) != 1 or not installed[0].startswith('package:/data/app/'):
            raise ValueError('installed runner-admitted Preview required')

    def _nodes(self):
        self.device('shell', 'uiautomator', 'dump', '/sdcard/preview-backup-synthetic.xml')
        return list(ET.fromstring(self.device('shell', 'cat', '/sdcard/preview-backup-synthetic.xml')).iter('node'))

    @staticmethod
    def _point(node):
        match = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.get('bounds', ''))
        if not match:
            raise UiIncomplete('visible bounds required')
        x1, y1, x2, y2 = map(int, match.groups())
        if x2 <= x1 or y2 <= y1:
            raise UiIncomplete('nonempty visible bounds required')
        return (x1+x2)//2, (y1+y2)//2

    def _tap_node(self, node):
        self.device('shell', 'input', 'tap', *map(str, self._point(node)))

    def _wait(self, predicate, seconds=90):
        deadline = time.monotonic()+seconds
        while time.monotonic() < deadline:
            try:
                value = predicate()
            except (CalledProcessError, ET.ParseError):
                value = None
            if value:
                return value
            time.sleep(.4)
        raise UiIncomplete('synthetic backup UI condition not reached')

    def _text(self):
        return '\n'.join(node.get('text', '') for node in self._nodes())

    def _pattern(self, pattern, seconds=90):
        return self._wait(lambda: re.search(pattern, self._text()), seconds)

    def _tap(self, *labels, desc=False, scroll=True):
        for _ in range(9 if scroll else 1):
            nodes = self._wait(self._nodes, seconds=15)
            found = [node for node in nodes if node.get('enabled') == 'true' and
                     node.get('content-desc' if desc else 'text') in labels and node.get('bounds') != '[0,0][0,0]']
            # Compose exposes some action text on a nonclickable child. Prefer its
            # smallest clickable ancestor over a same-named toolbar/page title.
            actions = []
            for leaf in found:
                parents = [node for node in nodes if node.get('clickable') == 'true' and leaf in node.iter('node')]
                actions.append(min(parents, key=lambda node: len(list(node.iter('node')))) if parents else leaf)
            found = list({id(node): node for node in actions}.values())
            clickable = [node for node in found if node.get('clickable') == 'true']
            found = clickable or found
            if len(found) == 1:
                self._tap_node(found[0]); return
            if len(found) > 1:
                raise UiIncomplete('ambiguous synthetic UI action')
            if scroll:
                self.device('shell', 'input', 'swipe', '200', '700', '200', '240', '350')
        raise UiIncomplete('expected synthetic UI action absent')

    def _editor(self, label, *, index, count, focused=False):
        edits = [node for node in self._nodes() if node.get('class') == 'android.widget.EditText' and node.get('enabled') == 'true']
        matched = [node for node in edits if label in (node.get('text', ''), node.get('content-desc', '')) or
                   any(child.get('text') == label for child in node.iter('node'))]
        if len(matched) > 1:
            raise UiIncomplete('ambiguous synthetic form field')
        if len(matched) == 1:
            target = matched[0]
        elif len(edits) == count:
            target = edits[index]  # Exact field order/count from the admitted source form.
        else:
            return []  # Dialog publication/IME layout is not an input-ready form yet.
        return [target] if not focused or target.get('focused') == 'true' else []

    def _edit(self, label, value, *, index, count):
        if not re.fullmatch(r'[A-Za-z0-9 ._-]+', value):
            raise ValueError('fixed ASCII synthetic input required')
        # ADB tap completion does not await Compose dialog publication or field focus.
        target = self._wait(lambda: self._editor(label, index=index, count=count))[0]
        self._tap_node(target)
        self._wait(lambda: self._editor(label, index=index, count=count, focused=True))
        self.device('shell', 'input', 'keycombination', '113', '29')  # Ctrl+A, API35.
        self.device('shell', 'input', 'keyevent', '67')
        self.device('shell', 'input', 'text', value.replace(' ', '%s'))

    def _expect_edit(self, label, value, *, index, count):
        # Only explicitly public synthetic seed fields use this readback, never passwords.
        def exact():
            fields = self._editor(label, index=index, count=count)
            return bool(fields) and fields[0].get('text') == value
        self._wait(exact)

    def _hide_ime(self):
        state = self.device('shell', 'dumpsys', 'input_method')
        if re.search(r'(?:mInputShown|mIsInputViewShown)=true', state):
            self.device('shell', 'input', 'keyevent', '4')

    def _password(self, create):
        self._pattern('Protéger la sauvegarde|Ouvrir la sauvegarde')
        self._edit('Mot de passe', PHRASE, index=0, count=2 if create else 1)
        if create:
            self._edit('Confirmer le mot de passe', PHRASE, index=1, count=2)
        self._hide_ime()  # Never dismiss the form when the CI hardware keyboard hides IME.
        self._tap('Choisir le fichier' if create else 'Déchiffrer et vérifier')

    def _downloads(self):
        nodes = self._nodes()
        if not any('documentsui' in node.get('package', '') for node in nodes):
            raise UiIncomplete('actual Android document picker required')
        self._tap('Show roots', 'Afficher les racines', 'Afficher la liste des racines',
                  'Open navigation drawer', desc=True, scroll=False)
        self._tap('Downloads', 'Téléchargements')

    def _pick(self, name):
        self._wait(lambda: any('documentsui' in node.get('package', '') for node in self._nodes()))
        self._downloads()
        self._tap(name)

    def _save(self, name):
        self._wait(lambda: any('documentsui' in node.get('package', '') for node in self._nodes()))
        self._downloads()
        self._edit('', name, index=0, count=1)
        self._tap('Save', 'Enregistrer', scroll=False)

    def _authenticate(self):
        seen = False
        pin_sent = False
        deadline = time.monotonic()+90
        while time.monotonic() < deadline:
            nodes = self._wait(self._nodes, seconds=15)
            system = [node for node in nodes if node.get('package') in ('com.android.systemui', 'com.android.settings')]
            credential = [node for node in system if 'credential' in node.get('resource-id', '').lower() or
                          node.get('text', '').lower() in ('use pin', 'utiliser le code', 'utiliser le code pin')]
            edits = [node for node in system if node.get('class') == 'android.widget.EditText' or
                     node.get('resource-id', '').endswith(('/pinEntry', '/passwordEntry'))]
            if credential or edits:
                seen = True
            if credential and not edits:
                self._tap_node(credential[0])
            elif edits and not pin_sent:
                self._tap_node(edits[0])
                self.device('shell', 'input', 'text', PIN)
                self.device('shell', 'input', 'keyevent', '66')
                pin_sent = True
            elif seen and not system:
                return
            time.sleep(.4)
        raise UiIncomplete('fresh native device-credential authentication required')

    def _restart(self):
        self.device('shell', 'am', 'force-stop', PACKAGE)
        self.device('shell', 'monkey', '-p', PACKAGE, '-c', 'android.intent.category.LAUNCHER', '1')
        self._wait(lambda: any(node.get('content-desc') == 'Paramètres' for node in self._nodes()))

    def _data(self):
        self._restart(); self._tap('Paramètres', desc=True, scroll=False)
        self._tap('Ouvrir la gestion des données')

    def _legacy_health(self):
        self._data(); self._tap('Sauvegarde des sources santé et corrections')
        self._tap('Sauvegarder ou restaurer mes données santé')

    def _pull(self, name, header):
        target = self.output/name
        if target.exists() or target.is_symlink():
            raise ValueError('synthetic output already exists; no overwrite')
        self.device('pull', DOWNLOAD+name, str(target))
        with target.open('rb') as stream:
            if stream.read(len(header)) != header or target.stat().st_size <= len(header):
                raise UiIncomplete('complete legacy encrypted backup required')
        return {'sha256': _hash(target), 'bytes': target.stat().st_size}

    def prepare_old(self, old_source):
        self._guard()
        if old_source not in (EAA, LEGACY_SUBSTITUTE):
            raise ValueError('explicit admitted old-source text profile required')
        if SEED.is_symlink() or not SEED.is_file() or SEED.stat().st_size != 1466 or _hash(SEED) != SEED_SHA256:
            raise ValueError('qualified single-record synthetic seed required')
        with SEED.open('rb') as stream:
            if stream.read(9) != b'PSHPARTS\x01':
                raise ValueError('portable health version one seed required')
        try:
            for name in (SEED.name, JOURNAL, HEALTH):
                self.device('shell', 'test', '!', '-e', DOWNLOAD+name)
            self.device('push', str(SEED), DOWNLOAD+SEED.name)
            if self.device('shell', 'sha256sum', DOWNLOAD+SEED.name).split()[0] != _hash(SEED):
                raise ValueError('synthetic seed transport mismatch')
            self.device('shell', 'locksettings', 'set-pin', PIN)
        except (CalledProcessError, TimeoutExpired, OSError) as error:
            raise ValueError('synthetic seed transport or device credential admission failed') from error
        # eaa's measure entry is on the real Profile page; 3db merged it into Settings.
        self._restart()
        if old_source == EAA:
            self._tap('Rechercher', desc=True, scroll=False)
            self._edit('Que cherchez-vous ?', 'Profil', index=0, count=1)
            self._hide_ime()
            self._tap('Profil et données')
        else:
            self._tap('Paramètres', desc=True, scroll=False)
        self._tap('Ajouter une mesure')
        self._edit('Valeur en kg', '72.4', index=0, count=3)
        self._hide_ime()
        self._edit('Appareil ou contexte · facultatif', 'SYNTHETIC_PREVIEW_BACKUP', index=2, count=3)
        self._hide_ime()
        self._expect_edit('Valeur en kg', '72.4', index=0, count=3)
        self._expect_edit('Appareil ou contexte · facultatif', 'SYNTHETIC_PREVIEW_BACKUP', index=2, count=3)
        self._tap('Enregistrer la mesure')
        self._wait(lambda: 'Enregistrer la mesure' not in self._text())
        self._legacy_health(); self._tap('Choisir une sauvegarde santé à vérifier'); self._pick(SEED.name)
        self._password(False)
        self._pattern(r'(?:Ajouts prévus\s*:\s*1 révisions?, 1 identités?|Ajouts\s*:\s*1 versions?, 1 nouveaux éléments)')
        self._tap('Ajouter à mes données, sans remplacer l’existant', 'Ajouter sans remplacer mes données')
        self._authenticate()
        self._pattern('Restauration enregistrée|Restauration terminée')
        self._tap('Créer une sauvegarde santé chiffrée')
        self._password(True); self._save(HEALTH); self._authenticate()
        self._pattern(r'Sauvegarde(?: santé)? terminée\s*:\s*1 (?:révisions|versions)')
        health = self._pull(HEALTH, b'PSHPARTS\x01')
        self._data(); self._tap('Créer une sauvegarde chiffrée')
        self._password(True); self._save(JOURNAL); self._authenticate()
        self._pattern('Sauvegarde chiffrée exportée')
        journal = self._pull(JOURNAL, b'PSBACKUP\x01')
        # Nonempty comes from the old application's authenticated full preview, not file size.
        self._tap('Vérifier et restaurer une sauvegarde'); self._pick(JOURNAL); self._password(False)
        count = int(self._pattern(r'([1-9][0-9]*) événements valides')[1])
        self._tap('Annuler', scroll=False)
        self.old = {'source': old_source, 'historical_identity': 'authentic October 10 Preview' if old_source == EAA
                    else 'legacy-format substitute; not the owner November 1 APK',
                    'journal_entries': count, 'raw_health_revisions': 1, 'journal': journal, 'health': health}
        return self.old

    def restore_upgraded(self):
        self._guard()
        if self.old is None:
            raise ValueError('old UI exports must precede the runner upgrade')
        for name, expected in ((JOURNAL, self.old['journal_entries']), (HEALTH, 1)):
            before = self.device('shell', 'sha256sum', DOWNLOAD+name).split()[0]
            self._restart(); self._tap('Paramètres', desc=True, scroll=False)
            self._tap('Sauvegarde et restauration')
            self._tap('Restaurer une sauvegarde'); self._pick(name); self._password(False)
            pattern = rf'Journal\s*:\s*{expected} événement' if name == JOURNAL else r'Santé\s*:\s*1 versions?'
            self._pattern(pattern)
            self._tap('Confirmer la restauration'); self._authenticate()
            self._password(False)  # Password was scrubbed before the fresh native challenge.
            self._pattern(pattern); self._tap('Confirmer la restauration')
            self._pattern('Restauration terminée')
            if self.device('shell', 'sha256sum', DOWNLOAD+name).split()[0] != before:
                raise ValueError('restoration changed the selected synthetic backup')
        self._restart()
        # Export the current stores after a real restart, then inspect without committing.
        # Reopening only the two old files would not prove persistence or absence of duplicates.
        self.device('shell', 'test', '!', '-e', DOWNLOAD+CURRENT)
        self._tap('Paramètres', desc=True, scroll=False)
        self._tap('Sauvegarde et restauration')
        self._tap('Créer une sauvegarde')  # Default BOTH; never the advanced separate exports.
        self._password(True); self._save(CURRENT); self._authenticate()
        self._pattern('Sauvegarde créée et vérifiée')
        self._pull(CURRENT, b'PSBUNDLE\x01')
        self._tap('Restaurer une sauvegarde'); self._pick(CURRENT); self._password(False)
        self._pattern('Cette sauvegarde contient le journal et les données Santé')
        self._pattern(rf'Journal\s*:\s*{self.old["journal_entries"]} événement')
        self._pattern(r'Santé\s*:\s*1 versions?')
        self._tap('Annuler la préparation')  # No third restoration and no new native proof.
        return {'legacy_files_restored_through_one_entry': 2, 'source_files_unchanged': True,
                'historical_identity': self.old['historical_identity']}
