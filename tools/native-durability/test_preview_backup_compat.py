"""Synthetic UIA field publication/focus contracts, not native backup qualification."""
import unittest
import xml.etree.ElementTree as ET

from preview_backup_compat import PreviewBackupCompat, UiIncomplete


def form(value='', context='', focus=None):
    # Exact public field structure in the 3db failure XML; masked attributes omitted.
    root = ET.Element('hierarchy')
    for index, (text, label) in enumerate(((value, 'Valeur en kg'),
                                         ('2026-11-08 09:07', 'Date et heure locales'),
                                         (context, 'Appareil ou contexte · facultatif'))):
        field = ET.SubElement(root, 'node', {'class': 'android.widget.EditText', 'enabled': 'true',
            'text': text, 'focused': str(focus == index).lower(), 'bounds': f'[90,{1067+index*214}][990,{1239+index*214}]'})
        ET.SubElement(field, 'node', text=label, attrib={'class': 'android.widget.TextView'})
    return list(root.iter('node'))


def bounded_fixture_wait(read, seconds=90):
    for _ in range(6):
        value = read()
        if value:
            return value
    raise UiIncomplete('synthetic fixture condition not reached')


class BackupFormReadinessTest(unittest.TestCase):
    def driver(self):
        driver = object.__new__(PreviewBackupCompat)
        driver._wait = bounded_fixture_wait
        return driver

    def test_delayed_dialog_and_focus_are_observed_before_any_input(self):
        driver = self.driver()
        state = dict(reads=0, tapped=False, focused=False, value='')
        commands = []
        def nodes():
            state['reads'] += 1
            if state['reads'] == 1:
                return []  # The tap opened the dialog, but no EditText was published yet.
            if state['tapped'] and state['reads'] >= 4:
                state['focused'] = True
            return form(state['value'], focus=0 if state['focused'] else None)
        def device(*args):
            commands.append(args)
            if args[:3] == ('shell', 'input', 'tap'):
                state['tapped'] = True
            else:
                self.assertTrue(state['focused'], 'No input may be injected before actual focus')
                if args[:3] == ('shell', 'input', 'text'):
                    state['value'] = args[3]
            return ''
        driver._nodes, driver.device = nodes, device
        driver._edit('Valeur en kg', '72.4', index=0, count=3)
        driver._expect_edit('Valeur en kg', '72.4', index=0, count=3)
        self.assertEqual('72.4', state['value'])
        self.assertEqual(1, sum(command[:3] == ('shell', 'input', 'text') for command in commands))

    def test_unfocused_form_never_receives_text(self):
        driver = self.driver()
        driver._nodes = form
        commands = []
        driver.device = lambda *args: commands.append(args)
        with self.assertRaises(UiIncomplete):
            driver._edit('Valeur en kg', '72.4', index=0, count=3)
        self.assertEqual(1, len(commands))
        self.assertEqual(('shell', 'input', 'tap'), commands[0][:3])

    def test_readback_rejects_missing_wrong_or_cleared_seed_values(self):
        driver = self.driver()
        for nodes in ([], form(), form('74.2')):
            driver._nodes = lambda nodes=nodes: nodes
            with self.assertRaises(UiIncomplete):
                driver._expect_edit('Valeur en kg', '72.4', index=0, count=3)
        driver._nodes = lambda: form('72.4', 'SYNTHETIC_PREVIEW_BACKUP')
        driver._expect_edit('Valeur en kg', '72.4', index=0, count=3)
        driver._expect_edit('Appareil ou contexte · facultatif', 'SYNTHETIC_PREVIEW_BACKUP', index=2, count=3)

    def test_duplicate_labels_cannot_fall_back_to_an_arbitrary_editor(self):
        driver = self.driver()
        nodes = form()
        next(node for node in nodes if node.get('text') == 'Date et heure locales').set('text', 'Valeur en kg')
        driver._nodes = lambda: nodes
        with self.assertRaises(UiIncomplete):
            driver._editor('Valeur en kg', index=0, count=3)
