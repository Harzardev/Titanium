import sys
from pak import *
import brotli
def text(b):
    k=kind(b)
    try:
        if k=='gzip': return gzip.decompress(b)
        if k=='brotli': return brotli.decompress(b[8:])
    except Exception as e: return b
    return b
UI=[b'chrome://',b'chrome-untrusted://',b'//resources/',b'CrLitElement',b'PolymerElement',b'mojo',b'loadTimeData',b'chrome-extension',b'DevTools',b'devtools',b'chrome.send',b'chrome.runtime']
def group(i,b):
    k=kind(b); t=text(b)
    if k=='flac': return 'sound'
    if k in ('png','webp','woff2','pdf','mp3'): return 'picture' if k!='woff2' else 'font'
    if k in ('gzip','brotli'):
        if b'<svg' in t[:3000]: return 'svg'
        if any(u in t for u in UI): return 'pages'
        return 'rest-packed'
    return k
