import numpy as np,json,os,shutil,glob,math,random,gzip,struct,sys
from scipy import ndimage as nd
from collections import Counter
from lite import load
LEG=json.load(open('/tmp/x.json')) if 0 else None
NS='qian2_sky'; OUT='pack'
def isle(n):
    p=glob.glob(f'isl/vanilla_{n:02d}_*.litematic')[0]; pal,a,_,_=load(p)
    d={}
    for y,z,x in np.argwhere(~np.isin(a,[i for i,q in enumerate(pal) if q[0].endswith('air')])):
        nm,pr=pal[a[y,z,x]]
        if nm=='minecraft:diamond_ore': nm='minecraft:stone'
        d[(int(x),int(y),int(z))]=(nm,tuple(sorted(pr.items())))
    return d
R={'north':'east','east':'south','south':'west','west':'north'}
def rotst(b,k):
    n,p=b; p=dict(p)
    for _ in range(k):
        q={}
        for a,v in p.items():
            if a in R: a=R[a]
            elif a=='facing': v=R.get(v,v)
            elif a=='axis': v={'x':'z','z':'x'}.get(v,v)
            q[a]=v
        p=q
    return n,tuple(sorted(p.items()))
def rot(d,k):
    o={}; c={}
    for (x,y,z),b in d.items():
        for _ in range(k): x,z=-z,x
        if b not in c: c[b]=rotst(b,k)
        o[(x,y,z)]=c[b]
    return norm(o)
def norm(d):
    m=np.array(list(d)).min(0); return {(x-int(m[0]),y-int(m[1]),z-int(m[2])):b for (x,y,z),b in d.items()}
def B(n,**p): return ('minecraft:'+n,tuple(sorted(p.items())))
G=B('grass_block',snowy='false')
PAL=dict(
 grass=(G,B('dirt'),'stone',[(B('short_grass'),.22),(B('dandelion'),.02)]),
 flower=(G,B('dirt'),'stone',[(B('short_grass'),.12),(B('cornflower'),.08),(B('poppy'),.07),(B('dandelion'),.07)]),
 fern=(G,B('dirt'),'stone',[(B('fern'),.2),(B('short_grass'),.1)]),
 snow=(B('grass_block',snowy='true'),B('dirt'),'stone',[(B('snow',layers='1'),1.)]),
 peak=(B('snow_block'),B('stone'),'stone',[(B('snow',layers='2'),.5)]),
 dry=(G,B('dirt'),'stone',[(B('short_grass'),.4)]),
 sand=(B('sand'),B('sandstone'),'sandstone',[(B('dead_bush'),.05)]),
 mesa=(B('red_sand'),None,'mesa',[(B('dead_bush'),.05)]),
 cherry=(G,B('dirt'),'stone',[(B('pink_petals',facing='north',flower_amount='4'),.25),(B('short_grass'),.12)]),
 myc=(B('mycelium',snowy='false'),B('dirt'),'stone',[(B('red_mushroom'),.05),(B('brown_mushroom'),.05)]),
 rock=(B('stone'),B('stone'),'stone',[]))
BANDS=['orange_terracotta','terracotta','orange_terracotta','white_terracotta','yellow_terracotta','orange_terracotta','light_gray_terracotta','red_terracotta']
def shard(r,kind,g):
    top,sub,core,pl=PAL[kind]; d={}; n=int(r*1.6)+3
    nz=nd.gaussian_filter(g.normal(size=(2*n+1,2*n+1)),1.3); nz/=nz.std()
    nt=nd.gaussian_filter(g.normal(size=(2*n+1,2*n+1)),2.2); nt/=nt.std()
    sx=g.uniform(.75,1.1); sz=g.uniform(.75,1.1); H=[]
    for i in range(-n,n+1):
        for j in range(-n,n+1):
            q=max(0,math.hypot(i/sx,j/sz)/r+nz[i+n,j+n]*.13)
            if q>=1: continue
            dep=int(round((1-q**1.6)*r*1.35+nz[i+n,j+n]*.6)); t=int(round(nt[i+n,j+n]*.55*(1-q)*min(1,r/4)+(max(0,1-q)*r*.62+nz[i+n,j+n]*.5*(1-q) if kind=='rock' else 0)))
            for y in range(t-max(dep,0)-(t if kind=='rock' else 0),t+1):
                if y==t: b=top
                elif y>=t-2 and sub: b=sub
                elif core=='mesa': b=B(BANDS[y%len(BANDS)])
                elif core=='sandstone': b=B('sandstone') if y>-r else B('stone')
                else: b=B(g.choice(['stone','stone','stone','stone','stone','stone','andesite','diorite']))
                d[(i,y,j)]=b
            H.append((i,t,j))
    # single connected body only
    s=max(H,key=lambda h:-abs(h[0])-abs(h[2])); seen={s}; st=[s]
    while st:
        x,y,z=st.pop()
        for a in((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
            q=(x+a[0],y+a[1],z+a[2])
            if q in d and q not in seen: seen.add(q); st.append(q)
    d={k:v for k,v in d.items() if k in seen}
    if top[0]=='minecraft:sand' or top[0]=='minecraft:red_sand':
        for k in list(d):   # nothing that can fall
            if d[k]==top and (k[0],k[1]-1,k[2]) not in d: d[k]=B('sandstone') if kind=='sand' else B('orange_terracotta')
    for h in H:
        if h not in d or d[h]!=top: continue
        u=g.random()
        for b,p in pl:
            if u<p: d[(h[0],h[1]+1,h[2])]=b; break
            u-=p
    return norm(d)
def surf(d):  # median top of soil = the level people stand on
    t={}
    for (x,y,z),(n,_) in d.items():
        if any(s in n for s in('grass_block','podzol','mycelium','sand','snow_block','coarse')): t[(x,z)]=max(y,t.get((x,z),-1))
    return int(np.median(list(t.values()))) if t else max(k[1] for k in d)
def cluster(big,small,kind,g,shards,lim,gap=(4,11)):
    S=160; occ=np.zeros((2*S,2*S),bool); out={}; ylo,yhi=0,0
    th=g.uniform(0,2*math.pi)
    def put(d,x0,z0,dy):
        nonlocal ylo,yhi
        for (x,y,z),b in d.items(): out[(x+x0,y+dy,z+z0)]=b; occ[x+x0+S,z+z0+S]=True
        ys=[k[1] for k in d]; ylo=min(ylo,min(ys)+dy); yhi=max(yhi,max(ys)+dy)
    items=[('b',rot(isle(n),int(g.integers(4)))) for n in big]+[('s',rot(isle(n),int(g.integers(4)))) for n in small]
    rs=sorted([float(r) for r in shards],reverse=True); items+=[('c',shard(r,'grass' if kind=='rock' and g.random()<.5 else 'rock' if g.random()<.12 and kind not in('sand','mesa') else kind,g)) for r in rs]
    d0=items[0][1]; s0=surf(d0); W=max(k[0] for k in d0); D=max(k[2] for k in d0); put(d0,-W//2,-D//2,-s0)
    for typ,d in items[1:]:
        dist=nd.distance_transform_edt(~occ); w=max(k[0] for k in d)+1; l=max(k[2] for k in d)+1; s=surf(d)
        cols=np.array(sorted({(k[0],k[2]) for k in d})); best=None
        lo,hi=gap if typ!='c' else (3,9)
        for _ in range(4000):
            a=th+g.normal()*(.95 if typ=='c' else .75)+(math.pi if g.random()<.15 else 0); q=g.uniform(8,75)
            x=int(q*math.cos(a)-w/2); z=int(q*math.sin(a)-l/2)
            m=dist[cols[:,0]+x+S,cols[:,1]+z+S].min()
            if lo<=m<=hi:
                dy=int(g.integers(-15,17) if typ!='c' else g.integers(-12,15))-s
                ys=[k[1] for k in d]
                if max(yhi,max(ys)+dy)-min(ylo,min(ys)+dy)<=lim: best=(x,z,dy); break
        if best: put(d,*best)
    return norm(out)
# --- ores: real 26.3 density per level, whole underground squeezed into 22 blocks of depth
OT={int(k):v for k,v in json.load(open('ore.json'))['t'].items()}; ON='coal iron copper gold redstone lapis diamond emerald'.split()
VEIN=dict(coal=12,iron=6,copper=8,gold=6,redstone=5,lapis=5,diamond=4,emerald=1)
HOST={'minecraft:'+n for n in('stone','diorite','andesite','granite')}; MB=[lo+8 for lo in sorted(OT)]
N6=((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1))
def ores(d,k,g):
    d={p:(B('stone') if b[0].endswith('_ore') else b) for p,b in d.items()}; left=set(d); stat=Counter()
    while left:
        st=[left.pop()]; comp=[st[0]]
        while st:
            x,y,z=st.pop()
            for a in N6:
                q=(x+a[0],y+a[1],z+a[2])
                if q in left: left.remove(q); st.append(q); comp.append(q)
        if len(comp)<12: continue
        c={p:d[p] for p in comp}; s0=surf(c); hs=sorted(p for p in comp if d[p][0] in HOST)
        if not hs: continue
        wy=np.array([72-(s0-p[1])*136/22 for p in hs]); used=set(); hset=set(hs)
        for o in ON:
            den=np.interp(wy,MB,[OT[lo][o] for lo in sorted(OT)])
            if o=='emerald': den=np.full(len(hs),.001 if k in('cherry','meadow','windswept','snowy_peak','stony_peak') else 0.)
            if o=='gold' and k=='badlands': den=den+.005
            want=den.sum(); 
            if want<=0: continue
            n=int(want/VEIN[o]+g.random()); pr=den/want
            for _ in range(n):
                p=hs[g.choice(len(hs),p=pr)]; blob=[p]; size=max(1,int(round(VEIN[o]*g.uniform(.6,1.4))))
                for _ in range(size*6):
                    if len(blob)>=size: break
                    b=blob[g.integers(len(blob))]; a=N6[g.integers(6)]; q=(b[0]+a[0],b[1]+a[1],b[2]+a[2])
                    if q in hset and q not in used and q not in blob: blob.append(q)
                for q in blob:
                    if q in used: continue
                    if o in('diamond','lapis') and any((q[0]+a[0],q[1]+a[1],q[2]+a[2]) not in d for a in N6): continue
                    used.add(q); d[q]=B(o+'_ore',**({'lit':'false'} if o=='redstone' else {})); stat[o]+=1
    return d,stat
# --- nbt
def nbt(d):
    pal={}; bl=[]
    for (x,y,z),b in sorted(d.items(),key=lambda k:(k[0][1],k[0][2],k[0][0])): bl.append((pal.setdefault(b,len(pal)),x,y,z))
    s=lambda t:struct.pack('>H',len(t.encode()))+t.encode(); T=lambda i,n:bytes([i])+s(n)
    sz=[max(k[i] for k in d)+1 for i in range(3)]; I=lambda v:struct.pack('>i',v)
    o=b'\x0a'+s('')+T(3,'DataVersion')+I(5023)+T(9,'size')+b'\x03'+I(3)+b''.join(map(I,sz))
    o+=T(9,'palette')+b'\x0a'+I(len(pal))
    for n,p in pal:
        o+=T(8,'id')+s(n)
        if p: o+=T(10,'properties')+b''.join(T(8,k)+s(v) for k,v in p)+b'\0'
        o+=b'\0'
    o+=T(9,'blocks')+b'\x0a'+I(len(bl))+b''.join(T(9,'pos')+b'\x03'+I(3)+I(x)+I(y)+I(z)+T(3,'state')+I(i)+b'\0' for i,x,y,z in bl)
    return gzip.compress(o+T(9,'entities')+b'\x0a'+I(0)+b'\0',9,mtime=0),sz
LOW=(55,80); HILL=(55,75); PEAK=(28,42)
# name: (zh, big, small, shard kind, height band, biomes)
GR={
 'plains':('平原',[1],[18,19,22],'grass',LOW,'plains sunflower_plains'),
 'forest':('森林',[2],[18,19],'grass',LOW,'forest dappled_forest'),
 'flower':('繁花森林',[3],[18,22],'flower',LOW,'flower_forest'),
 'birch':('樺木森林',[4],[20],'grass',LOW,'birch_forest old_growth_birch_forest'),
 'taiga':('針葉林',[5],[21,27],'fern',LOW,'taiga'),
 'old_taiga':('原生針葉林',[6],[21],'fern',LOW,'old_growth_pine_taiga old_growth_spruce_taiga'),
 'snowy':('雪地',[7],[23],'snow',LOW,'snowy_taiga snowy_plains ice_spikes'),
 'jungle':('叢林',[9],[22],'fern',LOW,'jungle sparse_jungle bamboo_jungle'),
 'savanna':('莽原',[10],[25],'dry',LOW,'savanna savanna_plateau'),
 'desert':('沙漠',[11],[24],'sand',LOW,'desert'),
 'badlands':('惡地',[12],[],'mesa',LOW,'badlands eroded_badlands wooded_badlands'),
 'swamp':('沼澤',[13],[22],'grass',LOW,'swamp mangrove_swamp'),
 'dark_forest':('黑森林',[14],[19],'grass',LOW,'dark_forest'),
 'mushroom':('蘑菇地',[16],[],'myc',LOW,'mushroom_fields'),
 'ocean':('海洋',[1,2,3],[18,19,22],'grass',LOW,'ocean deep_ocean lukewarm_ocean deep_lukewarm_ocean'),
 'warm_ocean':('溫暖海洋',[9],[22],'fern',LOW,'warm_ocean'),
 'cold_ocean':('寒冷海洋',[5,6],[21,27],'fern',LOW,'cold_ocean deep_cold_ocean'),
 'frozen_ocean':('冰凍海洋',[7],[23],'snow',LOW,'frozen_ocean deep_frozen_ocean'),
 'cherry':('櫻花樹林',[15],[26],'cherry',HILL,'cherry_grove'),
 'meadow':('草甸',[3,1],[18,19],'flower',HILL,'meadow'),
 'windswept':('風蝕丘陵',[17],[27,21],'rock',HILL,'windswept_hills windswept_gravelly_hills windswept_forest'),
 'snowy_peak':('雪峰',[8],[23],'peak',PEAK,'snowy_slopes frozen_peaks jagged_peaks grove'),
 'stony_peak':('裸岩山峰',[17],[27],'rock',PEAK,'stony_peaks')}
WT=[4,3,4]
TOT=Counter()
def main():
    shutil.rmtree(OUT,ignore_errors=True); W=f'{OUT}/data/{NS}'
    def J(p,o): os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w',encoding='utf8').write(json.dumps(o,indent=2,ensure_ascii=False)+'\n')
    J(f'{OUT}/pack.mcmeta',{"pack":{"description":"天空群島 Sky Islands - qian2","min_format":[121,0],"max_format":[121,0]}})
    import pickle; keep={}; st=[]
    for gi,(k,(zh,big,small,kind,band,bio)) in enumerate(GR.items()):
        lim={LOW:62,HILL:62,PEAK:46}[band]; el=[]
        for v in range(3):
            g=np.random.default_rng(1000*gi+v+7); b=[big[v%len(big)]]; sm=list(small)
            pick=lambda n:[sm[(v+i)%len(sm)] for i in range(n)] if sm else []
            if v==0: d=cluster(b,pick(2),kind,g,[6,4.5,4,3,2.5,2],lim)
            elif v==1: d=cluster(b,pick(1),kind,g,[7.5,5,3.5,3,2.2],lim)
            else:
                if sm: d=cluster([],pick(2) if len(sm)>1 else [sm[0]],kind,g,[7,5.5,4,3,2.5,2],lim)
                else: # minis only
                    a=shard(8.5,kind,g); d=cluster_from(a,kind,g,[6.5,5,4,3,2.5,2],lim)
            base=d
            for m in range(3):
              d,stt=ores(base,k,np.random.default_rng(9000*gi+100*v+m)); TOT.update(stt); TOT['host']+=sum(b[0] in HOST for b in d.values())+sum(stt.values())
              raw,sz=nbt(d); p=f'{W}/structure/{k}/{v+1}{"abc"[m]}.nbt'; os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'wb').write(raw)
              el.append({"weight":WT[v],"element":{"element_type":"minecraft:single_pool_element","location":f"{NS}:{k}/{v+1}{'abc'[m]}","processors":"minecraft:empty","projection":"rigid"}})
            keep[(k,v+1)]=d; assert sz[1]<=lim+1; print(k,v+1,sz,len(d),dict(stt))
        J(f'{W}/worldgen/template_pool/{k}.json',{"elements":el,"fallback":"minecraft:empty"})
        J(f'{W}/worldgen/structure/{k}.json',{"type":"minecraft:jigsaw","biomes":[f"minecraft:{b}" for b in bio.split()],"max_distance_from_center":116,"size":1,
          "spawn_overrides":{"monster":{"bounding_box":"full","spawns":[]}},
          "start_height":{"type":"minecraft:uniform","min_inclusive":{"absolute":band[0]},"max_inclusive":{"absolute":band[1]}},
          "project_start_to_heightmap":"WORLD_SURFACE_WG","dimension_padding":4,"start_pool":f"{NS}:{k}","step":"top_layer_modification","terrain_adaptation":"none","use_expansion_hack":False})
        st.append({"structure":f"{NS}:{k}","weight":1})
    J(f'{W}/worldgen/structure_set/islands.json',{"placement":{"type":"minecraft:random_spread","salt":20261227,"separation":8,"spacing":16},"structures":st})
    pickle.dump(keep,open('keep.pkl','wb'))
def cluster_from(a,kind,g,sh,lim):
    global isle; o=isle; isle=lambda n:a
    try: return cluster([0],[],kind,g,sh,lim)
    finally: isle=o
if __name__=='__main__':
    main(); h=TOT['host']; print('TOTAL %',{o:round(TOT[o]/h*100,3) for o in ON},h)
