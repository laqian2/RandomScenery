F="oak fancy_oak birch super_birch_bees_0002 spruce pine mega_spruce mega_pine jungle_tree mega_jungle_tree jungle_bush acacia dark_oak cherry swamp_oak azalea_tree red_poplar orange_poplar yellow_poplar huge_red_mushroom huge_brown_mushroom forest_rock ice_spike fallen_oak_tree fallen_birch_tree fallen_spruce_tree pumpkin berry_bush cactus mangrove".split()
N=10
if __name__=='__main__':
    for i,f in enumerate(F):
        print(f'forceload add {-8} {i*48-8} {N*40+8} {i*48+24}')
    for i,f in enumerate(F):
        for j in range(N): print(f'place feature minecraft:{f} {j*40+8} -60 {i*48+8}')
