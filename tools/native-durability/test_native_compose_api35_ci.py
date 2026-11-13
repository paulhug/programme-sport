"""Prepared profile guards only. No fabricated run, PASS summary or gate file."""
import inspect
import os
from pathlib import Path
import sys
import unittest
from unittest.mock import patch
sys.path.insert(0, str(Path(__file__).parent))
import native_compose_api35_ci as api35
import native_ready_recovery_ci as engine
import prepare_native_ready_recovery as disk


class NativeComposeApi35CiTest(unittest.TestCase):
    def test_api34_remains_default_and_api35_requires_its_exact_compose_ref(self):
        self.assertEqual(34, inspect.signature(engine.main).parameters['api'].default)
        self.assertEqual(34, engine.require_api_profile(34, 'SDK', disk.REF))
        self.assertEqual(34, engine.require_api_profile(34, 'COMPOSE', disk.COMPOSE_REF))
        self.assertEqual(35, engine.require_api_profile(35, 'COMPOSE', disk.COMPOSE35_REF))
        for api, oracle, ref in [(True, 'COMPOSE', disk.COMPOSE35_REF), ('35', 'COMPOSE', disk.COMPOSE35_REF),
                                 (33, 'SDK', disk.REF), (36, 'COMPOSE', disk.COMPOSE35_REF),
                                 (35, 'SDK', disk.COMPOSE35_REF), (35, 'COMPOSE', disk.COMPOSE_REF),
                                 (35, 'COMPOSE', disk.REF), (34, 'COMPOSE', disk.COMPOSE35_REF)]:
            with self.assertRaises(SystemExit):
                engine.require_api_profile(api, oracle, ref)

    def test_only_the_exact_additional_hosted_ref_is_admitted(self):
        base=dict(GITHUB_ACTIONS='true', RUNNER_ENVIRONMENT='github-hosted')
        with patch.dict(os.environ, {**base, 'GITHUB_REF': disk.COMPOSE35_REF}, clear=True):
            disk.require_runner()
        for ref in ('refs/heads/diagnostic/native-compose-ready-api35-v1-other', 'refs/heads/main'):
            with patch.dict(os.environ, {**base, 'GITHUB_REF': ref}, clear=True):
                with self.assertRaises(RuntimeError):
                    disk.require_runner()
        with patch.dict(os.environ, {**base, 'GITHUB_REF': disk.COMPOSE35_REF, 'RUNNER_ENVIRONMENT': 'self-hosted'}, clear=True):
            with self.assertRaises(RuntimeError):
                disk.require_runner()

    def test_api35_engine_without_prior_gate_refuses_before_sdk_lookup(self):
        with patch.dict(os.environ, dict(GITHUB_ACTIONS='true', GITHUB_REF=disk.COMPOSE35_REF), clear=True):
            with self.assertRaisesRegex(SystemExit, 'API35_API34_PREREQUISITES_REQUIRED'):
                engine.main(oracle='COMPOSE', required_ref=disk.COMPOSE35_REF, api=35)

    def test_unknown_compose_run_keeps_gate_closed_before_any_sdk_or_engine_call(self):
        # Remain valid after a future legitimate intake: simulate the unpinned state locally.
        with patch.object(api35, 'COMPOSE34_SOURCE', None), patch.object(api35, 'COMPOSE34_RUN_ID', None), \
             patch.object(api35.api34, 'prerequisite') as sdk_gate, patch.object(api35.engine, 'main') as native:
            for args in ([], ['--verify-api34-prerequisites']):
                with self.assertRaisesRegex(ValueError, 'ACTUAL_COMPOSE_API34_RUN_NOT_RECEIVED'):
                    api35.main(args)
            sdk_gate.assert_not_called()
            native.assert_not_called()

    def test_each_prior_oracle_requires_four_rows_explicitly_api34(self):
        # API shape only: no source, run, PASS, native receipt or provenance is manufactured.
        rows=[dict(api=34) for _ in range(4)]
        self.assertEqual(rows, api35.require_api34_rows(dict(rows=rows)))
        for value in (35, '34', True, None):
            changed=[dict(row) for row in rows];changed[2]['api']=value
            with self.assertRaisesRegex(ValueError, 'FOUR_API34_ROWS_REQUIRED'):
                api35.require_api34_rows(dict(rows=changed))
        with self.assertRaises(ValueError):
            api35.require_api34_rows(dict(rows=rows[:3]))


if __name__ == '__main__':
    unittest.main()
