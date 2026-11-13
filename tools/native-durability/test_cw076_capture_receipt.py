"""Entirely SYNTHETIC host fixtures, never a physical capture receipt."""
import hashlib
import json
from pathlib import Path
import struct
import tempfile
import unittest
import zlib

from cw076_capture_receipt import MATRIX, SITES, validate

SOURCE = 'a' * 40
RUN = 'synthetic-test-only'


def synthetic_png():
    def chunk(kind, payload):
        return struct.pack('>I', len(payload)) + kind + payload + struct.pack('>I', zlib.crc32(kind + payload) & 0xffffffff)
    return (b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', 8, 8, 8, 6, 0, 0, 0))
            + chunk(b'IDAT', zlib.compress((b'\x00' + b'\xff\x00\x00\xff' * 4 + b'\x00\xff\x00\xff' * 4) * 8)) + chunk(b'IEND', b''))


class SyntheticReceiptTest(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory(prefix='SYNTHETIC-cw076-')
        self.addCleanup(self.temp.cleanup)
        self.root = Path(self.temp.name)
        self.manifest = {'contract': 'cw076-native-style-captures-v1', 'source': SOURCE, 'run': RUN,
                         'model': 'SYNTHETIC-NOT-A-DEVICE', 'sdk': 36, 'synthetic_overlays': True,
                         'repository_modified': False, 'network_opt_in': True, 'claude_style_visa': False,
                         'collection_complete': True, 'expected_final_images': 32, 'collected_final_images': 32,
                         'started_at_utc': '2026-11-04T00:00:00Z', 'finished_at_utc': '2026-11-04T00:01:00Z', 'captures': []}
        data = synthetic_png()
        for site, zoom, theme in sorted(MATRIX):
            lat, lon = SITES[site]
            row = {'site': site, 'zoom': zoom, 'theme': theme, 'latitude': lat, 'longitude': lon,
                   'source': SOURCE, 'collected': True, 'activity_closed': True,
                   'stage': 'captured_requires_claude_review', 'started_at_utc': '2026-11-04T00:00:01Z',
                   'finished_at_utc': '2026-11-04T00:00:02Z', 'synthetic_position_accuracy_m': 20,
                   'synthetic_route_distance_m': 10, 'synthetic_geometry_scale_degrees': 360 / 2 ** zoom * .25}
            for key, suffix in [('image', ''), ('basemap_witness_image', '-basemap-witness')]:
                name = f'{site}-z{zoom}-{theme}{suffix}.png'
                (self.root / name).write_bytes(data)
                row[key] = {'file': name, 'bytes': len(data), 'sha256': hashlib.sha256(data).hexdigest(), 'width_px': 8, 'height_px': 8}
            for index, key in enumerate(('basemap_frame', 'basemap_frame_after', 'frame_before', 'frame_after')):
                row[key] = {'source': 'experience-vector', 'rendered_features': 1,
                            'geographic_layer_ids': ['SYNTHETIC-geography'], 'style_sha256': 'b' * 64,
                            'background': '#ffffff', 'latitude': lat, 'longitude': lon, 'zoom': zoom,
                            'bearing': 0, 'tilt': 0, 'width_px': 8, 'height_px': 8}
                row[key]['pixelcopy_requested_monotonic_ns' if index % 2 == 0 else 'pixelcopy_finished_monotonic_ns'] = index + 1
            for key in ('basemap_native_frame_witness', 'overlay_native_frame_witness'):
                row[key] = {'serial_repaint_handshakes': 2, 'full_frames_before_handshakes': 1, 'full_frames_after_handshakes': 3}
            row['basemap_pixel_witness'] = {'sample_stride_px': 4, 'sampled_pixels': 4, 'opaque_non_background_pixels': 4,
                                          'at_least_two_colors': True, 'no_product_overlays_in_witness': True,
                                          'non_uniform_geographic_content': True}
            for layer in ('route-line', 'measured-line', 'live-position-dot'):
                row[layer + '-rendered-features'] = 1
            self.manifest['captures'].append(row)
        self.write()

    def write(self):
        (self.root / 'manifest.json').write_text(json.dumps(self.manifest))

    def check(self):
        return validate(self.root, SOURCE, RUN)

    def test_synthetic_complete_structure_grants_no_visa_or_origin(self):
        receipt = self.check()
        self.assertTrue(receipt['integrity_complete'])
        self.assertFalse(receipt['claude_style_visa'])
        self.assertFalse(receipt['physical_origin_authenticated'])
        self.assertFalse(receipt['fps_gpu_measured'])

    def test_different_source_and_run_rejected(self):
        for source, run in [('c' * 40, RUN), (SOURCE, 'different-run')]:
            with self.subTest(source=source, run=run), self.assertRaisesRegex(ValueError, 'source/run'):
                validate(self.root, source, run)

    def test_incomplete_and_duplicate_matrix_rejected(self):
        original = list(self.manifest['captures'])
        for rows in (original[:-1], original[:-1] + [original[0]]):
            self.manifest['captures'] = rows
            self.write()
            with self.assertRaises(ValueError):
                self.check()

    def test_altered_png_even_rehashed_rejected(self):
        meta = self.manifest['captures'][0]['image']
        path = self.root / meta['file']
        data = bytearray(path.read_bytes()); data[-5] ^= 1
        path.write_bytes(data)
        with self.assertRaisesRegex(ValueError, 'SHA256'):
            self.check()
        meta['sha256'] = hashlib.sha256(data).hexdigest(); self.write()
        with self.assertRaisesRegex(ValueError, 'CRC'):
            self.check()

    def test_traversal_and_symlink_rejected(self):
        meta = self.manifest['captures'][0]['image']
        name = meta['file']; meta['file'] = '../' + name; self.write()
        with self.assertRaisesRegex(ValueError, 'path'):
            self.check()
        meta['file'] = name; self.write()
        path = self.root / name; target = self.root / 'SYNTHETIC-target.png'
        path.rename(target); path.symlink_to(target.name)
        with self.assertRaisesRegex(ValueError, 'symlink'):
            self.check()

    def test_camera_style_and_native_frame_rejections(self):
        row = self.manifest['captures'][0]
        for container, key, bad in [(row['frame_after'], 'latitude', 0),
                                    (row['frame_after'], 'style_sha256', 'c' * 64),
                                    (row['overlay_native_frame_witness'], 'full_frames_after_handshakes', 2)]:
            original = container[key]; container[key] = bad; self.write()
            with self.assertRaises(ValueError):
                self.check()
            container[key] = original


if __name__ == '__main__':
    unittest.main()
