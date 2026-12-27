import struct,zlib,sys,glob,re
from collections import Counter
def nbt(b):
    p=0
    def r(t):
        nonlocal p
        if t==1: p+=1; return b[p-1]
        if t in(2,3,4,5,6):
            f,n={2:('>h',2),3:('>i',4),4:('>Q',8),5:('>f',4),6:('>d',8)}[t]; v=struct.unpack_from(f,b,p)[0]; p+=n; return v
        if t in(7,11,12):
            n=struct.unpack_from('>i',b,p)[0]; p+=4; f={7:'b',11:'i',12:'Q'}[t]; v=struct.unpack_from(f'>{n}{f}',b,p); p+=struct.calcsize(f'>{n}{f}'); return v
        if t==8: n=struct.unpack_from('>H',b,p)[0]; p+=2; v=b[p:p+n].decode('utf8','replace'); p+=n; return v
        if t==9: tt=b[p]; n=struct.unpack_from('>i',b,p+1)[0]; p+=5; return [r(tt) for _ in range(n)]
        d={}
        while True:
            tt=b[p]; p+=1
            if not tt: return d
            k=r(8); d[k]=r(tt)
    p=3+struct.unpack_from('>H',b,1)[0]; return r(10)
def chunks(f):
    b=open(f,'rb').read()
    for i in range(1024):
        o=int.from_bytes(b[i*4:i*4+3],'big')*4096
        if o:
            n=int.from_bytes(b[o:o+4],'big'); c=b[o+4]
            try: yield nbt(zlib.decompress(b[o+5:o+4+n]) if c==2 else b[o+5:o+4+n])
            except Exception as e: print('bad',i,c,e)
if __name__=='__main__':
    tot=Counter(); st=Counter(); starts=Counter(); ys={}
    for f in glob.glob(sys.argv[1]+'/*.mca'):
        for c in chunks(f):
            tot[c.get('Status')]+=1; S=c.get('structures',{}).get('starts',{})
            for k,v in S.items():
                if 'qian2' in k: starts[(k,c['xPos'],c['zPos'])]+=1; print(k,c['xPos'],c['zPos'],c.get('Status'),v.get('Children',[{}])[0].get('BB'))
            for s in c['sections']:
                pal=[(q if isinstance(q,str) else q.get('Name') or q.get('id') or str(q)) for q in s.get('block_states',{}).get('palette',[])] if s.get('block_states') else []
                if s['Y']>=10 and set(pal)-{'minecraft:air'}: ys.setdefault((c['xPos'],c['zPos']),[]).append((s['Y'],len(pal)))
    print(tot); print('chunks with blocks above y160:',len(ys),list(ys.items())[:6])
