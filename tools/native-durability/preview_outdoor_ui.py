"""Original V1 Outdoor sequence on the runner's dedicated disposable Outdoor AVD.

No CLI, installation, launch, process stop, permission grant, location injection or
private-data reader. The admitted runner passes its existing device/call closures.
A fresh *empty journal* is mandatory: free recording has no editable title, so its
synthetic identity is provenance + empty->one, never a claim that it is named
SYNTHETIC. Commands stay in the real recording panel, with map geography still unconsented.
Missing observable controls yield INCOMPLETE, never a substitute route.
An incomplete run preserves its owned trace for inspection; it never bulk-cleans.
"""
import os
from pathlib import Path
import re
import xml.etree.ElementTree as ET

from d60_itinerary_ui import Incomplete, Ui

PACKAGE = 'com.programmesport.adaptive.preview'
CERT = 'df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f'
AVD = 'preview-outdoor'


def journal_count(tree, package=PACKAGE):
    """Unfiltered HistoryScreen evidence; never infer count from rendered rows."""
    texts = [n.get('text', '') for n in tree.iter('node') if n.get('package') == package]
    if 'Ton histoire sportive, activité par activité.' not in texts:
        raise Incomplete('Real unfiltered Journal is not visible')
    counts = [int(m.group(1)) for text in texts
              if (m := re.fullmatch(r'(\d+) activités trouvées', text))]
    fields = [n for n in tree.iter('node') if n.get('package') == package
              and n.get('class', '').endswith('EditText')]
    if len(counts) != 1 or len(fields) != 1:
        raise Incomplete('Journal count/search cannot be identified')
    if fields[0].get('text', '') not in ('', 'Sport, exercice, date, source ou note…'):
        raise Incomplete('Filtered journal cannot establish exclusive ownership')
    if 'Tous les sports' not in texts:
        raise Incomplete('Unfiltered sport selection is not observable')
    if counts[0] == 0 and 'Aucune activité enregistrée' not in texts:
        raise Incomplete('Empty search is not proof of an empty journal')
    return counts[0]


class PreviewOutdoorUi:
    def __init__(self, device, call, avd, *, package, certificate, output):
        if not callable(device) or not callable(call):
            raise ValueError('Admitted runner closures required')
        self.device, self.call = device, call
        expected = {'GITHUB_ACTIONS': 'true', 'GITHUB_REPOSITORY': 'paulhug/programme-sport',
                    'PUBLISH_RELEASE': 'false', 'VALIDATION_ONLY': 'true', 'DIAGNOSTIC': 'none'}
        if any(os.environ.get(k) != v for k, v in expected.items()):
            raise ValueError('Repository validation CI only')
        if avd != AVD or package != PACKAGE or certificate != CERT:
            raise ValueError('Only the admitted fresh Outdoor Preview AVD is allowed')
        if device('shell', 'getprop', 'ro.kernel.qemu').strip() != '1':
            raise ValueError('Phones prohibited')
        names = [v.strip() for v in device('emu', 'avd', 'name').splitlines()
                 if v.strip() not in ('', 'OK')]
        if names != [AVD]:
            raise ValueError('Wrong emulator profile; upgrade/restore userdata must be preserved')
        installed = device('shell', 'pm', 'path', PACKAGE).strip().splitlines()
        if len(installed) != 1 or not installed[0].startswith('package:/data/app/'):
            raise ValueError('Installed runner-admitted Preview required')
        self.output = Path(output)
        allowed = (Path.cwd() / 'build/reports/preview-upgrade-smoke').resolve()
        if self.output.is_symlink() or not self.output.resolve().is_relative_to(allowed):
            raise ValueError('Owned smoke report directory required')
        self.output.mkdir(parents=True, exist_ok=True)
        # Runner device closure forwards Ui command timeouts to its admitted ADB call.
        self.ui = Ui(device, package)
        self.report = dict(status='INCOMPLETE', complete=False,
                           synthetic=True, activity_named_synthetic=False,
                           phase='preflight', trace_created=False, activity_created=False,
                           activity_deleted=False, grants=[], geo_fixes=[])

    def capture(self, phase):
        self.report['phase'] = phase
        tree = self.ui.dump()
        (self.output / (phase + '.xml')).write_text(ET.tostring(tree, encoding='unicode'))
        return tree

    def has(self, tree, label, *, prefix=False):
        return self.ui.find(tree, label, prefix=prefix) is not None

    def wait(self, label, *, prefix=False):
        return self.ui.wait(lambda tree: self.ui.find(tree, label, prefix=prefix))

    def wait_any(self, *labels):
        def find(tree):
            for label in labels:
                node = self.ui.find(tree, label)
                if node is not None:
                    return node
            return None
        for _ in range(4):
            node = find(self.ui.dump())
            if node is not None:
                return node
            if not self.ui.scroll('down'):
                break
        return self.ui.wait(find)

    def journal(self):
        self.ui.tap('Corps')
        self.ui.tap('Progrès')
        self.wait('Explorer tout l’historique →')
        self.ui.tap('Explorer tout l’historique →', scroll='down')
        self.wait('Ton histoire sportive, activité par activité.')
        return journal_count(self.ui.dump())

    def run(self):
        try:
            if self.journal() != 0:
                raise Incomplete('Journal is not empty; no recording or deletion permitted')
            self.capture('empty-journal')
            self.ui.tap('Jour')
            tree = self.capture('before-recording')
            if any(self.has(tree, text, prefix=True) for text in
                   ('Sortie en cours', 'Sortie en pause', 'Sortie interrompue', 'Séance en cours')):
                raise Incomplete('An existing live session cannot be used as a synthetic fixture')
            self.ui.tap('Explorer')
            self.wait('Afficher la carte autour de toi ? Elle se charge depuis internet.')
            self.capture('geography-not-consented')
            self.report['geography_consent_absent'] = True
            self.ui.tap('Démarrer une sortie', scroll='down')
            self.wait('Commencer la sortie')
            # Walk avoids duel preparation; permissions must be handled by the
            # admitted runner separately if actually necessary, never by this module.
            self.ui.tap('Marche')
            self.report['trace_start_requested'] = True
            self.ui.tap('Enregistrer', scroll='down')
            self.wait('Pause')
            self.report['trace_created'] = True
            self.capture('recording')
            self.ui.tap('Pause')
            self.wait('Reprendre')
            self.capture('paused')
            self.ui.tap('Reprendre')
            self.wait("Reprendre l'enregistrement ?")
            self.capture('resume-confirmation')
            self.ui.tap('Reprendre')
            self.wait('Pause')
            self.report['pause_resume'] = True
            self.capture('resumed')
            self.ui.tap('Terminer')
            self.wait('Terminer la sortie ?')
            self.capture('finish-before-confirmation')
            # Source calls its cancellation Continuer, not Annuler.
            self.ui.tap('Continuer')
            self.wait('Pause')
            self.wait('Terminer')
            self.capture('cancel-preserves-active')
            self.report['cancel_preserves_active'] = True
            self.ui.tap('Terminer')
            self.wait('Terminer la sortie ?')
            self.ui.tap('Terminer')
            # Canonical UI separates finishing a trace from journal publication.
            # A short virtual outing is deliberately kept without inventing GPS.
            keep = self.wait_any('Garder quand même', 'Garder dans mon journal')
            self.capture('finished-not-yet-added')
            self.report['finish_confirmed'] = True
            self.ui.tap_node(keep)
            self.wait('Seules les mesures disponibles sont ajoutées. Le parcours prévu et les coordonnées ne sont pas copiés dans le journal sportif.')
            review = self.capture('explicit-journal-add-review')
            if self.has(review, 'Une activité proche existe déjà'):
                raise Incomplete('Unexpected existing candidate; no merge or distinct publication permitted')
            self.ui.tap('Ajouter au journal')
            self.wait('Ajoutée au journal sportif · Voir l’activité', prefix=True)
            self.report['journal_add_confirmed_separately'] = True
            self.ui.tap('Fermer', scroll='down')
            count = self.journal()
            self.capture('after-explicit-add-journal')
            if count != 1:
                raise Incomplete('Explicit add did not create exactly one activity; deletion prohibited')
            self.report['activity_created'] = True
            self.ui.tap('Supprimer cette activité', scroll='down')
            self.wait('Supprimer cette activité ?')
            self.capture('delete-only-created-activity')
            self.ui.tap('Supprimer')
            self.ui.wait(lambda tree: journal_count(tree) == 0)
            self.capture('journal-empty-after-delete')
            self.report.update(status='PASS', complete=True, activity_deleted=True)
        except Incomplete as error:
            self.report['failed_phase'] = self.report.get('phase')
            self.report['reason'] = str(error)
            self.capture('incomplete')
        return dict(self.report)
