from parts import *
import pickle
if not os.path.exists('trees.pkl'): pickle.dump(grab(),open('trees.pkl','wb'))
t=pickle.load(open('trees.pkl','rb'))
for k,v in t.items(): print(k,len(v),sorted(len(o) for o in v)[:10],Counter(b[0][10:] for o in v for b in o.values()).most_common(4))
from view import draw,C as COL
from PIL import Image
COL.update(red_poplar_leaves='b5482f',orange_poplar_leaves='cf7f2c',yellow_poplar_leaves='d9b13b',poplar_log='9b8f7a',azalea_leaves='66803a',flowering_azalea_leaves='a07a9c',mangrove_leaves='4d7a1e',packed_ice='8db4fa',pumpkin='cf7a1a',sweet_berry_bush='3f6b3a',mangrove_roots='4b3b26')
def sheet(ds,path,w=6,cell=(300,280),s=6):
    im=Image.new('RGB',(w*cell[0],(len(ds)+w-1)//w*cell[1]),(140,184,235))
    for i,d in enumerate(ds):
        draw(d,'/tmp/p.png',s); a=Image.open('/tmp/p.png').convert('RGB'); a.thumbnail((cell[0]-8,cell[1]-8)); im.paste(a,(i%w*cell[0]+4,i//w*cell[1]+4))
    im.save(path)
if __name__=='__main__':
    bs=[body(100+i,r,s) for i,(r,s) in enumerate([(3,''),(4,''),(5,''),(6,''),(7.5,''),(9,''),(13,''),(15,''),(17,''),(19,''),(21,''),(23,''),(16,'twin'),(18,'twin'),(18,'arch'),(21,'arch'),(17,'peak'),(20,'peak')])]
    flip=lambda d:norm({(x,-y,z):b for (x,y,z),b in d.items()})
    sheet(bs[4:],'bodies.png',7,(265,230)); sheet([flip(b) for b in bs[4:]],'under.png',7,(265,230))
    a,b=Image.open('bodies.png'),Image.open('under.png'); c=Image.new('RGB',(a.width,a.height*2)); c.paste(a,(0,0)); c.paste(b,(0,a.height)); c.save('bodies.png')
    sheet([v[0] for v in t.values() if v],'treesheet.png',8,(220,260),7)
