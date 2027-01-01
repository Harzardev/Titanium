import hashlib, lzma, os, sys

VERSION = '150.0.7871.287'
CODE = {'windows': ['libcef.dll', 'chrome_elf.dll', 'libGLESv2.dll', 'libEGL.dll'], 'linux': ['libcef.so', 'libGLESv2.so', 'libEGL.so']}
PROGRAM = {'windows': 'titanium-discord.exe', 'linux': 'titanium-discord'}
DATA = ['icudtl.dat', 'resources.pak', 'chrome_100_percent.pak', 'v8_context_snapshot.bin', 'locales/en-US.pak', 'LICENSE.txt']
MEMORY = 64 << 20

system, source, target = sys.argv[1:4]
only_data = '--data' in sys.argv
os.makedirs(target, exist_ok=True)
rows = []
for group, names in (('code', CODE[system]), ('data', [PROGRAM[system]] + DATA)):
    parts = []
    for name in names:
        with open(os.path.join(source, name), 'rb') as file:
            content = file.read()
        rows.append(f'{group} {len(content)} {hashlib.sha256(content).hexdigest()} {name}')
        parts.append(content)
    if group == 'code' and only_data:
        continue
    code = group == 'code'
    filters = [{'id': lzma.FILTER_X86}] if code else []
    filters.append({'id': lzma.FILTER_LZMA2, 'dict_size': MEMORY, 'lc': 4 if code else 3, 'lp': 0, 'pb': 0, 'mode': lzma.MODE_NORMAL, 'nice_len': 273, 'mf': lzma.MF_BT4, 'depth': 1000 if code else 0})
    packed = lzma.compress(b''.join(parts), format=lzma.FORMAT_RAW, filters=filters)
    with open(os.path.join(target, group), 'wb') as file:
        file.write(packed)
    print(system, group, sum(map(len, parts)), len(packed))
mark = hashlib.sha256('\n'.join(rows).encode()).hexdigest()[:8]
with open(os.path.join(target, 'list'), 'w', newline='\n') as file:
    file.write(f'{VERSION}-{mark}\n' + '\n'.join(rows) + '\n')
