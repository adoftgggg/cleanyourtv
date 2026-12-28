"""The scenes laid on a table."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from studio import *
def lights(night,key=1.,warm=True):
    if night:
        sky('christmas_photo_studio_01',.05,40,(.75,.82,1.)); lamp('AREA',(-.9,-.55,.95),(0,0,.12),13*key,(1,.72,.44),.35); lamp('AREA',(.8,.75,.7),(0,0,.15),7*key,(.55,.70,1.),.4); lamp('AREA',(.35,-1.1,.5),(0,0,.12),2.4*key,(1,.80,.62),.6)
    else:
        sky('blue_photo_studio',.75,120,sat=.25); lamp('AREA',(-.95,-.45,1.05),(0,0,.08),15*key,(1,.94,.86),.42); lamp('AREA',(.95,-.3,.6),(0,0,.1),4*key,(.90,.95,1.),.7); lamp('AREA',(.2,1.1,.8),(0,0,.12),7*key,(1,.98,.95),.5); lamp('AREA',(-.5,-.1,3.2),(-.3,0,0),30*key,(1,1,1),2.4)
def top(m,near=.10,far=.62,z=0): o=mesh('table',[(-3,-1.5,z),(3,-1.5,z),(3,1.6,z),(-3,1.6,z)],[(0,1,2,3)],m); fade(m,near,far); return o
def flames(name):
    """Where the candles burn, on a 960 by 540 screen: the launcher plays the fire itself."""
    import json; s=bpy.context.scene; bpy.context.view_layer.update(); L=[]
    for o in s.objects:
        h=o.get('flame',0.)
        if h: a,b=[world_to_camera_view(s,s.camera,o.matrix_world.translation+Vector((0,0,z))) for z in (0,h)]; L.append([round(a.x*960,1),round((1-a.y)*352,1),round((b.y-a.y)*352,1)])
    if L: os.makedirs(ROOT+'/bands',exist_ok=True); json.dump(L,open(f'{ROOT}/bands/{name}.flames.json','w')); print('flames',name,L)
def seamless(night,day='#fbfaf8',dark='#1b2036',rough=.55):
    m=mat('seamless',rgb(dark if night else day),rough); bump(m,noise(m,900,3),.05,.0003); return m
def streamer(m,loc,rz,L=.26,r=.017,turns=6,w=.008,seed=0):
    g=np.random.default_rng(seed); t=np.linspace(0,1,turns*40); a=t*turns*2*np.pi; R=r*(1-.35*t); x=t*L; X=np.stack([x-w/2,x+w/2],1)+(.35*R*np.sin(a))[:,None]; Y=np.repeat((R*np.cos(a))[:,None],2,1)+(.03*np.sin(t*4+g.uniform(0,6)))[:,None]; Z=np.repeat((R*(1+np.sin(a))+.0006)[:,None],2,1); o=sheet('streamer',X,Y,Z,m); o.location=loc; o.rotation_euler[2]=rz; s=o.modifiers.new('t','SOLIDIFY'); s.thickness=.0002; return o
def confetti(ms,n,X=(-1.5,.9),Y=(-.32,.42),r=.0045,seed=3,clear=(),shape='disc'):
    g=np.random.default_rng(seed); src=[]
    for k,m in enumerate(ms):
        a=np.linspace(0,2*np.pi,20,endpoint=False)
        if shape=='disc': V=[(r*np.cos(x),r*np.sin(x),.12*r*np.cos(x)**2*(k%3)) for x in a]
        else: q=[(1 if i%2==0 else .42) for i in range(10)]; V=[(r*1.35*v*np.cos(i*np.pi/5),r*1.35*v*np.sin(i*np.pi/5),0) for i,v in enumerate(q)]
        o=mesh('c',V,[tuple(range(len(V)))],m); s=o.modifiers.new('t','SOLIDIFY'); s.thickness=.00025; src.append(o)
    P=np.stack([g.uniform(*X,n),g.uniform(*Y,n),np.full(n,.0008)],1); k=np.ones(n,bool)
    for x,y,q in clear: k&=np.hypot(P[:,0]-x,P[:,1]-y)>q
    P=P[k]; n=len(P); flip=g.random(n)<.12; R=np.stack([np.where(flip,g.uniform(.3,1.2,n),g.normal(0,.05,n)),g.normal(0,.05,n),g.uniform(0,6.3,n)],1); P[flip,2]+=r*.6; return scatter(src,P,R,g.uniform(.8,1.25,n),name='confetti',seed=seed)
def glassware(night):
    """What clear glass needs to be seen: Home's colour behind it and, by day, grey cards out of frame that draw its outline on white."""
    backdrop(night)
    if night: return
    k=bpy.data.materials.new('card'); k.use_nodes=True; n,l=k.node_tree.nodes,k.node_tree.links; n.clear(); e,o=n.new('ShaderNodeEmission'),n.new('ShaderNodeOutputMaterial'); e.inputs[0].default_value=rgb('#59647a'); l.new(e.outputs[0],o.inputs[0])
    for V in ([(-.62,1.38,-.3),(-6,1.38,-.3),(-6,1.38,3),(-.62,1.38,3)],[(.50,1.38,-.3),(6,1.38,-.3),(6,1.38,3),(.50,1.38,3)]): q=mesh('edge',V,[(0,1,2,3)],k); q.visible_camera=q.visible_diffuse=q.visible_shadow=q.visible_glossy=False
def flutes(places,color):
    """Champagne flutes, filled, with their threads of bubbles."""
    gl=mat('glass',(1,1,1,1),.0,trans=1.,ior=1.5); O=[]
    out=[(0,.0052),(.0065,.0048),(.014,.0030),(.022,.0014),(.0285,.0002),(.0302,0),(.0312,.0008),(.0305,.0019),(.022,.0030),(.014,.0047),(.0056,.0088),(.0036,.019),(.0033,.045),(.0034,.075),(.0050,.086),(.0115,.098),(.0190,.118),(.0238,.145),(.0250,.172),(.0240,.200),(.0222,.222),(.0216,.2262),(.0211,.2272),(.0207,.2262)]
    inn=[(.0214,.221),(.0231,.200),(.0241,.172),(.0229,.145),(.0181,.119),(.0106,.100),(.0046,.0905),(.0,.0885)]
    wine=mat('champagne',rgb(color),.0,trans=1.,ior=1.34); lw=[(0,.0888),(.0044,.0906),(.0104,.1002),(.0179,.1192),(.0227,.1452),(.0239,.172),(.0234,.187),(.0236,.1882),(.0228,.1876),(0,.1874)]; air=mat('bubble',(1,1,1,1),0,trans=1.,ior=.75)
    for k,(x,y,rz) in enumerate(places):
        o=lathe('flute',out+inn,gl,160,2); weld(o); w=lathe('wine',lw,wine,128,1); weld(w); w.parent=o; g=np.random.default_rng(5+k); B=[]
        for c in range(9):
            a,q=g.uniform(0,6.3),g.uniform(0,.013)
            for z in np.arange(.098,.187,.0042): z=z+g.uniform(0,.003); rr=np.interp(z,[.09,.1,.12,.145,.172,.19],[.002,.008,.016,.021,.022,.021]); B.append((min(q,rr)*np.cos(a)+g.normal(0,.0005),min(q,rr)*np.sin(a)+g.normal(0,.0005),z))
        for _ in range(60): a=g.uniform(0,6.3); q=.0222-abs(g.normal(0,.0016)); B.append((q*np.cos(a),q*np.sin(a),.1876))
        t=scatter([ball('bb',.00055,air,seg=12)],B,S=g.uniform(.6,1.7,len(B)),name=f'bub{k}'); t.parent=o; o.visible_shadow=w.visible_shadow=t.visible_shadow=False; o.location=(x,y,.0012); o.rotation_euler[2]=rz; O.append(o)
    return O
def new_year(night):
    lights(night); top(seamless(night,dark='#171c33')); glassware(night); O=flutes(((-.115,-.035,0),(-.030,-.095,1)),'#f2c765')
    gold=mat('bucket',rgb('#e7c27a') if night else rgb('#e3bd78'),.16,1.); bump(gold,noise(gold,95,2,.5),.10,.0012)
    bk=lathe('bucket',[(0,.002),(.058,.002),(.0625,.004),(.0645,.010),(.0700,.060),(.0765,.120),(.0815,.160),(.0835,.1655),(.0865,.1672),(.0880,.1700),(.0868,.1728),(.0835,.1735),(.0805,.1712),(.0785,.160),(.0735,.120),(.0670,.060),(.0600,.012),(0,.010)],gold,200,2); bx,by=.105,.02; bk.location=(bx,by,0); O.append(bk)
    for s_ in (-1,1):
        h=tube('handle',[(s_*.082,0,.150),(s_*.098,0,.152),(s_*.106,0,.142),(s_*.106,0,.122),(s_*.098,0,.110),(s_*.0765,0,.108)],.0042,gold); h.location=(bx,by,0); h.rotation_euler[2]=.25; O.append(h)
    ice=mat('ice',rgb('#f4f9ff'),.05,trans=.88,ior=1.31,sss=.25,scale=.01); bump(ice,noise(ice,70,3),.35,.0015); g=np.random.default_rng(8); src=[box('ice',(.026,.026,.023),ice,bevel=.0045) for _ in range(2)]
    P=[]
    for _ in range(4000):
        a,q,z=g.uniform(0,6.3),.052*np.sqrt(g.random()),g.uniform(.140,.182); p=np.array([q*np.cos(a),q*np.sin(a),z-.25*max(0,q-.045)])
        if all(np.linalg.norm(p-x)>.0225 for x in P) and np.hypot(p[0]-.008,p[1])>.052*(1 if z>.15 else 1): P.append(p)
    P=np.array(P)+[bx,by,0]; scatter(src,P,g.uniform(0,6.3,(len(P),3)),g.uniform(.85,1.1,len(P)),name='ice').visible_shadow=False
    bt=asset('wine_bottles_01','wine_bottles_01_champagne')['wine_bottles_01_champagne']; bt.rotation_mode='XYZ'; bt.location=(bx-.018,by,.045); bt.rotation_euler=(math.radians(-5),math.radians(13),math.radians(-20)); O.append(bt)
    lin=pbr('rough_linen',3.2); 
    G=[mat('g1',rgb('#e8b84a'),.22,1.),mat('g2',rgb('#f3d99a'),.18,1.),mat('g3',rgb('#d9dce4'),.16,1.),mat('g4',rgb('#c98f3a'),.25,1.)]
    confetti(G,900,clear=((-.115,-.035,.034),(-.03,-.095,.034),(bx,by,.07)),r=.0040); confetti(G[:3],110,clear=((-.115,-.035,.036),(-.03,-.095,.036),(bx,by,.072)),r=.0062,seed=9,shape='star')
    for k,(x,y,rz,L) in enumerate(((-.44,-.10,.10,.20),(-.86,-.03,-.2,.24),(.215,-.115,.18,.17),(-.62,.10,.35,.2),(-1.18,-.12,.1,.24))): streamer(G[k%3],(x,y,0),rz,L,seed=k)
    if night: [only(q,O) for q in (lamp('AREA',(.55,.55,.30),(0,0,.16),7,(1,.74,.46),.30),lamp('AREA',(-.55,.60,.32),(0,0,.16),8,(.62,.76,1.),.30))]
    c=camera(7,17,(0,0,.1),2.2,dof=0,fstop=5.6); fit(c,corners(O)); return dict(expo=.22 if not night else .9,bounces=16,glass=False)
# ---- flowers
def petal(r0,h,open_,curl,half,th0,ruffle=0.,g=None,n=26,k=30,pinch=.10,lean=0.,z0=0.,p=1.6,notch=0.):
    """One petal round the flower's axis: a cup that opens, then rolls its lip outwards."""
    v=np.linspace(0,1,n)[:,None]; u=np.linspace(-1,1,k)[None]; w=half*np.clip(np.sin(np.pi*(.16+.60*v**.85)),0,1)**.8
    edge=v*(1-.16*np.abs(u)**2.6+pinch*np.exp(-(u/.22)**2)*.35-notch*np.exp(-(u/.16)**2)); th=th0+u*w; roll=np.clip(edge-.70,0,1)/.30
    R=r0*(.35+.65*np.minimum(edge*4,1))+open_*edge**p+curl*roll**1.8; Z=z0+h*edge-curl*.75*roll**2.4
    if ruffle: ph=g.uniform(0,6.3,4); q=ruffle*edge**2.2*(np.sin(u*7+ph[0]+2*v)+.6*np.sin(u*13+ph[1])+.4*np.sin(u*21+ph[2]+5*v)); R=R+q; Z=Z+.6*ruffle*edge**2*(np.sin(u*9+ph[3])+.5*np.sin(u*17+ph[1]))
    R=R*(1+lean*u); return R*np.cos(th),R*np.sin(th),np.broadcast_to(Z,R.shape)
def join(name,parts,m,sub=1,thick=.00035):
    V,F,U,b=[],[],[],0
    for X,Y,Z in parts:
        n,k=X.shape; i=np.arange(n*k).reshape(n,k)+b; F.append(np.stack([i[:-1,:-1],i[:-1,1:],i[1:,1:],i[1:,:-1]],-1).reshape(-1,4)); V.append(np.stack([X,Y,Z],-1).reshape(-1,3)); U.append(np.stack(np.meshgrid(np.linspace(0,1,k),np.linspace(0,1,n)),-1).reshape(-1,2)); b+=n*k
    o=mesh(name,np.concatenate(V),np.concatenate(F),m,0,np.concatenate(U))
    if thick: s=o.modifiers.new('t','SOLIDIFY'); s.thickness=thick; s.offset=0
    if sub: s=o.modifiers.new('s','SUBSURF'); s.levels=s.render_levels=sub
    return bake(o)
def petalmat(name,base,tip,edge,sss=.25,rough=.55,sheen=.35,scale=.004):
    """Velvet with veins: darker in the heart, lighter where the lip rolls."""
    m=mat(name,rgb(tip),rough,sss=sss,sssr=(1,.25,.2),scale=scale,sheen=sheen,spec=.35); n,l,b=nodes(m); uv=n.new('ShaderNodeUVMap'); s=n.new('ShaderNodeSeparateXYZ'); l.new(uv.outputs[0],s.inputs[0]); c=ramp(m,s.outputs[1],[(0,rgb(base)),(.55,rgb(tip)),(.93,rgb(tip)),(1,rgb(edge))],None)
    v=n.new('ShaderNodeTexNoise'); mp=n.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value=(46,3,1); l.new(uv.outputs[0],mp.inputs[0]); l.new(mp.outputs[0],v.inputs[0]); v.inputs['Scale'].default_value=1.; v.inputs['Detail'].default_value=5
    oi=n.new('ShaderNodeObjectInfo'); h=n.new('ShaderNodeHueSaturation'); r=n.new('ShaderNodeMapRange'); r.inputs[3].default_value=.80; r.inputs[4].default_value=1.12; l.new(oi.outputs['Random'],r.inputs[0]); mu=n.new('ShaderNodeMath'); mu.operation='MULTIPLY'; r2=n.new('ShaderNodeMapRange'); r2.inputs[3].default_value=.82; r2.inputs[4].default_value=1.14; l.new(v.outputs[0],r2.inputs[0]); l.new(r.outputs[0],mu.inputs[0]); l.new(r2.outputs[0],mu.inputs[1]); l.new(mu.outputs[0],h.inputs['Value']); l.new(c,h.inputs['Color']); l.new(h.outputs[0],b.inputs['Base Color']); bump(m,v.outputs[0],.22,.0006); return m
def bloom(name,m,specs,g,thick=.0007,sub=1):
    """A flower from its petals, each a cup with a rolled, softly waved lip. specs: turn, half-width, base radius, belly, height, lip roll, cupping, foot, wave."""
    P=[]
    for th0,half,r0,belly,h,lip,p,z0,wave in specs:
        n,k=30,34; v=np.linspace(0,1,n)[:,None]; u=np.linspace(-1,1,k)[None]; w=half*np.clip(.34+.66*np.sin(np.pi*np.clip(v*.62+.02,0,1)),0,1)*(1-.10*v**6); ph=g.uniform(0,6.3,5)
        t=v*(1-.20*np.abs(u)**3.2-.035*np.exp(-(u/.30)**2)*g.uniform(-.4,1)); roll=np.clip(t-.74,0,1)/.26; a=roll*np.pi*.80; side=1+.10*u*np.sin(ph[0])
        R=r0*np.minimum(t*7,1)**.7+belly*t**p+lip*np.sin(a)**1.2*(1+.5*np.sin(u*2.2+ph[1])); Z=z0+h*t-lip*.85*(1-np.cos(a))*(1+.4*np.sin(u*1.9+ph[2]))
        q=wave*t**3; R=(R+q*(np.sin(u*3.1+ph[3])+.5*np.sin(u*6.3+ph[4])))*side; Z=Z+q*.7*np.sin(u*4.3+ph[0]); th=th0+u*w; P.append((R*np.cos(th),R*np.sin(th),np.broadcast_to(Z,R.shape)))
    return join(name,P,m,sub,thick)
def rose(m,seed=0,R=.034,op=1.):
    g=np.random.default_rng(seed); S=[]
    for i in range(28):
        f=i/27; o=f**.95*op; S.append((i*2.39996+g.normal(0,.16),2.5-1.45*f**.55,.0012+.0050*f,R*(.05+.72*o),R*(1.28-.20*f**1.5)*g.uniform(.95,1.05),R*(.02+.34*max(0,f-.12)**.8)*g.uniform(.7,1.3),.50+.40*(1-f),-.10*R*f**2,R*(.006+.045*f)))
    return bloom('rose',m,S,g)
def peony(m,seed=0,R=.05,op=1.):
    """A garden peony: a bowl of broad guard petals round a silky, crowded heart."""
    g=np.random.default_rng(seed); S=[]
    for i in range(46): f=i/45; S.append((i*2.39996+g.normal(0,.3),.46+.34*f+.14*g.random(),.0015+.006*f,R*(.05+.66*f**.75)*op,R*(1.02-.20*f+.14*g.random()),R*(-.10-.06*g.random()+.10*f),.60,-.12*R*f**2,R*(.050-.018*f)))
    for i in range(15): f=i/14; S.append((i*2.39996+g.normal(0,.12),.92+.10*g.random(),.008,R*(.72+.26*f)*op,R*(.98-.18*f),R*(-.10+.22*f),.52,-.16*R-.10*R*f,R*.026))
    return bloom('peony',m,S,g,.0006)
def spray(n,g,r=.0034):
    """Gypsophila: a cloud of tiny white pompons."""
    m=mat('gyp',rgb('#fffdf8'),.7,sss=.4,sssr=(1,1,.9),scale=.003); P=[]
    for _ in range(26): d=g.normal(0,1,3); d/=np.linalg.norm(d); t=np.linspace(0,1,4)[:,None]; u=np.linspace(-1,1,4)[None]; q=np.array(Vector(d).to_track_quat('Z','Y').to_matrix()); x=r*(.35+.65*t)*np.ones_like(u)*np.sin(.9*t+.2); L=np.stack([u*r*.42*np.sin(np.pi*(.2+.7*t)),x*.35,r*t*np.ones_like(u)],-1)@q.T; P.append((L[...,0],L[...,1],L[...,2]))
    return join('gyp',P,m,0,0)
def leafmat(name='leaf',a='#1f4d1c',b_='#4f8a3a',rough=.38):
    m=mat(name,rgb(a),rough,sss=.12,sssr=(.4,1,.2),scale=.003,coat=.15,coatr=.3); n,l,b=nodes(m); uv=n.new('ShaderNodeUVMap'); s=n.new('ShaderNodeSeparateXYZ'); l.new(uv.outputs[0],s.inputs[0]); w=n.new('ShaderNodeTexWave'); w.wave_type='BANDS'; w.bands_direction='DIAGONAL'; w.inputs['Scale'].default_value=5; w.inputs['Distortion'].default_value=1.2; l.new(uv.outputs[0],w.inputs[0]); ramp(m,noise(m,40,5),[(.3,rgb(a)),(.75,rgb(b_))]); bump(m,w.outputs[1],.16,.0006); return m
def leaf(m,L=.07,W=.022,bend=.3,fold=.25,serr=0,seed=0,n=36,k=15):
    g=np.random.default_rng(seed); v=np.linspace(0,1,n)[:,None]; u=np.linspace(-1,1,k)[None]; w=W*np.sin(np.pi*v**.80)**.85*(1+serr*np.abs(np.sin(v*46))*np.abs(u)); a=bend*v*1.6; y=L*(np.sin(a)/np.maximum(a,1e-4))*v; z=L*v*np.sin(a*.6)*-.55; X=u*w; Z=z+np.abs(u)*w*fold+.05*W*np.sin(v*17+g.uniform(0,6))*u**2; return join('leaf',[(X,np.broadcast_to(y,X.shape),Z)],m,1,.0003)
def aim(o,p,d,roll=0): o.location=p; o.rotation_mode='QUATERNION'; o.rotation_quaternion=Vector(d).to_track_quat('Z','Y')@Euler((0,0,roll)).to_quaternion(); return o
def ribbonstrip(name,pts,w,m,up=(0,0,1),thick=.0004):
    """A satin band along a path; `w` may vary, `up` is the way its width points."""
    p=np.asarray(pts,float); t=np.gradient(p,axis=0); t/=np.linalg.norm(t,axis=1,keepdims=True); U=np.broadcast_to(np.asarray(up,float),p.shape); s=U-(U*t).sum(1,keepdims=True)*t; s/=np.linalg.norm(s,axis=1,keepdims=True); w=np.broadcast_to(np.asarray(w,float),(len(p),))[:,None]; j=np.linspace(-.5,.5,7); q=p[:,None]+s[:,None]*w[:,None]*j[None,:,None]; n=np.cross(t,s); q=q+n[:,None]*(w[:,None]*.022*np.sin((j+.5)*np.pi*2)[None,:,None]); o=sheet(name,q[...,0],q[...,1],q[...,2],m,1); x=o.modifiers.new('t','SOLIDIFY'); x.thickness=thick; return o
def bow(m,s=.03,w=.014,tails=.06,seed=0,front=False):
    """Two round loops, a knot, two notched tails. Faces -Y, sits at the origin."""
    g=np.random.default_rng(seed); O=[]; t=np.linspace(0,1,60)
    for d in (-1,1):
        a=t*2*np.pi; x=d*s*1.25*np.sin(a/2)**1.0*(.55+.45*np.sin(a/2)); z=s*.52*np.sin(a)*(np.sin(a/2)**.6)+.10*s*np.sin(a/2); y=-.10*s*np.sin(a/2)-.004; 
        if front: q=np.sin(a/2); O.append(ribbonstrip('loop',np.stack([d*s*1.30*q**1.1,-.006-.34*s*np.sin(a)*q**.5-.10*s*q,.20*s*q**1.5-.10*s*q**4],1),w*(.42+.78*q**.7),m,(-.22*d,0,1)))
        else: O.append(ribbonstrip('loop',np.stack([x,y+0*t,z],1),w*(.40+.60*np.sin(a/2)**.5),m,(0.25*d,1,0)))
        for q in (0,):
            x=d*(s*.10+tails*.62*t+.10*s*np.sin(t*6)); z=-tails*t**1.05; y=-.004-.10*s*np.sin(t*5); O.append(ribbonstrip('tail',np.stack([x,y,z],1),w*(.40+.60*np.minimum(t*3,1)**.7),m,(1,0,.55*d)))
    k=ball('knot',w*.52,m); k.scale=(.95,.72,.85); O.append(k); e=link(bpy.data.objects.new('bow',None))
    for o in O: o.parent=e
    return e,O
satin=lambda n,c:mat(n,rgb(c),.32,sheen=.5,spec=.7,coat=.25,coatr=.25)
def petals(srcm,n,X,Y,seed=4,L=.02,clear=()):
    g=np.random.default_rng(seed); S=[]
    for i in range(4): x,y,z=petal(.006,L,.010+.003*i,.004,.95,0,.0006,g,pinch=.05); o=join('fall',[(y,z-z.mean(),(x-x.min())*.42+.0004+np.abs(y)*.18)],srcm); S.append(o)
    P=np.stack([g.uniform(*X,n),g.uniform(*Y,n),np.full(n,.0006)],1); k=np.ones(n,bool)
    for x,y,q in clear: k&=np.hypot(P[:,0]-x,P[:,1]-y)>q
    P=P[k]; n=len(P); scatter(S,P,np.stack([g.normal(0,.22,n),g.normal(0,.22,n),g.uniform(0,6.3,n)],1),g.uniform(.8,1.3,n),name='petals')
def pillar(x,y,r,h,color,k,seed=0):
    """A thick church candle that has burnt for a while: a hollowed top, a run of wax, a gilt saucer."""
    m=mat('pillar'+color,rgb(color),.38,sss=.55,sssr=(1,.45,.25),scale=.012,coat=.15,coatr=.3); bump(m,noise(m,60,4),.10,.001); t=np.linspace(0,2*np.pi,96,endpoint=False)[None]; z=np.linspace(0,1,40)[:,None]; dr=np.clip(np.sin(t*3+seed)+.6*np.sin(t*5+2*seed),0,2)/1.6; rr=r*(1+.055*dr*np.clip((z-(.80-.45*dr))/.08,0,1)*np.clip((1.02-z)/.04,0,1)); rim=1+.030*np.sin(t*2+seed)+.018*np.sin(t*5+seed)
    X=np.concatenate([rr*np.cos(t),.90*r*np.cos(t),.80*r*np.cos(t),.35*r*np.cos(t),0*t]); Y=np.concatenate([rr*np.sin(t),.90*r*np.sin(t),.80*r*np.sin(t),.35*r*np.sin(t),0*t]); Z=np.concatenate([.004+h*z*(1+(rim-1)*z**6),.004+h*(rim+.004)+0*t,.004+h-.0050+0*t,.004+h-.0078+0*t,.004+h-.0080+0*t]); o=sheet('pillar',X,Y,Z,m,1,True); o.location=(x,y,0)
    go=mat('saucer',rgb('#e2b04a'),.2,1.); s=lathe('saucer',[(0,.0012),(r*1.20,.0012),(r*1.42,.0030),(r*1.50,.0062),(r*1.53,.0066),(r*1.50,.0052),(r*1.40,.0020),(r*1.20,0),(0,0)],go,120,1); s.location=(x,y,0); zt=h-.004; tube('wick',[(x,y,zt),(x+.0004,y,zt+.007),(x+.0016,y,zt+.0115)],.00055,mat('wk',rgb('#1c1410'),.9)); flame((x+.0012,y,zt+.0085),.026); lamp('POINT',(x,y,zt+.026),(0,0,0),k,(1,.56,.22),.006); return o
def heartbox(night):
    """The confectioner's box, in quilted red satin with a gilt edge, leaning on the bouquet."""
    t=np.linspace(0,2*np.pi,280,endpoint=False); hx=16*np.sin(t)**3/16; hy=(13*np.cos(t)-5*np.cos(2*t)-2*np.cos(3*t)-np.cos(4*t)+2.2)/16; R=.047; e=link(bpy.data.objects.new('box',None)); q=np.linspace(0,1,70)[:,None]; r=np.sin(q*np.pi/2)**.8; X,Y=R*r*hx,R*r*hy; pu=np.clip(1-r**5,0,1)**.55; a=(X+Y)/.0115; b=(X-Y)/.0115; quilt=(np.abs(np.sin(a*np.pi/2)*np.sin(b*np.pi/2)))**.35; Z=.016+.0085*pu*(.62+.38*quilt)
    sa=satin('quilt','#a30b22'); go=mat('gilt',rgb('#e8b84a'),.18,1.); O=[sheet('lid',X,Y,Z,sa,1,True)]; w=np.linspace(0,1,8)[:,None]; O.append(sheet('side',R*hx*(1+0*w),R*hy*(1+0*w),.016*w+0*hx,sa,0,True)); O.append(sheet('back',R*hx*w,R*hy*w,0*w+0*hx,sa,0,True))
    for z in (.0012,.0160): O.append(tube('edge',[(R*1.01*x_,R*1.01*y_,z) for x_,y_ in zip(hx[::4],hy[::4])],.0011,go,True))
    P=[(R*u*0+x_*1.,y_) for x_,y_,u in ()]; pts=[]
    for i in range(-9,10):
        for j in range(-9,10):
            x_=(i+j)*.0115; y_=(i-j)*.0115; rr=math.hypot(x_,y_); th=math.atan2(x_,y_); k=int(np.argmin(np.abs(np.angle(np.exp(1j*(np.arctan2(hx,hy)-th)))))); lim=R*math.hypot(hx[k],hy[k])
            if rr<lim*.86: pts.append((x_,y_,.016+.0085*.62+.0004))
    st=scatter([ball('stud',.0010,go,seg=16)],pts,name='studs') if pts else None; bw,_=bow(satin('gb','#e6b85a'),.015,.0085,.020,2,front=True); bw.location=(0,.013,.0285); bw.rotation_euler=(math.pi/2*-1,0,0)
    for o in O+[st,bw]: o.parent=e
    e.rotation_mode='QUATERNION'; e.location=(.079,-.076,.0405); e.rotation_quaternion=(Euler((math.radians(66),0,math.radians(20))).to_matrix()@Euler((0,0,math.radians(13))).to_matrix()).to_quaternion(); return e
def hearts(night):
    lights(night); top(seamless(night,'#fbf7f5','#2a1420')); O=[]; g=np.random.default_rng(12)
    M=petalmat('red','#24000a','#86061a','#97091f',sss=.20,scale=.004,rough=.60,sheen=.06); S=[rose(M,i,.0300,op) for i,op in enumerate((1.,.80,.92,.70,.86,.76))]; L=[leaf(leafmat(),.062,.019,.5,.3,.10,i) for i in range(3)]; stem=leafmat('stem','#2f5a22','#4c7f33')
    C=np.array([0,0,.172]); D=[(0,0,1)]
    for a0,n,ph in ((25,6,.3),(47,11,0),(68,14,.2),(80,15,.1)):
        for i in range(n): a=2*np.pi*i/n+ph; e=math.radians(a0+g.normal(0,2)); D.append((np.sin(e)*np.cos(a),np.sin(e)*np.sin(a),np.cos(e)))
    for i,d in enumerate(D):
        d=np.array(d); s=S[i%6]; r=(.098 if d[2]>.25 else .090)*g.uniform(.96,1.04); p=C+d*[r,r,r*.90]-d*.022; o=copy(s); aim(o,p,d+[0,0,.12],g.uniform(0,6)); o.scale=(g.uniform(.94,1.10),)*3; O.append(o)
    for i in range(40):
        a=g.uniform(0,6.3); e=math.radians(g.uniform(80,92)); d=np.array([np.sin(e)*np.cos(a),np.sin(e)*np.sin(a),np.cos(e)]); o=copy(L[i%3]); o.rotation_mode='QUATERNION'; o.location=C+d*[.088,.088,.075]; o.rotation_quaternion=Vector(d+[0,0,.25]).to_track_quat('Y','Z')@Euler((0,g.uniform(-.6,.6),0)).to_quaternion()
    for o in S+L: hide(o)
    paper=mat('paper',rgb('#f3e7dc'),.72,sss=.10,scale=.002,sheen=.2); bump(paper,noise(paper,260,5),.18,.0006); t=np.linspace(0,1,40)[:,None]; a=np.linspace(0,2*np.pi,260,endpoint=False)[None]
    for j,(rt,zt,ph) in enumerate(((.106,.150,0),(.114,.136,1.7),(.121,.120,3.1))):
        w=(.10+.90*t)**1.0; R=.013+(rt-.013)*t**.80; F=1+.065*w*np.sin(a*17+ph)+.045*w*np.sin(a*29+2*ph)+.05*w*np.sin(a*5+ph); Z=-.012+(zt+.012)*t+.012*t**3*np.sin(a*4+ph)+.008*t**3*np.sin(a*9-ph); o=sheet('wrap',R*F*np.cos(a),R*F*np.sin(a),Z*np.ones_like(a),paper,1,True); s=o.modifiers.new('t','SOLIDIFY'); s.thickness=.0003; o.location=(0,0,.045)
        O.append(o)
    a=np.linspace(0,2*np.pi,260,endpoint=False)[None]; t=np.linspace(0,1,24)[:,None]; R=(.0145+.030*t**1.4)*(1+.10*t*np.sin(a*13)+.05*t*np.sin(a*23)); o=sheet('skirt',R*np.cos(a),R*np.sin(a),(.040-.0392*t)*np.ones_like(a),paper,1,True); s=o.modifiers.new('t','SOLIDIFY'); s.thickness=.0003; O.append(o)
    sat=satin('satin','#9c0a1a'); q=np.linspace(0,2*np.pi,90); b=ribbonstrip('band',np.stack([.0172*np.cos(q),.0172*np.sin(q),0*q+.042],1),.016,sat); e,_=bow(sat,.034,.021,.040,front=True); e.location=(0,-.0300,.0415)
    # a table for two: rosé, candlelight and a box of chocolates
    glassware(night); F=flutes(((-.236,.020,0),(-.180,-.040,1)),'#f3a58e'); k=.03 if not night else .10; pillar(.226,.050,.0225,.130,'#f4ead9',k,1); pillar(.276,.004,.0205,.088,'#9c1226',k,2); pillar(.180,-.022,.0195,.052,'#f4ead9',k,4); heartbox(night)
    if night: [only(q,F) for q in (lamp('AREA',(.35,.60,.30),(-.2,0,.16),9,(1,.66,.50),.30),lamp('AREA',(-.80,.55,.32),(-.2,0,.16),10,(1,.74,.80),.30))]
    petals(M,150,(-1.3,.75),(-.26,.36),clear=((0,0,.06),(-.232,.020,.034),(-.180,-.040,.034),(.226,.050,.040),(.276,.004,.036),(.180,-.022,.035),(.080,-.075,.050)),L=.027)
    c=camera(6,17,(0,0,.1),2.2,dof=-.05,fstop=9); fit(c,corners(O),bottom=.875); return dict(expo=.02 if not night else .95,bounces=16,glass=False)
def mothers_day(night):
    lights(night); top(seamless(night,'#fbf7f6','#241a2c')); O=[]; g=np.random.default_rng(5)
    Ms=[petalmat('p1','#b8486f','#eb9fb8','#f1b4c6',.35,.6,.10),petalmat('p2','#d98fa5','#f7d3dc','#f9dde4',.40,.6,.10),petalmat('p3','#8a1f45','#cf5c84','#d97798',.30,.6,.10)]; S=[peony(Ms[i%2],i,.043,(1.,.86,.94,.8)[i]) for i in range(4)]; Q=[rose(Ms[(2,1,2)[i]],20+i,.0265,(.95,.8,.7)[i]) for i in range(3)]; Lm=leafmat(); L=[leaf(Lm,.080,.024,.55,.25,0,i) for i in range(3)]; st=leafmat('stem','#3c6a2a','#6b9a48')
    v=asset('ceramic_vase_01')['ceramic_vase_01']; v.scale=(.42,)*3; v.location=(0,0,0); bpy.context.view_layer.update(); O.append(v); zt=.4*.42; C=np.array([0,0,zt+.050]); D=[]
    def put(o,d,r,sc,back=.018): d=np.array(d); p=C+d*r*[1.08,1.,.96]; aim(o,p-d*back,d+[0,0,.12],g.uniform(0,6)); o.scale=(sc,)*3; O.append(o); D.append(d); tube('stem',[(0,0,zt-.05),(d[0]*.010,d[1]*.010,zt),tuple(C*.45+p*.55-d*.02),tuple(p-d*back)],.0018,st)
    ball_=lambda az,el:(math.sin(math.radians(el))*math.cos(math.radians(az)),math.sin(math.radians(el))*math.sin(math.radians(az)),math.cos(math.radians(el)))
    for i,(az,el) in enumerate(((-100,46),(-38,58),(-150,66),(20,40),(95,40),(170,44),(60,76),(130,78))): put(copy(S[(i*3)%4 if i!=1 else 1]),ball_(az,el),.090,g.uniform(.92,1.04))
    for i,(az,el) in enumerate(((-66,20),(-72,78),(-122,82),(-10,76),(-175,88),(-128,28),(150,14),(40,64),(110,62),(-20,30),(5,98),(-48,96),(-96,100),(-152,98))): put(copy(Q[i%3]),ball_(az,el),.100,g.uniform(.90,1.10))
    gy=[spray(26,g) for _ in range(3)]; P_,sg=[],mat('gs',rgb('#8fae72'),.5)
    for i in range(46):
        d=g.normal(0,1,3); d[2]=d[2]*.6+.28; d/=np.linalg.norm(d); b=C+d*g.uniform(.108,.128)
        for _ in range(7): e_=b+g.normal(0,.0095,3); tube('gst',[tuple(C+d*.06),tuple(b-d*.012),tuple(e_)],.00030,sg,res=4); P_.append(e_)
    scatter(gy,P_,g.uniform(0,6.3,(len(P_),3)),g.uniform(.75,1.25,len(P_)),name='gypsophila')
    # eucalyptus: round grey-green leaves in pairs along a hanging sprig
    eu=leafmat('euca','#5f7f72','#93ae9f',.55); el_=[leaf(eu,.028,.0135,.25,.12,0,i,20,11) for i in range(3)]; et=mat('et',rgb('#8a7a66'),.6)
    for az,el,ln in ((-20,84,.115),(-160,84,.120),(-60,104,.085),(-118,106,.085),(25,72,.11),(155,72,.11),(-95,112,.07),(200,96,.10),(-8,102,.10)):
        d=np.array(ball_(az,el)); t=np.linspace(0,1,13)[:,None]; C_=C+d*(.050+ln*t)-np.array([0,0,.045])*t**2; tube('esp',C_[::3],.0011,et,taper=((0,1),(1,.4)))
        for j in range(3,13):
            for sd in (-1,1):
                x=np.cross(d,[0,0,1.]); x/=np.linalg.norm(x); dr=x*sd+d*.55+g.normal(0,.18,3); o=copy(el_[j%3]); o.rotation_mode='QUATERNION'; o.location=C_[j]; o.rotation_quaternion=Vector(dr).to_track_quat('Y','Z')@Euler((0,g.uniform(-.7,.7),0)).to_quaternion(); o.scale=(1.15-.045*j,)*3
    for i in range(44):
        a=g.uniform(0,6.3); e=math.radians(g.uniform(84,112)); d=np.array([np.sin(e)*np.cos(a),np.sin(e)*np.sin(a),np.cos(e)]); o=copy(L[i%3]); o.rotation_mode='QUATERNION'; o.location=C+d*g.uniform(.03,.07)-[0,0,.018]; o.rotation_quaternion=Vector(d+[0,0,.2]).to_track_quat('Y','Z')@Euler((0,g.uniform(-.7,.7),0)).to_quaternion(); o.scale=(g.uniform(.8,1.05),)*3
    for o in S+Q+L+el_: hide(o)
    # the card, written by hand
    card=mat('card',rgb('#efb9c6' if not night else '#f3d6dc'),.7,sss=.05); bump(card,noise(card,700,3),.12,.0003); W_,H_=.120,.084
    for s in (1,-1): b=box('card',(W_,.0007,H_),card,bevel=.0002); b.location=(-.185,-.075+s*.013,H_/2-.0006); b.rotation_euler=(s*.32*-1,0,.16)
    ft=None
    for f in ('segoesc.ttf','Gabriola.ttf','Inkfree.ttf'):
        if os.path.exists('C:/Windows/Fonts/'+f): ft=bpy.data.fonts.load('C:/Windows/Fonts/'+f); break
    ink=mat('ink',rgb('#7d0f35'),.4); 
    for tx,z,s in (('Bonne fête',.054,.0205),('Maman',.026,.0245)):
        c=bpy.data.curves.new('t','FONT'); c.body=tx; c.size=s; c.align_x='CENTER'; c.extrude=.00012; c.font=ft; c.materials.append(ink); o=link(bpy.data.objects.new('t',c)); M=Matrix.Translation((-.185,-.088,H_/2-.0006))@Euler((.32*1,0,.16)).to_matrix().to_4x4(); o.matrix_world=M
        o.matrix_world=Matrix.Translation((-.185,-.075-.013,H_/2-.0006))@Euler((-.32*-1*-1*-1,0,.16)).to_matrix().to_4x4()@Matrix.Translation((0,-.0006,z-H_/2))@Matrix.Rotation(math.pi/2,4,'X')
    gift((.165,-.05,0),.092,.066,-.35,'#d98aa2','#fbf1ee',3)
    petals(Ms[1],70,(-1.3,.75),(-.24,.32),clear=((0,0,.075),(-.185,-.075,.085),(.165,-.05,.08)),L=.026)
    c=camera(6,17,(0,0,.15),2.2,dof=-.03,fstop=9); fit(c,corners(O),bottom=.865); return dict(expo=.10 if not night else 1.0)
def gift(p,w,h,rz,paper,band,seed=0,pattern=None):
    m=mat('paper'+str(seed),rgb(paper),.34,coat=.35,coatr=.12); n,l,b=nodes(m)
    if pattern:
        kind,c2,sc=pattern; tc=n.new('ShaderNodeTexCoord'); mp=n.new('ShaderNodeMapping'); l.new(tc.outputs['Object'],mp.inputs[0])
        if kind=='stripe': t=n.new('ShaderNodeTexWave'); t.wave_profile='SIN'; mp.inputs['Rotation'].default_value=(0,.0,.78); mp.inputs['Scale'].default_value=(sc,)*3; t.bands_direction='DIAGONAL'; t.inputs['Scale'].default_value=1; l.new(mp.outputs[0],t.inputs[0]); r=ramp(m,t.outputs[1],[(.49,rgb(paper)),(.51,rgb(c2))])
        else: t=n.new('ShaderNodeTexVoronoi'); t.inputs['Randomness'].default_value=0; mp.inputs['Scale'].default_value=(sc,)*3; mp.inputs['Location'].default_value=(.5,.5,.5); t.inputs['Scale'].default_value=1; l.new(mp.outputs[0],t.inputs[0]); r=ramp(m,t.outputs[0],[(.24,rgb(c2)),(.27,rgb(paper))])
    bump(m,noise(m,60,3),.05,.001); bump(m,noise(m,17,4,.5,dist=1.5),.16,.004); s=satin('band'+str(seed),band); e=link(bpy.data.objects.new('gift',None)); o=[box('b',(w,w,h),m,(0,0,h/2),bevel=.0016),box('lid',(w*1.045,w*1.045,h*.20),m,(0,0,h*.93),bevel=.0016)]; z=h*1.03; r=w*.17
    for a in (0,math.pi/2): o+=[box('r',(r,w*1.052,.0012),s,(0,0,z+.0002),a,.0003)]+[box('r',(r,.0012,z*q),s,(0,0,0),a,.0003) for q in ()]
    for sx,sy in ((0,1),(0,-1),(1,0),(-1,0)): k=.5*w*1.045+.0006; o.append(box('r',(r if sx==0 else .0012,r if sy==0 else .0012,h*.205),s,(sx*k,sy*k,h*.93),0,.0003)); k=.5*w+.0006; o.append(box('r',(r if sx==0 else .0012,r if sy==0 else .0012,h*.84),s,(sx*k,sy*k,h*.42),0,.0003))
    bw,_=bow(s,w*.34,r*1.05,w*.40,seed); bw.location=(0,0,z+w*.03); bw.rotation_euler=(-.62,0,.5); o.append(bw)
    for x in o: x.parent=e
    e.location=p; e.rotation_euler[2]=rz; return [x for x in o if x.type=='MESH']
def strandcol(cols,n,g,j=.10): c=np.array([rgb(x)[:3] for x in cols])[g.integers(0,len(cols),n)]; return np.clip(c*g.uniform(1-j*2,1+j*2,(n,1)),0,1)
def flame(p,h=.017,k=5.5):
    m=bpy.data.materials.new('flame'); m.use_nodes=True; n,l=m.node_tree.nodes,m.node_tree.links; n.clear(); o,e,tr,ad,tc,s,r,lw=[n.new('ShaderNode'+x) for x in ('OutputMaterial','Emission','BsdfTransparent','MixShader','TexCoord','SeparateXYZ','ValToRGB','LayerWeight')]; l.new(tc.outputs['Generated'],s.inputs[0]); l.new(s.outputs[2],r.inputs[0]); q=r.color_ramp.elements; q[0].position=0; q[0].color=(.05,.12,.9,1); q[1].position=1; q[1].color=(1,.30,.04,1); x=q.new(.18); x.color=(1,.42,.08,1); x=q.new(.5); x.color=(1,.72,.30,1); l.new(r.outputs[0],e.inputs[0]); e.inputs[1].default_value=k; lw.inputs[0].default_value=.35; l.new(lw.outputs[1],ad.inputs[0]); l.new(e.outputs[0],ad.inputs[1]); l.new(tr.outputs[0],ad.inputs[2]); l.new(ad.outputs[0],o.inputs[0])
    t=np.linspace(0,1,24); f=lathe('flame',[(max(1e-5,h*.20*np.sin(np.pi*x**.62)**1.1*(1-.25*x)),h*x) for x in t],m,40,1); f.location=p; f.visible_shadow=False; f.hide_render=k>4; f['flame']=h if k>4 else 0.; return f
def candle(p,r=.0032,h=.075,cols=('#ffffff','#e8456b'),lit=True,k=.045,spiral=True):
    m=mat('wax',rgb(cols[0]),.35,sss=.4,sssr=(1,.6,.4),scale=.004); 
    if spiral: n,l,b=nodes(m); tc=n.new('ShaderNodeTexCoord'); s=n.new('ShaderNodeSeparateXYZ'); l.new(tc.outputs['Object'],s.inputs[0]); at=n.new('ShaderNodeMath'); at.operation='ARCTAN2'; l.new(s.outputs[1],at.inputs[0]); l.new(s.outputs[0],at.inputs[1]); mu=n.new('ShaderNodeMath'); mu.operation='MULTIPLY_ADD'; l.new(s.outputs[2],mu.inputs[0]); mu.inputs[1].default_value=420; l.new(at.outputs[0],mu.inputs[2]); si=n.new('ShaderNodeMath'); si.operation='SINE'; l.new(mu.outputs[0],si.inputs[0]); ramp(m,si.outputs[0],[(.42,rgb(cols[0])),(.50,rgb(cols[1]))])
    o=lathe('candle',[(0,0),(r,0),(r,h*.5),(r,h-.0015),(r*.8,h),(r*.3,h-.0008),(0,h-.001)],m,32,1); o.location=p; w=tube('wick',[(0,0,h-.002),(.0002,0,h+.003),(.0010,0,h+.0062)],.00035,mat('wick',rgb('#1d1512'),.9)); w.parent=o; q=[o]
    if lit: q.append(flame((p[0]+.0006,p[1],p[2]+h+.0025))); lamp('POINT',(p[0],p[1],p[2]+h+.012),(0,0,0),k,(1,.56,.22),.004)
    return q
def balloon(p,r,col,seed=0,end=None):
    m=mat('latex',rgb(col),.09,sss=.25,sssr=(1,.6,.5),scale=.03,coat=.8,coatr=.03,trans=.12); t=np.linspace(0,np.pi,60); o=lathe('balloon',[(max(1e-5,r*np.sin(x)*(1-.10*np.cos(x)*-1*1)*(.98)),-r*1.16*np.cos(x)*(1+.10*(np.cos(x)>0)*np.cos(x))) for x in t],m,96,1); o.location=p; k=lathe('knot',[(.0001,-r*1.27),(r*.055,-r*1.38),(r*.075,-r*1.40),(r*.05,-r*1.33),(r*.03,-r*1.28),(r*.06,-r*1.20)],m,24,1); k.parent=o; g=np.random.default_rng(seed); e=end or (p[0]+g.uniform(-.03,.03),p[1],0); o.rotation_euler=(g.normal(0,.06),g.normal(0,.08),0)
    z0=p[2]-r*1.37; q=[(p[0]+(e[0]-p[0])*s+.010*np.sin(s*9+seed)*min(1,s*4)*(1-s),p[1]+(e[1]-p[1])*s,z0+(e[2]-z0)*s) for s in np.linspace(0,1,14)]; tube('string',q,.00045,satin('st','#ffffff')); return o
def party(night):
    lights(night); top(seamless(night,'#fbf9f6','#1d1b3a')); O=[]; g=np.random.default_rng(3)
    por=mat('china',rgb('#fdfcfa'),.12,coat=.6,coatr=.03); st=lathe('stand',[(0,0),(.052,0),(.054,.003),(.046,.008),(.022,.016),(.013,.034),(.0125,.052),(.020,.068),(.045,.075),(.130,.078),(.146,.081),(.150,.0855),(.1485,.0872),(.140,.0850),(.0,.0835)],por,160,2); O.append(st)
    ck=asset('strawberry_chocolate_cake')['strawberry_chocolate_cake']; ck.location=(0,0,.0838); ck.rotation_euler[2]=.6; O.append(ck); zt=.0838+.062
    for i in range(7): a=2*np.pi*i/7+.35; O+=candle((.040*np.cos(a),.040*np.sin(a),zt-.004),cols=(('#ffffff','#ec4b78'),('#ffffff','#3f9fe0'),('#ffffff','#f3b52f'),('#ffffff','#52b87a'))[i%4],k=.012 if not night else .05)
    gift((-.235,.05,0),.105,.095,.35,'#2f7fd0','#ffffff',11,('dot','#ffffff',62)); gift((-.36,-.055,0),.080,.056,-.3,'#f7f4ee','#e8456b',12,('stripe','#e8456b',300)); gift((.245,.03,0),.100,.120,-.4,'#f6c945','#d8344f',13); gift((-.62,.07,0),.12,.085,.2,'#e06a9b','#f6f0e4',14,('dot','#fbe3ec',50)); gift((-.95,-.02,0),.09,.07,-.5,'#58b58b','#f6c945',15); gift((.40,-.06,0),.07,.05,.3,'#7a5cc7','#f2ecff',16,('dot','#d9ccff',80))
    for i,(x,y,z,r,c) in enumerate(((.205,.22,.196,.036,'#e63956'),(.275,.26,.172,.034,'#f4b92e'),(.300,.20,.206,.034,'#2f8fe0'),(-.200,.24,.172,.036,'#8b5bd6'),(-.272,.28,.184,.034,'#ef6a9e'),(-.262,.20,.142,.030,'#35b58a'))): balloon((x,y,z),r,c,i,(.255 if x>0 else -.235,.09,.09))
    F=[mat('f%d'%i,rgb(c),.4) for i,c in enumerate(('#e8456b','#3f9fe0','#f3b52f','#52b87a','#8b5bd6','#ffffff'))]; confetti(F,900,clear=((0,0,.056),),r=.0042)
    for k,(x,y,rz) in enumerate(((-.52,-.13,.1),(.12,-.17,.1),(-1.15,-.08,-.1))): streamer(satin('s%d'%k,('#e8456b','#3f9fe0','#f3b52f')[k]),(x,y,0),rz,.19,seed=k,r=.013)
    c=camera(7,17,(0,0,.1),2.2,dof=-.02,fstop=9); fit(c,corners(O),top=.235); return dict(expo=.25 if not night else .9)
def bell(m,m2):
    a=np.linspace(0,2*np.pi,72,endpoint=False)[None]; v=np.linspace(0,1,26)[:,None]; r=.0043*np.interp(v,[0,.06,.18,.45,.75,.88,1],[.05,.42,.80,1.03,.90,.93,1.22]); s=np.cos(6*a); q=np.clip((v-.72)/.28,0,1); r=r*(1+.16*q*s); z=-.0072*np.minimum(v,.93)-.0004*q+.0012*q**2*(s+.4); o=sheet('bell',r*np.cos(a),r*np.sin(a),z*np.ones_like(a),m,1,True); x=o.modifiers.new('t','SOLIDIFY'); x.thickness=.0003; return bake(o)
def may_1(night):
    lights(night); w=pbr('wood_table_001',1.6,disp=0); O=[]; g=np.random.default_rng(9)
    lighten(w,'#dcbb90' if not night else '#6b4a30',.5 if not night else .3,.55,.8,2. if not night else 1.1)
    top(w,.10,.52)
    pot=asset('planter_pot_clay')['planter_pot_clay']; pot.scale=(.50,)*3; pot.location=(0,0,0); O.append(pot); R=.058; zt=.103
    moss=mat('soil',rgb('#2d2417'),.95); X=np.linspace(0,1,24)[:,None]; a=np.linspace(0,2*np.pi,90,endpoint=False)[None]; sheet('soil',R*X*np.cos(a),R*X*np.sin(a),(zt-.012+.010*(1-X**2))*np.ones_like(a)+.0015*np.sin(a*9+X*20)*X,moss,1,True)
    n=16000; q=R*np.sqrt(g.random(n)); a=g.uniform(0,6.3,n); B=np.stack([q*np.cos(a),q*np.sin(a),zt-.012+.010*(1-(q/R)**2)],1); d=g.normal(0,.55,(n,3)); d[:,2]=1; s=np.linspace(0,1,5)[None,:,None]; L=g.uniform(.004,.011,n)[:,None,None]; H=B[:,None]+d[:,None]*L*s+g.normal(0,.0009,(n,5,3))*s; hairs('moss',H,.00028,hairmat('moss',None,.6,trans=.25),var=strandcol(('#5f7f2a','#7d9a3a','#48651f'),n,g))
    lf=leafmat('lily','#1f5a24','#4c9440',.30); n_,l_,b_=nodes(lf); LS=[leaf(lf,.215,.030,.42+.12*i,.42,0,i,60,21) for i in range(4)]
    for i,(az,el,s) in enumerate(((190,34,1),(-12,36,1.02),(150,24,.98),(35,22,1),(225,46,.88),(-48,48,.86),(95,16,1.02),(262,30,.74),(-85,50,.62),(120,42,.9),(62,44,.9))):
        a,e=math.radians(az),math.radians(el); d=Vector((math.sin(e)*math.cos(a),math.sin(e)*math.sin(a),math.cos(e))); o=copy(LS[i%4]); o.rotation_mode='QUATERNION'; o.location=(d.x*.020,d.y*.020,zt-.008); o.rotation_quaternion=d.to_track_quat('Y','Z'); o.scale=(s,)*3; O.append(o)
    for o in LS: hide(o)
    bm=mat('bell',rgb('#fdfdf8'),.38,sss=.55,sssr=(1,1,.8),scale=.003,sheen=.15); be=bell(bm,None); st=mat('stalk',rgb('#7fae52'),.4,sss=.2,sssr=(.5,1,.2),scale=.002); P,RR,SS=[],[],[]
    for i in range(19):
        a=g.uniform(0,6.3); e=math.radians(g.uniform(3,27)); d=np.array([np.sin(e)*np.cos(a),np.sin(e)*np.sin(a),np.cos(e)]); h=g.uniform(.135,.195); t=np.linspace(0,1,40)[:,None]; out=np.array([np.cos(a),np.sin(a),0]); C=np.array([out[0]*.012,out[1]*.012,zt-.006])+d*h*t+out*.034*t**3-np.array([0,0,.020])*t**4; tube('stalk',C[::3],.00085,st,taper=((0,1),(1,.55)))
        for j in range(11):
            f=.40+.60*j/10; k=int(f*39); p=C[k]; b=a+(1 if j%2 else -1)*(.75+.2*g.random())*(1-.35*f)+g.normal(0,.25); l=.0095*(1.15-.55*(f-.4)/.6); q=np.array([np.cos(b),np.sin(b),0]); e_=p+q*l+[0,0,.0005]; tube('ped',[tuple(p),tuple(p+q*l*.55+[0,0,.0024]),tuple(e_+[0,0,.0012]),tuple(e_-[0,0,.0012])],.00032,st,res=5); P.append(e_-[0,0,.0010]); RR.append((g.normal(0,.22)+.25*q[1]*-1,g.normal(0,.22)+.25*q[0]*-1*-1*0,g.uniform(0,6))); SS.append((1.22-.62*(f-.4)/.6)*g.uniform(.93,1.07))
    s=scatter([be],P,RR,SS,name='bells')
    sat=satin('sat','#f7f3ea'); a=np.linspace(0,2*np.pi,100); ribbonstrip('band',np.stack([.0545*np.cos(a),.0545*np.sin(a),0*a+.058],1),.017,sat); e,_=bow(sat,.030,.019,.036,front=True); e.location=(.004,-.0575,.060); e.rotation_euler=(-.10,0,0)
    # a few sprigs lie on the table
    for i,(x,y,rz) in enumerate(((-.19,-.062,.50),(-.215,-.020,.12),(-.60,.0,-.25),(.205,-.045,2.55))):
        c,s_=math.cos(rz),math.sin(rz); t=np.linspace(0,1,30)[:,None]; bw=.050*(1 if i%2 else -1); C=np.stack([x+c*.15*(t[:,0]-.5)-s_*bw*t[:,0]**2,y+s_*.15*(t[:,0]-.5)+c*bw*t[:,0]**2,.0055+.010*np.sin(np.pi*t[:,0])],1); tube('stalk',np.concatenate([C[::3],C[-1:]]),.0008,st); Q,Z,S=[],[],[]
        for j in range(9): f=.42+.58*j/8; p=C[int(f*29)]; sd=1 if j%2 else -1; q=np.array([-s_*sd,c*sd,-.25+.35*g.random()]); l_=g.uniform(.005,.0085); Q.append(p+q*l_-[0,0,.0005]); Z.append((sd*1.3*c+g.normal(0,.25),sd*1.3*s_+g.normal(0,.25),g.uniform(-.6,.6))); S.append(1.30-.62*(f-.42)/.58); tube('ped',[tuple(p),tuple(p+q*l_)],.0003,st,kind='POLY')
        scatter([be],Q,Z,S,name='lying'); o=copy(LS[i%4]); o.location=(x-c*.09,y-s_*.09-.012,.010); o.rotation_euler=(0.0,0,rz-math.pi/2); o.scale=(.75,)*3; o.hide_render=False
    c=camera(6,17,(0,0,.1),2.2,dof=-.02,fstop=9); fit(c,corners(O),bottom=.865); return dict(expo=.2 if not night else 1.0)
def epiphany(night):
    lights(night,.85); w=pbr('wood_table_001',1.6); lighten(w,'#dcbb90' if not night else '#6b4a30',.5 if not night else .3,.55,.8,2. if not night else 1.1); top(w,.06,.46); O=[]; g=np.random.default_rng(4)
    # a linen cloth, softly creased, with its woven red lines
    ln=pbr('rough_linen',3.); lighten(ln,'#f6f1e8',.62,.85,.5,1.5); n,l=ln.node_tree.nodes,ln.node_tree.links; b=[x for x in n if x.type=='BSDF_PRINCIPLED'][0]; uv=n.new('ShaderNodeUVMap'); s=n.new('ShaderNodeSeparateXYZ'); l.new(uv.outputs[0],s.inputs[0]); mx=None
    for ax,cs in ((0,(.045,.060,.94,.955)),(1,(.07,.095,.905,.93))):
        for c in cs:
            q=n.new('ShaderNodeMath'); q.operation='COMPARE'; q.inputs[1].default_value=c; q.inputs[2].default_value=(.0042 if abs(c-.5)>.42 else .0018)*(1 if ax==0 else 1.6); l.new(s.outputs[ax],q.inputs[0]); 
            if mx: k=n.new('ShaderNodeMath'); k.operation='MAXIMUM'; l.new(mx,k.inputs[0]); l.new(q.outputs[0],k.inputs[1]); mx=k.outputs[0]
            else: mx=q.outputs[0]
    x=n.new('ShaderNodeMix'); x.data_type='RGBA'; l.new(mx,x.inputs[0]); l.new(b.inputs['Base Color'].links[0].from_socket,x.inputs[6]); x.inputs[7].default_value=rgb('#b3202c'); l.new(x.outputs[2],b.inputs['Base Color'])
    u,v=np.meshgrid(np.linspace(-.37,.33,260),np.linspace(-.235,.20,170)); d=np.hypot(u,v); f=np.clip((d-.15)/.12,0,1); Z=.0022+f*(.0030*(1+np.sin(u*31+v*17))+.0026*(1+np.sin(v*44-u*13+1))+.0022*(1+np.sin(u*70+v*52+2))*.6); c_=.05; o=sheet('cloth',u*np.cos(c_)-v*np.sin(c_)+.004*np.sin(v*22),u*np.sin(c_)+v*np.cos(c_)+.004*np.sin(u*19),Z,ln,1); s_=o.modifiers.new('t','SOLIDIFY'); s_.thickness=.0011
    por=mat('china',rgb('#fdfcf9'),.10,coat=.6,coatr=.03); go=mat('rim',rgb('#d9a441'),.2,1.); pl=lathe('plate',[(0,.004),(.075,.004),(.080,.0045),(.105,.007),(.150,.0125),(.1645,.0152),(.1660,.0160),(.1645,.0170),(.150,.0152),(.112,.0100),(.098,.0082),(0,.0080)],por,200,2); O.append(pl); pl.scale=(1.13,1.13,1); tube('rim',[(1.13*.1648*np.cos(a),1.13*.1648*np.sin(a),.0166) for a in np.linspace(0,2*np.pi,64,endpoint=False)],.00065,go,cyclic=True)
    # the galette: leafed sides, an egg-washed top scored in a rosette, one slice drawn out
    R,Hh=.125,.031; pas=mat('pastry',rgb('#d8983f'),.40,sss=.08,sssr=(1,.5,.2),scale=.002,coat=.45,coatr=.16); n,l,b=nodes(pas); at=n.new('ShaderNodeAttribute'); at.attribute_name='c'; l.new(at.outputs['Color'],b.inputs['Base Color']); bump(pas,noise(pas,330,6,.6),.22,.0008); bump(pas,noise(pas,70,4,.55),.22,.0022); n_=pas.node_tree.nodes; l.new(at.outputs['Alpha'],b.inputs['Coat Weight'])
    fr=mat('frangipane',rgb('#ecd08c'),.62,sss=.3,sssr=(1,.6,.3),scale=.004); bump(fr,noise(fr,420,6),.55,.0012); ramp(fr,noise(fr,300,5),[(.3,rgb('#dcb768')),(.7,rgb('#f8e8ba'))]); tones=np.array([rgb(x)[:3] for x in ('#f9de98','#e9a93c','#bf6d18','#74370c')])
    def tone(x): return np.stack([np.interp(np.clip(x,0,1),[0,.35,.70,1],tones[:,k]) for k in range(3)],-1)
    def cake(a0,a1,shift):
        na=int(1300*(a1-a0)/6.283); A_=np.linspace(a0,a1,na); q=np.linspace(0,1,260)**.92; T,Q=np.meshgrid(A_,q); cut=np.zeros_like(T); NC=20
        for i in range(NC):       # the rosette: long curved strokes of the knife, from the heart to the rim
            th=2*np.pi*i/NC; e=(T-th-1.25*Q**1.15+np.pi)%(2*np.pi)-np.pi; dd=np.abs(e)*np.maximum(Q,.03)*R; wd=.0006+.0011*np.sin(np.pi*np.clip((Q-.05)/.86,0,1)); cut=np.maximum(cut,np.exp(-(dd/wd)**2)*np.clip((Q-.06)/.07,0,1)*np.clip((.91-Q)/.05,0,1))
        rng=np.random.default_rng(2); nz=sum(np.sin(T*k+rng.uniform(0,6))*np.sin(Q*j+rng.uniform(0,6)) for k,j in ((5,9),(9,14),(14,6),(23,19)))/4; puff=np.abs(np.sin((T-1.25*Q**1.15)*NC/2))**.6*np.sin(np.pi*np.clip(Q,0,1))**.8
        notch=1-.030*np.exp(-((((A_*46/(2*np.pi))%1)-.5)/.13)**2)-.004*np.sin(A_*3+1); dome=Hh*(1.20-.34*Q**2.4-.20*np.clip((Q-.90)/.10,0,1)**2)+.0010*nz+.0013*puff; Zt=dome-.0017*cut
        ns=120; w=np.linspace(0,1,ns)[:,None]; rg=np.random.default_rng(3); LY=17; lw=w*LY+.55*np.sin(A_*5+1)[None]*np.sin(w*np.pi)+.30*np.sin(A_*13+w*5)+.16*np.sin(A_*31+w*9); li=np.floor(lw); lf_=lw-li; off=np.zeros_like(lw)      # each leaf of the pastry juts out by its own amount
        for k in range(LY+4):
            m=li==k-1; off+=m*(.0011*sum(np.sin(A_*f_+rg.uniform(0,6.3))/(1+f_/60) for f_ in (4,9,17,34,61,97,151))[None]*.55+rg.normal(0,.0007))
        prof=np.sin(np.pi*np.clip(w*.92+.04,0,1))**.5; gap=np.minimum(lf_,1-lf_); edge=np.clip(gap/.22,0,1)**.6; Rs=(R*notch)[None]*(1+.022*prof)+off*prof-.0024*(1-edge)*prof; Zs=dome[-1][None]*(1-w)+.0004
        sc=(1-(1-notch)[None]*Q**14); X=np.concatenate([Q*sc*R*np.cos(T),Rs*np.cos(A_)[None]]); Y=np.concatenate([Q*sc*R*np.sin(T),Rs*np.sin(A_)[None]]); Z=np.concatenate([Zt,Zs])
        br=np.concatenate([.53+.20*nz+.16*puff-.62*cut+.20*np.clip((Q-.86)/.14,0,1)+.10*np.clip((.25-Q)/.25,0,1),.30+.26*(1-w)**2.5+.16*np.sin(li*2.7+3*np.sin(A_*7))+.30*(1-edge)-.10*edge+60*off]); C=tone(br); gl=np.concatenate([.65*(1-.8*cut),0*w+.04*np.ones_like(A_)[None]])
        o=sheet('galette',X,Y,Z,pas); ca=o.data.color_attributes.new('c','FLOAT_COLOR','POINT'); ca.data.foreach_set('color',np.concatenate([C,gl[...,None]],-1).astype(np.float32).ravel()); P=[o]
        if a1-a0<6.2:
            for a in (a0,a1):
                k=int(np.argmin(abs(A_-a))); q2=np.linspace(0,1,160)[None]; h=np.linspace(0,1,90)[:,None]; zz=h*np.interp(q2,q,dome[:,k]); layer=((h<.24+.02*np.sin(q2*9))|(h>.70+.02*np.sin(q2*7))|(q2>.93)); off2=.0015*np.sin(h*np.pi*2*16+2.5*np.sin(q2*11)+np.sin(q2*31))*layer+.0011*np.sin(q2*60)*np.sin(h*30)*~layer; e=(1+.02*np.sin(np.pi*h)**.5*q2**9)*notch[k]; X=R*q2*e*np.cos(a)-off2*np.sin(a); Y=R*q2*e*np.sin(a)+off2*np.cos(a); c=sheet('cut',X,Y,zz,fr); c.data.materials.append(pas2); fc=layer[:-1,:-1].ravel(); c.data.polygons.foreach_set('material_index',fc.astype(np.int32)); P.append(c)
        m=(a0+a1)/2
        for p in P: p.location=(shift*np.cos(m),shift*np.sin(m),.0082)
        return P
    pas2=mat('leafing',rgb('#f0c777'),.6,sss=.15,scale=.002); ramp(pas2,noise(pas2,120,4,stretch=(1,1,9)),[(.35,rgb('#d99a45')),(.65,rgb('#fbe2a8'))]); c0,c1=math.radians(-128),math.radians(-88); O+=cake(c1,c0+2*np.pi,0); O+=cake(c0,c1,.034)
    g3=np.random.default_rng(12); cm=mat('crumb',rgb('#e7b25c'),.6); fk=[box('crumb',(.0045,.003,.0006),cm,bevel=.0002),box('crumb',(.0022,.0028,.0012),cm,bevel=.0003)]; a=g3.uniform(0,6.3,46); q=g3.uniform(.128,.150,46); a[:26]=math.radians(-108)+g3.normal(0,.42,26); scatter(fk,np.stack([q*np.cos(a),q*np.sin(a),np.interp(q,[.105,.150],[.0095,.0165])*1.0],1),g3.uniform(-.4,.4,(46,3))*[1,1,8],g3.uniform(.6,1.5,46),name='crumbs')
    # the crown of gilded card
    gold=mat('gold',rgb('#e9b23c'),.17,1.); bump(gold,noise(gold,240,3),.05,.0006); rc,N=.066,9; KR=.70; a=np.linspace(0,2*np.pi,1081)[None]; f=(a*N/(2*np.pi))%1; tp=.021+.036*np.clip(1-np.abs(f-.5)/.5,0,1)**1.5+.0095*np.exp(-((np.minimum(f,1-f))/.10)**2); h=np.linspace(0,1,40)[:,None]; flare=rc*(1+.16*(h*tp/.057)**1.4); cz=.0082+Hh*.93; T_=Matrix.Translation((.022,.052,cz-.003))@Euler((math.radians(-7),math.radians(9),.2)).to_matrix().to_4x4()@Matrix.Scale(KR,4)
    cr=[sheet('crown',flare*np.cos(a),flare*np.sin(a),h*tp,gold)]; x=cr[0].modifiers.new('t','SOLIDIFY'); x.thickness=.0009; ring=lambda z,r,k:[(rc*(1+.16*(z/.057)**1.4)*k*np.cos(t),rc*(1+.16*(z/.057)**1.4)*k*np.sin(t),z) for t in np.linspace(0,2*np.pi,72,endpoint=False)]
    for z,r in ((.0014,.0013),(.0165,.0011)): cr.append(tube('band',ring(z,r,1.008),r,gold,cyclic=True))
    pe=mat('pearl',rgb('#fbf3e6'),.16,sss=.2,coat=.8,coatr=.05); gems=[mat('gem%d'%i,rgb(c),.02,trans=.55,ior=1.7,coat=1,coatr=.01) for i,c in enumerate(('#c4122e','#1746b8','#0d8a4c'))]
    for i in range(N):
        t=2*np.pi*(i+.5)/N; z=.057; k=rc*1.16; b_=ball('pearl',.0032,pe,(k*np.cos(t),k*np.sin(t),z+.0024)); cr.append(b_)
        for j,q in enumerate((0,.5)): t=2*np.pi*(i+q)/N; e=ball('gem',.0040 if j else .0030,gems[i%3] if j else pe,(rc*1.022*np.cos(t),rc*1.022*np.sin(t),.0092)); e.scale=(.62,1,1.15) if j else (.7,1,1); e.rotation_euler[2]=t; cr.append(e)
        t=np.linspace(0,1,40); cc=2*np.pi*(i+.5)/N
        for s in (-1,1): w=s*.018*np.sin(t*np.pi)*(1-t*.4); zz=.0195+.026*t; k=rc*(1+.16*(zz/.057)**1.4)+.0004; cr.append(tube('orn',[(kk*np.cos(cc+ww/rc),kk*np.sin(cc+ww/rc),z_) for kk,ww,z_ in zip(k[::3],w[::3],zz[::3])],.00055,gold))
    for o in cr: o.matrix_world=T_@o.matrix_basis
    bpy.context.view_layer.update(); O+=cr
    # almonds, and the bean everyone hopes for
    al=mat('almond',rgb('#9a5a2a'),.55,sss=.08); ramp(al,noise(al,150,5,stretch=(3,3,.4)),[(.3,rgb('#6e3a17')),(.7,rgb('#b97a42'))]); bump(al,noise(al,230,4,stretch=(4,4,.4)),.45,.0009); t=np.linspace(0,np.pi,40); S=lathe('almond',[(max(1e-5,.0072*np.sin(x)**.85*(1-.32*np.cos(x)*-1*-1)),-.0125*np.cos(x)) for x in t],al,40,1); S.scale=(1,.62,1); bake(S); S.data.transform(Matrix.Diagonal((1,.62,1,1))); S.scale=(1,1,1); P=[]
    for x,y in ((-.245,-.085),(-.222,-.100),(-.262,-.108),(.235,-.105),(.216,-.118),(-.55,-.05),(-.585,-.075),(-.90,.0),(-1.02,-.09)): P.append((x,y,.0098 if abs(x)<.33 else .0050))
    scatter([S],P,np.stack([np.full(len(P),np.pi/2),np.zeros(len(P)),g.uniform(0,6.3,len(P))],1)+0,name='almonds')
    c=camera(27,17,(0,0,.04),2.2,dof=-.06,fstop=11); fit(c,corners([o for o in O]),top=.232,bottom=.875); 
    return dict(expo=.0 if not night else .7)
def feather(root,d,L,cols,g,up=(0,1,0),W=.030,curl=.25,n=520,fluff=1.):
    """A plume: a quill, and hundreds of soft barbs that split and fall."""
    d=np.array(d,float); d/=np.linalg.norm(d); f=np.array(up,float); f-=f@d*d; f/=np.linalg.norm(f); s=np.cross(d,f); t=np.linspace(0,1,80)[:,None]; C=np.array(root)+d*L*t+f*curl*L*t**2.2-np.array([0,0,1])*curl*.35*L*t**3+s*g.normal(0,.05)*L*t**2; Tn=np.gradient(C,axis=0); Tn/=np.linalg.norm(Tn,axis=1,keepdims=True); H,V,R=[],[],[]; k=np.linspace(0,1,8)[:,None]
    for sd in (-1,1):
        q=np.sort(g.uniform(.10,1,n)); clump=np.sin(q*g.uniform(60,80)+g.uniform(0,6))*.18; w=W*np.sin(np.pi*np.clip(q*.86+.10,0,1))**.62*(1+.16*g.normal(0,1,n)*fluff+clump*.5); i=(q*79).astype(int)
        for a,b,c_ in zip(q,w,i):
            tg=Tn[c_]; o=sd*s; an=.95-.55*a+g.normal(0,.07); dr=np.cos(an)*tg+np.sin(an)*o; H.append(C[c_]+dr*b*k+(-f*b*.30+tg*b*.22+np.array([0,0,-1])*b*.25*fluff)*k**2.2+g.normal(0,.0005,(8,3))*k)
            mix=np.clip((a-.55)/.45+g.normal(0,.08),0,1); V.append(np.array(rgb(cols[0])[:3])*(1-mix)+np.array(rgb(cols[1])[:3])*mix)
    return C,np.array(H),np.array(V)*g.uniform(.78,1.2,(len(V),1))
def carnival(night):
    lights(night,1.15); top(seamless(night,'#faf7fb','#231436')); O=[]; g=np.random.default_rng(7); zc=.150
    N,M=1100,560; x=np.linspace(-.118,.118,N); z=np.linspace(-.075,.075,M); X,Z=np.meshgrid(x,z); s=np.abs(X)/.118
    topl=.030+.030*np.sin(np.pi*np.clip(s,0,1)**.75)**1.2*1.0+.020*s**3-.012*np.exp(-(X/.012)**2); bot=-.058+.030*np.exp(-(X/.020)**2)*1.0-.006*np.sin(np.pi*s)+.075*s**3.2
    inside=(Z<topl)&(Z>bot)&(s<.985); ex=(np.abs(X)-.049)/.0275; ez=(Z-.004-.20*(np.abs(X)-.049))/.0128; eye=(np.abs(ex)**2.0+np.abs(ez+.22*(ex**2-.3)*1)**1.7)<1; keep=inside&~eye
    Yf=lambda X,Z:-.052*(1-(X/.125)**2)-.018*np.exp(-(X/.0125)**2)*np.exp(-((Z+.022)/.030)**2)-.0055*np.exp(-(((np.abs(X)-.050)/.034)**2+((Z-.026)/.012)**2)); Y=Yf(X,Z)
    idx=np.arange(N*M).reshape(M,N); kf=keep[:-1,:-1]&keep[1:,1:]&keep[1:,:-1]&keep[:-1,1:]; F=np.stack([idx[:-1,:-1],idx[:-1,1:],idx[1:,1:],idx[1:,:-1]],-1)[kf]; us,inv=np.unique(F,return_inverse=True); F=inv.reshape(F.shape); V=np.stack([X,Y,Z+zc],-1).reshape(-1,3)[us]
    vel=mat('lacquer',rgb('#3b1470'),.30,sheen=.3,coat=.55,coatr=.12); n,l,b=nodes(vel); tc=n.new('ShaderNodeTexCoord'); sx=n.new('ShaderNodeSeparateXYZ'); l.new(tc.outputs['Object'],sx.inputs[0])
    # harlequin lozenges: violet, emerald, wine, each leafed in gold at the seam
    XX,ZZ=V[:,0],V[:,2]-zc; p=(XX/.0205+ZZ/.0275); q=(XX/.0205-ZZ/.0275); i,j=np.floor(p),np.floor(q); seam=np.minimum(np.abs(p-np.round(p)),np.abs(q-np.round(q))); pal=np.array([rgb(c)[:3] for c in ('#4a1a8c','#0c6b46','#8c1238')]); C=pal[((i+2*j)%3).astype(int)]
    me=mesh('mask',V,F,vel); ca=me.data.color_attributes.new('c','FLOAT_COLOR','POINT'); ca.data.foreach_set('color',np.concatenate([C,(seam<.035)[:,None]],1).astype(np.float32).ravel()); at=n.new('ShaderNodeAttribute'); at.attribute_name='c'; mx=n.new('ShaderNodeMix'); mx.data_type='RGBA'; l.new(at.outputs['Alpha'],mx.inputs[0]); l.new(at.outputs['Color'],mx.inputs[6]); mx.inputs[7].default_value=rgb('#f0b93c'); l.new(mx.outputs[2],b.inputs['Base Color']); l.new(at.outputs['Alpha'],b.inputs['Metallic']); bump(vel,noise(vel,480,5),.10,.0005); sd=me.modifiers.new('t','SOLIDIFY'); sd.thickness=.0022; O.append(me)
    gold=mat('gold',rgb('#eeb63f'),.18,1.); P3=lambda a,b,o=.0012:(a,float(Yf(np.array(a),np.array(b)))-o,b+zc)
    def trim(pts,r=.0013,cyc=False):
        p=np.array(pts); tube('trim',[P3(*q) for q in p],r,gold,cyc); d=np.r_[0,np.cumsum(np.hypot(*np.diff(p,axis=0).T))]; m=int(d[-1]/.0036); t=np.linspace(0,d[-1],m); return np.stack([np.interp(t,d,p[:,0]),np.interp(t,d,p[:,1])],1)
    sx_=np.linspace(-.1160,.1160,240); f1=lambda a:np.interp(a,x,topl[0]); f2=lambda a:np.interp(a,x,bot[0]); B=[trim([(a,f1(a)) for a in sx_]),trim([(a,f2(a)) for a in sx_])]; E=[]
    for sgn in (-1,1):
        th=np.linspace(0,2*np.pi,140,endpoint=False); e=np.sign(np.cos(th))*np.abs(np.cos(th)); h=np.sign(np.sin(th))*np.abs(1-np.abs(e)**2)**(1/1.7); xs=sgn*(.049+.0275*e); zs=.004+.20*(.0275*e)+.0128*(h-.22*(e**2-.3)); E.append(trim(list(zip(xs,zs)),.0012,True)); cx,cz=sgn*.049,.004; o=np.stack([cx+(E[-1][:,0]-cx)*1.13,cz+(E[-1][:,1]-cz)*1.32],1); B.append(o)
        for (px,pz,sc,dr) in ((.094,.036,.0135,1),(.020,.030,.0095,-1),(.074,-.036,.0125,1),(.031,-.040,.0085,-1)):
            t=np.linspace(.0,1,46); r=sc*(1-t)**.85; a=dr*t*4.2*np.pi+(.6 if dr>0 else 2.4); tube('swirl',[P3(sgn*(px+rr*np.cos(aa)),pz+rr*np.sin(aa),.0014) for rr,aa in zip(r,a)],.00095,gold,taper=((0,.5,1),(.5,1,1.3)))
    dia=mat('stone',(1,1,1,1),.0,trans=1.,ior=2.2); st=ball('stone',.0011,dia,seg=10); [setattr(q,'use_smooth',False) for q in st.data.polygons]; Q=[P3(a,b,.0021) for c in B for a,b in c if abs(a)<.116]; scatter([st],Q,name='stones',S=np.random.default_rng(1).uniform(.9,1.15,len(Q)))
    gm=mat('ruby',rgb('#d0103a'),.02,trans=.6,ior=1.76,coat=1,coatr=.01); e=ball('gem',.0088,gm,P3(0,.0165,.004),24); e.scale=(.82,.55,1.25); O.append(e); a=np.linspace(0,2*np.pi,40,endpoint=False); tube('bezel',[(.0080*np.cos(t),e.location.y+.0008,zc+.0165+.0118*np.sin(t)) for t in a],.0012,gold,True)
    pals=[('#5a12b8','#8d3ff0'),('#0a7a45','#25c274'),('#e09a08','#ffd24a'),('#a30d4a','#f0427f'),('#4b0ea0','#c26bff')]; HH,VV=[],[]
    for r_,(cnt,L0,yo,sp,W) in enumerate(((17,.205,.016,1.22,.040),(13,.150,.004,1.06,.032),(9,.092,-.008,.76,.022))):
        for i in range(cnt):
            u=(i/(cnt-1)*2-1); a=u*sp; px=u*.088; L=L0*(1-.16*u**2)*g.uniform(.95,1.05); C,H_,V_=feather((px,float(Yf(np.array(px),np.array(.04)))+.010+yo,zc+float(f1(px))-.010),(np.sin(a),.10,np.cos(a)),L,pals[(i+r_*2)%5],g,(0,1,0) if r_%2==0 else (0,-1,0),W,.20+.12*abs(u),620); HH.append(H_); VV.append(V_); q=tube('quill',C[::8],.0009,mat('quill',rgb('#efe2c8'),.4),taper=((0,1),(1,.2))); O.append(q)
    hm=hairmat('plume',None,.45,sheen=.4,trans=.35); hairs('plumes',np.concatenate(HH),.00030,hm,(1,.5),np.concatenate(VV))
    sk=lathe('stick',[(0,.0),(.047,0),(.049,.002),(.046,.006),(.020,.0095),(.0085,.016),(.0050,.024),(.0066,.030),(.0044,.036),(.0036,.07),(.0036,.100),(0,.101)],gold,96,2); sk.location=(0,-.030,0); O.append(sk)
    # satin ribbons fall from the temples, beads and confetti lie around
    for sgn in (-1,1):
        for k,(c,dx) in enumerate((('#7b2fd0',.0),('#e3a21a',.012))): t=np.linspace(0,1,70); y0=float(Yf(np.array(.112),np.array(.03)))+.004; ribbonstrip('fall',np.stack([sgn*(.112+dx*.3+.030*t+.010*np.sin(t*9+k*2)),y0+.012*np.sin(t*7+k)+.02*k,zc+.030-(.172+.0*k)*t],1),.0125,satin('r%d%d'%(sgn,k),c),(1,.5*sgn,0))
    for k,(x0,y0,ax,ay,c) in enumerate(((-.27,-.03,.085,.032,'#eeb63f'),(-.20,-.075,.075,.026,'#6a22c4'),(.20,-.06,.080,.030,'#0e9a5c'),(-.70,.02,.10,.035,'#c3174f'),(-1.05,-.05,.09,.03,'#eeb63f'))):
        m=mat('bead%d'%k,rgb(c),.12,.75 if c!='#eeb63f' else 1.,coat=1,coatr=.03); a=np.linspace(0,2*np.pi,96,endpoint=False); r=1+.13*np.sin(3*a+k)+.07*np.sin(5*a+2*k); P=np.stack([x0+ax*r*np.cos(a),y0+ay*r*np.sin(a),0*a+.0034],1); P=np.concatenate([P,P[:1]]); d=np.r_[0,np.cumsum(np.linalg.norm(np.diff(P,axis=0),axis=1))]; t=np.arange(0,d[-1],.0064); scatter([ball('b',.0033,m,seg=28)],np.stack([np.interp(t,d,P[:,i]) for i in range(3)],1),name='beads%d'%k)
    F=[mat('f%d'%i,rgb(c),.3,.6) for i,c in enumerate(('#e6ab2c','#6a22c4','#0e9a5c','#d0225e'))]; confetti(F,1000,clear=((0,-.03,.052),),r=.0038)
    for k,(x_,y_,rz,c) in enumerate(((-.47,-.10,.1,'#e3a21a'),(.36,-.10,.1,'#7b2fd0'),(-1.3,-.08,.1,'#0e9a5c'))): streamer(satin('s%d'%k,c),(x_,y_,0),rz,.18,seed=k,r=.012)
    bpy.context.view_layer.update(); P=corners(O); c=camera(9,17,(0,0,.15),2.2,dof=0,fstop=10); fit(c,P,top=.232,bottom=.875); return dict(expo=.15 if not night else 1.0,bounces=8)
SC={'new-year':new_year,'hearts':hearts,'mothers-day':mothers_day,'party':party,'may-1':may_1,'epiphany':epiphany,'carnival':carnival}
if __name__=='__main__':
    for a in sys.argv[sys.argv.index('--')+1:]: k,m=a.rsplit('_',1); reset(); t=time.time(); d=SC[k](m=='N'); print('ready',a,round(time.time()-t),'s',flush=True); flames(a); shoot(a,**d)
