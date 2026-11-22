#!/usr/bin/env python3
"""Read-only CW076 export integrity receipt. Never authenticates a device or grants a visa."""
import argparse
import datetime as dt
import hashlib
import json
import math
from pathlib import Path
import re
import stat
import struct
import sys
import zlib

SITES = {'chamonix': (45.9237, 6.8694), 'calanques': (43.2110, 5.4390),
         'lyon': (45.7640, 4.8357), 'fontainebleau': (48.4047, 2.6987)}
MATRIX = {(s, z, t) for s in SITES for z in (10, 13, 15, 17) for t in ('light', 'dark')}
BUDGET = 192 * 1024 * 1024


def require(condition, message):
    if not condition:
        raise ValueError(message)


def integer(value, minimum=0):
    require(type(value) is int and value >= minimum, 'invalid integer')
    return value


def number(value):
    require(type(value) in (int, float) and math.isfinite(value), 'invalid finite number')
    return value


def digest(value):
    require(isinstance(value, str) and re.fullmatch('[0-9a-f]{64}', value), 'invalid SHA256')
    return value


def utc(value):
    require(isinstance(value, str) and value.endswith('Z'), 'UTC timestamp required')
    return dt.datetime.fromisoformat(value[:-1] + '+00:00')


def unique_object(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, 'duplicate JSON key')
        result[key] = value
    return result


def regular(path):
    # Reject a symlink anywhere, including the supplied directory's ancestors.
    for part in (path, *path.parents):
        require(not part.is_symlink(), 'symlink refused')
    require(stat.S_ISREG(path.lstat().st_mode), 'regular file required')
    return path.stat().st_size


def png_dimensions(data):
    """Validate chunks/CRC and bounded complete zlib scanlines (Android PNG, non-interlaced)."""
    require(data[:8] == b'\x89PNG\r\n\x1a\n', 'PNG signature')
    offset, chunks, compressed, ended = 8, [], bytearray(), False
    width = height = depth = color = None
    while offset < len(data):
        require(offset + 12 <= len(data), 'truncated PNG chunk')
        length, kind = struct.unpack('>I4s', data[offset:offset + 8])
        require(length <= BUDGET and offset + 12 + length <= len(data), 'PNG chunk size')
        payload = data[offset + 8:offset + 8 + length]
        crc = struct.unpack('>I', data[offset + 8 + length:offset + 12 + length])[0]
        require(zlib.crc32(kind + payload) & 0xffffffff == crc, 'PNG CRC')
        require(not ended and re.fullmatch(b'[A-Za-z]{4}', kind), 'PNG chunk order/type')
        if not chunks:
            require(kind == b'IHDR' and length == 13, 'PNG IHDR required first')
        if kind == b'IHDR':
            require(not chunks, 'duplicate IHDR')
            width, height, depth, color, compression, filtering, interlace = struct.unpack('>IIBBBBB', payload)
            require(0 < width <= 16384 and 0 < height <= 16384, 'PNG dimensions bounded')
            require((color, depth) in {(0, 1), (0, 2), (0, 4), (0, 8), (0, 16),
                    (2, 8), (2, 16), (3, 1), (3, 2), (3, 4), (3, 8), (4, 8), (4, 16), (6, 8), (6, 16)}, 'PNG color/depth')
            require(compression == filtering == interlace == 0, 'unsupported PNG method/interlace')
        elif kind == b'IDAT':
            require(not (b'IDAT' in chunks and chunks[-1] != b'IDAT'), 'non-contiguous IDAT')
            compressed.extend(payload)
        elif kind == b'IEND':
            require(length == 0 and b'IDAT' in chunks, 'PNG IEND')
            ended = True
        elif kind == b'PLTE':
            require(b'PLTE' not in chunks and b'IDAT' not in chunks and 0 < length <= 768 and length % 3 == 0, 'PNG palette')
        else:
            require(kind[0] & 32, 'unknown critical PNG chunk')
        chunks.append(kind)
        offset += length + 12
    require(ended and (color != 3 or b'PLTE' in chunks), 'incomplete PNG')
    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[color]
    stride = (width * channels * depth + 7) // 8 + 1
    expected = stride * height
    require(expected <= BUDGET, 'decoded PNG budget')
    decoder = zlib.decompressobj()
    raw = decoder.decompress(compressed, expected + 1)
    require(len(raw) == expected and decoder.eof and not decoder.unused_data and not decoder.unconsumed_tail,
            'PNG decompressed stream length/end')
    require(all(raw[y * stride] <= 4 for y in range(height)), 'PNG row filter')
    return width, height


def validate(directory, source, run):
    require(re.fullmatch('[0-9a-f]{40}', source), 'expected source must be SHA40')
    require(re.fullmatch('[a-z0-9][a-z0-9-]{7,39}', run), 'invalid expected run')
    root = Path(directory).absolute()
    manifest_path = root / 'manifest.json'
    require(regular(manifest_path) <= 2 * 1024 * 1024, 'manifest budget')
    manifest_bytes = manifest_path.read_bytes()
    m = json.loads(manifest_bytes, object_pairs_hook=unique_object)
    require(m['contract'] == 'cw076-native-style-captures-v1', 'contract mismatch')
    require(m['source'] == source and m['run'] == run, 'source/run mismatch')
    for key, expected in {'synthetic_overlays': True, 'repository_modified': False, 'network_opt_in': True,
                          'claude_style_visa': False, 'collection_complete': True}.items():
        require(m[key] is expected, key + ' mismatch')
    require(integer(m['expected_final_images']) == integer(m['collected_final_images']) == 32, 'incomplete collection')
    require(isinstance(m['model'], str) and bool(m['model'].strip()), 'model missing')
    integer(m['sdk'], 1)
    start, finish = utc(m['started_at_utc']), utc(m['finished_at_utc'])
    require(start <= finish, 'run time reversed')
    rows = m['captures']
    require(isinstance(rows, list) and len(rows) == 32, 'matrix must contain 32 rows')
    seen, files, total = set(), {'manifest.json'}, len(manifest_bytes)

    def image(meta, filename):
        nonlocal total
        require(meta['file'] == filename and '/' not in filename and '\\' not in filename, 'image path mismatch/traversal')
        require(filename not in files, 'duplicate image file')
        files.add(filename)
        path = root / filename
        size = regular(path)
        require(size == integer(meta['bytes'], 1) and size <= BUDGET - total, 'image size/budget')
        total += size
        data = path.read_bytes()
        require(hashlib.sha256(data).hexdigest() == digest(meta['sha256']), 'image SHA256 mismatch')
        dims = png_dimensions(data)
        require(dims == (integer(meta['width_px'], 1), integer(meta['height_px'], 1)), 'PNG dimensions mismatch')
        return dims

    def frame(f, lat, lon, zoom):
        require(f['source'] == 'experience-vector' and integer(f['rendered_features'], 1) > 0, 'geographic source/features missing')
        ids = f['geographic_layer_ids']
        require(isinstance(ids, list) and ids and all(isinstance(x, str) and x for x in ids)
                and len(set(ids)) == len(ids), 'geographic layers invalid')
        require(not set(ids) & {'route-line', 'measured-line', 'live-position-dot'}, 'product layer in geographic witness')
        digest(f['style_sha256'])
        require(isinstance(f['background'], str) and f['background'], 'background missing')
        for key, target, tolerance in [('latitude', lat, .00001), ('longitude', lon, .00001),
                                       ('zoom', zoom, .01), ('bearing', 0, .01), ('tilt', 0, .01)]:
            require(abs(number(f[key]) - target) < tolerance, 'camera mismatch: ' + key)
        return integer(f['width_px'], 1), integer(f['height_px'], 1)

    for row in rows:
        key = (row['site'], integer(row['zoom']), row['theme'])
        require(key in MATRIX and key not in seen, 'unexpected/duplicate matrix cell')
        seen.add(key)
        site, zoom, theme = key
        lat, lon = SITES[site]
        require(row['source'] == source and row['collected'] is True and row['activity_closed'] is True
                and row['stage'] == 'captured_requires_claude_review' and 'failure_class' not in row, 'cell not complete')
        require(row['latitude'] == lat and row['longitude'] == lon, 'site coordinates mismatch')
        require(start <= utc(row['started_at_utc']) <= utc(row['finished_at_utc']) <= finish, 'cell UTC bounds')
        require(row['synthetic_position_accuracy_m'] == 20 and number(row['synthetic_route_distance_m']) > 0,
                'synthetic overlay metadata')
        require(math.isclose(number(row['synthetic_geometry_scale_degrees']), 360 / 2 ** zoom * .25, rel_tol=1e-12), 'synthetic geometry scale')
        name = f'{site}-z{zoom}-{theme}'
        full = image(row['image'], name + '.png')
        small = image(row['basemap_witness_image'], name + '-basemap-witness.png')
        require(small == (min(320, full[0]), int(full[1] * min(320, full[0]) / full[0])), 'basemap thumbnail dimensions')
        for before_key, after_key in [('basemap_frame', 'basemap_frame_after'), ('frame_before', 'frame_after')]:
            before, after = row[before_key], row[after_key]
            require(frame(before, lat, lon, zoom) == frame(after, lat, lon, zoom) == full, 'frame dimensions changed')
            for k in ('style_sha256', 'geographic_layer_ids', 'background'):
                require(before[k] == after[k], 'style/geography changed during PixelCopy')
            require(integer(before['pixelcopy_requested_monotonic_ns'], 1)
                    <= integer(after['pixelcopy_finished_monotonic_ns'], 1), 'PixelCopy time reversed')
        require(row['basemap_frame_after']['pixelcopy_finished_monotonic_ns']
                <= row['frame_before']['pixelcopy_requested_monotonic_ns'], 'overlay precedes basemap')
        for k in ('basemap_native_frame_witness', 'overlay_native_frame_witness'):
            witness = row[k]
            require(integer(witness['serial_repaint_handshakes']) == 2
                    and integer(witness['full_frames_after_handshakes']) >= integer(witness['full_frames_before_handshakes'], 1) + 2,
                    'native frame handshakes missing')
        for layer in ('route-line', 'measured-line', 'live-position-dot'):
            integer(row[layer + '-rendered-features'], 1)
        pixel = row['basemap_pixel_witness']
        samples = ((full[0] + 3) // 4) * ((full[1] + 3) // 4)
        require(pixel['sample_stride_px'] == 4 and pixel['sampled_pixels'] == samples
                and 0 < integer(pixel['opaque_non_background_pixels']) <= samples, 'pixel sample counts')
        for k in ('at_least_two_colors', 'no_product_overlays_in_witness', 'non_uniform_geographic_content'):
            require(pixel[k] is True, 'basemap pixel witness missing')
    require(seen == MATRIX, 'incomplete matrix')
    require({p.name for p in root.iterdir()} == files, 'unexpected/missing export file')
    return {'contract': m['contract'], 'source': source, 'run': run, 'integrity_complete': True,
            'final_images': 32, 'basemap_witness_images': 32, 'bytes': total,
            'manifest_sha256': hashlib.sha256(manifest_bytes).hexdigest(), 'claude_style_visa': False,
            'physical_origin_authenticated': False, 'fps_gpu_measured': False,
            'scope': 'Export structure, PNG integrity and declared native witnesses only; not device admission or aesthetic approval.'}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('directory', help='extracted run directory containing manifest.json (no tar extraction)')
    parser.add_argument('--source', required=True, help='exact admitted pair SHA40, supplied independently')
    parser.add_argument('--run', required=True, help='exact expected run identifier')
    args = parser.parse_args()
    try:
        result = validate(args.directory, args.source, args.run)
    except (ValueError, KeyError, TypeError, OSError, zlib.error, struct.error) as failure:
        print(json.dumps({'integrity_complete': False, 'claude_style_visa': False,
                          'error': str(failure)}), file=sys.stderr)
        return 1
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return 0


if __name__ == '__main__':
    sys.exit(main())
