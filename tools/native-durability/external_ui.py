"""Recover only Pixel Launcher's system ANR on the verified disposable emulator.

Never dismiss a target-app error or export window titles / ANR payloads.
"""
import re
import threading

LAUNCHER = 'com.google.android.apps.nexuslauncher'


def focused_error(window_dump, target):
    lines = [line for line in window_dump.splitlines() if 'mCurrentFocus=' in line]
    for line in lines:
        if not re.search(r'Application (?:Not Responding|Error):', line):
            continue
        if re.search(r'Application Not Responding: ' + re.escape(LAUNCHER) + r'(?:\s|})', line):
            return 'PIXEL_LAUNCHER'
        if re.search(r'Application (?:Not Responding|Error): ' + re.escape(target) + r'(?::|\s|})', line):
            return 'TARGET_APP'
        return 'OTHER_APP'
    return None


class ExternalUiMonitor:
    def __init__(self, call, environment, target):
        self.call, self.target = call, target
        self.allowed = environment.get('emulator') == '1' and environment.get('hardware') in {'ranchu', 'goldfish'}
        self.stop_event = threading.Event()
        self.thread = None
        self.metadata = dict(owned_emulator_only=self.allowed, launcher_anr_recoveries=0,
                             target_error_seen=False, other_error_seen=False, reason_kind=None)

    def start(self):
        if self.allowed:
            self.thread = threading.Thread(target=self._run, daemon=True)
            self.thread.start()

    def _run(self):
        while not self.stop_event.is_set():
            try:
                kind = focused_error(self.call('shell', 'dumpsys', 'window', 'windows', timeout=8), self.target)
                if kind == 'PIXEL_LAUNCHER':
                    raw = self.call('shell', 'dumpsys', 'activity', 'lastanr', check=False, timeout=8)
                    self.metadata['reason_kind'] = next((name for name, token in (
                        ('INPUT_DISPATCH', 'Input dispatching timed out'), ('BROADCAST', 'Broadcast of Intent'),
                        ('SERVICE', 'executing service')) if token in raw), 'UNKNOWN')
                    self.call('shell', 'am', 'force-stop', LAUNCHER, timeout=8)
                    self.metadata['launcher_anr_recoveries'] += 1
                elif kind == 'TARGET_APP':
                    self.metadata['target_error_seen'] = True
                elif kind == 'OTHER_APP':
                    self.metadata['other_error_seen'] = True
            except Exception as error:
                self.metadata['monitor_error_category'] = type(error).__name__
            self.stop_event.wait(1)

    def stop(self):
        self.stop_event.set()
        if self.thread:
            self.thread.join(timeout=26)
