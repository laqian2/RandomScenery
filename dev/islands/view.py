import pickle,sys,cairocffi as cairo
C=dict(stone='7d7d7d',dirt='866043',grass_block='6fae3f',podzol='6b4a25',mycelium='6f6369',diorite='bcbcbc',andesite='888989',granite='956755',gravel='837f7e',coarse_dirt='77553b',mud='3c393d',clay='a0a6b3',sand='dbcfa3',sandstone='d8cb9b',red_sand='be6621',snow='f8fdfd',snow_block='f0f8f8',ice='91b7fd',water='3f76e4',oak_leaves='3f7a22',birch_leaves='6f9a4a',spruce_leaves='3e6440',jungle_leaves='348a12',acacia_leaves='5f8a1e',dark_oak_leaves='2f6a17',cherry_leaves='e9acc8',oak_log='6d5532',birch_log='d8d7d0',spruce_log='3b2611',jungle_log='55431a',acacia_log='676157',dark_oak_log='3c2e1a',cherry_log='37202b',cactus='587d2d',sugar_cane='94c065',red_mushroom_block='c82e2d',brown_mushroom_block='957051',mushroom_stem='cbc4b9',terracotta='985e44',orange_terracotta='a25426',white_terracotta='d2b2a1',yellow_terracotta='ba8523',light_gray_terracotta='876b62',red_terracotta='8f3d2f',brown_terracotta='4d3324',mossy_cobblestone='6e775e',vine='3a6a1c',melon='6f911e',short_grass='79b84a',fern='5e9440',pink_petals='f3b5d8',lily_pad='20802f')
def hx(s): return [int(s[i:i+2],16)/255 for i in(0,2,4)]
def draw(d,path,s=6,title=None):
    P=lambda x,y,z:((x-z)*s*.866,(x+z)*s*.43-y*s)
    ks=list(d); pts=[P(*k) for k in ks]; x0=min(p[0] for p in pts)-20; y0=min(p[1] for p in pts)-20
    w=int(max(p[0] for p in pts)-x0+30); h=int(max(p[1] for p in pts)-y0+30)
    im=cairo.ImageSurface(cairo.FORMAT_RGB24,w,h); c=cairo.Context(im); c.set_source_rgb(.55,.72,.92); c.paint()
    thin={'allium','azure_bluet','oxeye_daisy','pink_tulip','white_tulip','lily_of_the_valley','blue_orchid','leaf_litter','moss_carpet','melon_x','shelf_mushroom','cocoa','short_grass','fern','dandelion','poppy','cornflower','dead_bush','red_mushroom','brown_mushroom','pink_petals','snow','lily_pad','sugar_cane','vine'}
    nm={k:v[0][10:] for k,v in d.items()}; op=lambda k:k in nm and nm[k] not in thin
    for k in sorted(ks,key=lambda k:(k[0]+k[2]+k[1],k[1])):
        x,y,z=k; n=nm[k]; f=n in thin
        a,b,e=op((x,y+1,z)),op((x+1,y,z)),op((x,y,z+1))
        if not f and a and b and e: continue
        col=hx(C.get(n,'6d9a45' if 'ore' not in n else '707070')); H=.15 if n in('snow','pink_petals','lily_pad','leaf_litter','moss_carpet') else .5 if f else 1
        side=hx('866043') if n=='grass_block' or n in('podzol','mycelium') else col
        X,Y=P(x,y,z); X-=x0;Y-=y0; q=s*.866; r=s*.43
        def poly(ps,cc,m):
            c.set_source_rgb(*[min(1,v*m) for v in cc]); c.move_to(*ps[0]); [c.line_to(*p) for p in ps[1:]]; c.close_path(); c.fill_preserve(); c.set_line_width(.35); c.stroke()
        t=Y+s-H*s
        if f and H==.5: poly([(X-q*.5,t+r),(X+q*.5,t+r),(X+q*.3,Y+s),(X-q*.3,Y+s)],col,1.05); continue
        if not e: poly([(X-q,t),(X,t+r),(X,t+r+H*s),(X-q,t+H*s)],side,.78)
        if not b: poly([(X+q,t),(X,t+r),(X,t+r+H*s),(X+q,t+H*s)],side,.6)
        if not a: poly([(X,t-r),(X+q,t),(X,t+r),(X-q,t)],col,1.05)
    im.write_to_png(path); return w,h
if __name__=='__main__':
    from PIL import Image,ImageDraw,ImageFont
    import subprocess; F=subprocess.run("fc-list :lang=zh-tw file|head -1",shell=True,capture_output=True,text=True).stdout.strip().rstrip(':'); f=ImageFont.truetype(F,20)
    from build import GR
    K=pickle.load(open('keep.pkl','rb')); names=list(GR); 
    for part in range(4):
        ns=names[part*6:part*6+6]; sh=Image.new('RGB',(1560,len(ns)*400),(140,184,235)); dr=ImageDraw.Draw(sh)
        for i,n in enumerate(ns):
            for v in(1,2,3):
                draw(K[(n,v)],'/tmp/v.png',4); im=Image.open('/tmp/v.png').convert('RGB'); im.thumbnail((510,365)); sh.paste(im,((v-1)*520+(515-im.width)//2,i*400+(395-im.height)//2))
            dr.text((8,i*400+4),GR[n][0]+' '+n,font=f,fill=(20,30,40))
        sh.save(f'sheet{part+1}.png')
