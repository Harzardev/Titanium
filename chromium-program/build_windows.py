import os, subprocess, sys
here = os.path.dirname(os.path.abspath(__file__))
target = sys.argv[1] if len(sys.argv) > 1 else os.path.join(here, 'titanium-discord.exe')
command = [sys.executable, '-m', 'ziglang', 'cc', '-target', 'x86_64-windows-gnu', '-std=gnu17', '-O2', '-s', '-Wall', '-Wno-unused-parameter', '-Wno-parentheses',
           '-DUNICODE', '-D_UNICODE', '-DCEF_API_VERSION=15000', '-Iinclude-root', 'host.c', 'windows.c', 'titanium.rc', 'cef.lib', '-luser32', '-lkernel32',
           '-Wl,--subsystem,windows', '-o', os.path.abspath(target)]
subprocess.run(command, cwd=here, check=True)
print(target, os.path.getsize(target))
