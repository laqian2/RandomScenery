import nbtlib,numpy as np,glob,os
def load(p):
    n=nbtlib.load(p); r=n.get('',n)
    out=[]
    for name,R in r['Regions'].items():
        s=[int(R['Size'][k]) for k in 'xyz']; a=[abs(v) for v in s]
        pal=[(str(q['Name']),{k:str(v) for k,v in q.get('Properties',{}).items()}) for q in R['BlockStatePalette']]
        bits=max(2,(len(pal)-1).bit_length()); L=[int(v)&(2**64-1) for v in R['BlockStates']]
        N=a[0]*a[1]*a[2]; big=0
        arr=np.zeros(N,int); m=(1<<bits)-1
        for i in range(N):
            b=i*bits; j=b>>6; o=b&63; v=L[j]>>o
            if o+bits>64: v|=L[j+1]<<(64-o)
            arr[i]=v&m
        out.append((pal,arr.reshape(a[1],a[2],a[0]),len(R.get('Entities',[])),len(R.get('TileEntities',[]))))
    assert len(out)==1; return out[0]
if __name__=='__main__':
    from collections import Counter
    for p in sorted(glob.glob('isl/*.litematic')):
        pal,a,e,t=load(p); c=Counter(a.ravel().tolist())
        print(os.path.basename(p),a.shape,e,t,' '.join(f"{pal[i][0][10:]}{'' if not pal[i][1] else '*'}:{n}" for i,n in c.most_common() if 'air' not in pal[i][0]))
