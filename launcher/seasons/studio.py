"""The studio every scene of Home is photographed in: camera, light, materials, props. Run by Blender 4.5."""
import bpy,math,os,random,sys,time
import numpy as np
from mathutils import Vector,Matrix,Euler
from bpy_extras.object_utils import world_to_camera_view
ROOT=os.environ.get('STUDIO') or os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../work/studio')); A=os.path.join(ROOT,'assets'); OUT=os.path.join(ROOT,'out')
W,H=1920,704; CX=1330/1920
def rgb(h,k=1):
    h=h.lstrip('#'); c=[int(h[i:i+2],16)/255 for i in (0,2,4)]; return tuple(k*(x/12.92 if x<=.04045 else ((x+.055)/1.055)**2.4) for x in c)+(1,)
def reset(seed=1):
    bpy.ops.wm.read_factory_settings(use_empty=True); random.seed(seed); np.random.seed(seed); return bpy.context.scene
def link(o,parent=None):
    bpy.context.scene.collection.objects.link(o)
    if parent: o.parent=parent
    return o
# ---- light
def sky(hdr,k=1.,turn=0.,tint=None,sat=1.):
    w=bpy.data.worlds.new('sky'); bpy.context.scene.world=w; w.use_nodes=True; n,l=w.node_tree.nodes,w.node_tree.links; n.clear()
    o,b,e,m,t,hs=[n.new('ShaderNode'+x) for x in ('OutputWorld','Background','TexEnvironment','Mapping','TexCoord','HueSaturation')]
    e.image=bpy.data.images.load(f'{A}/hdris/{hdr}.hdr'); m.inputs['Rotation'].default_value[2]=math.radians(turn); b.inputs[1].default_value=k; hs.inputs['Saturation'].default_value=sat
    l.new(t.outputs['Generated'],m.inputs[0]); l.new(m.outputs[0],e.inputs[0]); l.new(e.outputs[0],hs.inputs['Color']); src=hs.outputs[0]
    if tint: x=n.new('ShaderNodeMix'); x.data_type='RGBA'; x.blend_type='MULTIPLY'; x.inputs[0].default_value=1; l.new(src,x.inputs[6]); x.inputs[7].default_value=tuple(tint)+(1,); src=x.outputs[2]
    l.new(src,b.inputs[0]); l.new(b.outputs[0],o.inputs[0])
def lamp(kind,loc,at,power,col=(1,1,1),size=1.,name='lamp'):
    d=bpy.data.lights.new(name,kind); d.energy=power; d.color=col[:3]
    if kind=='AREA': d.shape='DISK'; d.size=size
    elif kind=='SUN': d.angle=math.radians(size)
    else: d.shadow_soft_size=size
    o=link(bpy.data.objects.new(name,d)); o.location=loc; o.rotation_euler=(Vector(at)-Vector(loc)).to_track_quat('-Z','Y').to_euler(); return o
# ---- materials
def mat(name,col=(.8,.8,.8,1),rough=.5,metal=0.,sss=0.,sssr=(1,.4,.2),scale=.01,coat=0.,coatr=.05,trans=0.,ior=1.5,sheen=0.,emit=None,ek=0.,spec=.5,alpha=1.):
    m=bpy.data.materials.new(name); m.use_nodes=True; b=m.node_tree.nodes['Principled BSDF']; i=b.inputs
    for k,v in {'Base Color':col,'Roughness':rough,'Metallic':metal,'Subsurface Weight':sss,'Subsurface Radius':sssr,'Subsurface Scale':scale,'Coat Weight':coat,'Coat Roughness':coatr,'Transmission Weight':trans,'IOR':ior,'Sheen Weight':sheen,'Specular IOR Level':spec,'Alpha':alpha}.items(): i[k].default_value=v
    if emit: i['Emission Color'].default_value=emit; i['Emission Strength'].default_value=ek
    return m
def nodes(m): return m.node_tree.nodes,m.node_tree.links,m.node_tree.nodes['Principled BSDF']
def noise(m,scale=5,detail=6,rough=.55,stretch=None,coord='Object',dist=0.):
    n,l,_=nodes(m); t=n.new('ShaderNodeTexNoise'); t.inputs['Scale'].default_value=scale; t.inputs['Detail'].default_value=detail; t.inputs['Roughness'].default_value=rough; t.inputs['Distortion'].default_value=dist
    c=n.new('ShaderNodeTexCoord'); mp=n.new('ShaderNodeMapping'); mp.inputs['Scale'].default_value=stretch or (1,1,1); l.new(c.outputs[coord],mp.inputs[0]); l.new(mp.outputs[0],t.inputs[0]); return t.outputs['Fac']
def ramp(m,src,stops,to='Base Color'):
    n,l,b=nodes(m); r=n.new('ShaderNodeValToRGB'); e=r.color_ramp.elements
    while len(e)<len(stops): e.new(.5)
    for x,(p,c) in zip(e,stops): x.position=p; x.color=c if len(c)==4 else tuple(c)+(1,)
    l.new(src,r.inputs[0])
    if to: l.new(r.outputs[0],b.inputs[to])
    return r.outputs[0]
def bump(m,src,k=.3,dist=.002):
    n,l,b=nodes(m); x=n.new('ShaderNodeBump'); x.inputs['Strength'].default_value=k; x.inputs['Distance'].default_value=dist; l.new(src,x.inputs['Height'])
    if b.inputs['Normal'].links: l.new(b.inputs['Normal'].links[0].from_socket,x.inputs['Normal'])
    l.new(x.outputs[0],b.inputs['Normal'])
def fade(m,near,far,axis=1,nx=None):
    """The ground melts away towards the back, so no edge is ever seen."""
    n,l,_=nodes(m); out=[x for x in n if x.type=='OUTPUT_MATERIAL'][0]; s=out.inputs[0].links[0].from_socket; g=n.new('ShaderNodeNewGeometry'); sp=n.new('ShaderNodeSeparateXYZ'); l.new(g.outputs['Position'],sp.inputs[0])
    r=n.new('ShaderNodeMapRange'); r.interpolation_type='SMOOTHERSTEP'; r.inputs[1].default_value=near; r.inputs[2].default_value=far; r.inputs[3].default_value=0; r.inputs[4].default_value=1; l.new(sp.outputs[axis],r.inputs[0])
    t=n.new('ShaderNodeBsdfTransparent'); x=n.new('ShaderNodeMixShader'); l.new(r.outputs[0],x.inputs[0]); l.new(s,x.inputs[1]); l.new(t.outputs[0],x.inputs[2]); l.new(x.outputs[0],out.inputs[0])
def surface(m):
    """The node that shades a material, whether Principled or a library group: (node, colour input)."""
    for x in m.node_tree.nodes:
        if x.type=='BSDF_PRINCIPLED': return x,x.inputs['Base Color']
    for x in m.node_tree.nodes:
        if x.type=='GROUP' and 'Diffuse' in x.inputs: return x,x.inputs['Diffuse']
def lighten(m,to,k=.5,rough=None,sat=1.,val=1.):
    n,l=m.node_tree.nodes,m.node_tree.links; b,i=surface(m); s=i.links[0].from_socket; h=n.new('ShaderNodeHueSaturation'); h.inputs['Saturation'].default_value=sat; h.inputs['Value'].default_value=val; x=n.new('ShaderNodeMix'); x.data_type='RGBA'; x.inputs[0].default_value=k; x.inputs[7].default_value=rgb(to); l.new(s,h.inputs['Color']); l.new(h.outputs[0],x.inputs[6]); l.new(x.outputs[2],i)
    if rough is not None:
        for q in list(b.inputs['Roughness' if b.type!='GROUP' else 'Rough'].links): l.remove(q)
        r=b.inputs['Roughness' if b.type!='GROUP' else 'Rough']; r.default_value=rough if r.type=='VALUE' else (rough,)*3+(1,)
    if b.type!='GROUP': b.inputs['Specular IOR Level'].default_value=.3
    return m
# ---- shapes
def smooth(o,sub=0,bevel=0.):
    for p in o.data.polygons: p.use_smooth=True
    if bevel: b=o.modifiers.new('b','BEVEL'); b.width=bevel; b.segments=4
    if sub: s=o.modifiers.new('s','SUBSURF'); s.levels=s.render_levels=sub
    return o
def mesh(name,v,f,m=None,sub=0,uv=None):
    d=bpy.data.meshes.new(name); d.from_pydata([tuple(map(float,x)) for x in v],[],[tuple(map(int,x)) for x in f]); d.update(); o=link(bpy.data.objects.new(name,d))
    if m: d.materials.append(m)
    if uv is not None:
        u=d.uv_layers.new(); li=np.array([x.vertex_index for x in d.loops]); u.data.foreach_set('uv',np.asarray(uv,np.float32)[li].ravel())
    return smooth(o,sub)
def sheet(name,X,Y,Z,m=None,sub=0,wrap=False):
    n,k=X.shape; i=np.arange(n*k).reshape(n,k); j=np.concatenate([i,i[:,:1]],1) if wrap else i; f=np.stack([j[:-1,:-1],j[:-1,1:],j[1:,1:],j[1:,:-1]],-1).reshape(-1,4)
    g=np.stack(np.meshgrid(np.linspace(0,1,k),np.linspace(0,1,n)),-1).reshape(-1,2); return mesh(name,np.stack([X,Y,Z],-1).reshape(-1,3),f,m,sub,g)
def lathe(name,prof,m=None,seg=128,sub=1):
    p=np.array(prof,float); a=np.linspace(0,2*np.pi,seg,endpoint=False); return sheet(name,p[:,:1]*np.cos(a),p[:,:1]*np.sin(a),np.repeat(p[:,1:],seg,1),m,sub,True)
def tube(name,pts,r,m=None,cyclic=False,taper=None,kind='NURBS',res=12):
    c=bpy.data.curves.new(name,'CURVE'); c.dimensions='3D'; c.bevel_depth=r; c.bevel_resolution=5; c.resolution_u=res; c.use_fill_caps=True; s=c.splines.new(kind); s.points.add(len(pts)-1)
    for k,(q,p) in enumerate(zip(s.points,pts)): q.co=(*p,1); q.radius=1 if taper is None else float(np.interp(k/(len(pts)-1),*taper))
    s.use_cyclic_u=cyclic; 
    if kind=='NURBS': s.order_u=4; s.use_endpoint_u=not cyclic
    if m: c.materials.append(m)
    return link(bpy.data.objects.new(name,c))
def ball(name,r,m=None,loc=(0,0,0),seg=64):
    import bmesh; b=bmesh.new(); bmesh.ops.create_uvsphere(b,u_segments=seg,v_segments=seg//2,radius=r); d=bpy.data.meshes.new(name); b.to_mesh(d); b.free(); o=link(bpy.data.objects.new(name,d)); o.location=loc
    if m: d.materials.append(m)
    return smooth(o)
def box(name,size,m=None,loc=(0,0,0),rz=0,bevel=.004):
    import bmesh; b=bmesh.new(); bmesh.ops.create_cube(b,size=1); bmesh.ops.scale(b,vec=size,verts=b.verts); d=bpy.data.meshes.new(name); b.to_mesh(d); b.free(); o=link(bpy.data.objects.new(name,d)); o.location=loc; o.rotation_euler[2]=rz
    if m: d.materials.append(m)
    return smooth(o,0,bevel)
def bake(o):
    """Freezes the modifiers into the mesh, so that copies are true instances."""
    bpy.context.view_layer.update(); e=o.evaluated_get(bpy.context.evaluated_depsgraph_get()); d=bpy.data.meshes.new_from_object(e,preserve_all_data_layers=True,depsgraph=bpy.context.evaluated_depsgraph_get()); o.modifiers.clear()
    if o.type=='MESH': o.data=d; return o
    q=link(bpy.data.objects.new(o.name,d)); q.matrix_world=o.matrix_world; bpy.data.objects.remove(o); return q
def copy(o,loc=None,rot=None,s=None,parent=None):
    c=link(o.copy(),parent)
    if loc is not None: c.location=loc
    if rot is not None: c.rotation_euler=rot
    if s is not None: c.scale=(s,)*3 if np.isscalar(s) else s
    return c
def scatter(srcs,P,R=None,S=None,I=None,name='scatter',seed=0,realize=False):
    """Copies of the given objects on points: P positions, R euler rotations, S scales, I which one. Geometry nodes: no memory cost."""
    g=np.random.default_rng(seed); P=np.asarray(P,np.float32).reshape(-1,3); n=len(P)
    R=np.stack([np.zeros(n),np.zeros(n),g.uniform(0,6.283,n)],1) if R is None else np.asarray(R); S=np.ones(n) if S is None else np.asarray(S); I=g.integers(0,len(srcs),n) if I is None else np.asarray(I)
    c=bpy.data.collections.new(name+'_src')
    for k,o in enumerate(srcs):
        for u in list(o.users_collection): u.objects.unlink(o)
        if o.type=='MESH' and o.modifiers and o.modifiers[0].type!='NODES': bake(o)
        q=o.copy(); q.name=f'{k:03d}_{name}'; q.location=(0,0,0); c.objects.link(q)
    d=bpy.data.meshes.new(name); d.from_pydata(P.tolist(),[],[]); o=link(bpy.data.objects.new(name,d))
    for k,ty,v in (('rot','FLOAT_VECTOR',R),('sc','FLOAT_VECTOR',S if S.ndim==2 else np.repeat(S[:,None],3,1)),('idx','INT',I)):
        at=d.attributes.new(k,ty,'POINT'); at.data.foreach_set('vector' if ty!='INT' else 'value',np.asarray(v,np.float32 if ty!='INT' else np.int32).ravel())
    ng=bpy.data.node_groups.new(name,'GeometryNodeTree'); ng.interface.new_socket('Geometry',in_out='INPUT',socket_type='NodeSocketGeometry'); ng.interface.new_socket('Geometry',in_out='OUTPUT',socket_type='NodeSocketGeometry'); N,L=ng.nodes,ng.links
    i,ou,iop,ci=[N.new(x) for x in ('NodeGroupInput','NodeGroupOutput','GeometryNodeInstanceOnPoints','GeometryNodeCollectionInfo')]; ci.inputs[0].default_value=c; ci.inputs['Separate Children'].default_value=True; ci.inputs['Reset Children'].default_value=False
    def attr(k,ty): x=N.new('GeometryNodeInputNamedAttribute'); x.data_type=ty; x.inputs[0].default_value=k; return x.outputs[0]
    e=N.new('FunctionNodeEulerToRotation'); L.new(attr('rot','FLOAT_VECTOR'),e.inputs[0]); L.new(i.outputs[0],iop.inputs['Points']); L.new(ci.outputs[0],iop.inputs['Instance']); iop.inputs['Pick Instance'].default_value=True; L.new(attr('idx','INT'),iop.inputs['Instance Index']); L.new(e.outputs[0],iop.inputs['Rotation']); L.new(attr('sc','FLOAT_VECTOR'),iop.inputs['Scale']); L.new(iop.outputs[0],ou.inputs[0])
    o.modifiers.new('GN','NODES').node_group=ng; return o
def hairs(name,P,r,m,taper=(1,.15),var=None):
    """Real strands: P (strands, points, 3), r root radius."""
    P=np.asarray(P,np.float32); n,k=P.shape[:2]; c=bpy.data.hair_curves.new(name); c.add_curves([k]*n); c.position_data.foreach_set('vector',P.ravel()); rr=(np.broadcast_to(np.asarray(r,np.float32).reshape(-1,1),(n,1))*np.linspace(taper[0],taper[1],k)[None]).astype(np.float32); a=c.attributes.get('radius') or c.attributes.new('radius','FLOAT','POINT'); a.data.foreach_set('value',rr.ravel())
    if var is not None: b=c.attributes.new('var','FLOAT_COLOR','POINT'); v=np.asarray(var,np.float32); v=np.repeat(v[:,None],k,1) if v.ndim==2 else v; b.data.foreach_set('color',np.concatenate([v,np.ones((n,k,1),np.float32)],2).ravel())
    c.materials.append(m); return link(bpy.data.objects.new(name,c))
def hairmat(name,col=None,rough=.35,sheen=.0,spec=.4,trans=0.):
    m=mat(name,rgb(col or '#ffffff'),rough,sheen=sheen,spec=spec); n,l,b=nodes(m)
    if col is None: a=n.new('ShaderNodeAttribute'); a.attribute_name='var'; l.new(a.outputs['Color'],b.inputs['Base Color'])
    if trans:
        o=[x for x in n if x.type=='OUTPUT_MATERIAL'][0]; q=n.new('ShaderNodeBsdfTranslucent'); x=n.new('ShaderNodeMixShader'); x.inputs[0].default_value=trans; l.new(b.outputs[0],x.inputs[1]); l.new(q.outputs[0],x.inputs[2]); l.new(x.outputs[0],o.inputs[0]); q.inputs[0].default_value=rgb(col or '#ffffff')
        if col is None: l.new(a.outputs['Color'],q.inputs[0])
    return m
def weld(o):
    import bmesh; b=bmesh.new(); b.from_mesh(o.data); bmesh.ops.remove_doubles(b,verts=b.verts,dist=1e-5); bmesh.ops.recalc_face_normals(b,faces=b.faces); b.to_mesh(o.data); b.free(); [setattr(p,'use_smooth',True) for p in o.data.polygons]
def backdrop(night,y=1.4):
    """Home's own colour behind the set, seen only through glass."""
    m=bpy.data.materials.new('drop'); m.use_nodes=True; n,l=m.node_tree.nodes,m.node_tree.links; n.clear(); e,o=n.new('ShaderNodeEmission'),n.new('ShaderNodeOutputMaterial'); e.inputs[0].default_value=rgb('#0b0e14' if night else '#f1f4f9'); l.new(e.outputs[0],o.inputs[0]); q=mesh('drop',[(-6,y,-.6),(6,y,-.6),(6,y,3),(-6,y,3)],[(0,1,2,3)],m); q.visible_camera=q.visible_diffuse=q.visible_glossy=q.visible_shadow=False; return q
def only(lamp_,obs):
    """This lamp lights these things and nothing else."""
    c=bpy.data.collections.new('lit'); [c.objects.link(o) for o in obs]; lamp_.light_linking.receiver_collection=c
def hide(o): o.hide_render=True; o.hide_viewport=False; return o
def asset(n,*want):
    """A scanned model from the library: {name: object}, linked to the scene, its own transforms kept."""
    with bpy.data.libraries.load(f'{A}/{n}/{n}.blend',link=False) as (a,b): b.objects=[x for x in a.objects if not want or x in want]
    d={}
    for o in b.objects:
        if o and o.type in ('MESH','CURVE','EMPTY'): link(o); d[o.name]=o
    return d
def pbr(name,scale=1.,rough=None,disp=0.,coord='Object',hue=None):
    """A photographed surface of the library, laid flat at its true size."""
    with bpy.data.libraries.load(f'{A}/{name}/{name}.blend',link=False) as (a,b): b.materials=a.materials
    m=[x for x in b.materials if x][0]; n,l=m.node_tree.nodes,m.node_tree.links; c=n.new('ShaderNodeTexCoord'); p=n.new('ShaderNodeMapping'); p.inputs['Scale'].default_value=(scale,)*3; l.new(c.outputs[coord],p.inputs[0])
    for t in [x for x in n if x.type=='TEX_IMAGE']: l.new(p.outputs[0],t.inputs[0])
    for x in [x for x in n if x.type=='DISPLACEMENT']: x.inputs['Scale'].default_value=disp
    return m
# ---- camera and shutter
def camera(pitch=8,fov=24,aim=(0,0,0),dist=3.,yaw=0,dof=None,fstop=4.):
    c=bpy.data.cameras.new('cam'); o=link(bpy.data.objects.new('cam',c)); bpy.context.scene.camera=o; c.angle=math.radians(fov); c.clip_start=.01; c.clip_end=2000
    o.rotation_euler=(math.radians(90-pitch),0,math.radians(yaw)); f=o.rotation_euler.to_matrix()@Vector((0,0,-1)); o.location=Vector(aim)-f*dist
    if dof is not None: c.dof.use_dof=True; c.dof.focus_distance=dist+dof; c.dof.aperture_fstop=fstop
    return o
def corners(obs):
    bpy.context.view_layer.update(); dg=bpy.context.evaluated_depsgraph_get(); P=[]
    for o in obs:
        e=o.evaluated_get(dg); m=e.to_mesh(); v=np.empty(len(m.vertices)*3,np.float32); m.vertices.foreach_get('co',v); e.to_mesh_clear(); M=np.array(e.matrix_world); v=v.reshape(-1,3)@M[:3,:3].T+M[:3,3]
        for d in np.random.default_rng(0).normal(size=(40,3)): P.append(v[np.argmax(v@d)])
        for k in range(3): P+=[v[v[:,k].argmin()],v[v[:,k].argmax()]]
    return P
def fit(cam,P,top=.228,bottom=.885,cx=CX):
    """Moves the camera until the subject sits exactly between the round buttons and the app icons, on the right."""
    s=bpy.context.scene; s.render.resolution_x,s.render.resolution_y=W,H; f=cam.rotation_euler.to_matrix()@Vector((0,0,-1)); foc=cam.data.dof.focus_distance if cam.data.dof.use_dof else 0
    for _ in range(25):
        bpy.context.view_layer.update(); q=[world_to_camera_view(s,cam,Vector(p)) for p in P]; v=[x.y for x in q]; u=[x.x for x in q]; h=max(v)-min(v); d=sum(x.z for x in q)/len(q); mv=d*(1-h/(bottom-top))*.8; cam.location+=f*mv; foc-=mv
        cam.data.shift_y+=((max(v)+min(v))/2-(1-(top+bottom)/2))*H/W; cam.data.shift_x+=(max(u)+min(u))/2-cx
    if foc: cam.data.dof.focus_distance=foc
def shoot(name,spp=256,scale=1.,look='AgX - Medium High Contrast',expo=0.,bounces=10,thr=.01,glass=True,view='Khronos PBR Neutral'):
    s=bpy.context.scene; r=s.render; r.engine='CYCLES'; c=s.cycles; scale=float(os.environ.get('SCALE',scale)); spp=int(os.environ.get('SPP',spp))
    p=bpy.context.preferences.addons['cycles'].preferences if 'cycles' in bpy.context.preferences.addons else None; dev='CPU'
    if p and not os.environ.get('CPU'):
        for k in ((os.environ.get('GPU'),) if os.environ.get('GPU') in ('OPTIX','CUDA') else ('CUDA',)):
            try:
                p.compute_device_type=k; p.refresh_devices(); g=[d for d in p.devices if d.type==k]
                if g:
                    for d in p.devices: d.use=d.type==k
                    c.device='GPU'; dev=k; break
            except TypeError: pass
    r.resolution_x,r.resolution_y=W,H; r.resolution_percentage=int(scale*100); r.film_transparent=True; c.samples=spp; c.use_adaptive_sampling=True; c.adaptive_threshold=thr; c.use_denoising=True; c.denoiser='OPENIMAGEDENOISE'; c.denoising_input_passes='RGB_ALBEDO_NORMAL'; c.denoising_prefilter='ACCURATE'
    c.max_bounces=bounces; c.transparent_max_bounces=32; c.transmission_bounces=bounces; c.sample_clamp_indirect=8; c.film_transparent_glass=glass; c.film_transparent_roughness=.1; c.use_light_tree=True
    s.view_settings.view_transform=view; s.view_settings.look=look if view=='AgX' else 'None'; s.view_settings.exposure=expo; r.image_settings.file_format='PNG'; r.image_settings.color_mode='RGBA'; r.image_settings.color_depth='16'
    if os.environ.get('CROP'): r.use_border=r.use_crop_to_border=True; r.border_min_x,r.border_max_x,r.border_min_y,r.border_max_y=map(float,os.environ['CROP'].split(',')); name+='_crop'
    os.makedirs(OUT,exist_ok=True); r.filepath=f'{os.environ.get("OUTDIR",OUT)}/{name}.png'; t=time.time(); bpy.ops.render.render(write_still=True); print('done',name,dev,round(time.time()-t),'s',flush=True)
