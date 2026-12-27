"""verify.py server : every finished plot block by block against its pieces"""
import sys,glob,os,gzip
from collections import Counter
from rd import chunks,nbt
from lite import load
D=sys.argv[1]; T=f'{D}/plugins/RandomScenery/themes'
C={}; full=set()
for f in glob.glob(f'{D}/world/dimensions/minecraft/overworld/region/*.mca'):
    for c in chunks(f):
        if c['Status']!='minecraft:full': continue
        full.add((c['xPos'],c['zPos']))
        for s in c['sections']:
            b=s.get('block_states')
            if not b: continue
            Y=s['Y']-256 if s['Y']>127 else s['Y']; C[(c['xPos'],Y,c['zPos'])]=([(q if isinstance(q,str) else q.get('id') or q.get('')).replace('minecraft:','') for q in b['palette']],b.get('data'))
def at(x,y,z):
    t=C.get((x>>4,y>>4,z>>4))
    if not t: return 'air'
    p,d=t
    if not d: return p[0]
    n=max(4,(len(p)-1).bit_length()); per=64//n; i=(y&15)*256+(z&15)*16+(x&15); return p[(d[i//per]>>(i%per*n))&((1<<n)-1)]
S={}
def piece(th,f):
    if (th,f) in S: return S[th,f]
    p=f'{T}/{th}/{f}'
    if not os.path.exists(p):
        import re
        k=re.sub('[^ -~]','',f); p=[q for q in glob.glob(f'{T}/{th}/**/*',recursive=True) if re.sub('[^ -~]','',os.path.relpath(q,f'{T}/{th}'))==k][0]
    if f.endswith('.litematic'):
        import numpy as np
        pal,a,_,_=load(p); l=[(int(x),int(y),int(z),pal[a[y,z,x]][0][10:]) for y,z,x in np.argwhere(a>=0) if not pal[a[y,z,x]][0].endswith('air')]
        m=[min(q[i] for q in l) for i in range(3)]; l=[(x-m[0],y-m[1],z-m[2],n) for x,y,z,n in l]
    else:
        d=nbt(gzip.open(p).read()); l=[(*b['pos'],d['palette'][b['state']]['id'][10:]) for b in d['blocks']]; l=[q for q in l if q[3] not in('air','jigsaw','structure_void')]; m=[min(q[i] for q in l) for i in range(3)]; l=[(x-m[0],y-m[1],z-m[2],n) for x,y,z,n in l]
    S[th,f]=l; return l
import yaml
def soft(n): return n.endswith('_leaves') or n in('snow','vine','cocoa','shelf_mushroom','red_mushroom','brown_mushroom','short_grass','fern','dandelion','poppy','cornflower','dead_bush','pink_petals','lily_pad','sugar_cane','moss_carpet','leaf_litter')
def swaps(g):
    try: return {k:v for k,v in yaml.safe_load(open(f'{T}/sky_islands/places/{g}.yml'))[g].get('swap',{}).items()}
    except Exception: return {}
bad=Counter(); ok=0; half=done=0; ores=Counter(); stone=0
for g in glob.glob(f'{D}/plugins/RandomScenery/grown/*.txt'):
    for line in open(g):
        a=line.strip().split('|'); E={}
        for q in a[4:]:
            f,t,x,y,z=q.split('*'); f,_,gr=f.partition('#'); t,x,y,z=int(t),int(x),int(y),int(z); l=piece(a[0],f); sx=max(b[0] for b in l)+1; sz=max(b[2] for b in l)+1; sw=swaps(gr.split('.')[0]) if gr else {}
            for i,j,k,n in l:
                n=sw.get(n,n); i,k=[(i,k),(sz-1-k,i),(sx-1-i,sz-1-k),(k,sx-1-i)][t]; p=(x+i,y+j,z+k)
                if p in E and soft(n) and not soft(E[p]): continue
                E[p]=n
        exp=[(*p,n) for p,n in E.items()]
        ch={(e[0]>>4,e[2]>>4) for e in exp}
        if not ch&full: continue
        if not ch<=full: half+=1; exp=[e for e in exp if (e[0]>>4,e[2]>>4) in full]
        else: done+=1
        miss=0
        for x,y,z,n in exp:
            w=at(x,y,z)
            if w.endswith('_ore'): ores[w[:-4].replace('deepslate_','')]+=1
            if n in('stone','diorite','andesite','granite') or n.endswith('_ore'): stone+=1; good=w in('stone','diorite','andesite','granite') or w.endswith('_ore')
            else: good=w==n
            if good: ok+=1
            else: bad[n+'>'+w]+=1; miss+=1
        if miss>len(exp)*.02: print('BROKEN',miss,len(exp),line[:120])
print('plots whole',done,'at the frontier',half,'blocks ok',ok,'wrong',sum(bad.values()),bad.most_common(8)); print('ores %',{k:round(v*100/max(1,stone),2) for k,v in ores.items()},stone)

import re
where=Counter(); 
for (cx,Y,cz),(p,d) in C.items():
    for i,n in enumerate(p):
        if n in('yellow_poplar_leaves','cherry_planks','blast_furnace','stripped_acacia_wood','stripped_acacia_log'): where[n]+=1
print('small ones seen in sections',dict(where), 'full chunks',len(full))
