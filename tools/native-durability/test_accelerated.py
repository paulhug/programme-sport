import importlib.util
import json
import os
from pathlib import Path
import subprocess
import sys
import tempfile
import time
import unittest
from unittest.mock import patch

spec = importlib.util.spec_from_file_location("accelerated", Path(__file__).with_name("accelerated.py"))
module = importlib.util.module_from_spec(spec)
spec.loader.exec_module(module)


class LaunchDiagnosticsTest(unittest.TestCase):
    def test_weekly_ime_receipt_targets_changed_journey_and_keeps_full_orb_receipt_available(self):
        rows=module.suite_plan("experience-week-review")
        self.assertEqual(2,len(rows))
        self.assertTrue(rows[0][1][-1].endswith("#copilotImeRotationRecreationAndDecisionKeepControlsAndJournalCanonical"))
        self.assertTrue(rows[1][1][-1].endswith("#copilotContextRecreationAndBothBackStepsRestoreReviewedSection"))
        self.assertIn("weeklyCopilotReviewAdoptionAndGuidedStartKeepOneCanonicalActivity",repr(module.suite_plan("experience-captures")))

    def test_candidate_integrated_receipts_are_isolated_and_outdoor_is_last(self):
        rows = module.suite_plan("experience-captures")
        self.assertEqual(["native-week-p4", "native-session", "experience-captures", "native-records-body", "native-outside",
            "native-widget-share", "native-restore", "native-map", "candidate-outdoor"], [r[0] for r in rows])
        selected = [r[1][r[1].index("--classes")+1] for r in rows[:-1]]
        self.assertEqual(8,len(set(selected)))
        self.assertTrue(all("," not in s for s in selected))
        self.assertIn("NativeOutsideAppTest",selected[-4])
        self.assertTrue(all(0<r[2]<=1200 and not r[3] for r in rows))
        self.assertIn("tools/native-durability/outdoor_receipt.py",rows[-1][1])

    def test_navigation_repair_requalifies_affected_app_paths_without_replaying_outdoor(self):
        rows=module.suite_plan("experience-navigation-repair")
        self.assertEqual(["native-notification"],[r[0] for r in rows])
        self.assertTrue(all(r[2]<=600 and "--classes" in r[1] for r in rows))
        self.assertTrue(all(r[1][-1].count("#")==1 for r in rows))
        self.assertNotIn("outdoor_receipt.py",repr(rows))

    def test_multisport_convergence_covers_new_storage_journeys_migrations_and_real_outdoor(self):
        rows = module.suite_plan("multisport-convergence")
        self.assertEqual(["converged-storage", "converged-journeys", "converged-migrations", "converged-outdoor"], [row[0] for row in rows])
        self.assertIn("aquaticLearningAndOutdoorDocumentsRestoreOnAndroidWithoutDuplicatingFacts", " ".join(rows[0][1]))
        self.assertIn("aquaticPreparationManualPoolReportAndRecreationKeepHumanEvidenceSeparate", " ".join(rows[1][1]))
        self.assertIn("NativeMigrationDurabilityTest", " ".join(rows[2][1]))
        self.assertIn("tools/native-durability/outdoor_receipt.py", rows[3][1])
        self.assertNotIn("NativeJournalRecoveryTest", " ".join(arg for row in rows for arg in row[1]))

    def test_pedagogy_resources_uses_installed_application_without_repeating_journal_campaign(self):
        rows=module.suite_plan("pedagogy-resources")
        self.assertEqual(1,len(rows))
        name,args,budget,fine=rows[0]
        self.assertEqual("pedagogy-resources",name)
        self.assertEqual("tools/native-durability/ui_platform.py",args[1])
        self.assertEqual("com.programmesport.adaptive.NativePlatformDurabilityTest#all201ExerciseSheetsLoadFromTheInstalledApplicationResources",
            args[args.index("--classes")+1])
        self.assertIn("--disposable-install",args)
        self.assertNotIn("--force-stop",args)
        self.assertEqual(180,budget)
        self.assertFalse(fine)

    def test_journal_order_keeps_real_library_case_and_preceding_integrity_classes(self):
        rows=module.suite_plan("journal-order")
        self.assertEqual(["journal-alone","journal-after-database"],[r[0] for r in rows])
        selections=[r[1][r[1].index("--classes")+1] for r in rows]
        self.assertEqual("com.programmesport.NativeJournalRecoveryTest#sessionJournalRestoresResultsTimersPauseReplaysAndUncertainBootWithoutAutoValidation",selections[0])
        self.assertEqual("com.programmesport.NativeDatabaseDurabilityTest,com.programmesport.NativeJournalRecoveryTest",selections[1])
        for _,args,budget,fine in rows:
            self.assertEqual("tools/native-durability/run.py",args[1])
            self.assertNotIn("--force-stop",args);self.assertFalse(fine);self.assertLessEqual(budget,600)

    def test_emulator_space_numbers_are_reported_without_the_volatile_path(self):
        result=module.launch_diagnostics('PANIC: not enough disk space at /private/owner/device token=SECRET. Available: 7372.25 MB, need 7420.80 MB',1)
        self.assertEqual({'available':{'amount':7372.25,'unit':'MB'},'required':{'amount':7420.8,'unit':'MB'}},result['diskCapacity'])
        self.assertNotIn('private',str(result));self.assertNotIn('SECRET',str(result))

    def test_position_order_compares_raster_archive_and_an_isolated_case_without_the_million_point_fixture(self):
        plan=module.suite_plan("position-order")
        self.assertEqual(["position-after-raster","position-alone","position-after-health"],[p[0] for p in plan])
        selections=[p[1][p[1].index("--classes")+1].split(",") for p in plan]
        self.assertEqual([2,1,2],[len(x) for x in selections])
        self.assertEqual(selections[1][0],selections[0][1]);self.assertEqual(selections[1][0],selections[2][1])
        self.assertIn("nativeCipherHealthSummary",selections[2][0])
        for name,args,timeout,fine in plan:
            self.assertNotIn("--force-stop",args);self.assertFalse(fine);self.assertLessEqual(timeout,360)
            self.assertNotIn("nativeCipherMillion",repr(args));self.assertNotIn("run.py",args)

    def test_platform_diagnostic_keeps_all_ten_cases_fine_history_and_process_reader(self):
        plan=module.suite_plan("platform")
        self.assertEqual(module.suite_plan("full")[1:],plan)
        self.assertEqual(1,len(plan))
        name,args,timeout,fine=plan[0]
        self.assertEqual("platform",name)
        self.assertTrue(fine)
        self.assertIn("--force-stop",args)
        self.assertEqual(10,len(args[args.index("--classes")+1].split(",")))
        self.assertEqual(600,timeout)

    def test_beta_uses_the_existing_library_harness_and_all_required_integrity_classes(self):
        row = module.suite_plan("beta")[0]
        self.assertEqual("beta-library", row[0])
        args = row[1]
        self.assertEqual("tools/native-durability/run.py", args[1])
        self.assertIn("--force-stop", args)
        classes = args[args.index("--classes") + 1].split(",")
        self.assertEqual({"com.programmesport." + name for name in (
            "NativeDatabaseDurabilityTest", "NativeJournalRecoveryTest", "NativeHealthDurabilityTest",
            "NativeMigrationDurabilityTest", "NativeProcessDeathTest", "NativeSportJournalTest")}, set(classes))
        self.assertEqual(len(classes), len(set(classes)))
        self.assertEqual(900, row[2])

    def test_beta_preserves_the_full_platform_suite_and_its_fine_point_receipt(self):
        self.assertEqual(module.suite_plan("full")[1:], module.suite_plan("beta")[1:2])
        self.assertEqual(("outdoor",[sys.executable,"tools/native-durability/outdoor_receipt.py"],1200,False),module.suite_plan("beta")[3])
        self.assertTrue(module.suite_plan("beta")[1][3])

    def test_beta_receives_existing_activity_journeys_in_a_separate_instrumentation(self):
        name,args,budget,fine=module.suite_plan("beta")[2]
        self.assertEqual("functional",name)
        selection=args[args.index("--classes")+1].split(",")
        self.assertEqual(["com.programmesport.adaptive.NativeFunctionalConvergenceTest#"+name for name in module.FUNCTIONAL_METHODS],selection)
        self.assertEqual(2,len(selection))
        self.assertEqual(module.suite_plan("beta")[2:3],module.suite_plan("functional"))
        self.assertIn("--disposable-install",args);self.assertNotIn("--force-stop",args)
        self.assertEqual(600,budget);self.assertFalse(fine)

    def test_data_partition_is_explicit_and_preserves_unrelated_sdk_properties(self):
        with tempfile.TemporaryDirectory() as directory:
            avd=Path(directory)/"avd/fixture.avd";avd.mkdir(parents=True)
            config=avd/"config.ini";config.write_text("disk.dataPartition.size=6G\nhw.lcd.width=1080\n")
            report=module.configure_owned_data_partition(directory,"fixture")
            self.assertEqual(6*1024**3,report["previousDataPartitionBytes"])
            self.assertEqual(2*1024**3,report["configuredDataPartitionBytes"])
            self.assertIn("hw.lcd.width=1080",config.read_text())
            self.assertIn("disk.dataPartition.path="+str(avd/"userdata-qemu.img"),config.read_text())
            self.assertEqual(report["configuredDataPartitionBytes"],module.configure_owned_data_partition(directory,"fixture")["configuredDataPartitionBytes"])

    def test_config_symlink_cannot_modify_an_unowned_file(self):
        with tempfile.TemporaryDirectory() as directory, tempfile.TemporaryDirectory() as outside:
            avd=Path(directory)/"avd/fixture.avd";avd.mkdir(parents=True)
            sentinel=Path(outside)/"sentinel";sentinel.write_text("SYNTHETIC SENTINEL")
            (avd/"config.ini").symlink_to(sentinel)
            with self.assertRaises(ValueError):module.configure_owned_data_partition(directory,"fixture")
            self.assertEqual("SYNTHETIC SENTINEL",sentinel.read_text())

    def test_manager_has_an_explicit_owned_data_path(self):
        with tempfile.TemporaryDirectory() as directory:
            command = module.owned_avd_command("synthetic-manager", "fixture", directory)
            target = Path(command[command.index("--path") + 1])
            self.assertEqual(Path(directory) / "avd" / "fixture.avd", target)
            self.assertTrue(target.is_relative_to(directory))

    def test_storage_receipt_does_not_follow_links_or_export_names(self):
        with tempfile.TemporaryDirectory() as directory, tempfile.TemporaryDirectory() as outside:
            root = Path(directory)
            (root / "fixture").write_bytes(b"123")
            (Path(outside) / "private").write_bytes(b"x" * 8192)
            (root / "foreign").symlink_to(outside, target_is_directory=True)
            (root / "foreign-file").symlink_to(Path(outside) / "private")
            receipt = module.owned_storage(root)
            self.assertEqual(3, receipt["logicalBytes"])
            self.assertEqual(1, receipt["files"])
            self.assertEqual({"allocatedBytes", "logicalBytes", "files"}, set(receipt))

    def test_pending_q_keeps_only_the_two_failed_native_map_cases(self):
        plan = module.suite_plan("pending-Q")
        self.assertEqual(["raster", "map-lifecycle"], [row[0] for row in plan])
        self.assertTrue(all(row[2] == 180 for row in plan))
        self.assertNotIn("--force-stop", repr(plan))

    def test_pending_campaign_never_repeats_acquired_k_cases(self):
        suites = module.suite_plan("pending-K")
        self.assertEqual(6, len(suites))
        joined = repr(suites)
        for acquired in (module.LIBRARY, "nativeCipherMillionFinePoints", "isolatedInferenceServiceReportsMissingWeights", "productionOfflineFactoryReopensReadyPackages"):
            self.assertNotIn(acquired, joined)
        for name, command, timeout, require_fine in suites:
            self.assertEqual(1, command[command.index("--classes") + 1].count("#"))
            self.assertFalse(require_fine)
            self.assertLessEqual(timeout, 300)
            self.assertEqual(name == "activity", "--force-stop" in command)

    def test_failed_case_keeps_its_receipt_and_does_not_starve_the_next_case(self):
        with tempfile.TemporaryDirectory() as directory:
            report = {"status": "NOT_COMPLETED"}
            plans = [("first", ["first-harness"], 7, False), ("second", ["second-harness"], 11, False)]
            failure = subprocess.CalledProcessError(1, ["first-harness"])
            with patch.object(module.subprocess, "run", side_effect=[failure, subprocess.CompletedProcess([], 0)]) as invoke:
                failures = module.run_suites(plans, "synthetic-adb", "synthetic-serial", Path(directory), report)
            self.assertEqual(2, invoke.call_count)
            self.assertEqual([{"suite": "first", "category": "CalledProcessError"}], failures)
            saved = json.loads((Path(directory) / "accelerated.json").read_text())
            self.assertEqual("FAILED_OR_INCOMPLETE", saved["suites"][0]["status"])
            self.assertEqual("VALIDÉ INSTRUMENTATION", saved["suites"][1]["status"])
            self.assertEqual("NOT_COMPLETED", saved["status"])

    def test_failure_categories_do_not_export_private_host_content(self):
        log = """PANIC: Unknown AVD name /private/person/device
        Failed to initialize GL emulation https://private.invalid/map?token=secret
        gRPC bearer-token=secret transcript=SYNTHETIC-PERSONAL-TEXT
        """
        result = module.launch_diagnostics(log, 1)
        self.assertEqual({"exitCode": 1, "signals": ["AVD_NOT_FOUND", "GRAPHICS_INITIALIZATION_FAILED", "PANIC_OR_FATAL"]}, result)
        serialized = json.dumps(result)
        for private in ("secret", "private", "transcript", "SYNTHETIC", "http"):
            self.assertNotIn(private, serialized)

    def test_absent_signal_does_not_invent_a_graphics_cause(self):
        self.assertEqual({"exitCode": -9, "signals": []}, module.launch_diagnostics("Unclassified failure", -9))

    def test_host_library_and_gpu_failures_remain_distinct(self):
        self.assertEqual(["HOST_LIBRARY_MISSING"], module.launch_diagnostics("error while loading shared libraries: private.so", 127)["signals"])
        self.assertEqual(["GPU_MODE_UNSUPPORTED"], module.launch_diagnostics("Invalid GPU mode selected", 1)["signals"])

    def test_runner_directory_does_not_shadow_python_platform(self):
        # This is the same import context as a script/Ubuntu exception hook, not this
        # test process, which may already have cached the standard module.
        result = subprocess.run([sys.executable, "-c",
            "import platform; assert callable(platform.system); assert callable(platform.freedesktop_os_release)"],
            cwd=Path(__file__).parent, capture_output=True, text=True)
        self.assertEqual(0, result.returncode, "Runner directory masked the standard platform module")

    def test_repeated_launch_failures_remain_diagnostic_without_host_secrets(self):
        cases = (
            ("PANIC: Running multiple emulators with the same AVD /private/fixture", "AVD_ALREADY_RUNNING"),
            ("PANIC: Not enough disk space to run AVD; secret=token", "DISK_SPACE_LOW"),
            ("Could not bind socket: Address already in use on private host", "PORT_IN_USE"),
            ("Could not open config.ini /private/person", "AVD_CONFIG_MISSING"),
        )
        for log, category in cases:
            result = module.launch_diagnostics(log, 1)
            self.assertIn(category, result["signals"])
            self.assertNotIn("private", json.dumps(result))
            self.assertNotIn("token", json.dumps(result))

    def test_sdk_user_and_emulator_registries_are_owned_by_the_fixture(self):
        with tempfile.TemporaryDirectory() as first, tempfile.TemporaryDirectory() as second:
            with patch.dict(os.environ, {"ANDROID_AVD_HOME": "/private/old-avd", "ANDROID_USER_HOME": "/private/old-user"}):
                a = module.isolated_avd_environment(first)
                b = module.isolated_avd_environment(second)
            for key in ("ANDROID_USER_HOME", "ANDROID_EMULATOR_HOME", "ANDROID_AVD_HOME"):
                self.assertTrue(Path(a[key]).is_relative_to(first))
                self.assertTrue(Path(a[key]).is_dir())
                self.assertNotEqual(a[key], b[key])

    def test_preflight_stops_the_emulator_while_its_avd_files_still_exist(self):
        self._directory_lifetime(preflight=True, boot_fails=False)

    def test_failed_boot_also_stops_the_emulator_before_removing_its_files(self):
        self._directory_lifetime(preflight=False, boot_fails=True)

    def test_insufficient_disk_never_launches_an_emulator_or_claims_instrumentation(self):
        with tempfile.TemporaryDirectory() as directory:
            sdk=Path(directory)/"sdk";(sdk/"emulator").mkdir(parents=True)
            (sdk/"emulator/source.properties").write_text("Pkg.Revision = 37.2.12\n")
            output=Path(directory)/"receipt"
            usage=type("Usage",(),{"free":1024})()
            with patch.dict(os.environ,{"ANDROID_HOME":str(sdk)}), \
                 patch.object(sys,"argv",["accelerated.py","--output",str(output)]), \
                 patch.object(module,"command",return_value="synthetic-source\n"), \
                 patch.object(module.os,"access",return_value=True), \
                 patch.object(module.shutil,"disk_usage",return_value=usage), \
                 patch.object(module.subprocess,"Popen") as launch:
                with self.assertRaises(RuntimeError):module.main()
                launch.assert_not_called()
            report=json.loads((output/"accelerated.json").read_text())
            self.assertEqual("DISK_CHECK",report["phase"])
            self.assertEqual("NOT_COMPLETED",report["status"])
            self.assertNotIn("failures",report)

    def test_successful_diagnostic_overlay_never_qualifies_the_head(self):
        self._directory_lifetime(preflight=False,boot_fails=False,diagnostic=True)

    def _directory_lifetime(self, *, preflight, boot_fails, diagnostic=False):
        with tempfile.TemporaryDirectory() as directory:
            sdk = Path(directory) / "sdk"
            (sdk / "emulator").mkdir(parents=True)
            (sdk / "emulator/source.properties").write_text("Pkg.Revision = 37.2.12\n")
            output = Path(directory) / "evidence"
            state = {}
            class Process:
                def poll(self): return 1 if boot_fails else None
            process = Process()
            def launch(*args, **kwargs):
                state["avd"] = Path(kwargs["env"]["ANDROID_AVD_HOME"])
                self.assertTrue(state["avd"].is_dir())
                self.assertTrue(kwargs["start_new_session"])
                self.assertNotIn("-partition-size",args[0])
                config = next(state["avd"].glob("*.avd/config.ini")).read_text()
                self.assertIn("disk.dataPartition.size=2147483648", config)
                self.assertTrue(Path(kwargs["env"]["TMPDIR"]).parent == state["avd"].parent)
                return process
            def stop(owned):
                self.assertIs(process, owned)
                self.assertTrue(state["avd"].is_dir(), "AVD images removed before the emulator stopped")
                state["stopped"] = True
            def fixture_command(args, **kwargs):
                if "--path" in args:
                    avd = Path(args[args.index("--path") + 1]); avd.mkdir(parents=True)
                    (avd / "config.ini").write_text("disk.dataPartition.size=6G\nhw.lcd.width=1080\n")
                return "synthetic-source\n"
            argv = ["accelerated.py", "--output", str(output)] + (["--preflight-only"] if preflight else []) + (["--diagnostic-only"] if diagnostic else [])
            with patch.dict(os.environ, {"ANDROID_HOME": str(sdk)}), patch.object(sys, "argv", argv), \
                 patch.object(module, "command", side_effect=fixture_command), \
                 patch.object(module.os, "access", return_value=True), \
                 patch.object(module.shutil,"disk_usage",return_value=type("Usage",(),{"free":8*1024**3})()), \
                 patch.object(module.subprocess, "Popen", side_effect=launch), \
                 patch.object(module.subprocess, "run", return_value=subprocess.CompletedProcess([], 0, "1\n")), \
                 patch.object(module, "run_suites", return_value=[]), \
                 patch.object(module, "stop_owned_emulator", side_effect=stop):
                if boot_fails:
                    with self.assertRaises(RuntimeError): module.main()
                else:
                    module.main()
            self.assertTrue(state["stopped"])
            self.assertFalse(state["avd"].exists())
            report = json.loads((output / "accelerated.json").read_text())
            if diagnostic:
                self.assertTrue(report["diagnosticOnly"])
                self.assertEqual("DIAGNOSTIC TERMINÉ, PAS QUALIFICATION DU HEAD",report["status"])
                self.assertEqual([],report["failures"])
            else:
                self.assertEqual("NOT_COMPLETED" if boot_fails else "ENVIRONMENT_READY, NO INSTRUMENTATION", report["status"])
                self.assertNotIn("failures", report)  # No instrumentation was called.

    def test_stop_terminates_a_real_launcher_and_its_uncooperative_child(self):
        # Host subprocess lifecycle only; this is deliberately not an Android proof.
        with tempfile.TemporaryDirectory() as directory:
            pid_file = Path(directory) / "child.pid"
            heartbeat = Path(directory) / "heartbeat"
            child = "import signal,time,pathlib; signal.signal(signal.SIGTERM, signal.SIG_IGN); f=pathlib.Path(" + repr(str(heartbeat)) + "); n=0\nwhile True:\n n+=1; f.write_text(str(n)); time.sleep(.01)"
            launcher = "import subprocess,sys,time,pathlib; p=subprocess.Popen([sys.executable,'-c',sys.argv[2]]); pathlib.Path(sys.argv[1]).write_text(str(p.pid)); time.sleep(120)"
            process = subprocess.Popen([sys.executable, "-c", launcher, str(pid_file), child], start_new_session=True)
            try:
                deadline = time.monotonic() + 5
                while not heartbeat.exists() and time.monotonic() < deadline: time.sleep(.01)
                self.assertTrue(pid_file.exists())
                self.assertTrue(heartbeat.exists())
                module.stop_owned_emulator(process)
                self.assertIsNotNone(process.poll())
                # Check an observable effect rather than /proc: some host sandboxes expose
                # another PID namespace's procfs, and an exited child may remain a zombie.
                time.sleep(.05)
                last = heartbeat.read_text()
                time.sleep(.15)
                self.assertEqual(last, heartbeat.read_text(), "Owned emulator child kept writing after cleanup")
            finally:
                module.stop_owned_emulator(process)


if __name__ == "__main__":
    unittest.main()
