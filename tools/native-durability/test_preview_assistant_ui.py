"""Adversarial UIA extraction contracts; these are not native or model-quality results."""
import unittest
from pathlib import Path
from subprocess import TimeoutExpired
from unittest.mock import patch
import xml.etree.ElementTree as ET

import preview_assistant_ui as ui


def node(text='', *, cls='android.widget.TextView', clickable=False, box='[10,100][400,160]'):
    return ET.Element('node', {'package': ui.PACKAGE, 'text': text, 'class': cls,
        'clickable': str(clickable).lower(), 'enabled': 'true', 'bounds': box})


def screen(*children):
    root = ET.Element('hierarchy')
    root.append(node('Nouveau', cls='android.widget.Button', clickable=True, box='[10,0][100,50]'))
    root.extend(children)
    root.append(node('', cls='android.widget.EditText', box='[10,700][350,760]'))
    send = node('', cls='android.widget.Button', clickable=True, box='[350,700][410,760]')
    send.set('content-desc', 'Envoyer le message')
    root.append(send)
    return root


def reply(text, engine='Calcul local'):
    return node(text+'\n'+engine, cls='android.view.View', clickable=True, box='[10,200][400,600]')


class AssistantUiOwnership(unittest.TestCase):
    def test_old_answer_cannot_answer_a_pending_new_question(self):
        question = dict(ui.QUESTIONS)['culture']
        tree = screen(node('Ancienne question'), reply('Freetown.'), node(question))
        self.assertIsNone(ui.fresh_reply(tree, question))

    def test_attribution_outside_the_bubble_is_not_accepted(self):
        question = dict(ui.QUESTIONS)['culture']
        unowned = node('Freetown.', cls='android.view.View', clickable=True)
        self.assertIsNone(ui.fresh_reply(screen(node(question), unowned, node('Gemini Nano')), question))
        self.assertIsNone(ui.fresh_reply(screen(node(question), reply('Freetown.'), reply('Autre réponse.')), question))

    def test_fresh_wrong_subject_is_reported_instead_of_old_prompt_words(self):
        question = dict(ui.QUESTIONS)['culture']
        parsed = ui.fresh_reply(screen(node(question), reply('Le semi-marathon se court à une allure adaptée.')), question)
        self.assertEqual('Le semi-marathon se court à une allure adaptée.', parsed['answer'])
        self.assertEqual('FAIL', ui.verdict('culture', parsed, 'Indisponible')[0])
        parsed = ui.fresh_reply(screen(node(question), reply(ui.FALLBACK)), question)
        self.assertEqual('PASS', ui.verdict('culture', parsed, 'Indisponible')[0])

    def test_a_repeated_engine_name_in_the_answer_is_not_silently_cut(self):
        question = dict(ui.QUESTIONS)['identity']
        self.assertIsNone(ui.fresh_reply(screen(node(question), reply('Bonjour.\nGemini Nano\nUne explication.', 'Gemini Nano')), question))

    def test_an_unowned_device_is_never_contacted(self):
        calls = []
        with self.assertRaises(ui.AdmissionError):
            ui.drive(lambda *args: calls.append(args), lambda *args: None, ui.AVD,
                avd_owned=False, package=ui.PACKAGE, certificate=ui.CERT, source='1'*40,
                apk_sha256='2'*64, output='not-created')
        self.assertEqual([], calls)

    def test_an_admission_timeout_stops_before_any_question(self):
        environment={'GITHUB_ACTIONS':'true','GITHUB_REPOSITORY':'paulhug/programme-sport',
            'PUBLISH_RELEASE':'false','VALIDATION_ONLY':'true','DIAGNOSTIC':'none'}
        def unavailable(*args):
            raise TimeoutExpired('synthetic device admission',1)
        with patch.dict(ui.os.environ,environment), self.assertRaises(ui.AdmissionError) as refused:
            ui.drive(unavailable,lambda *args:None,ui.AVD,avd_owned=True,
                package=ui.PACKAGE,certificate=ui.CERT,source='1'*40,apk_sha256='2'*64,
                output=Path.cwd()/'build/reports/preview-upgrade-smoke/not-created')
        self.assertIsInstance(refused.exception.__cause__, TimeoutExpired)

    def test_old_shared_profile_is_rejected_without_ui_mutation(self):
        environment={'GITHUB_ACTIONS':'true','GITHUB_REPOSITORY':'paulhug/programme-sport',
            'PUBLISH_RELEASE':'false','VALIDATION_ONLY':'true','DIAGNOSTIC':'none'}
        commands = []
        def wrong_profile(*args):
            commands.append(args)
            return '1' if args == ('shell', 'getprop', 'ro.kernel.qemu') else 'preview-first-consent\nOK\n'
        with patch.dict(ui.os.environ,environment), self.assertRaises(ui.AdmissionError):
            ui.drive(wrong_profile,lambda *args:None,ui.AVD,avd_owned=True,
                package=ui.PACKAGE,certificate=ui.CERT,source='1'*40,apk_sha256='2'*64,
                output=Path.cwd()/'build/reports/preview-upgrade-smoke/not-created')
        self.assertEqual([('shell', 'getprop', 'ro.kernel.qemu'), ('emu', 'avd', 'name')], commands)

    def test_nano_status_is_scoped_to_its_actual_panel(self):
        panel = node('', cls='android.view.View')
        panel.extend([node('Gemini Nano sur cet appareil'), node('Indisponible')])
        self.assertEqual('Indisponible', ui.nano_state(screen(panel, node('Installation en cours'))))
        panel.append(node('Disponible'))
        with self.assertRaises(ui.Incomplete):
            ui.nano_state(screen(panel))
