import sys
from classes import *
KEEP=range(45300,46200)
def slim(src,dst,quiet=False):
    enc,r,al=read(src); out=[]; gone=0; credits=0; n=0
    for i,b in r:
        t=text(b); g=group(i,b); drop=False
        if b'About credits' in t[:3000] or b'<title>Credits' in t[:3000] or b'main-frame-error' in t: credits+=len(b)
        elif i in KEEP: pass
        elif g in ('pages','sound','font'): drop=True
        elif g in ('rest-packed','svg') and len(b)>300: drop=True
        elif g=='picture' and len(b)>3000: drop=True
        if drop: gone+=len(b); n+=1; b=b''
        out.append((i,b))
    write(dst,enc,out,al)
    if not quiet: print(src[-60:],'removed',n,round(gone/1e6,2),'MB, kept',round(sum(len(b) for i,b in out)/1e6,2),'credits/error page',credits)
if __name__=='__main__': slim(sys.argv[1],sys.argv[2])
