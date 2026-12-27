"""all pieces of the sky islands: bodies, trees captured from the game, ponds, plants, spikes"""
import numpy as np,math,os,glob,shutil,gzip
from scipy import ndimage as nd
from collections import Counter
from build import nbt,norm,B
from rd import chunks
T='/home/claude/RandomScenery/src/main/resources/themes/sky_islands'
G=B('grass_block',snowy='false'); D=B('dirt'); ST=B('stone')
def fld(g,shape,s): 
    a=nd.gaussian_filter(g.normal(size=shape),s,mode='wrap'); return a/a.std()
def clean(mask):
    m=nd.binary_opening(mask,np.ones((2,2))); l,n=nd.label(m)
    return l==1+np.argmax(nd.sum(m,l,range(1,n+1))) if n else mask
def level(h,mask,k=5):
    """no lone bumps or pits: every step has to be at least a few blocks wide"""
    out=np.full(h.shape,-99); lo,hi=int(h[mask].min()),int(h[mask].max())
    for v in range(lo,hi+1):
        a=(h>=v)&mask
        if v>lo:
            pad=a|~mask; a=nd.binary_opening(pad,nd.generate_binary_structure(2,1),iterations=1)&mask
            l,n=nd.label(a)
            for i in range(1,n+1):
                if (l==i).sum()<k: a[l==i]=False
            l,n=nd.label(mask&~a)
            for i in range(1,n+1):
                if (l==i).sum()<k: a[l==i]=True
        out[a]=v
    return out
def body(seed,R,style='',mat='grass'):
    g=np.random.default_rng(seed); n=int(R*2.6)+8; X,Z=np.mgrid[-n:n+1,-n:n+1].astype(float); f=np.full(X.shape,-9.)
    a0=g.uniform(0,2*math.pi)
    def lobe(cx,cz,r,sq=None):
        nonlocal f
        t=g.uniform(0,math.pi); s=sq or g.uniform(.72,1.0); u=(X-cx)*math.cos(t)+(Z-cz)*math.sin(t); v=-(X-cx)*math.sin(t)+(Z-cz)*math.cos(t)
        f=np.maximum(f,1-np.hypot(u,v/s)/r)
    twin=style=='twin'
    if twin:
        L=R*1.25; c,s=math.cos(a0),math.sin(a0); lobe(c*L,s*L,R*.8); lobe(-c*L,-s*L,R*.62)
    else:
        lobe(0,0,R*.85)
        for i in range(int(g.integers(1,4)) if R>9 else int(g.integers(0,2))):
            t=a0+g.normal()*1.1+(math.pi if i==1 else 0); q=R*g.uniform(.5,.85); lobe(q*math.cos(t),q*math.sin(t),R*g.uniform(.4,.62))
    mask=clean(f+fld(g,X.shape,max(1.6,R/7))*.09+fld(g,X.shape,1.1)*.03>.0) if not twin else None
    if twin:
        m=f+fld(g,X.shape,2)*.09>0; l,k=nd.label(m); sz=nd.sum(m,l,range(1,k+1)); m=np.isin(l,1+np.argsort(sz)[-2:]); mask=m
    d=nd.distance_transform_edt(mask)
    amp=min(3.0,R/8)*g.uniform(.5,1.1)
    h=fld(g,X.shape,max(2.2,R/3.6))*amp*.62+np.minimum(d,R*.5)/(R*.5)*amp*.6
    h-=np.clip(2.6-d,0,2)*(.62 if R>5 else .4)            # soft rim
    if style=='peak':
        t=a0+2; cx,cz=R*.25*math.cos(t),R*.25*math.sin(t); r=np.hypot(X-cx,(Z-cz)*1.15); h+=np.clip(1-r/(R*.62),0,1)**1.35*R*.95*(1+fld(g,X.shape,1.6)*.10)
    h=level(np.round(h).astype(int),mask) if style!='peak' else np.where(mask,np.round(nd.median_filter(h,3)).astype(int),-99)
    base=int(np.median(h[mask])); h=np.where(mask,h-base,-99)
    # underside: thin at the rim, a few hanging tips
    dep=1.7+np.maximum(d-1,0)**.9*g.uniform(.85,1.1)*(1.0 if R>9 else 1.15)
    pts=np.argwhere(d>d.max()*.45)
    for _ in range(int(g.integers(2,5)) if R>9 else 1):
        p=pts[g.integers(len(pts))]; r=np.hypot(X-X[p[0],p[1]],Z-Z[p[0],p[1]]); w=max(2.8,R*g.uniform(.25,.5)); dep+=np.clip(1-r/w,0,1)**1.15*R*g.uniform(.25,.6)
    dep*=1+fld(g,X.shape,max(1.3,R/9))*.13; dep=np.maximum(nd.gaussian_filter(dep,.55),1.6)
    o={}; S=(X.shape[0],int(dep.max()+h[mask].max()+6),X.shape[1])
    nz=[nd.gaussian_filter(g.normal(size=(X.shape[0],60,X.shape[1])),2.0) for _ in range(3)]; nz=[a/a.std() for a in nz]; soil=2.4+fld(g,X.shape,3)*.7
    for i,j in np.argwhere(mask):
        t=h[i,j]; b=int(round(-dep[i,j]+min(t,2)*.45)); b=min(b,t-1)
        if style=='peak' and t>2: b=min(b,-int(dep[i,j]))
        for y in range(b,t+1):
            k=t-y; q=(i,(y+30)%60,j)
            if mat=='mesa':
                c=G if 0 else B('red_sand') if k==0 and y<=3 else B('orange_terracotta') if k<=1 else B(['orange_terracotta','terracotta','terracotta','white_terracotta','orange_terracotta','yellow_terracotta','orange_terracotta','red_terracotta','light_gray_terracotta','terracotta','orange_terracotta','brown_terracotta'][(y+int(round(nz[0][q]*.35)))%12]) if y>-9 else ST
            elif mat=='sand': c=B('sand') if k==0 else B('sandstone') if k<=4+soil[i,j] else ST
            elif style=='peak' and t>4+soil[i,j]: c=ST
            else: c=G if k==0 else D if k<=soil[i,j] else ST
            if c==ST: c=B('andesite') if nz[0][q]>1.75 else B('diorite') if nz[1][q]>1.85 else B('granite') if nz[2][q]>1.9 else ST
            o[(int(i),int(y),int(j))]=c
    if twin:      # a natural rock bridge
        c,s=math.cos(a0),math.sin(a0); w=1.7+R*.05
        for i,j in np.argwhere(np.abs(-X*s+Z*c+np.sin((X*c+Z*s)*.22+a0)*1.6)<w):
            u=X[i,j]*c+Z[i,j]*s
            if abs(u)>L or (mask[i,j] and d[i,j]>2.5): continue
            e=abs(-X[i,j]*s+Z[i,j]*c+math.sin(u*.22+a0)*1.6)/w; t=int(round(1.8*math.cos(u/L*1.45)-.6)); th=int(round(2+abs(u)/L*3-e*1.2))
            for y in range(t-max(th,1),t+1): o.setdefault((int(i),y,int(j)),G if y==t else D if y==t-1 else ST)
        for p in [p for p,b in o.items() if b==G and (p[0],p[1]+1,p[2]) in o]: o[p]=D
    if style=='arch':   # a window through the rock
        c,s=math.cos(a0),math.sin(a0); r=max(3.2,R*.27); yc=-(r+3)
        for p in list(o):
            u=(p[0]-n)*c+(p[2]-n)*s+math.sin(((p[0]-n)*-s+(p[2]-n)*c)*.18)*2; v=p[1]-yc
            if (u/r)**2+(v/(r*.95 if v<0 else r*.8))**2<1 and p[1]<h[p[0],p[2]]-2: del o[p]
    # only what hangs together
    left=set(o); best=[]
    while left:
        st=[left.pop()]; cmp=[st[0]]
        while st:
            x,y,z=st.pop()
            for a,b2,c2 in((1,0,0),(-1,0,0),(0,1,0),(0,-1,0),(0,0,1),(0,0,-1)):
                q=(x+a,y+b2,z+c2)
                if q in left: left.remove(q); st.append(q); cmp.append(q)
        if len(cmp)>len(best): best=cmp
    return norm({p:o[p] for p in best})
def write(name,d):
    raw,sz=nbt(norm(d)); p=f'{T}/{name}.nbt'; os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'wb').write(raw); return sz
# ---- trees from the flat world
def grab():
    from trees import F,N
    C={}
    for f in glob.glob('fl/world/dimensions/minecraft/overworld/region/*.mca'):
        for c in chunks(f):
            for s in c['sections']:
                b=s.get('block_states')
                if not b: continue
                Y=s['Y']-256 if s['Y']>127 else s['Y']; pal=[]
                for q in b['palette']:
                    if isinstance(q,str): pal.append((q,()))
                    else: pal.append((q.get('id') or q.get(''),tuple(sorted((k,str(v)) for k,v in q.get('properties',{}).items()))))
                if len(pal)==1 and 'air' in pal[0][0]: continue
                C[(c['xPos'],Y,c['zPos'])]=(pal,b.get('data'))
    def at(x,y,z):
        t=C.get((x>>4,y>>4,z>>4))
        if not t: return None
        p,d=t
        if not d: return p[0]
        n=max(4,(len(p)-1).bit_length()); per=64//n; i=(y&15)*256+(z&15)*16+(x&15); return p[(d[i//per]>>(i%per*n))&((1<<n)-1)]
    out={}
    for i,f in enumerate(F):
        l=[]
        for j in range(N):
            cx,cz=j*40+8,i*48+8; o={}
            for x in range(cx-19,cx+20):
                for z in range(cz-19,cz+20):
                    for y in range(-60,-15):
                        b=at(x,y,z)
                        if b and 'air' not in b[0] and b[0]!='minecraft:beehive' and b[0]!='minecraft:bee_nest': o[(x-cx,y+60,z-cz)]=b
            if o: l.append(o)
        out[f]=l
    return out
def snowed(o):
    o=dict(o); top={}
    for (x,y,z) in o: top[(x,z)]=max(y,top.get((x,z),-9))
    for (x,z),y in top.items():
        if 'leaves' in o[(x,y,z)][0]: o[(x,y+1,z)]=B('snow',layers='1')
    return o
