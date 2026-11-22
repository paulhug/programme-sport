#!/usr/bin/env python3
"""D60 UI steps on an already-open map in Root's verified synthetic AVD.

Root's runner owns device/fixture/APK provenance. No installation, launch, GPS grant,
reset, save or saved-route deletion. Times include ADB/UIAutomator/network overhead;
these are not S21+ performance measurements. Photo pixels need a separate review.
"""
import argparse
import json
from pathlib import Path
import re
import subprocess
import time
import xml.etree.ElementTree as ET

from external_ui import focused_error


class Incomplete(RuntimeError):
    pass


def bounds(node):
    match = re.fullmatch(r'\[(\d+),(\d+)\]\[(\d+),(\d+)\]', node.get('bounds', ''))
    if not match:
        raise Incomplete('UI element has no usable bounds')
    left, top, right, bottom = map(int, match.groups())
    if right <= left or bottom <= top:
        raise Incomplete('UI element is not visible')
    return left, top, right, bottom


def labels(node):
    return list(dict.fromkeys(value.strip() for child in node.iter('node')
        for value in (child.get('text', ''), child.get('content-desc', '')) if value.strip()))


def parse_ui(raw):
    start = raw.find('<hierarchy')
    if start < 0:
        raise Incomplete('UIAutomator did not return a hierarchy')
    try:
        return ET.fromstring(raw[start:])
    except ET.ParseError as error:
        raise Incomplete('UI hierarchy is incomplete') from error


def search_rows(tree, package):
    """Use the list's real hierarchy, not text matches in a field or behind the overlay."""
    fields = [n for n in tree.iter('node') if n.get('package') == package and n.get('class', '').endswith('EditText') and n.get('focused') == 'true']
    if len(fields) != 1:
        raise Incomplete('Search field cannot be identified unambiguously')
    field_bottom = bounds(fields[0])[3]
    candidates = []
    for container in tree.iter('node'):
        if container.get('package') != package or container.get('clickable') == 'true':
            continue
        try:
            box = bounds(container)
        except Incomplete:
            continue
        if box[1] < field_bottom - 2:
            continue
        rows = [n for n in container if n.get('package') == package and n.get('clickable') == 'true'
            and n.get('class', '') not in ('android.widget.EditText', 'android.widget.Button', 'android.widget.ImageButton')
            and any(c.get('text', '').strip() for c in n.iter('node'))]
        if rows:
            candidates.append((container, rows, (box[2] - box[0]) * (box[3] - box[1])))
    if not candidates:
        raise Incomplete('Search result list is not exposed by this UI hierarchy')
    container, rows, _ = min(candidates, key=lambda item: (-len(item[1]), item[2]))
    if container.get('scrollable') == 'true':
        raise Incomplete('Only part of the result list is visible; cannot prove the five-result limit')
    return sorted(rows, key=lambda n: bounds(n)[1])


class Ui:
    def __init__(self, call, package):
        self.call, self.package = call, package

    def dump(self):
        remote = '/sdcard/d60-itinerary-ui.xml'
        self.call('shell', 'uiautomator', 'dump', remote, timeout=20)
        return parse_ui(self.call('shell', 'cat', remote, timeout=10))

    def find(self, tree, label, *, prefix=False):
        hits = []
        for node in tree.iter('node'):
            if node.get('package') != self.package or node.get('enabled') == 'false':
                continue
            own = (node.get('text', ''), node.get('content-desc', ''))
            if not any(value.startswith(label) if prefix else value == label for value in own):
                continue
            try:
                box = bounds(node)
            except Incomplete:
                continue
            hits.append(((box[2]-box[0]) * (box[3]-box[1]), node))
        if not hits:
            return None
        return min(hits, key=lambda pair: pair[0])[1]

    def wait(self, predicate, seconds=35):
        end = time.monotonic() + seconds
        while True:
            tree = self.dump()
            value = predicate(tree)
            if value is not None and value is not False:
                return value
            if time.monotonic() >= end:
                raise Incomplete('Expected UI step did not appear (network or UI state unknown)')
            time.sleep(.2)

    def tap_node(self, node):
        left, top, right, bottom = bounds(node)
        self.call('shell', 'input', 'tap', str((left+right)//2), str((top+bottom)//2))

    def scroll(self, direction):
        panes = []
        for node in self.dump().iter('node'):
            if node.get('package') == self.package and node.get('scrollable') == 'true':
                box = bounds(node)
                panes.append(((box[2]-box[0])*(box[3]-box[1]), box))
        if not panes:
            return False
        _, (left, top, right, bottom) = min(panes)
        start, end = (bottom-24, top+24) if direction == 'down' else (top+24, bottom-24)
        self.call('shell', 'input', 'swipe', str((left+right)//2), str(start), str((left+right)//2), str(end), '350')
        return True

    def tap(self, label, *, prefix=False, scroll=None):
        for _ in range(4):
            node = self.find(self.dump(), label, prefix=prefix)
            if node is not None:
                self.tap_node(node)
                return
            if scroll is None or not self.scroll(scroll):
                break
        raise Incomplete('Expected visible control is missing: ' + label)

    def field_empty(self, tree, label):
        for node in tree.iter('node'):
            if node.get('package') != self.package or not node.get('class', '').endswith('EditText'):
                continue
            if not any(label in text.splitlines() for text in labels(node)):
                continue
            texts = [line.strip() for child in node.iter('node') for line in child.get('text', '').splitlines() if line.strip() != label]
            return not any(texts)
        return None

    def address(self, field, name, *, inspect_results=False):
        self.tap(field, scroll='up')
        edit = self.wait(lambda tree: next((n for n in tree.iter('node')
            if n.get('package') == self.package and n.get('class', '').endswith('EditText') and n.get('focused') == 'true'), None))
        self.tap_node(edit)
        self.call('shell', 'input', 'keycombination', '113', '29')  # Ctrl+A, API34/35 AVD
        self.call('shell', 'input', 'keyevent', '67')
        self.call('shell', 'input', 'text', name)  # Fixed ASCII commune names only.
        # Closing the IME gives the five actual results enough room. Never proceed if Back closed the search too.
        self.call('shell', 'input', 'keyevent', '4')
        tree = self.wait(lambda t: t if any(name in value for n in t.iter('node') if n.get('clickable') == 'true'
            and not n.get('class', '').endswith('EditText') for value in labels(n)) else None)
        rows = search_rows(tree, self.package)
        names = [labels(row)[0].splitlines()[0].strip() for row in rows]
        normalized = [value.casefold() for value in names]
        if inspect_results and (len(rows) > 5 or normalized.count(name.casefold()) != 1 or normalized[0] != name.casefold()):
            raise Incomplete('Commune is duplicated, not first, or more than five results are exposed')
        chosen = [row for row in rows if labels(row)[0].splitlines()[0].strip().casefold() == name.casefold()]
        if len(chosen) != 1:
            raise Incomplete('The requested commune cannot be selected unambiguously')
        self.tap_node(chosen[0])
        admission = None
        for _ in range(4):
            tree = self.dump()
            admission = next((label for label in ('Confirmer ce point', 'Placer le point sur la carte') if self.find(tree, label) is not None), None)
            if admission is not None or not self.scroll('down'):
                break
        if admission == 'Confirmer ce point':
            self.tap('Confirmer ce point')
        elif admission == 'Placer le point sur la carte':
            self.tap('Placer le point sur la carte')
            # Deliberate synthetic manual point: never silently admit a commune centroid as an exact address.
            self.tap('Carte Outdoor.', prefix=True)
            self.tap('Confirmer')
        else:
            raise Incomplete('Place-admission step is unknown; no point was fabricated')
        return names


def drive(call, output, package):
    output = Path(output)
    output.mkdir(parents=True, exist_ok=True)
    if any((output / name).exists() for name in ('result.json', 'photo.png')):
        raise ValueError('Use a fresh output directory')
    result = dict(complete=False, level='synthetic AVD UIAutomator', s21_performance=False,
        timing_scope='ADB + UIAutomator + UI + network overhead', photo_visual_review='PENDING')
    ui = Ui(call, package)
    driver_started = time.monotonic()
    try:
        if focused_error(call('shell', 'dumpsys', 'window', 'windows'), package):
            raise Incomplete('An Android error window is focused; no recovery attempted')
        tree = ui.dump()
        if ui.find(tree, 'Départ') is None:
            ui.tap('Tracer un parcours')
        ui.tap('À pied', scroll='down')
        itinerary_started = time.monotonic()
        result['guillestre_results'] = ui.address('Départ', 'Guillestre', inspect_results=True)
        ui.address('Arrivée', 'Ceillac')
        metric = re.compile(r'^\d+(?:[.,]\d+)?\s*km\s*·.+·.+$')
        ui.scroll('down')
        result['result_text'] = ui.wait(lambda t: next((value for n in t.iter('node') if n.get('package') == package
            for value in (n.get('text', ''),) if metric.fullmatch(value.replace('\u00a0', ' '))), None), seconds=90)
        result['itinerary_automated_elapsed_ms'] = round((time.monotonic()-itinerary_started)*1000)
        tree = ui.dump()
        if any('Tracé partiel' in value or 'Tracé précédent' in value for n in tree.iter('node') for value in labels(n)):
            raise Incomplete('The visible result is partial or belongs to a previous itinerary')
        deleting = time.monotonic()
        ui.tap('Effacer arrivée', scroll='up')
        def cleared(tree):
            if ui.find(tree, 'Supprimer ce parcours enregistré ?') is not None:
                raise Incomplete('A saved-route confirmation appeared; it was not accepted')
            return ui.field_empty(tree, 'Arrivée') is True
        ui.wait(cleared)
        result['unsaved_delete_actions'] = 1
        result['delete_automated_elapsed_ms'] = round((time.monotonic()-deleting)*1000)
        ui.tap('Couches de la carte', prefix=True)
        ui.tap('Photos IGN')
        call('shell', 'input', 'keyevent', '4')
        ui.wait(lambda t: ui.find(t, 'Couches de la carte : Photos IGN', prefix=True))
        call('shell', 'screencap', '-p', '/sdcard/d60-photo.png')
        call('pull', '/sdcard/d60-photo.png', str(output/'photo.png'))
        if not (output/'photo.png').read_bytes().startswith(b'\x89PNG\r\n\x1a\n'):
            raise Incomplete('Photo capture is not a PNG image')
        result.update(complete=True, photo_capture='photo.png')
    except (Incomplete, subprocess.SubprocessError, OSError) as error:
        result.update(status='INCOMPLETE', reason=str(error)[:240])
    result['driver_elapsed_ms'] = round((time.monotonic()-driver_started)*1000)
    (output/'result.json').write_text(json.dumps(result, ensure_ascii=False, indent=2)+'\n')
    return result


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--serial', required=True)
    parser.add_argument('--package', required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--adb', default='adb')
    parser.add_argument('--server-port', type=int, default=5037)
    args = parser.parse_args()
    if not re.fullmatch(r'emulator-\d+', args.serial):
        parser.error('Only an explicitly selected synthetic emulator is supported')
    adb = [args.adb, '-P', str(args.server_port), '-s', args.serial]
    def call(*command, timeout=30):
        return subprocess.run([*adb, *command], capture_output=True, text=True, check=True, timeout=timeout).stdout
    result = drive(call, args.output, args.package)
    print(json.dumps(result, ensure_ascii=False))
    return 0 if result['complete'] else 2


if __name__ == '__main__':
    raise SystemExit(main())
