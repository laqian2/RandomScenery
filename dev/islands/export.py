from parts import *
import pickle
t=pickle.load(open('trees.pkl','rb')); shutil.rmtree(T,ignore_errors=True); os.makedirs(T)
def many(pre,l):
    for i,d in enumerate(l): write(f'{pre}_{i+1}',d)
SZ=dict(big=[17,18,19,20,21,22,23,24],mid=[10.5,11.5,12.5,13.5,14],small=[5.5,6.2,7,7.8,8.6],tiny=[3.2,3.7,4.2,4.7])
for m,cut in(('grass',1),('sand',.6),('mesa',.6)):
    for k,rs in SZ.items():
        rs=rs if cut==1 else rs[::2]; many(f"body/{'' if m=='grass' else m+'_'}{k}",[body(500+hash_i*7+len(m)*100+int(r*10),r,'',m) for hash_i,r in enumerate(rs)])
many('body/twin',[body(700+i,r,'twin') for i,r in enumerate([14,15.5,17,18])])
many('body/peak',[body(720+i,r,'peak') for i,r in enumerate([15,17,19,21])])
many('body/mesa_peak',[body(760+i,r,'peak','mesa') for i,r in enumerate([14,16,18])])
def snowcap(d):
    top={}
    for x,y,z in d: top[(x,z)]=max(y,top.get((x,z),-99))
    d=dict(d)
    for (x,z),y in top.items():
        if d[(x,y,z)][0] not in('minecraft:grass_block',):
            for k in range(2):
                if (x,y-k,z) in d: d[(x,y-k,z)]=B('snow_block')
    return d
many('body/snow_peak',[snowcap(body(740+i,r,'peak')) for i,r in enumerate([15,17,19,21])])
def pick(k,n=5):
    seen=[]; 
    for o in sorted(t[k],key=len):
        if all(norm(o)!=norm(s) for s in seen): seen.append(o)
    idx=np.linspace(0,len(seen)-1,min(n,len(seen))).round().astype(int); return [seen[i] for i in dict.fromkeys(idx.tolist())]
NM=dict(oak='oak',fancy_oak='big_oak',birch='birch',super_birch_bees_0002='tall_birch',spruce='spruce',pine='pine',mega_spruce='giant_spruce',mega_pine='giant_pine',jungle_tree='jungle',mega_jungle_tree='giant_jungle',jungle_bush='jungle_bush',acacia='acacia',dark_oak='dark_oak',cherry='cherry',swamp_oak='swamp_oak',azalea_tree='azalea',red_poplar='red_poplar',orange_poplar='orange_poplar',yellow_poplar='yellow_poplar',mangrove='mangrove',huge_red_mushroom='red_mushroom',huge_brown_mushroom='brown_mushroom',fallen_oak_tree='fallen_oak',fallen_birch_tree='fallen_birch',fallen_spruce_tree='fallen_spruce')
for k,n in NM.items(): many('tree/'+n,pick(k,4 if 'giant' in n or n in('oak','birch','red_mushroom','brown_mushroom') else 6))
many('tree/snowy_spruce',[snowed(o) for o in pick('spruce',6)]); many('tree/snowy_pine',[snowed(o) for o in pick('pine',4)])
many('tree/cactus',[{(0,y,0):B('cactus',age='0') for y in range(n)} for n in(1,2,3)])
def rock(seed,r,blk):
    g=np.random.default_rng(seed); n=int(r*1.6)+2; o={}; nz=nd.gaussian_filter(g.normal(size=(2*n+1,)*3),.9); nz/=nz.std(); s=g.uniform(.7,1.15,3)
    for x in range(-n,n+1):
        for y in range(-n,n+1):
            for z in range(-n,n+1):
                if math.hypot(x/s[0],y/s[1]/.85,z/s[2])/r+nz[x+n,y+n,z+n]*.09<1: o[(x,y,z)]=B(g.choice(blk))
    lo=min(p[1] for p in o); return {p:b for p,b in o.items() if p[1]>=lo+int(r*.5)}
for n,b in(('stone',['stone','stone','stone','andesite','cobblestone']),('mossy',['mossy_cobblestone','mossy_cobblestone','cobblestone','stone']),('sand',['sandstone','sandstone','smooth_sandstone']),('mesa',['terracotta','orange_terracotta','red_sandstone'])):
    many(f'rock/{n}',[rock(40+i,r,b) for i,r in enumerate([1.3,1.6,2.0,2.5])])
def ice(seed,r,h):
    g=np.random.default_rng(seed); o={}; tx,tz=g.uniform(-.12,.12,2)
    for y in range(h):
        q=r*(1-y/h)**.8+.35
        for x in range(-5,6):
            for z in range(-5,6):
                if math.hypot(x-tx*y,z-tz*y)+g.normal()*.12<q: o[(x,y,z)]=B('packed_ice')
    return o
many('rock/ice',[ice(i,r,h) for i,(r,h) in enumerate([(1.6,6),(2,9),(2.3,12),(2.7,16)])])
def pond(seed,r,rim=G,bed=('dirt','clay','gravel'),top=None):
    g=np.random.default_rng(seed); n=int(r)+4; X,Z=np.mgrid[-n:n+1,-n:n+1]; f=1-np.hypot(X/1.0,Z/g.uniform(.65,1))/r+fld(g,X.shape,1.6)*.10
    m=nd.binary_opening(f>0,np.ones((2,2))); l,k=nd.label(m); m=l==1+np.argmax(nd.sum(m,l,range(1,k+1))); d=nd.distance_transform_edt(m); o={}
    out=nd.binary_dilation(m,np.ones((3,3)))
    for i,j in np.argwhere(out):
        if not m[i,j]:
            o[(int(i),2,int(j))]=rim; o[(int(i),1,int(j))]=D; continue
        deep=2 if d[i,j]>1.6 else 1
        for y in range(3): o[(int(i),y,int(j))]=B('water',level='0') if y>2-deep else B(g.choice(bed))
        if top and d[i,j]>=1: o[(int(i),2,int(j))]=B(top) if g.random()<.85 or d[i,j]<1.5 else B('water',level='0')
    return o
many('pond/water',[pond(i,r) for i,r in enumerate([3,3.8,4.6,5.6])]); many('pond/ice',[pond(20+i,r,top='ice') for i,r in enumerate([3.2,4.2,5.2])]); many('pond/oasis',[pond(30+i,r,bed=('sand','clay')) for i,r in enumerate([2.6,3.4])])
# ---- one file per place
H='[55-75]'; 
def place(id,zh,en,bio,trees,cover,mat='',ponds=('water','0-1'),rocks=('stone','0-2'),center=None,height=None,swap=None,extra=()):
    m=mat+'_' if mat else ''; c=center or ([f'body/{m}big_*']+([] if mat else ['body/twin_*'])+[f'body/{m}mid_*']); q=lambda l:'['+', '.join(f'"{x}"' for x in l)+']'
    w={x:(5 if 'twin' in x else 8 if 'mid' in x else 10) for x in c}
    s=f'{id}:\n  name: {zh} | {en}\n  biomes: [{bio}]\n'
    if height: s+=f'\n  #zh 離地面幾格\n  #en Blocks above the ground\n  height: {height}\n'
    if swap: s+=f'\n  #zh 把草地換成別的\n  #en Swap the grass for something else\n  swap: {{{swap}}}\n'
    s+=f'\n  mix:\n    #zh 中間那座，再來是旁邊大大小小的島\n    #en The one in the middle, then the islands around it\n    - {{files: {q(c)}'+(', weights: {'+', '.join(f'"{k}": {v}' for k,v in w.items())+'}' if len(c)>1 else '')+'}\n'
    s+=f'    - {{files: ["body/{m}mid_*"], count: 0-1, gap: 5-10, rise: -12~12}}\n    - {{files: ["body/{m}small_*"], count: 1-3, gap: 4-9, rise: -13~13}}\n    - {{files: ["body/{m}tiny_*"], count: 1-4, gap: 3-8, rise: -12~12}}\n'
    s+='\n    #zh 種在島上的。every 是平均幾格地長一個，越小越多。count 是固定幾個\n    #en What stands on the islands. every: one per this many blocks of ground, smaller means more. count: a fixed number\n'
    if ponds: s+=f'    - {{files: ["pond/{ponds[0]}_*"], where: top, count: {ponds[1]}, sink: 3, slope: 0}}\n'
    for f,n,g in trees: s+=f"    - {{files: {q(['tree/'+x+'_*' for x in f.split()])}, where: top, every: {n}, gap: {g}}}\n"
    for f,n,g in extra: s+=f"    - {{files: {q([f])}, where: top, every: {n}, gap: {g}}}\n"
    if rocks: s+=f'    - {{files: ["rock/{rocks[0]}_*"], where: top, count: {rocks[1]}, gap: 2, sink: 1}}\n'
    if cover: s+='\n  #zh 鋪在地上的，數字是百分之幾\n  #en What covers the ground, in percent\n  cover: {'+', '.join((f'"{k}"' if '[' in k else k)+f': {v}' for k,v in cover.items())+'}\n'
    p=f'{T}/places/{id}.yml'; os.makedirs(os.path.dirname(p),exist_ok=True); open(p,'w').write(s)
g=lambda **k:k
PP='pink_petals[flower_amount=4]'; P2='pink_petals[flower_amount=2,facing=east]'; L3='leaf_litter[segment_amount=3]'; L4='leaf_litter[segment_amount=4,facing=south]'
place('plains','平原','Plains','plains, sunflower_plains',[('oak big_oak',260,4),('fallen_oak',1500,2)],g(short_grass=24,dandelion=1.5,cornflower=1,oxeye_daisy=1,azure_bluet=1))
place('forest','森林','Forest','forest',[('big_oak',260,3),('oak birch',42,2),('fallen_oak fallen_birch',800,1)],{'short_grass':12,L3:10,L4:8,'poppy':1,'lily_of_the_valley':1})
place('dappled_forest','白楊林','Dappled forest','dappled_forest',[('red_poplar orange_poplar yellow_poplar',85,3)],{'short_grass':12,L3:12,L4:12})
place('flower_forest','繁花森林','Flower forest','flower_forest',[('oak birch',190,4),('azalea',450,4)],g(short_grass=10,poppy=4,dandelion=4,cornflower=5,azure_bluet=4,allium=4,pink_tulip=4,white_tulip=3,oxeye_daisy=4))
place('birch_forest','樺木森林','Birch forest','birch_forest, old_growth_birch_forest',[('birch tall_birch',38,2),('fallen_birch',800,1)],g(short_grass=14,lily_of_the_valley=2,oxeye_daisy=1))
place('taiga','針葉林','Taiga','taiga',[('spruce pine',36,2),('fallen_spruce',900,1)],g(fern=20,short_grass=8,brown_mushroom=.5),rocks=('mossy','0-3'))
place('old_taiga','原生針葉林','Old growth taiga','old_growth_pine_taiga, old_growth_spruce_taiga',[('giant_spruce giant_pine',150,4),('spruce',80,2),('fallen_spruce',600,1)],g(fern=18,brown_mushroom=1.5,red_mushroom=.6),rocks=('mossy','2-5'),swap='grass_block: podzol')
place('snowy','雪地','Snowy land','snowy_plains, snowy_taiga',[('snowy_spruce snowy_pine',70,2)],g(snow=100),ponds=('ice','0-1'))
place('ice_spikes','冰刺','Ice spikes','ice_spikes',[('snowy_spruce',500,3)],g(snow=100),ponds=('ice','0-1'),rocks=None,extra=[('rock/ice_*',150,3)])
place('jungle','叢林','Jungle','jungle, bamboo_jungle',[('giant_jungle',300,5),('jungle',65,2),('jungle_bush',70,1)],g(short_grass=24,fern=14,melon=.4),rocks=('mossy','0-2'))
place('sparse_jungle','稀疏叢林','Sparse jungle','sparse_jungle',[('jungle',220,4),('jungle_bush',160,2)],g(short_grass=24,fern=10,melon=.4))
place('savanna','莽原','Savanna','savanna, savanna_plateau',[('acacia',150,4)],g(short_grass=48),ponds=('water','0-1'))
place('desert','沙漠','Desert','desert',[('cactus',130,4)],g(dead_bush=3),mat='sand',ponds=None,rocks=('sand','0-3'))
place('badlands','惡地','Badlands','badlands, eroded_badlands, wooded_badlands',[('cactus',400,4)],g(dead_bush=4),mat='mesa',ponds=None,rocks=('mesa','0-3'),center=['body/mesa_big_*','body/mesa_peak_*'])
place('swamp','沼澤','Swamp','swamp',[('swamp_oak',130,4)],g(short_grass=20,blue_orchid=3,brown_mushroom=1),ponds=('water','2-4'),rocks=None)
place('mangrove','紅樹林','Mangrove swamp','mangrove_swamp',[('mangrove',85,3)],g(short_grass=6,moss_carpet=12),ponds=('water','2-3'),rocks=None,swap='grass_block: mud, dirt: mud')
place('dark_forest','黑森林','Dark forest','dark_forest',[('dark_oak',58,2),('red_mushroom brown_mushroom',500,3),('oak birch',300,2)],{'short_grass':12,L3:10,'brown_mushroom':1,'red_mushroom':1})
place('mushroom','蘑菇地','Mushroom fields','mushroom_fields',[('red_mushroom brown_mushroom',130,3)],g(red_mushroom=4,brown_mushroom=5),swap='grass_block: mycelium')
place('ocean','海洋','Ocean','ocean, deep_ocean, lukewarm_ocean, deep_lukewarm_ocean',[('oak big_oak birch',100,3),('azalea',1200,4)],g(short_grass=22,dandelion=1,cornflower=1,oxeye_daisy=1))
place('warm_ocean','溫暖海洋','Warm ocean','warm_ocean',[('jungle',90,3),('jungle_bush',110,1)],g(short_grass=24,fern=8))
place('cold_ocean','寒冷海洋','Cold ocean','cold_ocean, deep_cold_ocean',[('spruce pine',60,2)],g(fern=16,short_grass=10),rocks=('mossy','0-3'))
place('frozen_ocean','冰凍海洋','Frozen ocean','frozen_ocean, deep_frozen_ocean',[('snowy_spruce',260,3)],g(snow=100),ponds=('ice','0-2'),rocks=None,extra=[('rock/ice_*',260,3)])
place('cherry','櫻花林','Cherry grove','cherry_grove',[('cherry',105,4)],{PP:26,P2:16,'short_grass':12},height='55-75')
place('meadow','草甸','Meadow','meadow',[('oak big_oak birch',800,4)],g(short_grass=30,cornflower=3,dandelion=3,poppy=2,allium=2,azure_bluet=3,oxeye_daisy=3),height='55-75',rocks=('stone','1-3'))
place('windswept','風蝕丘陵','Windswept hills','windswept_hills, windswept_gravelly_hills, windswept_forest',[('spruce',130,3),('oak',500,3)],g(short_grass=16),height='55-75',rocks=('stone','2-5'),center=['body/peak_*','body/mid_*'])
place('snowy_peak','雪峰','Snowy peaks','snowy_slopes, frozen_peaks, jagged_peaks, grove',[('snowy_spruce snowy_pine',110,2)],g(snow=100),ponds=None,height='28-42',center=['body/snow_peak_*','body/mid_*'])
place('stony_peak','裸岩山峰','Stony peaks','stony_peaks',[('spruce',400,3)],g(short_grass=12),ponds=None,height='28-42',rocks=('stone','2-5'),center=['body/peak_*'])
s='''#zh 天空群島：飄在高空的島。每一組都是當場組起來的，島形、樹、水池、石頭、花草、礦物，每次都不一樣
#zh 改完打 /scenery reload，之後新生成的地方才會變。想馬上看就打 /scenery place 天空群島
#en Sky Islands. Every group is put together on the spot: shapes, trees, ponds, rocks, flowers and ores
#en Type /scenery reload after a change. Only new land is affected. /scenery place sky_islands shows one right away

name: 天空群島 | Sky Islands


#zh ===== 平常只要改這三個 =====
#en ===== The three you may want to change =====

#zh 不要空島就改成 false
#en false for no islands
enabled: true

#zh 平均隔幾格有一組。數字越小越多
#en One group about every this many blocks. Smaller means more
distance: 256

#zh 離地面幾格，在這個範圍隨機。山上的寫在 places 裡
#en Blocks above the ground. Mountains have their own in places
height: 55-80


#zh ===== 下面不改也沒關係 =====
#en ===== No need to change anything below =====

place: air
icon: grass_block

#zh 兩組之間至少隔幾格
#en At least this many blocks between two groups
apart: 128

#zh 礦物照原版的比例
#en Vanilla amounts of ore
ores: normal

#zh 每種地方長什麼樣子，在 places 資料夾，一種一個檔
#zh 要改櫻花林就開 places/cherry.yml。不要某一種就把那個檔刪掉
#en What grows over each kind of place is in the places folder, one file each
#en For cherry groves open places/cherry.yml. Delete a file to have no islands there
'''
open(T+'/theme.yml','w').write(s)
R=os.path.dirname(T)+'/'
open(R+'files.txt','w').write('\n'.join(sorted(f[len(R):] for f in glob.glob(T+'/**/*.*',recursive=True)))+'\n')
print(len(glob.glob(T+'/**/*.nbt',recursive=True)),'pieces',len(glob.glob(T+'/places/*')),'places')
