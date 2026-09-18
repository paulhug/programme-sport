"""Regression tests for incomplete, stale and substituted tooling evidence."""
from datetime import datetime, timedelta, timezone
import hashlib
import json
from pathlib import Path
import tempfile
import unittest

from audit_dependencies import tooling_queries, validate_tooling_report


class ToolingAdvisoryTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.inventory = self.root / 'tooling.tsv'
        self.report = self.root / 'report.json'
        self.now = datetime(2026, 9, 18, 12, tzinfo=timezone.utc)
        self.inventory.write_text(
            'project\tconfiguration\tgroup\tname\tversion\n'
            ':\tclasspath\texample\tplugin\t2\n'
            ':app-ui\tandroidLintTool\texample\tlint\t3\n'
            ':data-local\tandroidLintTool\texample\tlint\t3\n')

    def evidence(self):
        queries = tooling_queries(self.inventory)
        return dict(checked_at=self.now.isoformat(), scope='resolved-tooling', status='completed',
                    inventory_sha256=hashlib.sha256(self.inventory.read_bytes()).hexdigest(),
                    query_sha256=hashlib.sha256(json.dumps({'queries': queries}).encode()).hexdigest(),
                    coordinates=len(queries), response={'results': [{} for _ in queries]}, findings=[])

    def validate(self, evidence):
        self.report.write_text(json.dumps(evidence))
        return validate_tooling_report(self.inventory, self.report, self.now)

    def test_shared_components_are_queried_once_without_losing_versions(self):
        self.assertEqual(2, len(tooling_queries(self.inventory)))
        with self.inventory.open('a') as output:
            output.write(':connectors\tandroidLintTool\texample\tlint\t2\n')
        self.assertEqual(3, len(tooling_queries(self.inventory)))
        self.assertEqual('completed', self.validate(self.evidence())['status'])

    def test_missing_lint_or_plugin_graph_is_rejected(self):
        original = self.inventory.read_text()
        for marker in ('classpath', 'androidLintTool'):
            with self.subTest(marker=marker):
                self.inventory.write_text('\n'.join(line for line in original.splitlines() if marker not in line))
                with self.assertRaises(ValueError):
                    tooling_queries(self.inventory)

    def test_invalid_rows_and_runtime_scope_are_rejected(self):
        original = self.inventory.read_text()
        for row in ('bad', ':\tclasspath\texample\tplugin\t', ':app-ui\tpreviewRuntimeClasspath\texample\tlib\t1'):
            with self.subTest(row=row):
                self.inventory.write_text(original + row + '\n')
                with self.assertRaises(ValueError):
                    tooling_queries(self.inventory)

    def test_inventory_change_cannot_reuse_previous_report(self):
        report = self.evidence()
        self.inventory.write_text(self.inventory.read_text().replace('plugin\t2', 'plugin\t4'))
        with self.assertRaises(ValueError):
            self.validate(report)

    def test_no_finding_claim_cannot_hide_advisory_or_partial_response(self):
        for response in ({'results': [{'vulns': [{'id': 'SYNTHETIC'}]}, {}]},
                         {'results': [{}]}, {'results': [{}, {'next_page_token': 'more'}]},
                         {'results': [{}, {'error': 'network'}]}):
            with self.subTest(response=response):
                report = self.evidence()
                report['response'] = response
                with self.assertRaises(ValueError):
                    self.validate(report)

    def test_stale_future_unzoned_and_wrong_scope_are_rejected(self):
        for field, value in [('checked_at', (self.now - timedelta(days=8)).isoformat()),
                             ('checked_at', (self.now + timedelta(hours=1)).isoformat()),
                             ('checked_at', self.now.replace(tzinfo=None).isoformat()),
                             ('scope', 'runtime'), ('coordinates', 0), ('query_sha256', 'other')]:
            with self.subTest(field=field, value=value):
                report = self.evidence()
                report[field] = value
                with self.assertRaises(ValueError):
                    self.validate(report)


if __name__ == '__main__':
    unittest.main()
