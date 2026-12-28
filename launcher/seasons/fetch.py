"""Fetches the approved Poly Haven assets (CC0) and checks each file against the published MD5."""
import json,hashlib,os,urllib.request as u
from concurrent.futures import ThreadPoolExecutor as P
R=os.path.join(os.environ.get('STUDIO') or os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../work/studio')),'assets'); UA={'User-Agent':'asset-browser/1.0'}
M='strawberry_chocolate_cake fir_sapling_medium jacaranda_tree tree_small_02 island_tree_01 ceramic_vase_01 planter_pot_clay wicker_basket_01 wooden_lantern_01 wine_bottles_01 grass_medium_01 dry_branches_medium_01'.split()
T='wood_table_001 rough_linen snow_02 coast_sand_01 leaves_forest_ground leafy_grass'.split()
H='blue_photo_studio christmas_photo_studio_01 citrus_orchard_puresky belfast_sunset_puresky dikhololo_night'.split()
def api(n): return json.load(u.urlopen(u.Request('https://api.polyhaven.com/files/'+n,headers=UA),timeout=60))
def jobs(n,res,hd):
    f=api(n)
    if hd: x=f['hdri'][res]['hdr']; return [(f'hdris/{n}.hdr',x)]
    x=f['blend'][res]['blend']; o=[(f'{n}/{n}.blend',x)]
    for k,v in x.get('include',{}).items():
        assert '..' not in k and not os.path.isabs(k),k; o.append((f'{n}/{k}',v))
    return o
def get(j):
    p,x=j; d=os.path.join(R,p); assert x['url'].startswith('https://dl.polyhaven.org/'),x['url']; os.makedirs(os.path.dirname(d),exist_ok=True)
    ok=lambda:os.path.exists(d) and hashlib.md5(open(d,'rb').read()).hexdigest()==x['md5']
    for _ in range(4):
        if ok(): return True
        try:
            with u.urlopen(u.Request(x['url'],headers=UA),timeout=120) as r,open(d,'wb') as w:
                while b:=r.read(1<<20): w.write(b)
        except Exception as e: err=e
    print('failed',p,flush=True); return ok()
with P(6) as p: J=sum(p.map(lambda a:jobs(*a),[(n,'2k',0) for n in M]+[(n,'4k',0) for n in T]+[(n,'4k',1) for n in H]),[])
print(len(J),'files',round(sum(x['size'] for _,x in J)/1e6),'MB',flush=True)
with P(6) as p: r=list(p.map(get,J))
print('checked',sum(r),'/',len(r))
