#!/usr/bin/env python3
"""Verify every ELF LOAD segment in merged native libraries without packaging an APK/AAB."""
import pathlib
import struct
import sys

root = pathlib.Path(sys.argv[1] if len(sys.argv) > 1 else 'app/build/intermediates/merged_native_libs/debug/mergeDebugNativeLibs/out/lib')
files = sorted(root.rglob('*.so'))
if not files:
    sys.exit(f'No native libraries found in {root}')
failed = []
for path in files:
    data = path.read_bytes()
    if data[:4] != b'\x7fELF':
        failed.append(str(path)); continue
    endian = '<' if data[5] == 1 else '>'
    is64 = data[4] == 2
    offset = struct.unpack_from(endian + ('Q' if is64 else 'I'), data, 32 if is64 else 28)[0]
    stride, count = struct.unpack_from(endian + 'HH', data, 54 if is64 else 42)
    aligns = []
    for i in range(count):
        start = offset + i * stride
        if struct.unpack_from(endian + 'I', data, start)[0] == 1:
            aligns.append(struct.unpack_from(endian + ('Q' if is64 else 'I'), data, start + (48 if is64 else 28))[0])
    # Android's 16 KB device requirement applies to arm64 and x86_64.
    ok = bool(aligns) and all(a >= 16384 for a in aligns)
    required = path.parent.name in ('arm64-v8a', 'x86_64')
    print(f'{path.parent.name}/{path.name}: LOAD alignment {aligns} {"PASS" if ok else "FAIL" if required else "32-bit"}')
    if required and not ok: failed.append(str(path))
if failed: sys.exit('Incompatible native libraries: ' + ', '.join(failed))
