"""What falls and flies over the scenes: each thing turned once round in 16 pictures, lit like the scenes. One strip per kind."""
import sys,os; sys.path.insert(0,os.path.dirname(os.path.abspath(__file__)))
from table import *
N=16
def strip(name,objs,tile=96,r=1.18,spin=None,sun=2.6,k=.75):
    """objs: made to fit a circle of radius 1; each gets one row."""
    s=bpy.context.scene; sky('blue_photo_studio',k,120,sat=.3); lamp('SUN',(-3,-5,5),(0,0,0),sun,(1,.96,.9),12); lamp('SUN',(4,2,3),(0,0,0),sun*.5,(.9,.95,1),20); g=np.random.default_rng(4)
    for j,o in enumerate(objs):
        ax=Vector(g.normal(0,1,3)); ax.normalize(); base=Euler(g.uniform(0,6.3,3)).to_matrix().to_4x4()
        for i in range(N):
            q=copy(o) if o.type!='EMPTY' else o; M=spin(j,i/N) if spin else Matrix.Rotation(2*math.pi*i/N,4,ax)@base; q.matrix_world=Matrix.Translation(((i-(N-1)/2)*2*r,0,-j*2*r))@M; q.hide_render=False
        o.hide_render=True
    c=bpy.data.cameras.new('c'); c.type='ORTHO'; c.ortho_scale=N*2*r; co=link(bpy.data.objects.new('c',c)); co.location=(0,-20,-(len(objs)-1)*r); co.rotation_euler=(math.pi/2,0,0); s.camera=co; n=len(objs)
    import studio; W0,H0=studio.W,studio.H; studio.W,studio.H=N*tile,n*tile; os.environ.pop('SCALE',None); os.environ.pop('CROP',None); shoot('strip_'+name,spp=40,scale=1.); studio.W,studio.H=W0,H0
def fitted(o):
    o=bake(o) if o.modifiers else o; v=np.empty(len(o.data.vertices)*3,np.float32); o.data.vertices.foreach_get('co',v); v=v.reshape(-1,3); v-=(v.max(0)+v.min(0))/2; v/=np.linalg.norm(v,axis=1).max(); o.data.vertices.foreach_set('co',v.ravel()); o.data.update(); return o
def loose(m,cup,seed,w=.95,notch=0.):
    g=np.random.default_rng(seed); n,k=34,30; v=np.linspace(0,1,n)[:,None]; u=np.linspace(-1,1,k)[None]; hw=w*.62*np.sin(np.pi*(.07+.80*v**.9))**.75; X=(v-.5)*2*(1-notch*np.exp(-(u/.25)**2)*v**6)*np.ones_like(u); Y=hw*u; Z=cup*(.75*(v-.45)**2*2+.55*u**2*hw)+.05*np.sin(u*6+v*5+seed)*v; o=join('loose',[(X,Y,Z)],m,1,.012); return fitted(o)
def thin(m,k=.35):
    n,l,b=nodes(m); o=[x for x in n if x.type=='OUTPUT_MATERIAL'][0]; t=n.new('ShaderNodeBsdfTranslucent'); x=n.new('ShaderNodeMixShader'); x.inputs[0].default_value=k; src=b.inputs['Base Color'].links
    if src: l.new(src[0].from_socket,t.inputs[0])
    else: t.inputs[0].default_value=b.inputs['Base Color'].default_value
    l.new(b.outputs[0],x.inputs[1]); l.new(t.outputs[0],x.inputs[2]); l.new(x.outputs[0],o.inputs[0]); return m
def petals_(): return [loose(thin(petalmat('p%d'%i,a,b,c,.2,.6,.2,.05)),.5+.15*i,i,.95,.16) for i,(a,b,c) in enumerate((('#ee8fb1','#fbd3e1','#fff2f6'),('#e06a96','#f7b9cf','#fde3ec'),('#f3a9c3','#fff0f5','#ffffff')))]
def roses_(): return [loose(petalmat('r%d'%i,a,b,c,.2,.5,.4,.05),.6+.2*i,i+5,1.25,.05) for i,(a,b,c) in enumerate((('#5a0010','#b30a1c','#d42a3c'),('#3d0008','#8e0714','#b31526'),('#7a0a1c','#cf2438','#e85a68')))]
def leaves_():
    O=[]
    for i,(a,b,kind) in enumerate((('#8c2408','#d9561a','maple'),('#a9621c','#eda22c','beech'),('#6b2a10','#b8471a','oak'),('#b07a1c','#f2c648','beech'))):
        th=np.linspace(-np.pi,np.pi,420,endpoint=False); t=np.abs(th)
        if kind=='maple': R=.36+.64*np.maximum.reduce([np.exp(-((t-c)/w)**2)*h for c,w,h in ((0,.22,1.),(.82,.20,.86),(1.62,.20,.60))])*(1+.10*np.abs(np.sin(th*13)))
        elif kind=='oak': X0=np.cos(t); R=.92/np.sqrt(np.cos(th)**2+(np.sin(th)/.46)**2)*(1+.16*np.cos(th*14)*np.sin(t)**.5)
        else: R=.96/np.sqrt(np.cos(th)**2+(np.sin(th)/.50)**2)*(1+.022*np.abs(np.sin(th*24)))*(1+.10*np.cos(th)**9)
        v=np.linspace(.0,1,26)[:,None]; X=v*R*np.cos(th); Y=v*R*np.sin(th); vein=np.exp(-(Y/.022)**2); an=np.arctan2(Y,X+.45)
        for q in (-.95,-.62,-.32,.32,.62,.95): vein=np.maximum(vein,np.exp(-((an-q)*np.hypot(X+.45,Y)/.020)**2)*.7*(X>-.45))
        Z=.16*X**2+.24*Y**2-.030*vein+.05*np.sin(X*5+i)*np.sin(Y*6); m=thin(mat('lf%d'%i,rgb(b),.55),.40); o=sheet('leaf',X,Y,Z,m,0,True); nz=.5+.25*np.sin(X*7+i)+.25*np.sin(Y*9+X*4); C=(np.array(rgb(a)[:3])*(1-nz[...,None])+np.array(rgb(b)[:3])*nz[...,None])*(1-.0*vein[...,None])+vein[...,None]*np.array(rgb('#f6d58a')[:3])*.35; c=o.data.color_attributes.new('c','FLOAT_COLOR','POINT'); c.data.foreach_set('color',np.concatenate([C,np.ones(C.shape[:2]+(1,))],-1).astype(np.float32).ravel()); n,l,bb=nodes(m); at=n.new('ShaderNodeAttribute'); at.attribute_name='c'; l.new(at.outputs['Color'],bb.inputs['Base Color']); [l.new(at.outputs['Color'],x.inputs[0]) for x in n if x.type=='BSDF_TRANSLUCENT']; st=bake(tube('st',[(-.80 if kind!='maple' else -.34,0,.08),(-1.1,.03,.13),(-1.32,.10,.12)],.022,mat('stem%d'%i,rgb('#7a4a20'),.6))); bpy.ops.object.select_all(action='DESELECT'); st.select_set(True); o.select_set(True); bpy.context.view_layer.objects.active=o; bpy.ops.object.join(); O.append(fitted(o))
    return O
def confetti_(cols):
    O=[]
    for i,c in enumerate(cols):
        m=mat('foil%d'%i,rgb(c),.24,.85); 
        if i%3==2: v=np.linspace(0,1,60)[:,None]; u=np.linspace(-.13,.13,5)[None]; a=v*2*np.pi*1.6; o=sheet('curl',(v-.5)*2+0*u,np.sin(a)*.26+u*np.cos(a*.5),np.cos(a)*.26+u*np.sin(a*.5),m)
        elif i%3==1: a=np.linspace(0,2*np.pi,48,endpoint=False)[None]; v=np.linspace(0.001,1,12)[:,None]; o=sheet('disc',v*np.cos(a),v*np.sin(a),.22*(v*np.cos(a))**2+0*a,m,0,True)
        else: x,y=np.meshgrid(np.linspace(-1,1,24),np.linspace(-.55,.55,10)); o=sheet('rect',x,y,.30*x**2+.08*x*y,m)
        s=o.modifiers.new('t','SOLIDIFY'); s.thickness=.02; O.append(fitted(o))
    return O
def flakes_():
    """Real snow comes down in clumps of broken stars, not in balls."""
    m=mat('flake',rgb('#ffffff'),.35,sss=.4,sssr=(.7,.85,1),scale=.1,emit=rgb('#dfeaff'),ek=.35); O=[]
    for i in range(3):
        g=np.random.default_rng(i+2); B=[]
        for _ in range((1,4,7)[i]):
            R_=np.array(Euler(g.uniform(0,6.3,3)).to_matrix()); p=g.normal(0,.34,3)*(i>0); s=1. if i==0 else g.uniform(.45,.75)
            for a in range(6):
                t=a*np.pi/3; d=np.array([np.cos(t),np.sin(t),0]); e=np.array([-np.sin(t),np.cos(t),0]); L=[((0,0,0),d)]+[(d*q,d*q+(d*.5+e*z*.86)*w) for q,w in ((.38,.30),(.62,.26),(.82,.14)) for z in (-1,1)]
                for x,y in L: B.append((R_@np.array(x)*s+p,R_@np.array(y)*s+p))
        c=bpy.data.curves.new('fl','CURVE'); c.dimensions='3D'; c.bevel_depth=.045; c.bevel_resolution=2; c.materials.append(m)
        for x,y in B: q=c.splines.new('POLY'); q.points.add(1); q.points[0].co=(*x,1); q.points[1].co=(*y,1); q.points[1].radius=.55
        O.append(fitted(bake(link(bpy.data.objects.new('fl',c)))))
    return O
def wings(kind):
    """Rows of a wing beat: butterflies seen a little from above, and a bat."""
    O=[]
    cols=(('#f59a1c','#2a160c'),('#5fb4ee','#13243f'),('#fbf3dc','#5a4a3a')) if kind=='butterfly' else (('#17131b','#0b090d'),)
    for i,(a,b) in enumerate(cols):
        e=link(bpy.data.objects.new('fly',None)); W_=[]
        for s in (-1,1):
            if kind=='butterfly':
                parts=[]
                for pts in ([(0,.05),(.28,.50),(.72,.86),(.98,.78),(.94,.42),(.72,.12),(.30,-.02)],[(0,.0),(.42,-.02),(.74,-.22),(.70,-.62),(.42,-.80),(.18,-.58),(.04,-.18)]): 
                    P=np.array(pts+[pts[0]]); t=np.linspace(0,len(P)-1,140); X=np.interp(t,range(len(P)),P[:,0]); Y=np.interp(t,range(len(P)),P[:,1]); ker=np.hanning(23); ker/=ker.sum(); X=np.convolve(np.r_[X[-12:-1],X,X[1:12]],ker,'valid')[:140]; Y=np.convolve(np.r_[Y[-12:-1],Y,Y[1:12]],ker,'valid')[:140]; c=np.array([X.mean()*.55,Y.mean()*.6]); v=np.linspace(0,1,24)[:,None]; parts.append((c[0]+v*(X-c[0]),c[1]+v*(Y-c[1])))
                m=thin(mat('w%d%d'%(i,s),(1,1,1,1),.5,sheen=.4),.35); V=[]
                for x,y in parts:
                    v=np.linspace(0,1,24)[:,None]*np.ones_like(x); edge=np.clip((v-.80)/.07,0,1); dots=(np.sin(np.linspace(0,1,140)*2*np.pi*13)>.75)[None]*(np.abs(v-.91)<.035); ang=np.arctan2(y,x+.02); vein=(np.abs(np.sin(ang*9))<.10)*.55; C=np.array(rgb(a)[:3])[None,None]*(1-.35*(1-v[...,None])); mx=np.maximum(edge,vein)[...,None]; C=C*(1-mx)+np.array(rgb(b)[:3])*mx; C=np.where(dots[...,None],1.,C); o=sheet('wing',s*x,y,.05*np.sin(x*4)+0*x,m); q=o.data.color_attributes.new('c','FLOAT_COLOR','POINT'); q.data.foreach_set('color',np.concatenate([C,np.ones(C.shape[:2]+(1,))],-1).astype(np.float32).ravel()); V.append(o)
                n,l,bb=nodes(m); at=n.new('ShaderNodeAttribute'); at.attribute_name='c'; l.new(at.outputs['Color'],bb.inputs['Base Color']); [l.new(at.outputs['Color'],z.inputs[0]) for z in n if z.type=='BSDF_TRANSLUCENT']
            else:
                m=mat('bw%d'%s,rgb(a),.6,sheen=.3); T=[(.99,.30),(.76,.095),(.52,-.085),(.29,-.215)]; V=[]; top=np.array([(.05,.10),(.25,.24),(.46,.40),(.74,.42),(1.,.30)]); u=np.linspace(0,1,120); X=np.interp(u,np.linspace(0,1,5),top[:,0]); Y=np.interp(u,np.linspace(0,1,5),top[:,1]); lowx=.05+.95*u; seg=(1-u)*4; low=-.30+.62*u**1.5+.12*np.abs(np.sin(seg*np.pi))*(1-.3*u); v=np.linspace(0,1,14)[:,None]; o=sheet('wing',s*(X*(1-v)+lowx*v),Y*(1-v)+low*v,.05*np.sin(v*np.pi)+0*u,m); sd=o.modifiers.new('t','SOLIDIFY'); sd.thickness=.015; V.append(o)
                for tx,ty in T: V.append(tube('fin',[(s*.46,.40,.02),(s*(.46+tx)/2,(.44+ty)/2,.05),(s*tx,ty,.0)],.014,m))
            W_.append(V)
        bm=mat('body%d'%i,rgb(b),.7,sheen=.5); body=ball('body',.5,bm,(0,0,0),24); body.scale=((.075,.62,.075) if kind=='butterfly' else (.20,.44,.18)); H=[body]
        if kind=='bat': q=ball('h',.115,bm,(0,.26,.03),24); H+=[q]+[lathe('ear',[(.045,0),(.03,.06),(.0001,.13)],bm,16,0) for _ in (0,1)]; H[-1].location=(.06,.33,.03); H[-2].location=(-.06,.33,.03); H[-1].rotation_euler=H[-2].rotation_euler=(-1.4,0,0)
        else: H+=[tube('an',[(0,.28,0),(s*.08,.46,.06),(s*.17,.58,.09)],.008,bm) for s in (-1,1)]
        O.append((W_,H))
    s=bpy.context.scene; sky('blue_photo_studio',.75 if kind!='bat' else .35,120,sat=.3); lamp('SUN',(-3,-5,5),(0,0,0),2.6 if kind!='bat' else 1.2,(1,.96,.9),12); r=1.12; n=len(O)
    tilt=Matrix.Rotation(math.radians(38 if kind=='butterfly' else 78),4,'X')
    for j,(W_,H) in enumerate(O):
        for i in range(N):
            ph=2*math.pi*i/N; a=(.20+1.05*(.5+.5*math.cos(ph))) if kind=='butterfly' else (.12+.72*math.cos(ph)); B=Matrix.Translation(((i-(N-1)/2)*2*r,0,-j*2*r-(.10*math.cos(ph) if kind=='bat' else 0)))@tilt@Matrix.Scale(.94,4)
            for s_,V in zip((-1,1),W_):
                for o in V: q=copy(o); q.matrix_world=B@Matrix.Rotation(-s_*a,4,'Y')@o.matrix_basis
            for o in H: q=copy(o); q.matrix_world=B@o.matrix_basis
        for V in W_+[H]: [setattr(o,'hide_render',True) for o in V]
    c=bpy.data.cameras.new('c'); c.type='ORTHO'; c.ortho_scale=N*2*r; co=link(bpy.data.objects.new('c',c)); co.location=(0,-20,-(n-1)*r); co.rotation_euler=(math.pi/2,0,0); s.camera=co; import studio; tile=96; studio.W,studio.H=N*tile,n*tile; shoot('strip_'+kind,spp=40,scale=1.); studio.W,studio.H=1920,704
for a in sys.argv[sys.argv.index('--')+1:]:
    reset()
    if a=='petals': strip(a,petals_())
    if a=='roses': strip(a,roses_())
    if a=='leaves': strip(a,leaves_())
    if a=='confetti': strip(a,confetti_(('#f2c14e','#e2456f','#3f9fe8','#e9eef5','#3fbf74','#8b5bd6')))
    if a=='gold': strip(a,confetti_(('#e8b84a','#f3d99a','#d9dce4')))
    if a=='snow': strip(a,flakes_(),k=1.1)
    if a in ('butterfly','bat'): wings(a)
