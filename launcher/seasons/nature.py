"""The scenes under the sky."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from table import *
NV=dict(view='AgX',look='AgX - Punchy')
def day(turn=60,k=.75,sun=3.6,col=(1,.93,.82),d=(-6,-5,6.5),sat=.8,angle=1.2): sky('citrus_orchard_puresky',k,turn,sat=sat); lamp('SUN',d,(0,0,0),sun,col,angle)
def moonlight(k=.10,moon=.55,d=(5,4,7)): sky('dikhololo_night',k,20,(.62,.78,1.)); lamp('SUN',d,(0,0,0),moon,(.62,.76,1.),2.); lamp('SUN',(-5,-7,5),(0,0,0),moon*.35,(.60,.72,1.),6.)
def land(m,h,X=(-60,40),Y=(-34,110),n=(420,520),near=30,far=80):
    x=np.linspace(*X,n[0]); y=Y[0]+(Y[1]-Y[0])*np.linspace(0,1,n[1])**1.8; A_,B_=np.meshgrid(x,y); o=sheet('land',A_,B_,h(A_,B_),m,1); fade(m,near,far); return o
def snowcap(m,lo=.18,hi=.55,k=1.):
    n,l=m.node_tree.nodes,m.node_tree.links; b=[x for x in n if x.type=='BSDF_PRINCIPLED'][0]; out=[x for x in n if x.type=='OUTPUT_MATERIAL' and x.inputs[0].links][0]; src=out.inputs[0].links[0].from_socket
    s=n.new('ShaderNodeBsdfPrincipled'); s.inputs['Base Color'].default_value=rgb('#f4f8ff'); s.inputs['Roughness'].default_value=.6; s.inputs['Subsurface Weight'].default_value=.3; s.inputs['Subsurface Scale'].default_value=.02; s.inputs['Subsurface Radius'].default_value=(.6,.8,1)
    a=b.inputs['Alpha']; 
    if a.links: l.new(a.links[0].from_socket,s.inputs['Alpha'])
    g=n.new('ShaderNodeNewGeometry'); z=n.new('ShaderNodeSeparateXYZ'); l.new(g.outputs['Normal'],z.inputs[0]); ab=n.new('ShaderNodeMath'); ab.operation='ABSOLUTE'; l.new(z.outputs[2],ab.inputs[0]); t=n.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value=2.2; t.inputs['Detail'].default_value=6; l.new(g.outputs['Position'],t.inputs[0]); mu=n.new('ShaderNodeMath'); mu.operation='MULTIPLY'; l.new(ab.outputs[0],mu.inputs[0]); r0=n.new('ShaderNodeMapRange'); r0.inputs[1].default_value=.32; r0.inputs[2].default_value=.62; l.new(t.outputs[0],r0.inputs[0]); l.new(r0.outputs[0],mu.inputs[1]); r=n.new('ShaderNodeMapRange'); r.inputs[1].default_value=lo; r.inputs[2].default_value=hi; r.inputs[4].default_value=k; l.new(mu.outputs[0],r.inputs[0]); x=n.new('ShaderNodeMixShader'); l.new(r.outputs[0],x.inputs[0]); l.new(src,x.inputs[1]); l.new(s.outputs[0],x.inputs[2]); l.new(x.outputs[0],out.inputs[0])
def cone(o,base,top=.05,p=.92,keep=.0):
    """Gives a scanned sapling the outline of a well-grown fir: wide skirts, a fine point."""
    d=o.data=o.data.copy(); v=np.empty(len(d.vertices)*3,np.float32); d.vertices.foreach_get('co',v); v=v.reshape(-1,3); H=v[:,2].max(); r=np.hypot(v[:,0],v[:,1]); b=np.clip((v[:,2]/H*26).astype(int),0,25); env=np.array([np.quantile(r[b==i],.965) if (b==i).sum()>30 else np.nan for i in range(26)]); x=np.arange(26); ok=~np.isnan(env); env=np.interp(x,x[ok],env[ok]); env=np.maximum(np.convolve(np.r_[env[0],env,env[-1]],[.25,.5,.25],'valid'),.05); z=np.clip(v[:,2]/H,0,1); want=base*(1-z)**p*np.clip(.55+z*9,0,1)+top; k=want/np.interp(z*26-.5,x,env); k=np.clip(k,.05,3.2); inner=np.clip(r/.10,0,1); k=1+(k-1)*inner; v[:,0]*=k; v[:,1]*=k; d.vertices.foreach_set('co',v.ravel()); d.update(); return o
def dense(src,turns,squeeze=1.,name='fir',seed=0):
    """Several saplings grown on one trunk: the full tree of a nursery."""
    g=np.random.default_rng(seed); O=[copy(src,(0,0,0),(0,0,a),(squeeze*k,squeeze*k,z)) for a,k,z in turns]; c=bpy.data.collections.new(name)
    for o in O: bpy.context.scene.collection.objects.unlink(o); c.objects.link(o)
    return c
def plant(c,loc,rz=0,s=1.): e=link(bpy.data.objects.new('plant',None)); e.instance_type='COLLECTION'; e.instance_collection=c; e.location=loc; e.rotation_euler[2]=rz; e.scale=(s,)*3; return e
def snow(night):
    m=pbr('snow_02',.45); lighten(m,'#f7faff',.72,.55,.3,1.4); b=[x for x in m.node_tree.nodes if x.type=='BSDF_PRINCIPLED'][0]; b.inputs['Subsurface Weight'].default_value=.25; b.inputs['Subsurface Radius'].default_value=(.5,.8,1); b.inputs['Subsurface Scale'].default_value=.04; return m
def hsnow(x,y): return np.clip((34-y)/20,0,1)*(.22*np.sin(x*.21+y*.13+1)+.16*np.sin(x*.37-y*.29))+.05*np.sin(x*1.3+y*.9)+.02*np.sin(x*2.9-y*2.1)+.012*np.maximum(y-6,0)**1.25-.25*np.exp(-(x*x+y*y)/30)*0
def forest(night,clear=5.5,seed=2,n=34,X=(-34,17),near=9,smin=.55,smax=.95,h=hsnow,free=()):
    A1=asset('fir_sapling_medium','fir_sapling_medium_a_LOD0','fir_sapling_medium_b_LOD0','fir_sapling_medium_c_LOD0'); S=list(A1.values()); [cone(o,o.dimensions.z*.25) for o in S]; [snowcap(m,.10,.42) for o in S for m in o.data.materials if m]; g=np.random.default_rng(seed); C=[dense(o,[(0,1,1),(1.35,.94,.985),(2.5,.98,1.01),(4.1,.92,.975),(5.3,.96,1.)],1.,'fir%d'%i) for i,o in enumerate(S)]
    for o in S: hide(o)
    P=[]
    for _ in range(6000):
        y=near+30*g.random()**1.3; x=g.uniform(*X)*(1+.012*y)
        if abs(x)<clear*(1-.012*y) and y<near+6: continue
        if any(math.hypot(x-a,y-b)<r for a,b,r in free): continue
        if all(math.hypot(x-a,y-b)>2.9 for a,b in P): P.append((x,y))
        if len(P)>=n: break
    for i,(x,y) in enumerate(P): plant(C[i%3],(x,y,float(h(x,y))-.15*smax),g.uniform(0,6.3),g.uniform(smin,smax))
    return S,C
def christmas(night):
    if night: moonlight(.05,.10)
    else: day(150,.62,2.7,(1,.90,.76),(-7,-5,4),.7)
    land(snow(night),lambda x,y:hsnow(x,y)*np.clip((np.hypot(x,y)-1.5)/4,0,1)+.05*np.exp(-(x*x+y*y)/3)); S,_=forest(night,smin=.42,smax=.74); g=np.random.default_rng(8)
    XR=[(i*2.399,1-.07*(i%4)/3) for i in range(11)]; src=[o for o in S if '_c_' in o.name][0]; cone(src,1.95,.03,.95); me=src.data.copy(); T=src.copy(); T.data=me; T.hide_render=False
    for i,m in enumerate(me.materials):
        q=m.copy(); me.materials[i]=q; n,l=q.node_tree.nodes,q.node_tree.links; out=[x for x in n if x.type=='OUTPUT_MATERIAL' and x.inputs[0].links][0]; l.new(out.inputs[0].links[0].from_node.inputs[1].links[0].from_socket,out.inputs[0]); snowcap(q,.55,.98,.34)
    tr=dense(T,[(a,k,1+.008*math.sin(a*3)) for a,k in XR],1.,'xmas'); plant(tr,(0,0,-.10)); H_=5.75
    v=np.empty(len(me.vertices)*3,np.float32); me.vertices.foreach_get('co',v); v=v.reshape(-1,3); v=v[g.choice(len(v),60000)]; R=[]
    for a,k in XR: c,s=math.cos(a),math.sin(a); R.append(np.stack([(v[:,0]*c-v[:,1]*s)*k,(v[:,0]*s+v[:,1]*c)*k,v[:,2]-.10],1))
    V=np.concatenate(R); th=np.arctan2(V[:,1],V[:,0]); rr=np.hypot(V[:,0],V[:,1])
    def tip(z,a,dz=.16,da=.22):
        k=(abs(V[:,2]-z)<dz)&(abs((th-a+np.pi)%(2*np.pi)-np.pi)<da)
        if not k.any(): return None
        i=np.where(k)[0]; return V[i[np.argsort(rr[i])[-max(1,len(i)//25)]]]
    # glass baubles hang from the tips, in red, gold and pearl
    mats=[mat('b_red',rgb('#b5091c'),.07,.35,coat=1,coatr=.02),mat('b_gold',rgb('#e8ae3e'),.12,1.),mat('b_pearl',rgb('#efe4d6'),.16,.25,coat=1,coatr=.03),mat('b_wine',rgb('#7a0a1c'),.32,.5)]; cap=mat('cap',rgb('#d9b25a'),.25,1.); src=[]
    for m in mats: b=ball('bauble',1,m,seg=48); k=lathe('cap',[(0,1.16),(.16,1.15),(.20,1.10),(.20,.96)],cap,20,0); k.data.transform(Matrix()); bpy.ops.object.select_all(action='DESELECT'); b.select_set(True); k.select_set(True); bpy.context.view_layer.objects.active=b; bpy.ops.object.join(); src.append(b)
    P,Sz,I=[],[],[]
    for _ in range(900):
        z=H_*(.09+.83*g.random()**1.25); p=tip(z,g.uniform(-np.pi,np.pi)); r=g.uniform(.062,.100)*(1-.35*z/H_)
        if p is None: continue
        p=p*[.93,.93,1]-[0,0,r*1.1]
        if all(np.linalg.norm(p-q)>.30-.12*z/H_ for q in P): P.append(p); Sz.append(r); I.append(int(g.choice(4,p=[.42,.30,.16,.12])))
        if len(P)>=215: break
    scatter(src,P,S=Sz,I=I,name='baubles')
    # the string of lights winds down the branches
    hot=mat('bulb',rgb('#fff1d6'),.3,emit=rgb('#ffb04a'),ek=(24 if night else 9)); B=[]
    for t in np.linspace(0,1,430):
        z=H_*(.95-.89*t**.88); a=t**.8*2*np.pi*11; p=tip(z,(a+np.pi)%(2*np.pi)-np.pi,.14,.15)
        if p is not None: B.append(p*[.90,.90,1]+g.normal(0,.02,3))
    scatter([ball('bulb',.021,hot,seg=14)],B,name='bulbs',S=g.uniform(.8,1.15,len(B)))
    for z,r,k in ((1.1,1.5,1),(2.6,1.05,.7),(4.1,.6,.45)):
        for a in ((-2.2,-.95) if night else ()): lamp('POINT',(r*math.cos(a),r*math.sin(a),z),(0,0,0),9.5*k,(1,.62,.26),.25)
    # the star
    gs=mat('star',rgb('#ffcf5c'),.22,1.,emit=rgb('#ffb63d'),ek=(1.6 if night else .25)); V_,F_=[(0,-.085,0),(0,.085,0)],[]
    for i in range(10): r=.30 if i%2==0 else .125; a=np.pi/2+i*np.pi/5; V_.append((r*np.cos(a),0,r*np.sin(a)))
    for i in range(10): F_+=[(0,2+i,2+(i+1)%10),(1,2+(i+1)%10,2+i)]
    st=mesh('star',V_,F_,gs); [setattr(p,'use_smooth',False) for p in st.data.polygons]; st.location=(0,0,H_-.04)
    if night: lamp('POINT',(0,-.35,H_+.12),(0,0,0),9,(1,.7,.32),.1)
    e=link(bpy.data.objects.new('gifts',None)); G=[]
    for i,(x,y,w,h,rz,p,b,pt) in enumerate(((-1.18,-1.05,.095,.075,.3,'#b81326','#f1d48c',('dot','#f6e6d0',60)),(-.62,-1.42,.075,.055,-.25,'#f3ece0','#b81326',('stripe','#b81326',300)),(.62,-1.38,.085,.060,.35,'#0f5a3c','#e9bd55',None),(1.22,-1.0,.100,.085,-.35,'#e2b24a','#a40f22',None),(-1.75,-.75,.070,.050,.1,'#123c78','#e8eef8',('dot','#dfe8f8',70)),(.05,-1.68,.060,.042,.6,'#a40f22','#f5efe4',None),(1.80,-.85,.062,.046,.4,'#f3ece0','#0f5a3c',('stripe','#0f5a3c',330)))): 
        for o in gift((x/6,y/6,0),w,h,rz,p,b,40+i,pt): G.append(o)
    for o in list(bpy.context.scene.objects):
        if o.name.startswith('gift') and o is not e and o.parent is None: o.parent=e
    e.scale=(7.4,)*3; e.location=(0,-.25,.06)
    c=camera(3,20,(0,0,2.5),30); fit(c,[(0,0,H_+.45),(-1.5,-1.4,0),(1.5,-1.4,0),(0,-2.5,0)],top=.228,bottom=.87); return dict(expo=.15 if not night else 1.1,bounces=6)
def chalet(x,y,z,s,night,rz=.5):
    """A log cabin under the snow, its windows lit."""
    wo=mat('logs',rgb('#6b4023'),.75); ramp(wo,noise(wo,3,8,.65,stretch=(1,8,8)),[(.3,rgb('#432512')),(.7,rgb('#8a5a34'))]); bump(wo,noise(wo,8,6,stretch=(.4,8,8)),.4,.02); sn=mat('roof snow',rgb('#f6f9ff'),.6,sss=.3,sssr=(.5,.8,1),scale=.1); bump(sn,noise(sn,2.4,6),.35,.06); st=mat('chimney',rgb('#77706a'),.9); bump(st,noise(st,5,3),.8,.05); gl=mat('window',rgb('#ffcf87'),.3,emit=rgb('#ffa645'),ek=(7 if night else 1.1)); fr=mat('frame',rgb('#efe6d8'),.6); O=[]
    w,d,h=2.1,1.5,2.1
    for i in range(9):
        q=.13+i*.24
        for sy in (-1,1): O.append(tube('log',[(-w-.25,sy*d,q),(w+.25,sy*d,q)],.125,wo,kind='POLY'))
        for sx in (-1,1): O.append(tube('log',[(sx*w,-d-.25,q+.12),(sx*w,d+.25,q+.12)],.125,wo,kind='POLY'))
    for i in range(7):       # the gables
        q=h+.12+i*.24; k=d*(1-(i+.6)/7.2)
        for sx in (-1,1): O.append(tube('log',[(sx*w,-k,q),(sx*w,k,q)],.125,wo,kind='POLY'))
    X,T=np.meshgrid(np.linspace(-w-.62,w+.62,60),np.linspace(-1,1,61)); e=(1-((X/(w+.62))**2)**8)*(1-(T**2)**9); O.append(sheet('eaves',X,T*(d+.55),h+1.88-1.95*np.abs(T)+.0*X,wo)); O[-1].modifiers.new('t','SOLIDIFY').thickness=.09; O.append(sheet('snow',X*1.02,T*(d+.62),h+1.93-1.95*np.sqrt(T**2+.004)+.34*np.clip(e,0,1)**.4+.05*np.sin(X*2.1+T*3),sn,1)); O[-1].modifiers.new('t','SOLIDIFY').thickness=.05
    O+=[box('stack',(.52,.52,1.5),st,(.95,.55,h+1.75),0,.03),box('cap',(.66,.66,.24),sn,(.95,.55,h+2.6),0,.10),box('door',(.78,.10,1.5),fr,(.0,-d-.12,.80),0,.02),box('door',(.64,.12,1.38),wo,(.0,-d-.14,.78),0,.02)]
    for cx in (-1.2,1.2):
        O+=[box('frame',(.86,.08,.86),fr,(cx,-d-.13,1.18),0,.02),box('pane',(.70,.10,.70),gl,(cx,-d-.135,1.18),0,.0),box('bar',(.05,.12,.72),fr,(cx,-d-.14,1.18),0,.0),box('bar',(.72,.12,.05),fr,(cx,-d-.14,1.18),0,.0),box('sill',(.95,.24,.12),sn,(cx,-d-.20,.76),0,.05)]
    O+=[box('pane',(.10,.62,.62),gl,(-w-.135,0,1.2),0,0.),box('bar',(.12,.05,.66),fr,(-w-.14,0,1.2),0,0.),box('bar',(.12,.66,.05),fr,(-w-.14,0,1.2),0,0.)]; e=link(bpy.data.objects.new('chalet',None))
    for o in O: o.parent=e
    e.location=(x,y,z-.02); e.scale=(s,)*3; e.rotation_euler[2]=rz
    if night: lamp('POINT',(x-.12,y-1.0*s*2.6,z+.42),(0,0,0),5,(1,.60,.26),.1)
def winter(night):
    if night: moonlight(.10,.42); lamp("AREA",(-1.6,-4.2,2.6),(0,0,1.),13,(1,.88,.76),1.6)
    else: day(150,.62,2.7,(1,.90,.76),(-7,-5,4),.7)
    land(snow(night),lambda x,y:.30*hsnow(x,y)*np.clip((np.hypot(x,y)-.5)/2,.1,1)+.045*np.exp(-(x*x+y*y)/.35),X=(-26,18),Y=(-5,60),near=24,far=56); forest(night,1.6,5,64,(-24,12),9.,.13,.26,lambda x,y:.30*hsnow(x,y),((-1.92,13.5,1.25),(-1.8,10.5,.8))); O=[]; g=np.random.default_rng(4)
    chalet(-1.84,13.5,.30*float(hsnow(-1.84,13.5)),.262,night)
    sm=mat('snowball',rgb('#f6f9ff'),.62,sss=.35,sssr=(.5,.8,1),scale=.03); bump(sm,noise(sm,38,8,.7),.55,.012); bump(sm,noise(sm,240,4),.5,.003); tex=bpy.data.textures.new('lump','CLOUDS'); tex.noise_scale=.16; tex.noise_depth=4
    for i,(r,z) in enumerate(((.40,.35),(.285,.90),(.205,1.31))):
        b=ball('snow',r,sm,(0,0,z),128); b.scale=(1.03,1.0,.95); d=b.modifiers.new('d','DISPLACE'); d.texture=tex; d.strength=.045*r/.3; d.texture_coords='GLOBAL'; O.append(b)
    coal=mat('coal',rgb('#17171a'),.42,coat=.3); bump(coal,noise(coal,60,4),.8,.006); hd=lambda x,z,r,c:(x,-math.sqrt(max(0,r*r-x*x-(z-c)**2))*1.0-.004,z)
    for x,z in ((-.068,1.362),(.068,1.362)): b=ball('eye',.021,coal,hd(x,z,.205,1.31),20); b.scale=(1,.7,1)
    for x,z in zip((-.082,-.050,-.017,.017,.050,.082),(1.252,1.232,1.222,1.222,1.232,1.252)): ball('smile',.0115,coal,hd(x,z,.205,1.31),14)
    for z in (.80,.92,1.03): b=ball('button',.0225,coal,hd(0,z,.285,.90),20); b.scale=(1,.6,1)
    ca=mat('carrot',rgb('#e8701a'),.5,sss=.2,scale=.01); bump(ca,noise(ca,30,4,stretch=(1,1,14)),.5,.003); L=.25; k=lathe('carrot',[(.0001,0),(.020,.002),(.0275,.014)]+[(.0275*(1-t)**.75+.0012,.014+(L-.014)*t) for t in np.linspace(.08,1,16)]+[(.0001,L+.001)],ca,40,1); k.rotation_euler=(math.radians(94),0,math.radians(-22)); k.location=(0,-.190,1.312)
    br=asset('dry_branches_medium_01','dry_branches_medium_01_b','dry_branches_medium_01_c'); ks=sorted(br); 
    for s,o in zip((-1,1),(br[ks[1]],br[ks[0]])):
        o.location=(s*.22,-.02,.965); d=Vector((s*.86,-.22,.46)); o.rotation_mode='QUATERNION'; o.rotation_quaternion=d.to_track_quat('Y','Z'); o.scale=(1.02 if o.name.endswith('c') else .82,)*3; O.append(o)
    # the felt hat with its red band, dusted with snow
    fe=mat('felt',rgb('#1b1b20'),.85,sheen=.7); bump(fe,noise(fe,420,5),.4,.002); snowcap(fe,.55,.80,.95); hat=lathe('hat',[(0,.262),(.105,.262),(.123,.256),(.128,.245),(.122,.15),(.119,.05),(.122,.020),(.135,.010),(.190,.014),(.214,.022),(.219,.018),(.214,.010),(.18,.0),(.10,-.004)],fe,128,2); hb=lathe('band',[(.1222,.024),(.1245,.026),(.1240,.066),(.1218,.068)],satin('hb','#a81427'),128,1); hx=Matrix.Translation((.012,.010,1.462))@Euler((math.radians(-5),math.radians(9),0)).to_matrix().to_4x4()
    for o in (hat,hb): o.matrix_world=hx; O.append(o)
    # a hand-knitted scarf: every stitch is there
    def knit(name,path,W,up,cols,out):
        p=np.asarray(path,float); d=np.r_[0,np.cumsum(np.linalg.norm(np.diff(p,axis=0),axis=1))]; n=int(d[-1]/.0045); t=np.linspace(0,d[-1],n); C=np.stack([np.interp(t,d,p[:,i]) for i in range(3)],1); Tn=np.gradient(C,axis=0); Tn/=np.linalg.norm(Tn,axis=1,keepdims=True); N=np.stack([np.interp(t,d,np.asarray(out,float)[:,i]) for i in range(3)],1); N-=(N*Tn).sum(1,keepdims=True)*Tn; N/=np.linalg.norm(N,axis=1,keepdims=True); S_=np.cross(Tn,N); k=150; u=np.linspace(-.5,.5,k)[None]; cn=11; ph=u*cn; cell=np.abs(((ph+.5)%1)-.5); row=t[:,None]/.0155; st=np.abs(np.sin(np.pi*(row+cell*1.3)))**.7*np.sin(np.pi*np.clip(cell*2,0,1))**.6; h=.013*np.sqrt(np.clip(1-(2*u)**6,0,1))+.0075*st; q=C[:,None]+S_[:,None]*(u*W)[...,None]+N[:,None]*h[...,None]; o=sheet(name,q[...,0],q[...,1],q[...,2],None); stripe=((t//.085)%2).astype(int); 
        for m in cols: o.data.materials.append(m)
        o.data.polygons.foreach_set('material_index',np.repeat(stripe[:-1],k-1).astype(np.int32)); x=o.modifiers.new('t','SOLIDIFY'); x.thickness=.010; x.offset=-1; O.append(o)
        E=C[-1]; m=26; H=np.linspace(0,1,8)[None,:,None]; j=np.linspace(-.47,.47,m); base=E+S_[-1]*(j*W)[:,None]+N[-1]*.008
        for c in range(9): f=base+g.normal(0,.0022,(m,3)); hairs('fringe',f[:,None]+Tn[-1]*.075*H+N[-1]*(.010*np.sin(H*3))+g.normal(0,.007,(m,1,3))*H,.0016,cols[0],(1,.8))
    wo=[mat('w1',rgb('#b01025'),.85,sheen=.8),mat('w2',rgb('#efe6d8'),.85,sheen=.8)]; [bump(w,noise(w,800,4),.5,.001) for w in wo]
    a=np.linspace(-.35*np.pi,1.78*np.pi,120); r=.192; z=1.118+.018*np.sin(a*1+1.2); knit('scarf',np.stack([r*1.04*np.cos(a),r*np.sin(a),z],1),.105,None,wo,np.stack([np.cos(a),np.sin(a),0*a+.12],1))
    t=np.linspace(0,1,60); th=-1.95; x=-.02+.115*t**.9*0+.085+.02*np.sin(t*3); zz=1.10-.42*t; y=-np.sqrt(np.maximum(.300**2-(x)**2-np.minimum(np.abs(zz-.90),.24)**2,.0))-.012; y=np.minimum(y,-.205-.09*np.sin(np.clip(t,0,1)*np.pi*.62)); knit('end',np.stack([x,y,zz],1),.100,None,wo,np.stack([.18+0*t,-1+0*t,.25-.4*t],1))
    if night:
        A_=asset('wooden_lantern_01'); e=link(bpy.data.objects.new('lan',None))
        for o in A_.values(): o.parent=e
        e.location=(.72,-.42,.03); e.rotation_euler[2]=.35; flame((.72,-.42,.14),.05,26); lamp('POINT',(.72,-.42,.20),(0,0,0),7,(1,.55,.20),.03); O+=[o for o in A_.values() if o.type=='MESH']
    bpy.context.view_layer.update(); P=[p for p in corners(O) if abs(p[0])<.35 or p[2]<1]+[(0,-.4,0)]; c=camera(1.6,19,(0,0,.8),8); fit(c,P,top=.228,bottom=.87); c.data.shift_x+=.0; return dict(expo=.10 if not night else 1.5,bounces=6)
def meadow(P,seed=0,s=(.7,1.2),tall=False,tone=None,sat=1.,val=1.,k=.35):
    A_=asset('grass_medium_01',*['grass_medium_01_%s_LOD0'%x for x in (('large_a','large_b','large_c','mid_a','mid_b','mid_c','small_a','small_b')+(('tall_a','tall_b') if tall else ()))]); S=list(A_.values())
    for m in {m for o in S for m in o.data.materials if m}: 
        if tone: lighten(m,tone,k,None,sat,val)
        else: lighten(m,'#5f8f2e',.12,None,sat,val)
    g=np.random.default_rng(seed); n=len(P); return scatter(S,P,np.stack([g.normal(0,.08,n),g.normal(0,.08,n),g.uniform(0,6.3,n)],1),g.uniform(*s,n),name='grass',seed=seed)
def spread(n,near,far,h,seed=0,bias=1.):
    """Points all over what the camera sees of the ground, and only there; denser where the eye is close."""
    g=np.random.default_rng(seed); s=bpy.context.scene; c=s.camera; bpy.context.view_layer.update(); f=[c.matrix_world.to_3x3()@v for v in c.data.view_frame(scene=s)]; o=np.array(c.location); d=near*(far/near)**(g.random(n)**bias); xs=[v.x/v.y for v in f]; lo,hi=min(xs)*1.06-.01,max(xs)*1.06+.01; u=g.uniform(lo,hi,n); y=o[1]+d; x=o[0]+u*d; return np.stack([x,y,h(x,y)],1)
def hill(x,y): return .16*np.sin(x*.16+.6)+.12*np.sin(x*.31+y*.2)+.05*np.sin(x*.8-y*.5)+.010*np.maximum(y-8,0)**1.2
def leaves(o,idx,n,g):
    """Where the leaves of a scanned tree are, and which way they look; the leaves themselves are taken off."""
    m=o.data; N=len(m.polygons); mi=np.zeros(N,np.int32); m.polygons.foreach_get('material_index',mi); C=np.zeros(N*3,np.float32); m.polygons.foreach_get('center',C); D=np.zeros(N*3,np.float32); m.polygons.foreach_get('normal',D); k=np.where(mi==idx)[0]; k=g.choice(k,n,replace=len(k)<n); return C.reshape(-1,3)[k],D.reshape(-1,3)[k],mi
def strip(o,idx):
    import bmesh; b=bmesh.new(); b.from_mesh(o.data); bmesh.ops.delete(b,geom=[f for f in b.faces if f.material_index==idx],context='FACES'); d=o.data.copy(); b.to_mesh(d); b.free(); o.data=d
def blossom(ms,seed):
    """A cluster of five-petalled flowers with their stamens."""
    g=np.random.default_rng(seed); parts=[]; V=[]; yl=[]
    for _ in range(9):
        d=g.normal(0,1,3); d[2]=d[2]*.8+.15; d/=np.linalg.norm(d); q=np.array(Vector(d).to_track_quat('Z','Y').to_matrix()); p=d*g.uniform(.026,.040); r=g.uniform(.0155,.020); tw=g.uniform(0,6)
        for i in range(5):
            a=tw+i*2*np.pi/5; v=np.linspace(0,1,5)[:,None]; u=np.linspace(-1,1,5)[None]; w=.62*np.sin(np.pi*(.10+.74*v))**.8; X=r*v*(1-.10*(1-u**2)*(v>.9)); Y=r*w*u; Z=r*(.30*v**1.6+.12*u**2*v); L=np.stack([X*np.cos(a)-Y*np.sin(a),X*np.sin(a)+Y*np.cos(a),np.broadcast_to(Z,Y.shape)],-1)@q.T+p; parts.append((L[...,0],L[...,1],L[...,2]))
        yl.append(p+q[:,2]*r*.10)
    return join('blossom',parts,ms,0,0)
def pinkmat(night):
    m=mat('blossom',rgb('#f7b9cf'),.6,sheen=.2); n,l,b=nodes(m); uv=n.new('ShaderNodeUVMap'); s=n.new('ShaderNodeSeparateXYZ'); l.new(uv.outputs[0],s.inputs[0]); c=ramp(m,s.outputs[1],[(0,rgb('#d2487a')),(.18,rgb('#f3a9c3')),(.6,rgb('#fbd3e1')),(1,rgb('#fff0f5'))],None); oi=n.new('ShaderNodeObjectInfo'); h=n.new('ShaderNodeHueSaturation'); mr=n.new('ShaderNodeMapRange'); mr.inputs[3].default_value=.55; mr.inputs[4].default_value=1.25; l.new(oi.outputs['Random'],mr.inputs[0]); l.new(mr.outputs[0],h.inputs['Saturation']); l.new(c,h.inputs['Color']); l.new(h.outputs[0],b.inputs['Base Color']); o=[x for x in n if x.type=='OUTPUT_MATERIAL'][0]; t=n.new('ShaderNodeBsdfTranslucent'); l.new(h.outputs[0],t.inputs[0]); x=n.new('ShaderNodeMixShader'); x.inputs[0].default_value=.38; l.new(b.outputs[0],x.inputs[1]); l.new(t.outputs[0],x.inputs[2]); l.new(x.outputs[0],o.inputs[0]); return m
def lanterns(P,night,r=.13,k=9):
    if not night: return
    pa=mat('lantern',rgb('#ffe3b0'),.7,emit=rgb('#ffa53e'),ek=7); ir=mat('iron',rgb('#2a2018'),.5,.6)
    for i,(x,y,z,zt) in enumerate(P):
        t=np.linspace(0,1,40); o=lathe('lantern',[(r*(.42+.58*np.sin(np.pi*(.12+.76*q))**.8)*(1+.022*np.cos(q*np.pi*22)),r*1.9*(q-.5)) for q in t],pa,64,0); o.location=(x,y,z); 
        for s in (-1,1): c=lathe('cap',[(0,0),(r*.50,0),(r*.50,.02),(0,.02)],ir,32,0); c.location=(x,y,z+s*r*.95-.01)
        tube('wire',[(x,y,z+r),(x,y,(z+zt)/2),(x,y,zt)],.004,ir,kind='POLY'); lamp('POINT',(x,y-r*1.6,z),(0,0,0),k,(1,.60,.25),.10); lamp('POINT',(x,y+r*1.6,z),(0,0,0),k,(1,.60,.25),.10)
def hang(o,spots,night,drop=.34,r=.13,k=9):
    if not night: return
    bpy.context.view_layer.update(); m=o.data; v=np.empty(len(m.vertices)*3,np.float32); m.vertices.foreach_get('co',v); M=np.array(o.matrix_world); v=v.reshape(-1,3)[::3]@M[:3,:3].T+M[:3,3]; P=[]
    for x,y in spots:
        d=np.hypot(v[:,0]-x,v[:,1]-y); q=v[(d<.42)&(v[:,2]>M[2,3]+1.5)]
        if len(q)<5: continue
        z=np.sort(q[:,2])[len(q)//50]; p=q[np.argmin(np.abs(q[:,2]-z))]; P.append((float(p[0]),float(p[1]),float(p[2])-drop,float(p[2])+.06))
    lanterns(P,night,r,k); print('lanterns',len(P))
def spring(night):
    if night: moonlight(.20,.90)
    else: day(60,.70,3.3,(1,.93,.80))
    g=np.random.default_rng(3); gr=pbr('leafy_grass',.5); lighten(gr,'#4c7420',.80,.95,1.,.8); land(gr,hill,near=30,far=70); T=asset('island_tree_01','island_tree_01_LOD0')['island_tree_01_LOD0']; C,D,_=leaves(T,1,15000,g); strip(T,1); T.location=(0,0,float(hill(0,0))-.05); m=pinkmat(night); S=[blossom(m,i) for i in range(5)]; n=len(C); C=C+D*.02+g.normal(0,.035,(n,3)); fl=scatter(S,C,g.uniform(0,6.3,(n,3)),g.uniform(.85,1.45,n),name='flowers'); fl.location=T.location; T.scale=fl.scale=(1.12,)*3; T.rotation_euler[2]=fl.rotation_euler[2]=.4
    far=bpy.data.collections.new('cherry')
    for o in (T,fl): q=o.copy(); q.location=(0,0,0); far.objects.link(q)
    for x,y,s,a in ((-9.5,15,.62,2),(-17.5,24,.74,1),(-23,17,.66,4),(8.6,20,.62,3),(15,31,.72,5),(-4.4,33,.70,.5),(-33,32,.80,2.4),(-12,40,.8,3.3),(4.5,42,.8,1.2)): plant(far,(x,y,float(hill(x,y))-.05),a,s)
    c=camera(2.5,20,(0,0,2.5),26); fit(c,corners([T])+[(-2.7,0,3),(2.7,0,3),(0,-1.2,.05)],top=.228,bottom=.86); cd=-c.location.y; P=spread(80000,cd*.55,cd+66,hill,1); P=P[(np.hypot(P[:,0],P[:,1])>.35)&(P[:,1]<22+16*g.random(len(P)))]; meadow(P,2,(.55,1.05),tone='#9cbf56',sat=.95,val=1.5,k=.55)
    # fallen petals, daisies
    pt=[]; v=np.linspace(0,1,5)[:,None]; u=np.linspace(-1,1,5)[None]; w=.62*np.sin(np.pi*(.10+.74*v))**.8; pt=join('pt',[(.020*v*np.ones_like(u),.020*w*u,.006*v**2+.004*u**2)],m,0,0); n=9000; a=g.uniform(0,6.3,n); q=3.1*np.sqrt(g.random(n))*g.uniform(.5,1.25,n); X=q*np.cos(a); Y=q*np.sin(a)-.2; scatter([pt],np.stack([X,Y,hill(X,Y)+g.uniform(.02,.13,n)],1),g.uniform(-.5,.5,(n,3))*[1,1,12],g.uniform(.9,1.5,n),name='fallen')
    dw=mat('daisy',rgb('#ffffff'),.6,sss=.1); dy=mat('eye',rgb('#f2b41c'),.7); pr=[]
    for i in range(15): a=i*2*np.pi/15; v=np.linspace(0,1,4)[:,None]; u=np.linspace(-1,1,3)[None]; X=.008+.020*v*np.ones_like(u); Y=.0036*np.sin(np.pi*(.2+.6*v))*u; Z=.004*v*np.ones_like(u); pr.append((X*np.cos(a)-Y*np.sin(a),X*np.sin(a)+Y*np.cos(a),Z))
    d=join('daisy',pr,dw,0,0); e=ball('eye',.0085,dy,(0,0,.002),16); bpy.ops.object.select_all(action='DESELECT'); d.select_set(True); e.select_set(True); bpy.context.view_layer.objects.active=d; bpy.ops.object.join(); Q=spread(2600,cd*.6,cd+18,hill,9); Q[:,2]+=.13; scatter([d],Q,g.normal(0,.25,(len(Q),3)),g.uniform(1,1.6,len(Q)),name='daisies')
    lanterns([(-1.75,-.8,2.05,3.0),(-.75,-1.35,2.35,3.4),(.65,-1.3,2.0,3.2),(1.75,-.7,2.3,3.2),(-.1,-1.5,1.75,3.1)],night,k=11)
    return dict(expo=.05 if not night else 1.0,bounces=6,**(NV if night else {}))
def autumn(night):
    if night: moonlight(.20,.90)
    else: day(200,.62,3.3,(1,.84,.62),(-7,-5,4.4))
    g=np.random.default_rng(6); gr=pbr('leaves_forest_ground',.42); lighten(gr,'#b8641c',.30,.85,1.1,1.5 if not night else 1.1); land(gr,hill,near=30,far=70); T=asset('tree_small_02','tree_small_02_LOD0')['tree_small_02_LOD0']; J=asset('jacaranda_tree','jacaranda_tree_LOD0')['jacaranda_tree_LOD0']
    def fire(o,seed,tones):
        for i,m in enumerate(o.data.materials):
            if m and 'leaves' in m.name:
                n,l=m.node_tree.nodes,m.node_tree.links; b,ci=surface(m); s=ci.links[0].from_socket; bw=n.new('ShaderNodeRGBToBW'); l.new(s,bw.inputs[0]); ge=n.new('ShaderNodeNewGeometry'); t=n.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value=.55 if o is J else 1.1; t.inputs['Detail'].default_value=8; t.inputs['Roughness'].default_value=.72; l.new(ge.outputs['Position'],t.inputs[0]); c=n.new('ShaderNodeValToRGB'); e=c.color_ramp.elements
                while len(e)<len(tones): e.new(.5)
                for x,(p,h) in zip(e,tones): x.position=p; x.color=rgb(h)
                l.new(t.outputs[0],c.inputs[0]); mr=n.new('ShaderNodeMapRange'); mr.inputs[1].default_value=0; mr.inputs[2].default_value=.16; mr.inputs[3].default_value=.45; mr.inputs[4].default_value=1.25; l.new(bw.outputs[0],mr.inputs[0]); x=n.new('ShaderNodeMix'); x.data_type='RGBA'; x.blend_type='MULTIPLY'; x.inputs[0].default_value=1; l.new(c.outputs[0],x.inputs[6]); l.new(mr.outputs[0],x.inputs[7]); l.new(x.outputs[2],ci)
                b.inputs['Translucency'].default_value=.5
    tones=[(.28,'#7d1808'),(.42,'#c93a0c'),(.53,'#ee7413'),(.64,'#f6a41f'),(.78,'#f7c94a')]; fire(J,1,tones); fire(T,2,tones); k=.40; J.scale=(k,)*3; J.location=(0,0,float(hill(0,0))-.1); J.rotation_euler[2]=2.2
    cs=[]
    for o,s in ((T,1.35),(J,.40)): c=bpy.data.collections.new('t'); q=o.copy(); q.location=(0,0,0); q.scale=(s,)*3; c.objects.link(q); cs.append(c)
    hide(T)
    for i,(x,y,s,a) in enumerate(((-12.5,17,.55,2),(-19,26,.80,1),(-27,18,.60,4),(9.5,22,.60,3),(15,33,.85,5),(-6.5,34,.80,.5),(-35,34,.9,2.4),(-13,44,.95,1),(4.5,45,.95,2))): plant(cs[1 if i%2 else 0],(x,y,float(hill(x,y))-.05),a,s*(.85 if i%2 else 1.0))
    # real leaves, fallen
    L=asset('tree_small_02','tree_small_02_leaves_d_LOD0'); 
    lm=[]
    for i,h in enumerate(('#c93a0c','#ee7413','#f3b02a','#8c2408','#d9861d')): 
        v=np.linspace(0,1,9)[:,None]; u=np.linspace(-1,1,7)[None]; w=.36*np.sin(np.pi*v**.8)**.8*(1+.25*np.abs(np.sin(v*11))); m=mat('fallen%d'%i,rgb(h),.6,sss=.05); lm.append(join('lf',[(.075*(v-.5)*np.ones_like(u),.075*w*u,.012*np.sin(v*3+i)+.016*np.abs(u)**1.5*(i%3-.6)+.010*(v-.5)**2*8)],m,1,0))
    for o in L.values(): bpy.data.objects.remove(o)
    c=camera(2.5,20,(0,0,3),32); fit(c,corners([J])+[(0,-1.4,.05)],top=.228,bottom=.86); cd=-c.location.y; P=spread(85000,cd*.55,cd+40,hill,4); n=len(P); P[:,2]+=g.uniform(.006,.03,n); q=6000; a=g.uniform(0,6.3,q); rr=4.2*np.sqrt(g.random(q)); X=rr*np.cos(a); Y=rr*np.sin(a)-.4; P=np.concatenate([P,np.stack([X,Y,hill(X,Y)+g.uniform(.008,.05,q)],1)]); n=len(P); scatter(lm,P,np.stack([g.normal(0,.4,n),g.normal(0,.4,n),g.uniform(0,6.3,n)],1),g.uniform(.8,1.5,n),name='carpet')
    G=spread(5000,cd*.55,cd+40,hill,8); meadow(G,5,(.6,1.),tone='#8a7a2a',sat=.8,val=1.1)
    hang(J,((-3.0,-.9),(-2.0,-1.6),(-.9,-1.9),(.5,-1.7),(1.5,-1.5),(2.6,-.8),(3.4,.2)),night,.42,.15,15)
    return dict(expo=.0 if not night else 1.0,bounces=6,**(NV if night else {}))
def pumpkin(R,seed,skin,face=None,H_=.80,ribs=10):
    """A pumpkin with ribs, a dry stalk and real thickness; carved right through when it has a face."""
    g=np.random.default_rng(seed); nt,na=110,300; t=np.linspace(0,1,nt)[:,None]; a=np.linspace(0,2*np.pi,na,endpoint=False)[None]; ph=np.pi*t; ofs=.10*np.sin(3*a+seed)+.05*np.sin(5*a+2*seed); rib=np.abs(np.cos((a*ribs+ofs*3)/2))**.55; r=np.sin(ph)**.88; amp=.135*np.sin(ph)**.6; rad=R*r*(1-amp*(1-(1-rib)*-1*-1)*0-amp*(1-np.abs(np.sin((a*ribs+ofs*3)/2))**.62))*(1+.025*np.sin(a+seed)+.018*np.sin(2*a+seed*2)); Z=R*H_*np.cos(ph); Z=Z-R*.26*np.exp(-(np.sin(ph)/.34)**2)*np.sign(np.cos(ph))*np.where(np.cos(ph)>0,1,.5); Z=Z*(1+.02*np.sin(2*a+seed))
    X=rad*np.cos(a); Y=rad*np.sin(a); o=sheet('pumpkin',X,Y,Z,skin,0,True); weld(o)
    if face:
        fl=flesh.copy(); n,l,b=nodes(fl); tc=n.new('ShaderNodeTexCoord'); vd=n.new('ShaderNodeVectorMath'); vd.operation='DISTANCE'; vd.inputs[1].default_value=(0,-.10*R,-.42*R); l.new(tc.outputs['Object'],vd.inputs[0]); mr=n.new('ShaderNodeMapRange'); mr.inputs[1].default_value=-.48*R; mr.inputs[2].default_value=.62*R; sz=n.new('ShaderNodeSeparateXYZ'); l.new(tc.outputs['Object'],sz.inputs[0]); hx=n.new('ShaderNodeMath'); hx.operation='ABSOLUTE'; l.new(sz.outputs[0],hx.inputs[0]); hy=n.new('ShaderNodeMath'); hy.operation='MULTIPLY_ADD'; hy.inputs[1].default_value=.55; l.new(hx.outputs[0],hy.inputs[0]); l.new(sz.outputs[2],hy.inputs[2]); l.new(hy.outputs[0],mr.inputs[0]); g_=n.new('ShaderNodeValToRGB'); e_=g_.color_ramp.elements; e_[0].position=0; e_[0].color=(1.,.80,.30,1) if GLOW>.3 else (.80,.24,.030,1); e_[1].position=1; e_[1].color=(.92,.20,.008,1) if GLOW>.3 else (.10,.022,.004,1); q_=e_.new(.42); q_.color=(1.,.50,.045,1) if GLOW>.3 else (.38,.085,.010,1); l.new(mr.outputs[0],g_.inputs[0]); wv=noise(fl,9/R*.5,6,.6); mu=n.new('ShaderNodeMath'); mu.operation='MULTIPLY_ADD'; mu.inputs[1].default_value=1.1*GLOW; mu.inputs[2].default_value=.45*GLOW; l.new(wv,mu.inputs[0]); l.new(g_.outputs[0],b.inputs['Emission Color']); l.new(mu.outputs[0],b.inputs['Emission Strength'])
        o.data.materials.append(fl); inn=sheet('inner',X*.88,Y*.88,Z*.86,fl,0,True); weld(inn); m=o.modifiers.new('h','BOOLEAN'); m.operation='DIFFERENCE'; m.object=inn; m.solver='EXACT'; cut=[]
        for poly in face:
            p=np.array(poly)*R; n=len(p); V_=[(x*1.06,-R*1.4,z*1.02) for x,z in p]+[(x*.90,-R*.25,z*.96) for x,z in p]; F_=[tuple(range(n)),tuple(range(2*n-1,n-1,-1))]+[(i,i+n,(i+1)%n+n,(i+1)%n) for i in range(n)]; c=mesh('cut',V_,F_,fl); [setattr(q,'use_smooth',False) for q in c.data.polygons]
            import bmesh; b=bmesh.new(); b.from_mesh(c.data); bmesh.ops.recalc_face_normals(b,faces=b.faces); b.to_mesh(c.data); b.free(); m=o.modifiers.new('c','BOOLEAN'); m.operation='DIFFERENCE'; m.object=c; m.solver='EXACT'; cut.append(c)
        bake(o); [bpy.data.objects.remove(c) for c in cut+[inn]]; [setattr(p_,'use_smooth',True) for p_ in o.data.polygons]; o.data.set_sharp_from_angle(angle=math.radians(32))
    s=np.linspace(0,1,14); aa=np.linspace(0,2*np.pi,60,endpoint=False)[None]; w=R*np.interp(s,[0,.12,.35,.8,.93,1],[.24,.135,.092,.085,.10,.088])[:,None]*(1+.17*np.cos(aa*5+s[:,None]*2.4)); cx=R*.20*s**2.2; zz=R*(H_-.31)+R*.46*s; X=np.concatenate([cx[:,None]+w*np.cos(aa),np.full((1,60),cx[-1])]); Y=np.concatenate([w*np.sin(aa),np.zeros((1,60))]); Z=np.concatenate([zz[:,None]*np.ones_like(aa)+.10*w*np.cos(aa)*-s[:,None],np.full((1,60),zz[-1]+.002)]); k=sheet('stalk',X,Y,Z,stalk,1,True); k.parent=o; k.rotation_euler[2]=g.uniform(-1,1); return o
def pskin(name,c1,c2,c3):
    m=mat(name,rgb(c1),.36,sss=.10,sssr=(1,.35,.1),scale=.02,coat=.25,coatr=.22); ramp(m,noise(m,5,9,.68,stretch=(1,1,.35)),[(.30,rgb(c2)),(.52,rgb(c1)),(.72,rgb(c3))]); bump(m,noise(m,26,7,.65),.22,.006); bump(m,noise(m,130,3),.18,.002); return m
def halloween(night):
    global flesh,stalk,GLOW
    GLOW=.74 if night else .26
    if night: moonlight(.16,.55,(4,7,5)); lamp('AREA',(-3,-4,3),(0,0,.4),26,(1,.62,.36),1.5)
    else: day(200,.58,3.0,(1,.86,.66),(-7,-5,4.6))
    h=lambda x,y:.25*hill(x,y)*np.clip(np.hypot(x,y)/3,0,1); g=np.random.default_rng(2); gr=pbr('leaves_forest_ground',.8); lighten(gr,'#9a5a22',.22,.85,1.,1.4 if not night else 1.2); land(gr,h,X=(-34,24),Y=(-9,60),near=20,far=50)
    flesh=mat('flesh',rgb('#5a2408'),.7,sss=.0,sssr=(1,.6,.2),scale=.02); stalk=mat('stalk',rgb('#8a8a52'),.75); ramp(stalk,noise(stalk,30,6,stretch=(3,3,.4)),[(.3,rgb('#4f4a26')),(.7,rgb('#a59e6a'))]); bump(stalk,noise(stalk,60,5,stretch=(4,4,.3)),.6,.006)
    or_=pskin('orange','#e8690c','#b94806','#f58a1e'); or2=pskin('orange2','#dd7a1c','#a9520c','#f0a040'); wh=pskin('white','#efe6cf','#d8cba6','#fbf6e8'); gr_=pskin('green','#54663f','#33452a','#8b9a62')
    arc=lambda x0,x1,z,am,n:[(x,z+am*(1-((x-(x0+x1)/2)/((x1-x0)/2))**2)) for x in np.linspace(x0,x1,n)]
    eye=lambda s:[(s*.17,.20),(s*.30,.13),(s*.50,.17),(s*.57,.40),(s*.40,.34),(s*.26,.27)]
    top_=[(-.62,-.02),(-.52,-.13),(-.40,-.17),(-.36,-.07),(-.25,-.085),(-.225,-.215),(-.05,-.235),(-.03,-.115),(.10,-.11),(.13,-.225),(.27,-.205),(.31,-.08),(.42,-.055),(.45,-.15),(.62,-.02)]; bot_=[(.55,-.20),(.42,-.34),(.30,-.41),(.27,-.29),(.14,-.315),(.11,-.46),(-.06,-.465),(-.10,-.335),(-.22,-.32),(-.26,-.42),(-.42,-.34),(-.55,-.20)]
    f1=[eye(-1),eye(1),[(-.075,.02),(.075,.02),(0,.15)],top_+bot_]; O=[]
    hap=lambda s:[(s*(.33+.13*math.cos(q)),.20+.155*math.sin(q)) for q in np.linspace(0,2*np.pi,20,endpoint=False)]; f2=[hap(-1),hap(1),[(-.06,-.02),(.06,-.02),(0,.08)],[(-.50,-.12),(-.30,-.21),(-.13,-.24),(-.12,-.15),(.02,-.15),(.03,-.245),(.28,-.21),(.50,-.12),(.42,-.30),(.22,-.42),(.10,-.44),(.08,-.34),(-.06,-.34),(-.08,-.44),(-.24,-.41),(-.42,-.30)]]
    def put(o,x,y,R,H_,rz,tilt=0): o.location=(x,y,float(h(x,y))+R*H_*.90); o.rotation_euler=(tilt,tilt*.4,rz); O.append(o)
    a=pumpkin(.50,1,or_,f1,.80,11); put(a,0,0,.50,.80,.06); b=pumpkin(.30,4,or2,f2,.86,9); put(b,.80,-.18,.30,.86,-.16); put(pumpkin(.27,6,or2,None,.74,10),-.74,-.08,.27,.74,.8,.06); put(pumpkin(.165,8,wh,None,.62,12),-.52,-.52,.165,.62,.3,-.05); put(pumpkin(.13,9,gr_,None,.70,10),.42,-.60,.13,.70,1.,.05); put(pumpkin(.33,12,or_,None,.78,10),-3.9,1.1,.33,.78,.8); put(pumpkin(.22,13,wh,None,.62,12),-3.3,.6,.22,.62,.1); put(pumpkin(.26,14,or2,None,.80,10),-6.1,1.6,.26,.8,.1); main=O[:5]
    fl=1. if night else .35
    for o,R,k in ((a,.50,16),(b,.30,6.5)): q=o.location; lamp('POINT',(q.x,q.y+.02,q.z-R*.30),(0,0,0),k*(.05 if night else .02),(1,.66,.20),.05)
    if night: lamp('POINT',(0,-1.0,.10),(0,0,0),3.0,(1,.5,.15),.2)
    wax=mat('wax',rgb('#f3ead6'),.4,sss=.6,sssr=(1,.55,.3),scale=.02); 
    for i,(x,y,hh,r) in enumerate(((-.27,-.66,.17,.034),(-.15,-.74,.11,.036),(.66,-.66,.13,.034),(1.16,-.52,.16,.032),(-1.12,-.50,.14,.034))):
        t=np.linspace(0,2*np.pi,72,endpoint=False)[None]; z=np.linspace(0,1,24)[:,None]; dr=np.clip(np.sin(t*4+i)+.6*np.sin(t*7+2*i),0,2)/1.6; rr=r*(1+.12*dr*(z>.45-.4*dr)*np.clip((z-.1)*4,0,1)+.03*np.sin(z*9+t*2)); X=np.concatenate([rr*np.cos(t),.72*r*np.cos(t),0*t]); Y=np.concatenate([rr*np.sin(t),.72*r*np.sin(t),0*t]); Z=np.concatenate([hh*z*np.ones_like(t)+.006*np.sin(t*3+i)*z,0*t+hh-.008,0*t+hh-.010]); o=sheet('cand',X,Y,Z,wax,1,True); z0=float(h(x,y)); o.location=(x,y,z0+.005); tube('w',[(x,y,z0+hh-.01),(x+.001,y,z0+hh+.012)],.0018,mat('wk',rgb('#1c1410'),.9),kind='POLY'); flame((x,y,z0+hh+.010),.058,5.5); lamp('POINT',(x,y-.004,z0+hh+.045),(0,0,0),.55 if night else .12,(1,.55,.2),.012)
    # bare trees: the scanned trunks without a single leaf
    T=asset('island_tree_01','island_tree_01_LOD0')['island_tree_01_LOD0']; strip(T,1); J=asset('jacaranda_tree','jacaranda_tree_LOD0')['jacaranda_tree_LOD0']; strip(J,2)
    for o in (T,J):
        for m in o.data.materials:
            if m: lighten(m,'#2a211c' if night else '#5a4a40',.55,.9)
    J.scale=(.205,)*3; J.location=(2.75,2.9,-.05); J.rotation_euler[2]=.9; T.scale=(.62,)*3; T.location=(-2.9,4.6,-.05); T.rotation_euler[2]=2.
    for o,x,y,s,r_ in ((J,-7.4,8,.23,2.2),(T,6.8,9,.72,1.),(J,-13.5,11,.27,4.),(T,-10.2,6.4,.60,3.3)): copy(o,(x,y,0),(0,0,r_),s)
    lm=[]
    for i,c_ in enumerate(('#a83a12','#c4691c','#c99436','#6b2a10','#8c5a2a')): v=np.linspace(0,1,9)[:,None]; u=np.linspace(-1,1,7)[None]; w=.36*np.sin(np.pi*v**.8)**.8*(1+.25*np.abs(np.sin(v*11))); lm.append(join('lf',[(.075*(v-.5)*np.ones_like(u),.075*w*u,.012*np.sin(v*3+i)+.016*np.abs(u)**1.5*(i%3-.6)+.010*(v-.5)**2*8)],mat('fl%d'%i,rgb(c_),.6),1,0))
    c=camera(.7,20,(0,0,.4),6); fit(c,corners([a])+[(0,-.80,.02),(-1.0,-.4,.2),(1.1,-.4,.2)],top=.35,bottom=.875); cd=-c.location.y; P=spread(42000,cd*.6,cd+22,h,4); n=len(P); P[:,2]+=g.uniform(.006,.035,n); scatter(lm,P,np.stack([g.normal(0,.5,n),g.normal(0,.5,n),g.uniform(0,6.3,n)],1),g.uniform(.45,1.0,n),name='carpet'); G=spread(4200,cd*.6,cd+24,h,8); G=G[(np.hypot(G[:,0],G[:,1])>.7)]; meadow(G,5,(.35,.7),tone='#7d7a35',sat=.8)
    return dict(expo=.0 if not night else .85,bounces=8)
def paint(o,C,m):
    c=o.data.color_attributes.new('c','FLOAT_COLOR','POINT'); c.data.foreach_set('color',np.concatenate([C.reshape(-1,3),np.ones((C.size//3,1))],1).astype(np.float32).ravel()); n,l,b=nodes(m); a=n.new('ShaderNodeAttribute'); a.attribute_name='c'; l.new(a.outputs['Color'],b.inputs['Base Color']); return o
L3=lambda h:np.array(rgb(h)[:3])
def egg(kind,cols,s=.030):
    """A blown egg, painted by hand: brush bands, dots, zigzags, small flowers."""
    n,k=200,360; v=np.linspace(0,1,n)[:,None]; a=np.linspace(0,2*np.pi,k,endpoint=False)[None]; ph=np.pi*v; z=-np.cos(ph); w=np.sin(ph)*(1-.13*z); c=[L3(x) for x in cols]; wob=.006*np.sin(a*7)+.004*np.sin(a*17+1); u=v+wob; C=np.broadcast_to(c[0],(n,k,3)).copy()
    def on(M,col): C[M]=col
    band=lambda c0,w0:np.abs(u-c0)<w0
    if kind=='stripe':
        for i,x in enumerate(np.linspace(.16,.84,7)): on(np.broadcast_to(band(x,.026 if i%2 else .040),(n,k)),c[1+i%(len(c)-1)])
    if kind=='zig':
        for i,x in enumerate((.30,.44,.58,.72)): q=.040*np.abs(((a*9/np.pi+i)%2)-1)-.020; on(np.abs(u-x-q)<.014,c[1+i%(len(c)-1)])
        on(np.broadcast_to(band(.17,.016)|band(.85,.016),(n,k)),c[-1])
    if kind=='dot':
        for i in range(8):
            x=.13+.105*i; m=max(4,int(14*np.sin(np.pi*x))); da=((a*m/(2*np.pi)+.5*(i%2))%1-.5)*2*np.pi/m*np.sin(np.pi*x); on(np.hypot(da,(v-x)*np.pi*1.05)<.088,c[1+i%(len(c)-1)])
    if kind=='flower':
        for i,x in enumerate((.27,.50,.73)):
            m=(5,7,5)[i]; da=((a*m/(2*np.pi)+.5*(i%2))%1-.5)*2*np.pi/m*np.sin(np.pi*x); dz=(v-x)*np.pi*1.05; rr=np.hypot(da,dz); an=np.arctan2(dz,da); on(rr<.17*(.62+.38*np.abs(np.cos(2.5*an))),c[1]); on(rr<.052,c[2])
        on(np.broadcast_to(band(.385,.008)|band(.615,.008)|band(.12,.014)|band(.88,.014),(n,k)),c[3 if len(c)>3 else 2])
    o=sheet('egg',s*.78*w*np.cos(a),s*.78*w*np.sin(a),np.broadcast_to(s*z*1.06,(n,k)),None,0,True); m=mat('shell_'+kind+cols[0],(1,1,1,1),.30,sss=.12,sssr=(1,.8,.7),scale=.004,coat=.45,coatr=.12); bump(m,noise(m,900,4),.10,.0004); o.data.materials.append(m); return paint(o,C,m)
def tulip(col,edge,seed,h=.20):
    g=np.random.default_rng(seed); m=petalmat('tu%d'%seed,edge,col,col,.40,.42,.15,.004); P=[petal(.0060,.043,.0085+.004*(i>2),-.0035 if i>2 else -.005,1.02,i*np.pi/3*2+(np.pi/3 if i>2 else 0)+g.normal(0,.05),.0005,g,pinch=.10,p=.75,z0=-.001*(i>2)) for i in range(6)]; f=join('tulip',P,m,1,.0006); st=mat('tst',rgb('#7ba04a'),.45,sss=.2,sssr=(.5,1,.2),scale=.003); bx,by=g.normal(0,.012,2); s=bake(tube('st',[(0,0,0),(bx*.3,by*.3,h*.5),(bx,by,h)],.0024,st)); f.data.transform(Matrix.Translation((bx,by,h-.001))@Euler((g.normal(0,.12),g.normal(0,.12),g.uniform(0,6))).to_matrix().to_4x4()); lm=leafmat('tl%d'%seed,'#4f7c3c','#87ad68',.45); L=[]
    for i in range(3): q=leaf(lm,.17*g.uniform(.8,1.05),.017,.55,.5,0,seed*3+i,44,13); q.data.transform(Euler((math.radians(g.uniform(62,76)),0,g.uniform(0,6.3))).to_matrix().to_4x4()); L.append(q)
    bpy.ops.object.select_all(action='DESELECT'); [q.select_set(True) for q in [f,s]+L]; bpy.context.view_layer.objects.active=f; bpy.ops.object.join(); return f
def rabbit(night):
    """The chocolate rabbit of the confectioner's window: cast in a mould, its coat engraved, a gold ribbon and a bell round its neck. It looks towards -X."""
    def blob(c,q,rot=(0,0,0)): b=ball('b',1,None,(0,0,0),56); b.data.transform(Matrix.Translation(c)@Euler(rot).to_matrix().to_4x4()@Matrix.Diagonal((*q,1))); return b
    P=[blob((.012,0,.092),(.074,.066,.092),(0,-.10,0)),blob((-.012,0,.150),(.050,.049,.062),(0,-.18,0)),blob((-.030,0,.228),(.054,.047,.048),(0,.12,0)),blob((-.064,0,.214),(.031,.031,.026)),blob((.088,0,.040),(.026,.026,.026)),blob((.0,0,.010),(.098,.074,.012))]
    for s in (-1,1):
        P+=[blob((.022,s*.048,.062),(.060,.031,.056),(0,.15,0)),blob((-.048,s*.044,.024),(.052,.020,.017),(0,0,s*.10)),blob((-.052,s*.024,.128),(.018,.0155,.044),(s*.12,.55,0)),blob((-.078,s*.018,.098),(.017,.0135,.0125)),blob((-.071,s*.0145,.206),(.018,.0155,.0145)),blob((-.052,s*.029,.236),(.017,.012,.014))]
        e=ball('ear',1,None,(0,0,0),72); v=np.empty(len(e.data.vertices)*3,np.float32); e.data.vertices.foreach_get('co',v); v=v.reshape(-1,3); h=(v[:,2]+1)/2; w=.0225*np.interp(h,[0,.12,.45,.75,.92,1],[.62,.78,1.08,.98,.70,.52]); f=np.clip(-v[:,0],0,1); q=np.stack([v[:,0]*.0120+.0145*f*np.exp(-(v[:,1]/.62)**4)*np.exp(-((h-.52)/.36)**4),v[:,1]*w,h*.150],1); e.data.vertices.foreach_set('co',q.astype(np.float32).ravel()); e.data.transform(Matrix.Translation((-.010,s*.0170,.250))@Euler((-s*.13,.20,-s*.30)).to_matrix().to_4x4()); P.append(e)
    bpy.ops.object.select_all(action='DESELECT'); [q.select_set(True) for q in P]; bpy.context.view_layer.objects.active=P[0]; bpy.ops.object.join(); o=P[0]; m=o.modifiers.new('r','REMESH'); m.mode='VOXEL'; m.voxel_size=.0015; s=o.modifiers.new('s','SMOOTH'); s.factor=.5; s.iterations=16; bake(o); smooth(o)
    # the engraver's strokes: short locks combed along the body, none on the face, the paws and inside the ears
    d=o.data; n=len(d.vertices); V=np.empty(n*3,np.float32); d.vertices.foreach_get('co',V); V=V.reshape(-1,3); N=np.empty(n*3,np.float32); d.vertices.foreach_get('normal',N); N=N.reshape(-1,3); x,y,z=V.T; an=np.arctan2(y,x-.01)
    def locks(k,rz,sh):       # rows of pointed tufts, each row set between those above it
        r=z/rz+.30*np.sin(an*3+sh)+.16*np.sin(an*7+2*sh); i=np.floor(r); t=r-i; u=an*k/(2*np.pi)+.5*(i%2)+.10*np.sin(i*2.3); c=np.abs((u%1)-.5)*2; tip=np.clip(1-c**1.5,0,1); return np.clip((t-(1-tip)*.85)/.35,0,1)*(1-t)**.6+.35*np.abs(np.sin(c*7+t*2))*t*(1-t)
    face=np.clip((z-.185)/.018,0,1); low=np.clip((.034-z)/.012,0,1); paw=np.exp(-(((x+.074)/.024)**2+((z-.100)/.020)**2+((np.abs(y)-.018)/.020)**2)); k=(1-face)*(1-low)*(1-np.clip(paw*2,0,1)); H_=.0021*(.65*locks(17,.0270,0)+.35*locks(29,.0170,1.3))*k
    H_+=-.0011*(1-low)*np.exp(-(((np.abs(y)-.048)/.03)**2))*0
    for s in (-1,1): H_-=.0022*np.exp(-((np.abs(y-s*.0445)-.0068)/.0014)**2)*np.clip((-.076-x)/.010,0,1)*np.clip((.030-z)/.006,0,1)        # the toes
    H_-=.0024*np.exp(-(y/.0013)**2)*np.clip((-.080-x)/.006,0,1)*np.clip((.209-z)/.003,0,1)*np.clip((z-.193)/.004,0,1)       # the lip under the nose
    e_=np.array([-.0610,.0365,.2360]); rr=np.sqrt(((x-e_[0])/1.0)**2+((np.abs(y)-e_[1])/1.4)**2+((z-e_[2])/1.12)**2); H_-=.0016*np.exp(-((rr-.0118)/.0016)**2)*(z>.2)
    ey=np.stack([an*0,an*0],1); V=V+N*H_[:,None]; d.vertices.foreach_set('co',V.astype(np.float32).ravel()); d.update(); O=[o]
    ch=mat('chocolate',rgb('#4a1f0b'),.30,sss=.10,sssr=(1,.45,.2),scale=.004,coat=.30,coatr=.12,spec=.5); ramp(ch,noise(ch,9,4),[(.30,rgb('#431a08')),(.72,rgb('#57270f'))]); bump(ch,noise(ch,55,3),.05,.003); o.data.materials.clear(); d.materials.append(ch)
    dk=mat('dark',rgb('#160703'),.10,coat=1.,coatr=.02); wh=mat('white chocolate',rgb('#f3e2c0'),.30,sss=.4,sssr=(1,.8,.5),scale=.004,coat=.3)
    for s in (-1,1): b=ball('eye',1,dk,(e_[0]-.0005,s*e_[1]*.985,e_[2]),48); b.scale=(.0086,.0050,.0100); b.rotation_euler=(0,0,-s*.25); O.append(b)
    b=ball('nose',1,mat('nose',rgb('#d58a86'),.3,sss=.4,scale=.004,coat=.4),(-.0915,0,.2175),32); b.scale=(.0045,.0074,.0052); O.append(b)
    # the ribbon and the bell
    sa=satin('gold ribbon','#d99a26'); sa.node_tree.nodes['Principled BSDF'].inputs['Metallic'].default_value=.55; a=np.linspace(0,2*np.pi,120); zc=lambda t:.1865+.0075*np.cos(t); vt=np.arctan2(V[:,1],V[:,0]+.020); vr=np.hypot(V[:,1],V[:,0]+.020); rn=np.array([vr[(np.abs(np.angle(np.exp(1j*(vt-t))))<.09)&(np.abs(V[:,2]-zc(t))<.0062)].max() for t in a[:-1]]); kn=np.exp(-.5*(np.arange(-9,10)/4.)**2); kn/=kn.sum(); rn=np.convolve(np.r_[rn[-9:],rn,rn[:9]],kn,'valid')+.0016; rn=np.r_[rn,rn[:1]]; xf=float(-.020-rn[len(rn)//2]); O.append(ribbonstrip('collar',np.stack([-.020+rn*np.cos(a),rn*np.sin(a),zc(a)],1),.0125,sa,(.12,0,1),.0006)); e,B=bow(sa,.034,.0165,.052,3,front=True); e.rotation_euler=(-.12,0,-math.pi/2+.25); e.location=(xf-.0015,-.004,.1775); O+=B
    au=mat('bell gold',rgb('#f0bf4a'),.14,1.); g_=link(bpy.data.objects.new('bell',None)); L=[ball('bell',.0125,au,(0,0,0),48),tube('seam',[(.0126*math.cos(t),.0126*math.sin(t),0) for t in np.linspace(0,2*np.pi,40,endpoint=False)],.0009,au,True),box('slot',(.0022,.0130,.0170),dk,(-.0062,0,-.0055),0,.0006),tube('loop',[(0,.0035*math.cos(t),.0135+.0035*math.sin(t)) for t in np.linspace(0,2*np.pi,20,endpoint=False)],.0009,au,True)]
    for q in L: q.parent=g_
    g_.location=(xf-.0135,-.006,.1610); O+=[L[0]]; e2=link(bpy.data.objects.new('rabbit',None))
    for q in [o]+[z_ for z_ in bpy.context.scene.objects if z_.parent is None and z_ is not e2 and z_.name.split('.')[0] in ('eye','nose','collar','bow','bell')]: q.parent=e2
    return e2,O
def easter(night,back=False):
    if night: moonlight(.11,.40,(4,5,7)); lamp('AREA',(-1.1,-1.2,1.0),(0,0,.12),21,(1,.72,.46),.6); lamp('AREA',(1.2,1.2,1.0),(0,0,.15),7,(.6,.75,1.),.5)
    else: day(60,.70,3.2,(1,.92,.78),(-6,-5,6)); 
    h=lambda x,y:.012*np.sin(x*2.1+.5)+.010*np.sin(x*3.3+y*2)*np.clip(3-y*.5,0,1)+.030*np.sin(x*.55+1)*np.clip((y-2)/4,0,1); g=np.random.default_rng(5); gr=pbr('leafy_grass',2.2); lighten(gr,'#4a7a1c' if not night else '#4c7420',.82,.95,1.,.8); land(gr,h,X=(-26,20),Y=(-2.6,60),near=26,far=48,n=(500,420)); e,O=rabbit(night); e.rotation_euler[2]=math.radians(38); e.location=(0,0,.034); bpy.context.view_layer.update()
    c=camera(1.5,20,(0,0,.18),2.2,dof=-.03,fstop=7); fit(c,corners(O[:1])+[(0,-.20,.0)],top=.232,bottom=.865); cd=-c.location.y
    E=[egg('stripe',('#f7f1e6','#7a4fc4','#e2589a')),egg('zig',('#4aa9d8','#fdf8ee','#f6c944')),egg('dot',('#f3c33f','#fbf6ea','#e4603f')),egg('flower',('#f6b7cb','#ffffff','#f3b52f','#c43f78')),egg('stripe',('#fdf7ea','#2f9d8c','#f3b740')),egg('dot',('#6cbf6a','#fdf8ee','#fdf8ee')),egg('flower',('#8a63cf','#ffe27a','#ffffff','#ffffff')),egg('zig',('#ef7d5a','#fff6e6','#fff6e6'))]; K=[]
    def lay(i,x,y,rz,tilt=1.25): o=copy(E[i]); o.location=(x,y,float(h(x,y))+.0400); o.rotation_euler=(tilt,g.uniform(-.2,.2),rz); K.append((x,y,.034))
    for q in ((0,-.245,-.135,.5),(1,-.170,-.195,2.),(2,-.085,-.165,1.1,.9),(3,-.300,-.055,2.8),(4,.055,-.200,.3),(6,.140,-.170,2.2),(5,.205,-.110,1.4,.7),(7,-.58,-.10,.6),(2,-.66,-.05,2.),(3,-.93,-.12,1.),(1,-1.22,.02,.4),(0,-1.30,-.06,2.4),(6,-1.55,.05,1.),(4,.52,-.08,.8)): lay(*q)
    bk=asset('wicker_basket_01')['wicker_basket_01']; bk.scale=(.62,)*3; bk.location=(.285,.045,float(h(.285,.045))); bk.rotation_euler[2]=-.35; K.append((.285,.045,.13)); hay=hairs('nest',[[(.285+math.cos(a)*q+g.normal(0,.02)*s,.045+math.sin(a)*q*.75+g.normal(0,.02)*s,.050+.022*math.sin(s*3+a)) for s in np.linspace(0,1,7)] for a,q in zip(g.uniform(0,6.3,1500),.085*np.sqrt(g.random(1500)))],.0006,hairmat('hay',None,.6),(1,.6),var=strandcol(('#d9bd74','#b8974c','#efdca0'),1500,g))
    for i,(x,y,z) in enumerate(((-.055,-.012,.078),(.0,-.030,.082),(.055,-.010,.078),(-.028,.032,.084),(.030,.034,.084),(.002,.004,.108))): o=copy(E[(i*3+1)%8]); o.location=(.285+x,.045+y,z); o.rotation_euler=(g.uniform(.5,1.4),g.uniform(-.5,.5),g.uniform(0,6))
    T=[tulip('#d81f3c','#f0b030',1),tulip('#f4b81f','#e98a1a',2),tulip('#e8608f','#fbd9e2',3),tulip('#fbf3e4','#e8e0a0',4),tulip('#8a3fb0','#5a1f80',5)]; P=[];
    for x,y in ((-.33,.16),(-.42,.26),(-.27,.30),(-.52,.14),(.44,.20),(.52,.30),(.40,.36),(.60,.16),(-.80,.18),(-.88,.30),(-1.05,.22),(-1.22,.34),(-1.45,.20),(-1.62,.33),(-1.86,.24),(-.65,.42),(-1.35,.5),(.78,.32),(.20,.50)): P.append((x,y,float(h(x,y))-.004)); K.append((x,y,.012))
    n=len(P); scatter(T,P,np.stack([g.normal(0,.06,n),g.normal(0,.06,n),g.uniform(0,6.3,n)],1),g.uniform(.86,1.12,n),np.arange(n)%5,name='tulips'); [hide(q) for q in E]; P=spread(78000,cd*.62,cd+14,h,1); k=np.ones(len(P),bool)
    for x,y,q in K+[(0,0,.150),(-.09,-.06,.09)]: k&=np.hypot(P[:,0]-x,P[:,1]-y)>q*.8
    P=P[k&(P[:,1]<4+9*g.random(len(P)))]; A_=meadow(P,2,(.26,.44),tone='#9cbf56',sat=.95,val=1.5,k=.55)
    if not back: return daisies(K,cd,h,g,night)
    # an orchard in flower, far behind: photographed alone, sky.py puts it out of focus
    T=asset('tree_small_02','tree_small_02_LOD0')['tree_small_02_LOD0']; tw=T.copy(); tw.data=T.data.copy()
    for o_,tn,sa_,va in ((T,'#7fae45',1.,1.5),(tw,'#f4b6cb',.35,2.)):
        for i,m in enumerate(o_.data.materials):
            if m and 'leaves' in m.name: m=m.copy(); o_.data.materials[i]=m; lighten(m,tn,.75 if o_ is tw else .45,None,sa_,va)
    link(tw); g2=np.random.default_rng(14)
    for i in range(46): x=-15+28*(i+g2.uniform(-.3,.3))/45; y=g2.uniform(17,30); copy((T,tw)[int(g2.random()<.45)],(x*(.55+.45*y/30),y,float(h(x,y))-.05),(0,0,g2.uniform(0,6.3)),g2.uniform(.17,.30)*y/22)
    hide(T); hide(tw); c.data.dof.use_dof=False
    for o_ in bpy.context.scene.objects:
        if not (o_.name.startswith('tree_small') or o_.type in ('LIGHT','CAMERA')): o_.hide_render=True
    return dict(expo=.22 if not night else 1.05,bounces=6)
def daisies(K,cd,h,g,night):
    dw=mat('daisy',rgb('#ffffff'),.6,sss=.1); dy=mat('dc',rgb('#f2b41c'),.7); pr=[]
    for i in range(17): a=i*2*np.pi/17; v=np.linspace(0,1,6)[:,None]; u=np.linspace(-1,1,5)[None]; X=.0030+.0085*v*np.ones_like(u); Y=.0013*np.sin(np.pi*(.2+.62*v))*u; Z=.0022*v**1.5*np.ones_like(u)+.0004*u**2; pr.append((X*np.cos(a)-Y*np.sin(a),X*np.sin(a)+Y*np.cos(a),Z))
    d=join('daisy',pr,dw,1,.0002); q=ball('dc',.0034,dy,(0,0,.0010),20); s=bake(tube('ds',[(0,0,-.05),(0.002,0,0)],.0005,leafmat('dstem'))); bpy.ops.object.select_all(action='DESELECT'); [z.select_set(True) for z in (d,q,s)]; bpy.context.view_layer.objects.active=d; bpy.ops.object.join(); Q=spread(170,cd*.72,cd+3.,h,9); k=np.ones(len(Q),bool)
    for x,y,w in K[:15]+[(0,0,.2)]: k&=np.hypot(Q[:,0]-x,Q[:,1]-y)>w
    Q=Q[k]; Q[:,2]+=g.uniform(.038,.055,len(Q)); scatter([d],Q,np.stack([g.normal(.25,.2,len(Q)),g.normal(0,.2,len(Q)),g.uniform(0,6,len(Q))*0],1),g.uniform(.9,1.3,len(Q)),name='daisies'); return dict(expo=.22 if not night else 1.05,bounces=8)
def beams(name,L,m):
    """Square iron bars from point to point, all in one mesh."""
    A_=np.array([x[0] for x in L],float); B=np.array([x[1] for x in L],float); R=np.array([x[2] for x in L],float)[:,None]; d=B-A_; d/=np.linalg.norm(d,axis=1,keepdims=True)+1e-9; up=np.where(np.abs(d[:,2:])>.9,[[1.,0,0]],[[0,0,1.]]); s=np.cross(d,up); s/=np.linalg.norm(s,axis=1,keepdims=True); u=np.cross(s,d); V=[]
    for P in (A_,B):
        for i,j in ((1,1),(-1,1),(-1,-1),(1,-1)): V.append(P+R*(i*s+j*u)*.72)
    V=np.stack(V,1).reshape(-1,3); q=np.array([(0,1,5,4),(1,2,6,5),(2,3,7,6),(3,0,4,7)]); F=(np.arange(len(L))[:,None,None]*8+q[None]).reshape(-1,4); o=mesh(name,V,F,m); [setattr(p,'use_smooth',False) for p in o.data.polygons]; return o
def july(night):
    if night: moonlight(.24,.95); 
    else: day(60,.70,3.2,(1,.93,.80),(-7,-6,5))
    g=np.random.default_rng(5); H=33.; S=10.; h=lambda x,y:.0*x+.02*np.sin(x*.3+y*.2)
    iron=mat('iron',rgb('#8d6b4a' if not night else '#a8713a'),.45,.35); half=lambda z:.625*np.exp(-z/3.3*3.15)+.030*(1-z/3.3)+.012; leg=lambda z:np.interp(z,[0,.58,1.16,1.7,3.05],[.235,.175,.105,.075,.03]); L=[]; b=lambda a,c,ra:L.append((np.array(a)*S,np.array(c)*S,ra*S*.62))
    lv=np.concatenate([np.linspace(0,.56,13),np.linspace(.64,1.14,14),np.linspace(1.22,2.98,52)])
    for sx in (-1,1):
        for sy in (-1,1):
            pr=None
            for z in lv:
                o=half(z); w=min(leg(z),o*(.98 if z>1.2 else .62)); q=[np.array([sx*(o-i*w),sy*(o-j*w),z]) for i,j in ((0,0),(1,0),(1,1),(0,1))]; big=z<1.2
                for i in range(4): b(q[i],q[(i+1)%4],.0052 if big else .0034)
                if pr is not None:
                    for i in range(4): b(pr[i],q[i],.0120 if big else .0078); b(pr[i],q[(i+1)%4],.0046 if big else .0028); b(pr[(i+1)%4],q[i],.0046 if big else .0028); m0,m1=(pr[i]+pr[(i+1)%4])/2,(q[i]+q[(i+1)%4])/2; b(m0,m1,.0030 if big else .0018)
                pr=q
    zz=np.concatenate([np.linspace(1.24,2.0,13),np.linspace(2.05,2.98,24)]); pr=None
    for z in zz:       # over the second floor the four legs are one lattice shaft
        o=half(z); c=[np.array([a*o,d*o,z]) for a,d in ((-1,-1),(1,-1),(1,1),(-1,1))]
        for i in range(4): b(c[i],c[(i+1)%4],.0042)
        if pr is not None:
            for i in range(4):
                b(pr[i],c[(i+1)%4],.0046); b(pr[(i+1)%4],c[i],.0046); m0,m1=(pr[i]+pr[(i+1)%4])/2,(c[i]+c[(i+1)%4])/2; b(m0,m1,.0026)
                for u in (.25,.75): b(pr[i]*(1-u)+pr[(i+1)%4]*u,(c[i]+c[(i+1)%4])/2,.0022)
        pr=c
    for z,o in ((.60,half(.60)+.050),(1.18,half(1.18)+.034)):      # the balconies, their rails and brackets
        for zz,oo,ra in ((z-.028,o,.006),(z+.028,o+.004,.005),(z+.052,o+.004,.003)):
            c=[np.array([a*oo,d*oo,zz]) for a,d in ((-1,-1),(1,-1),(1,1),(-1,1))]
            for i in range(4): b(c[i],c[(i+1)%4],ra)
        n=int(46*o/.2); 
        for s_ in np.linspace(-o,o,n):
            for p in ((s_,-o),(s_,o),(-o,s_),(o,s_)): b((p[0],p[1],z-.028),(p[0]*1.004,p[1]*1.004,z+.052),.0019)
    for k in range(4):
        a=k*np.pi/2; t=np.linspace(0,np.pi,60); R=np.array([[math.cos(a),-math.sin(a),0],[math.sin(a),math.cos(a),0],[0,0,1]]); ap=[np.stack([ra*np.cos(t),-(half(.06+rz*np.sin(t))-.006),.06+rz*np.sin(t)],1)@R.T for ra,rz in ((.375,.44),(.405,.475))]
        for q,ra in zip(ap,(.0085,.0070)): [b(q[i],q[i+1],ra) for i in range(59)]
        for i in range(0,58): b(ap[0][i],ap[1][i+1],.0028); b(ap[1][i],ap[0][i+1],.0028)
    e=link(bpy.data.objects.new('tower',None)); T=[beams('eiffel',L,iron)]
    for z,o,t_ in ((.60,half(.60)+.040,.045),(1.18,half(1.18)+.026,.036),(3.00,.056,.040),(3.055,.040,.050)): T.append(box('deck',(2*o*S,2*o*S,t_*S),iron,(0,0,z*S),0,.03))
    T.append(lathe('dome',[(0,1.75),(.10,1.72),(.24,1.60),(.33,1.35),(.33,1.30),(0,1.30)],iron,32,1)); T[-1].location=(0,0,29.6); T.append(tube('mast',[(0,0,31.2),(0,0,32.6),(0,0,34.3)],.075,iron,taper=((0,1),(1,.35)),kind='POLY')); st=mat('stone',rgb('#cfc6b6'),.8); bump(st,noise(st,2,6),.3,.05)
    for sx in (-1,1):
        for sy in (-1,1): T.append(box('foot',(3.4,3.4,.9),st,(sx*(half(0)-.115)*S,sy*(half(0)-.115)*S,.25),0,.06))
    for o in T: o.parent=e
    ty=38.; e.location=(0,ty,0); e.rotation_euler[2]=math.radians(0); bpy.context.view_layer.update()
    gr=pbr('leafy_grass',.5); lighten(gr,'#7fa648',.55,.95,1.05,1.05); n,l=gr.node_tree.nodes,gr.node_tree.links; bb,ci=surface(gr); ge=n.new('ShaderNodeNewGeometry'); sp=n.new('ShaderNodeSeparateXYZ'); l.new(ge.outputs['Position'],sp.inputs[0]); w=n.new('ShaderNodeMath'); w.operation='SINE'; mu=n.new('ShaderNodeMath'); mu.operation='MULTIPLY'; mu.inputs[1].default_value=1.15; l.new(sp.outputs[0],mu.inputs[0]); l.new(mu.outputs[0],w.inputs[0]); mr=n.new('ShaderNodeMapRange'); mr.interpolation_type='SMOOTHSTEP'; mr.inputs[1].default_value=-.35; mr.inputs[2].default_value=.35; mr.inputs[3].default_value=.80; mr.inputs[4].default_value=1.12; l.new(w.outputs[0],mr.inputs[0]); ns=n.new('ShaderNodeTexNoise'); ns.inputs['Scale'].default_value=.35; ns.inputs['Detail'].default_value=9; ns.inputs['Roughness'].default_value=.68; l.new(ge.outputs['Position'],ns.inputs[0]); m2=n.new('ShaderNodeMapRange'); m2.inputs[1].default_value=.3; m2.inputs[2].default_value=.7; m2.inputs[3].default_value=.72; m2.inputs[4].default_value=1.22; l.new(ns.outputs[0],m2.inputs[0]); m3=n.new('ShaderNodeMath'); m3.operation='MULTIPLY'; l.new(mr.outputs[0],m3.inputs[0]); l.new(m2.outputs[0],m3.inputs[1]); hs=n.new('ShaderNodeHueSaturation'); l.new(ci.links[0].from_socket,hs.inputs['Color']); l.new(m3.outputs[0],hs.inputs['Value']); l.new(hs.outputs[0],ci); land(gr,h,X=(-190,120),Y=(-260,170),near=70,far=130,n=(520,620))
    pa=pbr('coast_sand_01',.5); lighten(pa,'#c9b28a' if not night else '#7a6a52',.45,.95,.8,.95); st2=mat('kerb',rgb('#d8d0c2' if not night else '#6e675c'),.8)
    sheet('walk',*np.meshgrid(np.linspace(-3.0,3.0,8),np.linspace(-260,70,60)),np.full((60,8),.035),pa)
    for s_ in (-1,1): box('kerb',(.22,330,.16),st2,(s_*3.1,-95,.06),0,.02)
    fg=mat('flag',(1,1,1,1),.6,sheen=.4); po=mat('pole',rgb('#e9e6df'),.3,.4); go=mat('finial',rgb('#e0b04a'),.25,1.); FL=[]
    for i,(y,ph) in enumerate(((-52,0.),(-36,1.1),(-20,2.3),(-4,.7),(12,1.9))):
        for s_ in (-1,1):
            fx=9.2+(12-y)*.20
            u,v=np.meshgrid(np.linspace(0,1,61),np.linspace(0,1,25)); X=3.0*u*(.93); w=.30*u**.8*np.sin(u*7.2-ph*2-s_+v*.9)+.10*u*np.sin(u*13+ph+v*2); Z=2.0*v-.42*u**1.6*(1-.25*v)-.05*np.sin(u*9+ph)*u; o=sheet('flag',X,w,Z,fg,1); C=np.where(u[...,None]<1/3,L3('#0a3a9a'),np.where(u[...,None]<2/3,L3('#fbfaf6'),L3('#d8202f'))); paint(o,C,fg) if i+s_<0 else o.data.color_attributes.new('c','FLOAT_COLOR','POINT').data.foreach_set('color',np.concatenate([C,np.ones(u.shape+(1,))],-1).astype(np.float32).ravel()); o.location=(s_*fx+.06,y,4.6); p=tube('pole',[(s_*fx,y,0),(s_*fx,y,6.9)],.065,po,kind='POLY'); ball('fin',.15,go,(s_*fx,y,7.0),20)
            if night: lamp('POINT',(s_*fx+1.2,y-1.6,5.4),(0,0,0),34,(1,.86,.70),.3)
    n_,l_,b_=nodes(fg); tl=n_.new('ShaderNodeBsdfTranslucent'); at=[z for z in n_ if z.type=='ATTRIBUTE'][0]; l_.new(at.outputs['Color'],tl.inputs[0]); ms=n_.new('ShaderNodeMixShader'); ms.inputs[0].default_value=.35; ou=[z for z in n_ if z.type=='OUTPUT_MATERIAL'][0]; l_.new(b_.outputs[0],ms.inputs[1]); l_.new(tl.outputs[0],ms.inputs[2]); l_.new(ms.outputs[0],ou.inputs[0])
    c=camera(1.6,19,(0,ty,16),92); P=corners([o for o in T if o.type=='MESH'])+[(0,ty,34.3)]; fit(c,P,top=.228,bottom=.835); cd=-c.location.y
    A_=asset('tree_small_02','tree_small_02_LOD0')['tree_small_02_LOD0']; I_=asset('island_tree_01','island_tree_01_LOD0')['island_tree_01_LOD0']
    for o in (A_,I_):
        for m in o.data.materials:
            if m and 'leaves' in m.name: lighten(m,'#5f8f34',.40,None,.95,1.25)
    cs=[dense(A_,[(0,1,1),(1.7,.98,.97),(3.3,1.02,1.03),(4.8,.95,.98)],1.15,'lime'),dense(I_,[(0,1,1),(2.1,.95,1.04)],1.,'elm')]; hide(A_); hide(I_)
    for y in np.arange(-6,74,5.):
        for s_ in (-1,1):
            for x,s in ((12.4,1.25),(20.8,1.4)): plant(cs[0],(s_*x+g.normal(0,.2),float(y)+g.normal(0,.3),-.05),g.uniform(0,6.3),s*g.uniform(.94,1.06))
    for x in np.arange(-120,84,3.3):
        if abs(x)>9.5: plant(cs[1],(float(x)+g.normal(0,.6),ty+g.uniform(12,30),-.05),g.uniform(0,6.3),g.uniform(1.25,1.8))
    for x in np.concatenate([np.arange(-100,-24,3.9),np.arange(26,74,3.9)]): plant(cs[0],(float(x)+g.normal(0,.8),g.uniform(6,30),-.05),g.uniform(0,6.3),g.uniform(1.2,1.65))
    if night:       # gold light climbs inside the iron, and small sparks run over it
        for z,o,k_ in ((.12,.46,1500),(.42,.34,1150),(.80,.22,800),(1.25,0,1200),(1.75,0,640),(2.3,0,360),(2.8,0,180)):
            for sx in ((-1,1) if o else (0,)):
                for sy in ((-1,1) if o else (0,)): lamp('POINT',(sx*o*S,ty+sy*o*S,z*S),(0,0,0),k_,(1,.56,.18),.25)
        for x in (-7,7): lamp('SPOT',(x,ty-17,.4),(x*.4,ty-4,14),9000,(1,.60,.24),.4)
        em=mat('spark',(1,1,1,1),.5,emit=rgb('#fff0cf'),ek=40); i=g.choice(len(L),420); a=g.random(420)[:,None]; scatter([ball('s',.055,em,seg=8)],np.array([L[j][0] for j in i])*(1-a)+np.array([L[j][1] for j in i])*a+[0,ty,0],name='sparks')
        lamp('POINT',(0,ty,34.4),(0,0,0),800,(.9,.95,1),.1); ball('beacon',.22,mat('bc',(1,1,1,1),.5,emit=rgb('#f4f7ff'),ek=30),(0,ty,34.4),16)
    return dict(expo=.0 if not night else .7,bounces=5,**(NV if night else {}))
def summer(night):
    g=np.random.default_rng(3)
    if night: sky('belfast_sunset_puresky',.30,150,(1,.66,.60),1.5); lamp('SUN',(-.35,30,3.4),(0,0,0),.085,(1,.40,.12),2.2); lamp('AREA',(-5,-7,4),(0,0,1),240,(.80,.66,.92),4)
    else: day(60,.85,3.8,(1,.94,.82),(-5,-6,7.5))
    sh=lambda x:3.3+.55*np.sin(x*.21+.4)+.22*np.sin(x*.55+1); h=lambda x,y:.10*np.sin(x*.4+y*.3)*np.clip((sh(x)-y)/2,0,1)+.045*np.sin(x*1.1-y*.8)*np.clip((sh(x)-y)/2,0,1)+.16*np.clip((sh(x)-y),-3,1.5)-.17
    # sand: photographed grain, wind ripples, darker where the water has just been
    x=np.linspace(-26,16,900); y=np.linspace(-20,7,700); A_,B=np.meshgrid(x,y); Z=h(A_,B); rp=.007*np.sin(B*17+1.4*np.sin(A_*1.7)+.9*np.sin(A_*4.1+B))*np.clip((sh(A_)-B-1)/1,0,1); foot=np.zeros_like(Z)
    for i in range(46):
        s=i/45; fx=-9+11.5*s; fy=.55+1.0*math.sin(s*5)+(.10 if i%2 else -.10); d=((A_-fx)/.15)**2+((B-fy)/.062)**2; foot-=.030*np.exp(-d**1.4); foot+=.010*np.exp(-((np.sqrt(d)-1.35)/.32)**2)
    sa=pbr('coast_sand_01',.55); lighten(sa,'#ecd7ae',.45,None,.75,1.55); o=sheet('sand',A_,B,Z+rp+foot,sa,0); n,l=sa.node_tree.nodes,sa.node_tree.links; b,ci=surface(sa); w=np.clip(1-(sh(A_)-B+.15)/.9,0,1); wet=o.data.color_attributes.new('wet','FLOAT_COLOR','POINT'); wet.data.foreach_set('color',np.repeat(w.reshape(-1,1),4,1).astype(np.float32).ravel()); at=n.new('ShaderNodeAttribute'); at.attribute_name='wet'; mx=n.new('ShaderNodeMix'); mx.data_type='RGBA'; mx.blend_type='MULTIPLY'; l.new(at.outputs['Fac'],mx.inputs[0]); l.new(ci.links[0].from_socket,mx.inputs[6]); mx.inputs[7].default_value=rgb('#b59a78'); l.new(mx.outputs[2],ci); mr=n.new('ShaderNodeMapRange'); mr.inputs[3].default_value=.9; mr.inputs[4].default_value=.12; l.new(at.outputs['Fac'],mr.inputs[0]); [l.remove(q) for q in list(b.inputs['Roughness'].links)]; l.new(mr.outputs[0],b.inputs['Roughness'])
    # the sea: swell, chop, foam where it breaks
    yy=2.0+np.concatenate([np.linspace(0,9,520),9+np.geomspace(.03,420,420)]); xx=np.linspace(-1,1,900); U,Y=np.meshgrid(xx,yy); X=-5+U*(22+.9*np.maximum(Y-3,0)); D=Y-sh(X); q=np.clip(D/6,0,1); sw=sum(a*np.sin(X*kx+Y*ky+p)*np.exp(-Y*dk) for a,kx,ky,p,dk in ((.050,.10,1.15,0,.004),(.035,-.25,1.9,1,.010),(.022,.6,2.9,2,.02),(.014,-1.1,4.2,3,.03),(.009,2.0,5.9,4,.045),(.007,-2.7,7.1,5,.05))); br=.075*np.exp(-((D-1.35-.18*np.sin(X*.7))/.20)**2)+.050*np.exp(-((D-3.1-.25*np.sin(X*.5+1))/.28)**2)+.02*np.exp(-((D-.12)/.10)**2); Zs=-.20+sw*np.clip(D/2,.06,1)+br+.012*np.clip(D,0,1)
    fo=np.exp(-((D-.10)/.13)**2)+.9*np.exp(-((D-1.22-.18*np.sin(X*.7))/.14)**2)+.55*np.exp(-((D-2.98-.25*np.sin(X*.5+1))/.16)**2)+.35*np.exp(-((D-.7)/.45)**2)
    wa=mat('sea',rgb('#1c8fa8'),.06,ior=1.333,spec=.5); sea=sheet('sea',X,Y,Zs,wa); n,l,b=nodes(wa); C=np.stack([np.clip(D/14,0,1),np.clip(fo,0,1),np.clip((D+.02)/.35,0,1)],-1); paint(sea,C,wa); at=[z for z in n if z.type=='ATTRIBUTE'][0]; sp=n.new('ShaderNodeSeparateColor'); l.new(at.outputs['Color'],sp.inputs[0]); deep=[(0,'#c4ebdd'),(.10,'#7fd6cc'),(.40,'#35b3bd'),(1,'#1787a6')] if not night else [(0,'#8c6a70'),(.12,'#5a4a68'),(.4,'#352f56'),(1,'#241f46')]; cr=ramp(wa,sp.outputs[0],[(p,rgb(c)) for p,c in deep],None); ns=noise(wa,7,8,.7,coord='Object'); ns2=noise(wa,26,5,.6,coord='Object'); ad=n.new('ShaderNodeMath'); ad.operation='MULTIPLY'; l.new(ns,ad.inputs[0]); l.new(ns2,ad.inputs[1]); mm=n.new('ShaderNodeMath'); mm.operation='MULTIPLY'; r1=n.new('ShaderNodeMapRange'); r1.inputs[1].default_value=.17; r1.inputs[2].default_value=.31; l.new(ad.outputs[0],r1.inputs[0]); l.new(sp.outputs[1],mm.inputs[0]); l.new(r1.outputs[0],mm.inputs[1]); mc=n.new('ShaderNodeMix'); mc.data_type='RGBA'; l.new(mm.outputs[0],mc.inputs[0]); l.new(cr,mc.inputs[6]); mc.inputs[7].default_value=rgb('#ffffff') if not night else rgb('#e9c3b4'); l.new(mc.outputs[2],b.inputs['Base Color']); r2=n.new('ShaderNodeMapRange'); r2.inputs[3].default_value=.06; r2.inputs[4].default_value=.8; l.new(mm.outputs[0],r2.inputs[0]); l.new(r2.outputs[0],b.inputs['Roughness']); l.new(sp.outputs[2],b.inputs['Alpha']); bump(wa,noise(wa,3.2,7,.6,stretch=(1,2.2,1)),.35,.06); bump(wa,noise(wa,13,5,.6,stretch=(1,1.8,1)),.25,.015); fade(wa,300,415)
    # palms: ringed trunks, every leaflet cut and folded
    def palm(x0,y0,ht,lean,seed,sc):
        q=np.random.default_rng(seed); z0=float(h(x0,y0)); t=np.linspace(0,1,420); path=np.stack([x0+lean*t**1.7,y0+.12*t,z0-.12+ht*(t-.05*t*t)],1); a=np.linspace(0,2*np.pi,48,endpoint=False)[None]; ring=(t*46)%1; R=np.interp(t,[0,.05,.12,1],[.24,.17,.135,.082])*sc*(1+.10*ring**2); nn=.006*np.sin(a*5+t[:,None]*90)+.004*np.sin(a*11+t[:,None]*37); tr=mat('trunk%d'%seed,rgb('#8f7355'),.85); ramp(tr,noise(tr,9,8,.7,stretch=(1,1,3)),[(.3,rgb('#5f4a36')),(.7,rgb('#b39a7a'))]); bump(tr,noise(tr,40,6,stretch=(1,1,.4)),.6,.01); sheet('trunk',path[:,:1]+(R[:,None]+nn)*np.cos(a),path[:,1:2]+(R[:,None]+nn)*np.sin(a),path[:,2:]+0*a,tr,0,True); top=path[-1]; lm=[leafmat('palm%d%d'%(seed,i),c1,c2,.34) for i,(c1,c2) in enumerate((('#2f6a24','#6da33c'),('#3f7a2a','#86b548'),('#8a7a34','#b9a452')))]; mid=mat('mid%d'%seed,rgb('#9aa64e'),.45); V=[[],[],[]]
        for i in range(23):
            az=i*2.399+q.uniform(-.2,.2); up=np.interp(i,[0,22],[-.22,1.35]); Lf=q.uniform(1.5,1.85)*sc; s=np.linspace(0,1,64); dr=np.array([math.cos(az),math.sin(az)]); rr=Lf*s*(1-.14*s*max(up,0)); zz=Lf*(math.sin(up)*s*.85-(.60+.10*(1.2-up))*s**2.2); S_=np.stack([top[0]+dr[0]*rr,top[1]+dr[1]*rr,top[2]+zz],1); tube('mid',S_[::7],.019*sc,mid,taper=((0,.3,1),(1,.55,.12)),res=6); Tg=np.gradient(S_,axis=0); Tg/=np.linalg.norm(Tg,axis=1,keepdims=True); sd=np.cross(Tg,[0,0,1.]); sd/=np.linalg.norm(sd,axis=1,keepdims=True); K=2 if up<-.20 else int(q.random()<.45)
            for j in np.linspace(7,63,74):
                j0=int(j); l_=.47*sc*math.sin(math.pi*min(1,.12+.90*s[j0]))**.6*q.uniform(.9,1.08)
                for sg in (-1,1):
                    d0=sd[j0]*sg*.80+Tg[j0]*(.42+.55*s[j0])+np.array([0,0,.10]); d0/=np.linalg.norm(d0); v=np.linspace(0,1,8)[:,None]; c0=S_[j0]+d0*l_*v+np.array([0,0,-1])*l_*(.24+.12*q.random())*v**1.9; wv=Tg[j0]*.8+np.array([0,0,.35*sg*0]); w_=.0165*sc*np.sin(np.pi*(.10+.88*v))**.7; nrm=np.cross(d0,wv); nrm/=np.linalg.norm(nrm); u=np.array([-1,0,1.]); X=c0[:,None]+wv*(u[None,:,None]*w_[:,None])+nrm*(np.abs(u)[None,:,None]*w_[:,None]*.5); V[K].append((X[...,0],X[...,1],X[...,2]))
        for i in range(3):
            if V[i]: join('fronds',V[i],lm[i],0,0)
        co=mat('coco%d'%seed,rgb('#6f5230'),.6); bump(co,noise(co,30,5,stretch=(4,4,.6)),.5,.004)
        for k in range(6): z=k*1.05; ball('coco',.098*sc,co,(top[0]+.15*sc*math.cos(z),top[1]+.15*sc*math.sin(z),top[2]-.16*sc),32).scale=(1,1,1.16)
        return path
    palm(-1.95,.75,2.95,.75,1,.92); palm(-2.75,1.55,2.35,-.45,2,.80); palm(-8.6,1.4,2.7,.6,4,.85)
    # parasol
    px,py=1.05,.15; pz=float(h(px,py)); Mt=Matrix.Translation((px,py,pz))@Euler((math.radians(7),math.radians(-9),0)).to_matrix().to_4x4(); N=8; u=np.linspace(0,2*np.pi,N*28,endpoint=False)[None]; v=np.linspace(0,1,44)[:,None]; sc=np.abs(np.sin(u*N/2)); R=1.22*v*(1-.050*sc*v); Z=2.36-.44*v**1.65-.060*v**2*sc; vr=np.linspace(0,1,8)[1:,None]; Rv=R[-1:]*(1+.004*np.sin(u*40)*vr); Zv=Z[-1:]-.13*vr*(.80+.20*np.abs(np.sin(u*N*1.5))); X=np.concatenate([R*np.cos(u),Rv*np.cos(u)]); Y=np.concatenate([R*np.sin(u),Rv*np.sin(u)]); Z=np.concatenate([Z+0*u,Zv]); cl=mat('canvas',(1,1,1,1),.75,sheen=.3); bump(cl,noise(cl,400,3),.12,.001); um=sheet('parasol',X,Y,Z,cl,1,True); seg=(np.floor(u*N/(2*np.pi)+.0)%2)[0]; paint(um,np.where(np.broadcast_to(seg[None,:,None],X.shape+(1,))>.5,L3('#d8352c'),L3('#fdf6ea')),cl); n,l,b=nodes(cl); tl=n.new('ShaderNodeBsdfTranslucent'); at=[z for z in n if z.type=='ATTRIBUTE'][0]; l.new(at.outputs['Color'],tl.inputs[0]); ms=n.new('ShaderNodeMixShader'); ms.inputs[0].default_value=.35; ou=[z for z in n if z.type=='OUTPUT_MATERIAL'][0]; l.new(b.outputs[0],ms.inputs[1]); l.new(tl.outputs[0],ms.inputs[2]); l.new(ms.outputs[0],ou.inputs[0]); wd=mat('ash',rgb('#d9b98a'),.42,coat=.2,coatr=.2); ramp(wd,noise(wd,14,6,stretch=(8,8,.5)),[(.3,rgb('#b98f5c')),(.7,rgb('#e6caa0'))]); PA=[um,tube('pole',[(0,0,-.35),(0,0,2.36),(0,0,2.46)],.022,wd,kind='POLY'),ball('fin',.034,wd,(0,0,2.47),24)]
    for i in range(N): a=2*np.pi*i/N; PA.append(tube('rib',[(1.20*k*math.cos(a),1.20*k*math.sin(a),2.36-.44*k**1.65-.014) for k in np.linspace(0,1,9)],.0055,wd)); PA.append(tube('strut',[(0,0,1.72),(.62*math.cos(a),.62*math.sin(a),2.36-.44*.51**1.65-.02)],.005,wd,kind='POLY'))
    for o in PA: o.matrix_world=Mt@o.matrix_basis
    # deck chair
    dc=link(bpy.data.objects.new('chair',None)); wq=.29; bar=lambda a,b,r=.016:tube('bar',[a,b],r,wd,kind='POLY'); D_=[]
    for s_ in (-1,1): D_+=[bar((-.52,s_*wq,.02),(.42,s_*wq,.90)),bar((.50,s_*(wq-.035),.02),(-.46,s_*(wq-.035),.40)),bar((.10,s_*(wq+.03),.60),(.44,s_*(wq+.03),.06),.012)]
    D_+=[bar((.42,-wq,.90),(.42,wq,.90)),bar((-.46,-wq,.40),(-.46,wq,.40)),bar((.50,-wq,.03),(.50,wq,.03)),bar((-.50,-wq,.04),(-.50,wq,.04))]; s=np.linspace(0,1,70)[:,None]; w=np.linspace(-.245,.245,61)[None]; X=-.46+.88*s; Z=.415+.50*s-.92*s*(1-s)*(1-.0*w)+.02*(w/.245)**2*np.sin(np.pi*s); cv=mat('deck',(1,1,1,1),.8,sheen=.3); bump(cv,noise(cv,600,3),.15,.001); cc=sheet('cloth',X+0*w,w+0*s,Z+0*w,cv); sx=cc.modifiers.new('t','SOLIDIFY'); sx.thickness=.004; stp=(np.floor((w+.245)/.0700)%2)[0]; paint(cc,np.where(np.broadcast_to(stp[None,:,None],X.shape[:1]+(61,1))>.5,L3('#1f5fa8'),L3('#fbf5e8')),cv); D_.append(cc)
    for o in D_: o.parent=dc
    dc.scale=(1.12,)*3; dc.rotation_euler[2]=math.radians(122); dc.location=(.62,-.55,float(h(.62,-.55))-.01)
    # ball, starfish, shells
    bs=mat('vinyl',(1,1,1,1),.18,coat=.7,coatr=.05); bb=ball('ball',.20,bs,(0,0,0),96); V=np.empty(len(bb.data.vertices)*3,np.float32); bb.data.vertices.foreach_get('co',V); V=V.reshape(-1,3); k=(np.floor((np.arctan2(V[:,1],V[:,0])+np.pi)/(2*np.pi)*6-1e-4)%6).astype(int); pal=np.array([L3(c) for c in ('#d8352c','#fdf8ee','#f3b81f','#fdf8ee','#1f6fc0','#fdf8ee')]); C=np.where((np.abs(V[:,2])>.192)[:,None],L3('#fdf8ee'),pal[k]); paint(bb,C,bs); bb.location=(1.98,-.72,float(h(1.98,-.72))+.185); bb.rotation_euler=(.9,.35,.4)
    sm=mat('star',rgb('#d9652c'),.7,sss=.15,scale=.01); ramp(sm,noise(sm,60,5),[(.35,rgb('#c04a1c')),(.65,rgb('#ee9450'))]); bump(sm,noise(sm,130,3),.9,.006)
    for x,y,s_,z in ((-.42,-.92,.15,.3),(-5.2,-.5,.17,1.2)):
        a=np.linspace(0,2*np.pi,200,endpoint=False)[None]; v=np.linspace(0,1,26)[:,None]; ra=.32+.68*np.abs(np.cos(a*2.5))**2.6; o=sheet('starfish',s_*v*ra*np.cos(a),s_*v*ra*np.sin(a),.02+s_*.26*(1-v**2)**.7*(.5+.5*ra),sm,1,True); o.location=(x,y,float(h(x,y))+.004); o.rotation_euler[2]=z
    # a small sail far out
    wh=mat('sail',rgb('#fdfaf2'),.7); hu=mat('hull',rgb('#f7f4ec'),.25,coat=.5); bx,by=-9.5,58.; t=np.linspace(0,1,24)[:,None]; w=np.linspace(-1,1,17)[None]; e=link(bpy.data.objects.new('boat',None)); Q=[sheet('hull',2.6*(t-.5)*(1+.0*w)*2,.55*np.sin(np.pi*np.clip(t*.86+.10,0,1))**.7*w,.55-.55*(1-np.abs(w)**2.2)*np.sin(np.pi*np.clip(t*.9+.05,0,1))**.5+.10*(t-.5)**2*4,hu,1)]
    for sg,Ls,Hs in ((1,2.0,5.6),(-1,1.7,4.7)): v=np.linspace(0,1,24)[:,None]; u=np.linspace(0,1,12)[None]; Q.append(sheet('sail',sg*Ls*u*(1-v)+sg*.08,.28*np.sin(np.pi*u)*np.sin(np.pi*(.1+.8*v)),.95+Hs*v+0*u,wh))
    Q.append(tube('mast',[(0,0,.4),(0,0,7.)],.035,wd,kind='POLY'))
    for o in Q: o.parent=e
    e.location=(-17.,150.,-.25); e.rotation_euler=(.06,0,.35); e.scale=(.95,)*3
    c=camera(3.3,24,(0,0,1.5),12); fit(c,[(-2.9,1,0),(2.35,0,0),(-1.2,.8,3.75),(0,-1.25,-.02),(1.0,0,2.9)],top=.228,bottom=.875); return dict(expo=.0 if not night else .1,bounces=6,**(NV if night else {}))
SC2={'orchard':lambda n:easter(n,True),'christmas':christmas,'winter':winter,'spring':spring,'autumn':autumn,'halloween':halloween,'easter':easter,'july-14':july,'summer':summer}
if __name__=='__main__':
    for a in sys.argv[sys.argv.index('--')+1:]: k,m=a.rsplit('_',1); reset(); t=time.time(); d=SC2[k](m=='N'); print('ready',a,round(time.time()-t),'s',flush=True); flames(a); shoot(a,**d)
