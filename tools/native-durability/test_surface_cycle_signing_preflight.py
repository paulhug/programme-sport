"""Policy-only causal tests: no key, SDK, build, emulator or native measurement is used."""
import os
import unittest
from unittest import mock
import native_map_surface_cycle_ci as subject

REFUSAL = 'NON_EXECUTABLE_EXISTING_DEBUG_SIGNING_NOT_ESTABLISHED'


class SurfaceSigningPreflightTest(unittest.TestCase):
    def test_missing_provision_never_delegates_to_the_build_recipe(self):
        with mock.patch.object(subject, 'verify_prerequisite', return_value={}), \
             mock.patch.object(subject, 'execute') as build_recipe:
            with self.assertRaisesRegex(SystemExit, REFUSAL):
                subject.main([])
            build_recipe.assert_not_called()

    def test_direct_execution_refuses_before_sdk_lookup_or_build_subprocess(self):
        # Ref/runner admission is a separate existing boundary, not signing evidence.
        with mock.patch.dict(os.environ, {'GITHUB_ACTIONS': 'true', 'GITHUB_REF': subject.REF}, clear=True), \
             mock.patch.object(subject.recovery_disk, 'require_runner'), \
             mock.patch.object(subject, 'run') as command, \
             mock.patch.object(subject.subprocess, 'Popen') as process:
            with self.assertRaisesRegex(SystemExit, REFUSAL):
                subject.execute()
            command.assert_not_called()
            process.assert_not_called()

    def test_read_only_api35_prerequisite_verification_remains_available(self):
        with mock.patch.object(subject, 'verify_prerequisite', return_value={}), \
             mock.patch.object(subject, 'execute') as build_recipe:
            self.assertEqual(0, subject.main(['--verify-api35-prerequisite']))
            build_recipe.assert_not_called()


if __name__ == '__main__':
    unittest.main()
