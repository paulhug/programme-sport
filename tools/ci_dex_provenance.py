"""Read Preview BuildConfig static constants, not arbitrary matching DEX strings.

Subset of the official DEX format: https://source.android.com/docs/core/runtime/dex-format
Unminified Preview only. Unsupported encodings fail closed; no DEX is executed.
"""
import struct
import zipfile

DESCRIPTOR = 'Lcom/programmesport/adaptive/BuildConfig;'


def constants(data):
    if len(data) < 112 or data[:4] != b'dex\n' or data[4:8] not in (b'035\0', b'037\0', b'038\0', b'039\0', b'040\0'):
        raise ValueError('Supported standard DEX required')
    if struct.unpack_from('<I', data, 40)[0] != 0x12345678:
        raise ValueError('Little-endian DEX required')
    def uint(offset):
        return struct.unpack_from('<I', data, offset)[0]
    def table(header, width):
        count, offset = uint(header), uint(header + 4)
        if count > 1_000_000 or offset + count * width > len(data):
            raise ValueError('DEX table outside file')
        return count, offset
    def uleb(offset):
        value = 0
        for n in range(5):
            byte = data[offset]; offset += 1
            value |= (byte & 127) << (7 * n)
            if not byte & 128:
                return value, offset
        raise ValueError('Invalid ULEB128')
    strings_count, strings_offset = table(56, 4)
    types_count, types_offset = table(64, 4)
    fields_count, fields_offset = table(80, 8)
    classes_count, classes_offset = table(96, 32)
    def string(index):
        if not 0 <= index < strings_count:
            raise ValueError('Invalid string index')
        offset = uint(strings_offset + index * 4)
        _, offset = uleb(offset)
        return data[offset:data.index(b'\0', offset)].decode('utf-8', errors='replace')
    def descriptor(index):
        if not 0 <= index < types_count:
            raise ValueError('Invalid type index')
        return string(uint(types_offset + index * 4))
    found = []
    for n in range(classes_count):
        offset = classes_offset + n * 32
        if descriptor(uint(offset)) != DESCRIPTOR:
            continue
        class_index = uint(offset)
        fields_at, values_at = uint(offset + 24), uint(offset + 28)
        if not fields_at or not values_at:
            raise ValueError('BuildConfig static values absent')
        static_count, fields_at = uleb(fields_at)
        for _ in range(3):
            _, fields_at = uleb(fields_at)
        if static_count > fields_count:
            raise ValueError('Invalid static field count')
        names, index = [], 0
        for _ in range(static_count):
            delta, fields_at = uleb(fields_at)
            _, fields_at = uleb(fields_at)
            index += delta
            if index >= fields_count:
                raise ValueError('Invalid field index')
            owner, _, name = struct.unpack_from('<HHI', data, fields_offset + index * 8)
            if owner != class_index:
                raise ValueError('Static field owner differs')
            names.append(string(name))
        count, values_at = uleb(values_at)
        if count > len(names) or len(set(names)) != len(names):
            raise ValueError('Invalid static value count')
        result = {}
        for name in names[:count]:
            header = data[values_at]; values_at += 1
            kind, arg = header & 31, header >> 5
            if kind in (0x1e, 0x1f):
                if (kind == 0x1e and arg != 0) or (kind == 0x1f and arg > 1):
                    raise ValueError('Invalid null/boolean')
                value = None if kind == 0x1e else bool(arg)
            elif kind in (0x04, 0x17) and arg <= 3:
                size = arg + 1
                raw = data[values_at:values_at + size]; values_at += size
                if len(raw) != size:
                    raise ValueError('Truncated value')
                value = int.from_bytes(raw, 'little', signed=kind == 0x04)
                if kind == 0x17:
                    value = string(value)
            else:
                raise ValueError('Unsupported BuildConfig value')
            result[name] = value
        found.append(result)
    if len(found) > 1:
        raise ValueError('Duplicate BuildConfig class')
    return found[0] if found else None


def verify_apk(apk, expected):
    found = []
    with zipfile.ZipFile(apk) as archive:
        seen = set()
        for info in archive.infolist():
            if info.filename in seen:
                raise ValueError('Duplicate APK member')
            seen.add(info.filename)
            if info.filename.startswith('classes') and info.filename.endswith('.dex') and '/' not in info.filename:
                if info.file_size > 256_000_000:
                    raise ValueError('DEX too large')
                values = constants(archive.read(info))
                if values is not None:
                    found.append(values)
    if len(found) != 1 or any(found[0].get(k) != value for k, value in expected.items()):
        raise ValueError('APK BuildConfig revision/run/version differs')
    return expected
