import copy
import json
from pathlib import Path
import tempfile
import unittest
from phase_costs import collect, validate


def sample():
    return dict(schema=1, synthetic=True, complete=False, elapsedMs=21,
                phases=[dict(phase='INGEST_PAGE', ordinal=0, status='running', startedMs=3, durationMs=None)])


class PhaseTests(unittest.TestCase):
    def test_timeout_metadata_is_retained_as_incomplete(self):
        with tempfile.TemporaryDirectory() as directory:
            output = Path(directory)
            collect(lambda *a, **k: json.dumps(sample()), output)
            self.assertFalse(json.loads((output/'health-phases.json').read_text())['complete'])

    def test_unknown_payload_fields_are_never_saved(self):
        for mutate in [lambda d: d.update(payload='PRIVATE'), lambda d: d['phases'][0].update(source='PRIVATE')]:
            with tempfile.TemporaryDirectory() as directory:
                data=sample(); mutate(data); output=Path(directory)
                collect(lambda *a, **k: json.dumps(data), output)
                self.assertFalse((output/'health-phases.json').exists())
                self.assertNotIn('PRIVATE', (output/'health-phases-unavailable.json').read_text())

    def test_fake_completion_bad_ordinals_and_costs_are_refused(self):
        for mutate in [lambda d: d.update(complete=True), lambda d: d['phases'][0].update(ordinal=4),
                       lambda d: d['phases'][0].update(status='passed', durationMs=50),
                       lambda d: d.update(elapsedMs=True), lambda d: d.update(phases=[])]:
            data=sample(); mutate(data)
            with self.assertRaises(ValueError): validate(data)

    def test_failed_collector_does_not_hide_native_failure(self):
        def unavailable(*a, **k): raise RuntimeError('PRIVATE')
        with tempfile.TemporaryDirectory() as directory:
            collect(unavailable, Path(directory))
            self.assertFalse(json.loads((Path(directory)/'health-phases-unavailable.json').read_text())['complete'])


if __name__ == '__main__': unittest.main()
