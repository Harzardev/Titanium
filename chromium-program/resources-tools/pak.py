import struct,gzip,sys
def read(p):
    d=open(p,'rb').read(); v,enc=struct.unpack('<IB',d[:5]); assert v==5
    n,a=struct.unpack('<HH',d[8:12]); e=[struct.unpack('<HI',d[12+6*i:18+6*i]) for i in range(n+1)]
    al=[struct.unpack('<HH',d[12+6*(n+1)+4*i:16+6*(n+1)+4*i]) for i in range(a)]
    return enc,[(e[i][0],d[e[i][1]:e[i+1][1]]) for i in range(n)],al
def write(p,enc,r,al):
    o=12+6*(len(r)+1)+4*len(al); h=struct.pack('<IBBBBHH',5,enc,0,0,0,len(r),len(al)); t=b''
    for i,b in r: t+=struct.pack('<HI',i,o); o+=len(b)
    t+=struct.pack('<HI',0,o)
    for x in al: t+=struct.pack('<HH',*x)
    open(p,'wb').write(h+t+b''.join(b for i,b in r))
def kind(b):
    if b[:4]==b'fLaC': return 'flac'
    if b[:4]==b'\x89PNG': return 'png'
    if b[:2]==b'\x1f\x8b': return 'gzip'
    if b[:2]==b'\x1e\x9b': return 'brotli'
    if b[:4]==b'RIFF': return 'webp' if b[8:12]==b'WEBP' else 'wav'
    if b[:4]==b'wOF2': return 'woff2'
    if b[:4]==b'%PDF': return 'pdf'
    if b[:3]==b'ID3' or b[:2]==b'\xff\xfb': return 'mp3'
    if not b: return 'empty'
    return 'text' if all(c>8 for c in b[:200]) else 'binary'
