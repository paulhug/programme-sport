import importlib.util
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).parent))
spec = importlib.util.spec_from_file_location('d60_itinerary_ui', Path(__file__).with_name('d60_itinerary_ui.py'))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)
PACKAGE = 'synthetic.fixture'


def hierarchy(names, scrollable='false'):
    rows = ''.join(f'<node package="{PACKAGE}" class="android.view.View" clickable="true" bounds="[0,{110+i*90}][411,{190+i*90}]">'
        f'<node text="{name}"/><node text="Guillestre · Hautes-Alpes"/></node>' for i, name in enumerate(names))
    return module.parse_ui(f'<hierarchy><node package="{PACKAGE}" bounds="[0,0][411,891]">'
        f'<node package="{PACKAGE}" class="android.widget.EditText" focused="true" text="Guillestre" bounds="[50,0][411,100]"/>'
        f'<node package="{PACKAGE}" scrollable="{scrollable}" bounds="[0,100][411,800]">{rows}</node>'
        '</node></hierarchy>')


class D60UiParsingTest(unittest.TestCase):
    def test_query_text_is_not_a_result_and_duplicates_are_never_silently_deduplicated(self):
        rows = module.search_rows(hierarchy(['Guillestre', 'Guillestre', 'Rue des Écoles']), PACKAGE)
        self.assertEqual(3, len(rows))
        self.assertEqual(['Guillestre', 'Guillestre', 'Rue des Écoles'], [module.labels(row)[0] for row in rows])

    def test_a_scrollable_partial_list_cannot_prove_the_five_result_limit(self):
        with self.assertRaisesRegex(module.Incomplete, 'Only part'):
            module.search_rows(hierarchy(['Guillestre'], scrollable='true'), PACKAGE)

    def test_another_package_cannot_supply_the_requested_result(self):
        with self.assertRaises(module.Incomplete):
            module.search_rows(hierarchy(['Guillestre']), 'other.app')

    def test_unknown_xml_and_invisible_bounds_stop_without_a_tap(self):
        with self.assertRaises(module.Incomplete):
            module.parse_ui('UIAutomator unavailable')
        with self.assertRaises(module.Incomplete):
            module.bounds(module.ET.fromstring('<node bounds="[0,0][0,0]"/>'))

    def test_arrival_must_actually_be_empty_before_deletion_qualifies(self):
        ui = module.Ui(None, PACKAGE)
        for value, expected in [('', True), ('Ceillac', False)]:
            tree = module.parse_ui(f'<hierarchy><node package="{PACKAGE}" class="android.widget.EditText" content-desc="Arrivée" text="{value}"/></hierarchy>')
            self.assertIs(expected, ui.field_empty(tree, 'Arrivée'))
        self.assertIsNone(ui.field_empty(module.parse_ui('<hierarchy/>'), 'Arrivée'))


if __name__ == '__main__':
    unittest.main()
