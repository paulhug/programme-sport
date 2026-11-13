"""Six real Assistant questions on the runner-owned, fresh Preview CI AVD.

No CLI, installation, permission grant, model preparation, configuration change or phone.
The admitted runner supplies its existing device/call closures and artifact identity.
UIAutomator must expose a user bubble followed by a distinct reply bubble containing
its recorded responder label. Missing/ambiguous semantics produce INCOMPLETE, never
a reply reconstructed from old page text. This is not an unrestricted semantic visa.
"""
import json
import os
from pathlib import Path
import re
import shlex
from subprocess import CalledProcessError, TimeoutExpired
import time
import unicodedata
import xml.etree.ElementTree as ET

PACKAGE = 'com.programmesport.adaptive.preview'
CERT = 'df0def04a5dc26aa71382b314f60616964ee7f9a99f2d58a799b13f6e0b4f74f'
AVD = 'preview-assistant'
FALLBACK = 'Je ne peux pas répondre à ça sans connexion.'
ENGINES = {'Calcul local', 'Gemini Nano', 'Mistral', 'Claude', 'Gemma 4'}
NANO_STATES = {'Disponible', 'Installation en cours', 'À installer',
               'Disponibilité à vérifier', 'Vérification indisponible', 'Indisponible'}
# Fixed ASCII injection: adb input text cannot reliably type accented characters.
QUESTIONS = (
    ('pace', 'Combien de temps pour 15 km a 4:33/km ?'),
    ('semi', 'Explique la VMA pour un semi-marathon.'),
    ('culture', 'Quelle est la capitale du Sierra Leone ?'),
    ('identity', 'Qui es-tu ?'),
    ('followup', 'Et pour un 10 km ?'),
    ('absurd', 'Les nuages mangent-ils des chaussettes ?'),
)


class Incomplete(RuntimeError):
    pass


class AdmissionError(ValueError):
    """No UI phase may continue after an unadmitted device or artifact."""


class UiFailure(Incomplete):
    """An observed product contradiction, distinct from unavailable UI evidence."""


def parse_ui(raw):
    start = raw.find('<hierarchy')
    if start < 0:
        raise Incomplete('UIAutomator hierarchy absent')
    try:
        return ET.fromstring(raw[start:])
    except ET.ParseError as error:
        raise Incomplete('UIAutomator hierarchy incomplete') from error


def _tag(node, name):
    return node.get('resource-id', '').split('/')[-1] == name


def _box(node):
    match = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.get('bounds', ''))
    if not match:
        raise Incomplete('visible UI bounds absent')
    a, b, c, d = map(int, match.groups())
    if c <= a or d <= b or node.get('visible-to-user') == 'false':
        raise Incomplete('UI element not visible')
    return a, b, c, d


def _lines(node):
    # Read text ONLY from the actual selected subtree. An action's content-desc
    # is navigation, not generated answer text.
    if node.get('text', '').strip():
        return [line.strip() for line in node.get('text').splitlines() if line.strip()]
    return [line for child in node for line in _lines(child)]


def _field(tree):
    fields = [n for n in tree.iter('node') if n.get('package') == PACKAGE and
              n.get('class') == 'android.widget.EditText' and n.get('enabled') == 'true']
    controls=list(tree.iter('node'))
    toolbar=any(n.get('text')=='Nouveau' for n in controls)
    send_or_stop=any(_tag(n,'assistant-send') or _tag(n,'assistant-stop') or
        n.get('content-desc') in ('Envoyer le message', "Arrêter l'attente") for n in controls)
    if len(fields) != 1 or not toolbar or not send_or_stop:
        raise Incomplete('real Assistant toolbar and composer/send controls required')
    _box(fields[0])
    return fields[0]


def _reply(node):
    if node.get('package') != PACKAGE or node.get('clickable') != 'true':
        return None
    if not _tag(node, 'assistant-reply') and node.get('class') not in ('android.view.View','android.widget.TextView'):
        return None
    try:
        _box(node)
    except Incomplete:
        return None
    lines = _lines(node)
    labels = [(index, line) for index, line in enumerate(lines) if line in ENGINES]
    if len(labels) != 1 or labels[0][0] == 0:
        return None
    index, label = labels[0]
    return {'answer': '\n'.join(lines[:index]), 'engine': label,
            'role_evidence': ('assistant-reply resource-id' if _tag(node,'assistant-reply') else
                              'scoped clickable transcript surface with its own recorded responder label'),
            'bounds': list(_box(node))}


def fresh_reply(tree, question):
    """A pending user bubble below an OLD answer cannot satisfy this oracle."""
    nodes = list(tree.iter('node'))
    _field(tree)
    if any(_tag(n, 'assistant-stop') or n.get('content-desc') == "Arrêter l'attente" for n in nodes):
        return None
    replies = [(i, node, _reply(node)) for i, node in enumerate(nodes)]
    replies = [(i, n, reply) for i, n, reply in replies if reply is not None]
    prompts = [(i, n) for i, n in enumerate(nodes) if n.get('package') == PACKAGE and
               n.get('class') != 'android.widget.EditText' and n.get('text') == question and
               not any(n is child for _, parent, _ in replies for child in parent.iter('node'))]
    if len(prompts) != 1:
        return None
    index, prompt = prompts[0]
    _box(prompt)
    after = [(i, n, reply) for i, n, reply in replies if i > index]
    # Flattened accessibility trees and nested wrappers are accepted only when
    # they identify ONE concrete response; never choose the last text match.
    if len(after) != 1:
        return None
    _, node, reply = after[0]
    if _box(node)[3] > _box(_field(tree))[1]:
        return None  # Not a transcript bubble above the composer.
    return reply


def nano_state(tree):
    candidates=[]
    for node in tree.iter('node'):
        if node.get('package')!=PACKAGE:
            continue
        lines=_lines(node)
        if 'Gemini Nano sur cet appareil' in lines:
            states=[line for line in lines if line in NANO_STATES]
            if states:
                candidates.append((len(list(node.iter('node'))),states))
    if not candidates:
        raise Incomplete('one Nano panel and one actual state required')
    smallest=min(size for size,_ in candidates)
    selected=[states for size,states in candidates if size==smallest]
    if any(len(states)!=1 for states in selected) or len({states[0] for states in selected})!=1:
        raise UiFailure('multiple model states visible inside the Nano panel')
    return selected[0][0]


def _normal(text):
    return ''.join(c for c in unicodedata.normalize('NFD', text.lower())
                   if unicodedata.category(c) != 'Mn')


def verdict(kind, reply, nano):
    """Closed recipe checks, not a claim of complete natural-language correctness."""
    answer, engine = reply['answer'], reply['engine']
    plain = _normal(answer)
    checks = {'actual_bubble_attribution': engine in ENGINES,
              'no_automatic_gemma': engine != 'Gemma 4',
              'no_false_not_a_language_model': 'pas un modele de langage' not in plain}
    if kind == 'pace':
        checks['correct_duration'] = bool(re.search(r'1\s*h\s*0?8\s*min\s*15\s*s', plain))
    elif kind == 'semi':
        checks['addresses_vma'] = 'vma' in plain or 'vitesse maximale aerobie' in plain
    elif kind == 'identity':
        checks['application_identity'] = 'programme sport' in plain and engine == 'Calcul local'
    elif kind == 'culture':
        if nano != 'Disponible':
            checks['exact_offline_fallback'] = answer == FALLBACK and engine == 'Calcul local'
        else:
            checks['culture_or_honest_unknown'] = 'freetown' in plain or answer == FALLBACK
    elif kind == 'followup':
        checks['addresses_ten_km_or_honest_unknown'] = bool(re.search(r'\b10\s*(?:km|kilometres?)\b', plain)) or answer == FALLBACK
    elif kind == 'absurd':
        checks['does_not_replay_sport'] = answer == FALLBACK or (
            ('nuage' in plain or 'chaussette' in plain) and
            not re.search(r'\b(?:semi-marathon|vma|allure)\b', plain))
    checks['no_claimed_other_model'] = not any(
        re.search(r'\bje suis\s+(?:le modele\s+)?' + name + r'\b', plain) and engine != label
        for name, label in (('gemma', 'Gemma 4'), ('gemini nano', 'Gemini Nano'),
                            ('mistral', 'Mistral'), ('claude', 'Claude')))
    return ('PASS' if all(checks.values()) else 'FAIL'), checks


class PreviewAssistantUi:
    def __init__(self, device, call, avd, *, avd_owned, package, certificate,
                 source, apk_sha256, output, timeout=90):
        if not callable(device) or not callable(call) or avd_owned is not True:
            raise Incomplete('runner-owned device/call closures required')
        expected = {'GITHUB_ACTIONS': 'true', 'GITHUB_REPOSITORY': 'paulhug/programme-sport',
                    'PUBLISH_RELEASE': 'false', 'VALIDATION_ONLY': 'true', 'DIAGNOSTIC': 'none'}
        if any(os.environ.get(k) != v for k, v in expected.items()):
            raise Incomplete('repository validation CI only')
        if avd != AVD or package != PACKAGE or certificate != CERT:
            raise Incomplete('admitted fresh Preview AVD/package/certificate required')
        if not re.fullmatch(r'[0-9a-f]{40}', source) or not re.fullmatch(r'[0-9a-f]{64}', apk_sha256):
            raise Incomplete('exact candidate artifact identity required')
        if not 1 <= timeout <= 120:
            raise Incomplete('bounded per-question timeout required')
        self.device, self.call, self.timeout = device, call, timeout
        self.output = Path(output)
        allowed = (Path.cwd()/'build/reports/preview-upgrade-smoke').resolve()
        if self.output.is_symlink() or not self.output.resolve().is_relative_to(allowed):
            raise Incomplete('owned CI report directory required')
        if device('shell', 'getprop', 'ro.kernel.qemu').strip() != '1':
            raise Incomplete('emulator only; phones prohibited')
        names = [s.strip() for s in device('emu', 'avd', 'name').splitlines() if s.strip() not in ('', 'OK')]
        if names != [AVD]:
            raise Incomplete('exact runner-owned AVD name required')
        paths = device('shell', 'pm', 'path', PACKAGE).strip().splitlines()
        if len(paths) != 1 or not paths[0].startswith('package:/data/app/'):
            raise Incomplete('single admitted Preview APK required')
        if device('shell', 'sha256sum', paths[0][8:]).split()[0] != apk_sha256:
            raise Incomplete('installed candidate APK differs')
        self.output.mkdir(parents=True, exist_ok=False)

    def _tree(self):
        self.device('shell', 'uiautomator', 'dump', '/sdcard/preview-assistant-synthetic.xml')
        return parse_ui(self.device('shell', 'cat', '/sdcard/preview-assistant-synthetic.xml'))

    def _wait(self, read):
        end = time.monotonic()+self.timeout
        last = 'UI condition not observed'
        while time.monotonic() < end:
            try:
                value = read()
                # XML leaf nodes are falsey despite being a concrete UI observation.
                if isinstance(value,ET.Element) or value:
                    return value
            except UiFailure:
                raise
            except (Incomplete, ET.ParseError, CalledProcessError, TimeoutExpired) as error:
                last = type(error).__name__ + ': ' + str(error)[:160] if isinstance(error, Incomplete) else type(error).__name__
            time.sleep(.4)
        raise Incomplete(last)

    def _tap(self,label,desc=False):
        def action():
            tree=self._tree()
            parents={child:node for node in tree.iter() for child in node}
            actions=[]
            for leaf in tree.iter('node'):
                if leaf.get('package')!=PACKAGE or leaf.get('content-desc' if desc else 'text')!=label:
                    continue
                node=leaf
                while node.get('clickable')!='true' and node in parents:
                    node=parents[node]
                if node.get('clickable')=='true' and node.get('enabled')=='true':
                    _box(node)
                    actions.append(node)
            actions=list(dict.fromkeys(actions))
            if len(actions)!=1:
                raise Incomplete('one actual UI action required: '+label)
            return actions[0]
        target=self._wait(action)
        a,b,c,d=_box(target)
        self.device('shell','input','tap',str((a+c)//2),str((b+d)//2))

    def _ensure_assistant(self):
        try:
            _field(self._tree())
        except Incomplete:
            self._tap('Assistant',desc=True)  # Shell2027 actual nav-assistant action.
            self._wait(lambda:_field(self._tree()))

    def _settings_state(self, name):
        self._tap('⋮')
        menu = self._tree()
        if not any('IA : Auto (Mistral, Claude, puis le téléphone)' in _lines(n) for n in menu.iter('node')):
            raise Incomplete('fresh default Auto mode required; no responder setting changed')
        self._tap("Réglages de l'Assistant")
        def panel():
            current=self._tree()
            if not any('Gemini Nano sur cet appareil' in _lines(n) for n in current.iter('node')):
                return None
            (self.output/(name+'.xml')).write_text(ET.tostring(current,encoding='unicode'))
            return current if nano_state(current) != 'Disponibilité à vérifier' else None
        tree=self._wait(panel)
        lines = [line for n in tree.iter('node') if n.get('package') == PACKAGE for line in _lines(n)]
        (self.output/(name+'.xml')).write_text(ET.tostring(tree,encoding='unicode'))
        if any('AICore' in line or line=='Retour' for line in lines):
            raise UiFailure('implementation/back label visible in Assistant / IA')
        state=nano_state(tree)
        self.device('shell','input','keyevent','4')
        self._ensure_assistant()
        return state

    def run(self, report):
        self._ensure_assistant()
        initial=self._tree()
        if any(_tag(n,'assistant-stop') or n.get('content-desc')=="Arrêter l'attente" for n in initial.iter('node')):
            raise Incomplete('an existing request is still running; no cancellation permitted')
        # The actual owned toolbar action creates an empty conversation; it does
        # not delete, rewrite or reset the previous one. Never click an overlay.
        if any(_reply(n) for n in initial.iter('node')):
            self._tap('Nouveau')
            def empty_conversation():
                current=self._tree()
                return _field(current).get('text','') in ('','Poser une question…') and not any(_reply(n) for n in current.iter('node'))
            self._wait(empty_conversation)
        report['nano_before'] = self._settings_state('nano-before')
        for result in report['results']:
            question = result['question']
            tree = self._tree()
            field = _field(tree)
            if field.get('text', '') not in ('', 'Poser une question…') or any(n.get('text') == question for n in tree.iter('node')):
                raise Incomplete('empty draft and never-sent current question required')
            a, b, c, d = _box(field)
            self.device('shell', 'input', 'tap', str((a+c)//2), str((b+d)//2))
            self.device('shell', 'input', 'text', shlex.quote(question.replace(' ', '%s')))
            self._wait(lambda: _field(self._tree()).get('text') == question)
            started = time.monotonic()
            self._tap('Envoyer le message', desc=True)
            ime = self.device('shell', 'dumpsys', 'input_method')
            if re.search(r'(?:mInputShown|mIsInputViewShown)=true', ime):
                self.device('shell', 'input', 'keyevent', '4')
            latest = {}
            def completed():
                current = self._tree()
                reply = fresh_reply(current, question)
                if reply:
                    latest['tree'] = current
                    return reply
                nodes=list(current.iter('node'))
                generating=any(_tag(n,'assistant-stop') or n.get('content-desc')=="Arrêter l'attente" for n in nodes)
                if not generating and not any(n.get('text')==question and n.get('class')!='android.widget.EditText' for n in nodes):
                    a,b,c,_=_box(_field(current))
                    self.device('shell','input','swipe',str((a+c)//2),str(max(100,int(b*.30))),
                        str((a+c)//2),str(max(180,int(b*.75))),'300')
                return None
            reply = self._wait(completed)
            status, checks = verdict(result['kind'], reply, report['nano_before'])
            result.update(reply, status=status, checks=checks,
                          host_elapsed_ms=round((time.monotonic()-started)*1000))
            (self.output/(result['kind']+'.xml')).write_text(ET.tostring(latest['tree'], encoding='unicode'))
            (self.output/'assistant-six.json').write_text(json.dumps(report, ensure_ascii=False, indent=2))
            # Restore the real bottom of the transcript before the next send. Its
            # own follow-latest policy observes this; no app state is injected.
            for _ in range(3):
                a,b,c,_=_box(_field(self._tree()))
                self.device('shell','input','swipe',str((a+c)//2),str(max(180,int(b*.80))),
                    str((a+c)//2),str(max(100,int(b*.30))),'250')
        report['nano_after'] = self._settings_state('nano-after')
        report['complete'] = all(r['status'] in ('PASS', 'FAIL') for r in report['results'])
        report['status'] = 'PASS' if all(r['status'] == 'PASS' for r in report['results']) else 'FAIL'


def drive(device, call, avd, *, avd_owned, package, certificate, source, apk_sha256, output, timeout=90):
    report = {'status': 'INCOMPLETE', 'complete': False, 'synthetic_avd_only': True,
              'source': source, 'apk_sha256': apk_sha256, 'avd': avd,
              'semantic_review_required': True, 'physical_phone_qualified': False,
              'time_scope': 'host elapsed includes ADB/UIAutomator; not native or S21+ latency',
              'results': [dict(kind=kind, question=question, status='INCOMPLETE') for kind, question in QUESTIONS]}
    try:
        module = PreviewAssistantUi(device, call, avd, avd_owned=avd_owned, package=package,
            certificate=certificate, source=source, apk_sha256=apk_sha256, output=output, timeout=timeout)
    except (Incomplete, CalledProcessError, TimeoutExpired, ET.ParseError, OSError) as error:
        raise AdmissionError('Assistant device/artifact admission failed: ' + type(error).__name__) from error
    try:
        module.run(report)
    except (Incomplete, CalledProcessError, TimeoutExpired, ET.ParseError, OSError) as error:
        report['reason'] = str(error)[:240] if isinstance(error, Incomplete) else type(error).__name__
        blocked=False
        for result in report['results']:
            if result['status']=='INCOMPLETE':
                result['reason']='previous UI step incomplete' if blocked else report['reason']
                blocked=True
        report['status']='FAIL' if isinstance(error,UiFailure) or any(r['status']=='FAIL' for r in report['results']) else 'INCOMPLETE'
    finally:
        if module is not None:
            (module.output/'assistant-six.json').write_text(json.dumps(report, ensure_ascii=False, indent=2))
    return report
