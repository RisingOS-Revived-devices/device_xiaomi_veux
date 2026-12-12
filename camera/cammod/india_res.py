#!/usr/bin/env python3
"""Copies the India filter resources from the 5.3 camera into the decoded 6.2 camera (run with python3 -I).

Usage: india_res.py <apktool-decoded 5.3 camera> <apktool-decoded 6.2 camera>

6.2 still defines the India beauty filters (V0/z BI_SUNNY, BI_PINK, BI_STRONG, BI_M_TEA)
but ships none of their LUTs, thumbnails or names; 5.3 (marble OS3.0.4.0, vendor
miuicamera-cupid 2bb171f) has them all. Its beauty_india_dusk.png is byte-identical to 6.2's
lut_beauty_india_dusk.png, so these are the same Xiaomi assets under 6.2's LUT names.
CamMod.indiaFilters() looks everything up by name and skips a filter whose resource is missing.
"""
import os
import re
import shutil
import sys

SRC, DST = sys.argv[1:3]

# 5.3 LUT -> the name V0/z gives it in 6.2 (loaded with getIdentifier(name, "raw")).
LUTS = {f'beauty_india_{n}': f'lut_beauty_india_{n}' for n in ('sunny', 'pink', 'strong', 'tea')}
ICONS = [f'portrait_india_effect_image_{n}' for n in ('sunny', 'pink', 'strong', 'm_tea')]
# 5.3 string -> CamMod name (6.2 obfuscates its own resource names, so no clash either way).
STRINGS = {
    'portait_effect_entry_nature': 'cammod_india_nature',
    'portrait_india_effect_entry_sunny': 'cammod_india_sunny',
    'portrait_india_effect_entry_pink': 'cammod_india_pink',
    'portrait_india_effect_entry_strong': 'cammod_india_strong',
    'portait_effect_entry_tea': 'cammod_india_tea',
}


def copy(src, dst):
    if os.path.exists(dst):
        sys.exit(f'{dst} already exists')
    shutil.copyfile(src, dst)
    print('added', os.path.relpath(dst, DST))


for old, new in LUTS.items():
    copy(os.path.join(SRC, 'res/raw', old + '.png'), os.path.join(DST, 'res/raw', new + '.png'))

for d in sorted(os.listdir(os.path.join(SRC, 'res'))):
    if not d.startswith('drawable'):
        continue
    for icon in ICONS:
        src = os.path.join(SRC, 'res', d, icon + '.webp')
        if os.path.exists(src) and os.path.isdir(os.path.join(DST, 'res', d)):
            copy(src, os.path.join(DST, 'res', d, icon + '.webp'))

# Every 6.2 locale that 5.3 translates; the default values/ must get all names.
for d in sorted(os.listdir(os.path.join(DST, 'res'))):
    dst = os.path.join(DST, 'res', d, 'strings.xml')
    src = os.path.join(SRC, 'res', d, 'strings.xml')
    if not (d.startswith('values') and os.path.exists(dst) and os.path.exists(src)):
        continue
    text = open(src, encoding='utf-8').read()
    lines = []
    for old, new in STRINGS.items():
        m = re.search(rf'^    <string name="{old}">(.*)</string>$', text, re.M)
        if m:
            lines.append(f'    <string name="{new}">{m.group(1)}</string>\n')
        elif d == 'values':
            sys.exit(f'{old} missing from the default strings')
    if not lines:
        continue
    out = open(dst, encoding='utf-8').read()
    if 'cammod_india_' in out or out.count('</resources>') != 1:
        sys.exit(f'{dst}: unexpected content')
    open(dst, 'w', encoding='utf-8').write(out.replace('</resources>', ''.join(lines) + '</resources>'))
    print(f'added {len(lines)} strings to', os.path.relpath(dst, DST))
