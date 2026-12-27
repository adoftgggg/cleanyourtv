"""The day picture for Christmas: a tree built branch by branch and needle by needle in 3D, lit by a winter sun.

    python launcher/seasons/render_christmas.py        (needs numpy and opencv-python-headless; half a minute)
"""
import math
import pathlib

import cv2
import numpy as np

W,H=2400,1500            # the poster, four times what the screen shows of it
SUN=np.array([-.55,.62,.56]); SUN/=np.linalg.norm(SUN)
rng=np.random.default_rng(12)
def ss(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)

def radius(y): return .318*np.clip(1-y,0,1)**.93+.004
def proj(p,cx,base,h): return cx+p[...,0]*h, base-(p[...,1]*h)+p[...,2]*h*.20
def build(seed,dens=1.):
    r=np.random.default_rng(seed); segs=[]
    y=.075
    while y<.995:
        n=int((7+30*(1-y))*dens)
        for k in range(n):
            th=r.uniform(0,2*np.pi); tone=r.uniform(.68,1.12); L=radius(y)*r.uniform(.78,1.16)+.012; d=np.array([math.cos(th),0,math.sin(th)]); s=np.array([-d[2],0,d[0]])
            t=np.linspace(0,1,9)[:,None]; drop=.20+.16*(1-y)
            sp=np.array([0,y+r.uniform(-.008,.008),0])+d*L*t+np.array([0,1,0])*(-drop*L*t+.17*L*t**3)
            out=[(sp[i],sp[i+1],t[i,0],1.) for i in range(8)]
            for q in np.arange(.22,1.,.085):
                i=q*8; a=sp[int(i)]+(sp[min(8,int(i)+1)]-sp[int(i)])*(i%1); l=L*.40*(1.05-q)+.006
                for sd in (-1,1):
                    e=a+(d*.72+s*sd*.75)*l+np.array([0,-.16*l+r.uniform(-.004,.004),0]); m=(a+e)/2+np.array([0,.05*l,0])
                    out+= [(a,m,q,.9),(m,e,min(1,q+.12),1.)]
            for a,b,q,w in out: segs.append((*a,*b,q,tone,d[0],d[2]))
        y+=.0165+.006*(1-y)
    for k in range(60): a=np.array([0,.965+k*.0009,0]); segs.append((*a,*(a+np.array([0,.0012,0])),1,1,-.3,.6))
    return np.array(segs)
def needles(segs,seed,per=5):
    r=np.random.default_rng(seed); a=np.repeat(segs[:,:3],per,0); b=np.repeat(segs[:,3:6],per,0); q=np.repeat(segs[:,6],per); o=np.repeat(segs[:,8:10],per,0); tn=np.repeat(segs[:,7],per)
    n=len(a); u=r.uniform(0,1,(n,1)); p=a+(b-a)*u; dr=b-a; ln=np.linalg.norm(dr,axis=1,keepdims=True)+1e-6; dr/=ln
    j=r.normal(0,1,(n,3)); j-=dr*(j*dr).sum(1,keepdims=True); j/=np.linalg.norm(j,axis=1,keepdims=True)+1e-6
    v=dr*.62+j*.78; e=p+v*r.uniform(.011,.0205,(n,1))
    lit=np.clip(o[:,0]*SUN[0]+o[:,1]*SUN[2]+.35+.35*j[:,1],-.2,1.15); inner=ss(.1,1,q)
    return p,e,lit*tn,inner,r.uniform(0,1,n)
def paint(img,mask,x0,y0,x1,y1,c,th):
    f=16; A=np.stack([x0,y0],1); B=np.stack([x1,y1],1); A=np.round(A*f).astype(int); B=np.round(B*f).astype(int)
    for a,b,k,t in zip(A.tolist(),B.tolist(),c.tolist(),th.tolist()):
        cv2.line(img,a,b,k,t,cv2.LINE_AA,4); cv2.line(mask,a,b,255,t,cv2.LINE_AA,4)
def ball(img,x,y,r,col,mask=None,gold=False):
    R=int(r*1.15)+2; xi,yi=int(x),int(y); yy,xx=np.mgrid[-R:R+1,-R:R+1].astype(np.float32); d=np.hypot(xx+xi-x,yy+yi-y)/r
    a=np.clip((1-d)*r+.5,0,1); nx,ny=(xx+xi-x)/r,-(yy+yi-y)/r; nz=np.sqrt(np.clip(1-nx**2-ny**2,0,1)); col=np.array(col,np.float32)
    dif=np.clip(nx*SUN[0]+ny*SUN[1]+nz*SUN[2],0,1); fres=(1-nz)**3
    refl=np.where((ny>.05)[...,None],np.array([252,240,226.]),np.array([150,150,140.]))        # snow light above, the tree below
    c=col*(.26+.86*dif)[...,None]*(1-.45*fres)[...,None]+refl*(.10+.42*fres)[...,None]*(.75 if gold else .6)
    hs=np.exp(-(((nx+.40)/.17)**2+((ny-.44)/.13)**2)); win=np.exp(-(((nx-.34)/.30)**2+((ny+.52)/.10)**2))*.20
    c=c+255*(hs*.95+win)[...,None]
    h,w=img.shape[:2]
    if xi+R<1 or yi+R<1 or xi-R>=w-1 or yi-R>=h-1: return
    ys,xs=slice(max(0,yi-R),min(h,yi+R+1)),slice(max(0,xi-R),min(w,xi+R+1)); cy,cx=slice(ys.start-yi+R,ys.stop-yi+R),slice(xs.start-xi+R,xs.stop-xi+R)
    al=a[cy,cx,None]; img[ys,xs]=(img[ys,xs]*(1-al)+np.clip(c[cy,cx],0,255)*al).astype(np.uint8)
    if mask is not None: mask[ys,xs]=np.maximum(mask[ys,xs],(al[...,0]*255).astype(np.uint8))
def tree(cx,base,h,shape,per=12,deco=True,thick=2):
    img=np.zeros((*shape,3),np.uint8); img[:]=(40,58,30); m=np.zeros(shape,np.uint8); segs=build(3)
    p,e,lit,inn,rn=needles(segs,5,per); pass
    dark=np.array([16,28,12.]); mid=np.array([44,82,34.]); lightc=np.array([96,158,98.])
    s=np.clip((.10+.95*lit)*(.10+.90*inn**1.25)*(.72+.5*rn),0,1.12)[:,None]
    c=np.where(s<.5,dark+(mid-dark)*s*2,mid+(lightc-mid)*(s*2-1))
    # snow lies on the upper side of the outer twigs
    sn=(rn>.955)&(inn>.80); c[sn]=np.array([252,246,238.])*(.80+.2*np.clip(lit[sn],0,1))[:,None]
    x0,y0=proj(p,cx,base,h); x1,y1=proj(e,cx,base,h); y0[sn]-=2; y1[sn]=y0[sn]-1+(y1[sn]-y0[sn])*.3
    th=np.where(sn,thick*3,thick)
    z=(p[:,2]+.18*p[:,1]*0)
    items=[]; r=np.random.default_rng(21); cols=[((36,28,196),0),((60,170,226),1),((228,224,220),0),((40,30,140),0),((52,150,214),1)]
    # baubles, spaced out over the front
    got=[]
    if not deco: r=None
    for _ in range(6000 if deco else 0):
        y=r.uniform(.10,.86); a=r.uniform(-1.32,1.32); R=radius(y)*1.03; q=np.array([math.sin(a)*R,y-.27*radius(y)*.8,math.cos(a)*R]); X,Y=proj(q,cx,base,h); rad=h*(.0225-.008*y)
        if all(math.hypot(X-g[0],Y-g[1])>h*(.078-.03*y) for g in got): got.append((X,Y,rad,q[2])); 
        if len(got)>54: break
    for k,(X,Y,rad,zz) in enumerate(got): items.append((zz+.045,'b',X,Y,rad,cols[k%5]))
    # a string of gold beads winding up the tree
    N=900
    for k in range(N):
        s_=k/N; a=2*np.pi*7.2*s_**.8; y=.115+.82*s_; R=radius(y)*1.0; q=np.array([math.sin(a)*R,y-(.20*radius(y))-.010*abs(math.sin(a*6.5)),math.cos(a)*R])
        if deco and q[2]>-.02: X,Y=proj(q,cx,base,h); items.append((q[2]+.006,'g',X,Y,h*.0038,(88,186,238)))
    # little warm lamps
    for k in range(150 if deco else 0):
        y=r.uniform(.08,.95); a=r.uniform(-1.5,1.5); R=radius(y)*r.uniform(.9,1.02); q=np.array([math.sin(a)*R,y-.25*radius(y),math.cos(a)*R]); X,Y=proj(q,cx,base,h); items.append((q[2]+.01,'l',X,Y,h*.0036,(170,226,255)))
    items.sort(key=lambda t:t[0]); o=np.argsort(z); z=z[o]; x0,y0,x1,y1,c,th=[v[o] for v in (x0,y0,x1,y1,c,th)]
    cv2.rectangle(img,(int(cx-h*.018),int(base-h*.13)),(int(cx+h*.018),int(base+h*.012)),(48,66,92),-1); cv2.rectangle(m,(int(cx-h*.018),int(base-h*.13)),(int(cx+h*.018),int(base+h*.012)),255,-1)
    at=0
    for it in items+[(9,)]:
        to=np.searchsorted(z,it[0]); paint(img,m,x0[at:to],y0[at:to],x1[at:to],y1[at:to],c[at:to],th[at:to]); at=to
        if len(it)==1: break
        _,k,X,Y,rad,col=it
        if k=='b':
            sh=img.copy() if False else None
            cv2.circle(img,(int(X+rad*.25),int(Y+rad*.35)),int(rad*1.02),(22,38,18),-1,cv2.LINE_AA)
            cv2.rectangle(img,(int(X-rad*.2),int(Y-rad*1.22)),(int(X+rad*.2),int(Y-rad*.9)),(90,190,232),-1,cv2.LINE_AA); ball(img,X,Y,rad,col[0],m,col[1])
        elif k=='g': ball(img,X,Y,rad,col,m,True)
        else:
            ball(img,X,Y,rad,(200,238,255),m)
    return img,m,[(i[2],i[3]) for i in items if i[1]=='l']
def star(img,x,y,r):
    yy,xx=np.mgrid[0:img.shape[0],0:img.shape[1]].astype(np.float32); g=np.exp(-((xx-x)**2+(yy-y)**2)/(2*(r*1.5)**2))[...,None]*.55; img[:]=np.clip(img*(1-g)+np.array([170,232,255.])*g,0,255).astype(np.uint8)
    P=[(x+(r if i%2==0 else r*.43)*math.sin(i*math.pi/5),y-(r if i%2==0 else r*.43)*math.cos(i*math.pi/5)) for i in range(10)]
    for i in range(10):
        a,b=P[i],P[(i+1)%10]; mx=((a[0]+b[0])/2-x)/r,-((a[1]+b[1])/2-y)/r; k=.62+.55*max(0,mx[0]*-.6+mx[1]*.7)+(.16 if i%2 else 0)
        cv2.fillPoly(img,[np.round(np.array([a,b,(x,y)])*16).astype(int)],tuple(np.clip(np.array([92,196,246.])*k,0,255)),cv2.LINE_AA,4)
def quad(img,p,c0,c1,vert=True):
    """a face with a gradient from c0 (top or left) to c1"""
    p=np.array(p,np.float32); m=np.zeros(img.shape[:2],np.uint8); cv2.fillPoly(m,[np.round(p*16).astype(int)],255,cv2.LINE_AA,4); k=1 if vert else 0
    yy,xx=np.mgrid[0:img.shape[0],0:img.shape[1]]; t_=ss(p[:,k].min(),p[:,k].max(),(yy if vert else xx).astype(np.float32))[...,None]; a=m[...,None]/255.
    img[:]=np.clip(img*(1-a)+(np.array(c0)*(1-t_)+np.array(c1)*t_)*a,0,255).astype(np.uint8)
def gift(img,x,y,w,h,d,col,rib):
    """a box seen a little from above: front, right side, top, its ribbon and bow; y is the foot of the front"""
    c=np.array(col,float); b=np.array(rib,float); sx,sy=d*.62,d*.36
    n=img.shape; sh=np.zeros(n[:2],np.float32); cv2.fillPoly(sh,[np.int32([(x-w*.02,y+4),(x+w,y+5),(x+w+sx+w*.42,y-sy+12),(x+w*.5,y-sy)])],1.); sh=cv2.GaussianBlur(sh,(0,0),w*.055)[...,None]*.42; img[:]=(img*(1-sh)+np.array([128,98,84.])*sh).astype(np.uint8)
    F=[(x,y-h),(x+w,y-h),(x+w,y),(x,y)]; R=[(x+w,y-h),(x+w+sx,y-h-sy),(x+w+sx,y-sy),(x+w,y)]; T=[(x,y-h),(x+sx,y-h-sy),(x+w+sx,y-h-sy),(x+w,y-h)]
    quad(img,F,c*1.02,c*.72); quad(img,R,c*.60,c*.42); quad(img,T,c*1.28+18,c*1.1+8)
    q=w*.075
    quad(img,[(x+w/2-q,y-h),(x+w/2+q,y-h),(x+w/2+q,y),(x+w/2-q,y)],b*1.02,b*.76); quad(img,[(x,y-h/2-q),(x+w,y-h/2-q),(x+w,y-h/2+q),(x,y-h/2+q)],b*.99,b*.84)
    u=lambda s,v:(x+s*w+v*sx,y-h-v*sy)
    quad(img,[u(.5-.075,0),u(.5+.075,0),u(.5+.075,1),u(.5-.075,1)],b*1.15,b*1.04); quad(img,[u(0,.5-.1),u(1,.5-.1),u(1,.5+.1),u(0,.5+.1)],b*1.15,b*1.04)
    v=lambda yy_:(x+w+sx*.5,yy_); quad(img,[(x+w+sx*.42,y-h-sy*.42),(x+w+sx*.58,y-h-sy*.58),(x+w+sx*.58,y-sy*.58),(x+w+sx*.42,y-sy*.42)],b*.66,b*.5)
    cx,cy=u(.5,.5)
    for s in (-1,1):
        for k,(l,wd,sh_) in enumerate(((.36,.17,.72),(.30,.105,1.12),(.17,.05,.60))):
            cv2.ellipse(img,(int((cx+s*w*l*.52)*16),int((cy-w*(.12+.02*k))*16)),(int(w*l*.55*16),int(w*wd*.62*16)),s*-24,0,360,tuple(np.clip(b*sh_,0,255)),-1,cv2.LINE_AA,4)
    ball(img,cx,cy-w*.055,w*.062,b*.95)
def poster():
    img=np.zeros((H,W,3),np.float32); yy,xx=np.mgrid[0:H,0:W].astype(np.float32); hz=H*.70
    k=ss(0,hz,yy)[...,None]; img[:]=np.array([246,226,205.])*(1-k)+np.array([250,243,238.])*k
    g=np.exp(-(((xx-W*.30)/(W*.26))**2+((yy-H*.40)/(H*.34))**2))[...,None]; img=img*(1-.55*g)+np.array([232,246,255.])*.55*g
    r=np.random.default_rng(8)
    def wood(img,foot,hh,n,haze,amp,seed):
        r=np.random.default_rng(seed)
        kinds=[]
        for s in range(3):
            im,m,_=tree(int(hh*.42),int(hh*1.06),hh,(int(hh*1.2),int(hh*.84)),per=2,deco=False,thick=1); kinds.append((im if s%2 else im[:,::-1],m if s%2 else m[:,::-1]))
        u8=img
        for x in np.sort(r.uniform(-.02,1.02,n)): pass
        for x in r.permutation(np.linspace(-.02,1.02,n)+r.uniform(-.012,.012,n)):
            im,m=kinds[r.integers(3)]; s=r.uniform(.62,1.12); im=cv2.resize(im,None,fx=s*.86,fy=s,interpolation=cv2.INTER_AREA); m=cv2.resize(m,None,fx=s*.86,fy=s,interpolation=cv2.INTER_AREA)
            X=int(x*W-im.shape[1]/2); Y=int(foot+amp*math.sin(x*7+seed)-im.shape[0]*.90); ys,xs=slice(max(0,Y),min(H,Y+im.shape[0])),slice(max(0,X),min(W,X+im.shape[1]))
            if xs.stop<=xs.start: continue
            c=im[ys.start-Y:ys.stop-Y,xs.start-X:xs.stop-X].astype(np.float32); a=m[ys.start-Y:ys.stop-Y,xs.start-X:xs.stop-X,None]/255.; c=c*(1-haze)+np.array([244,228,212.])*haze
            u8[ys,xs]=u8[ys,xs]*(1-a)+c*a
    wood(img,H*.70,250,46,.80,14,1); m1=ss(H*.665,H*.70,yy+14*np.sin(xx/W*9))[...,None]*.6; img=img*(1-m1)+np.array([250,242,234.])*m1
    wood(img,H*.745,400,24,.58,18,4)
    # snow, in soft swells, blue where it turns from the sun
    sn=H*.735+20*np.sin(xx/W*6.2+.6)+9*np.sin(xx/W*15+2); a=ss(-5,7,yy-sn)[...,None]; n=cv2.GaussianBlur(r.normal(0,1,(H,W)).astype(np.float32),(0,0),42); n/=n.std(); n2=cv2.GaussianBlur(r.normal(0,1,(H,W)).astype(np.float32),(0,0),5); n2/=n2.std()
    sh=np.clip(.80+.055*n+.014*n2+.12*ss(0,H*.2,yy-sn),0,1)[...,None]; img=img*(1-a)+(np.array([255,251,247.])*sh+np.array([246,222,200.])*(1-sh)*.92)*a
    cx,base,h=1230,1300,1050
    s=np.zeros((H,W),np.float32); cv2.ellipse(s,(cx+230,base+38),(560,84),4,0,360,1.,-1); cv2.ellipse(s,(cx+10,base+42),(410,70),0,0,360,1.4,-1); s=np.clip(cv2.GaussianBlur(s,(0,0),38),0,1)[...,None]*.46; img=img*(1-s)+np.array([172,134,112.])*s
    t_,m,l=tree(cx,base,h,(H,W)); m=m[...,None]/255.; img=img*(1-m)+t_*m; img=np.clip(img,0,255).astype(np.uint8)
    for (x,y) in l:
        x,y=int(x),int(y); R=26
        if y-R<0 or x-R<0 or y+R>=H or x+R>=W: continue
        q=np.exp(-(np.mgrid[-R:R,-R:R]**2).sum(0)/(2*7.5**2))[...,None]*.62; p=img[y-R:y+R,x-R:x+R]; p[:]=np.clip(p+np.array([90,170,235.])*q,0,255).astype(np.uint8)
    star(img,cx,int(base-h*1.0)-8,66)
    gift(img,700,1440,210,150,170,(42,36,176),(120,200,240)); gift(img,1500,1445,250,125,190,(74,108,38),(226,232,240)); gift(img,955,1475,165,120,130,(170,106,52),(232,236,244)); gift(img,1330,1482,150,165,120,(70,166,222),(46,38,170))
    f=cv2.GaussianBlur(r.normal(0,1,(H,W)).astype(np.float32),(0,0),.8)[...,None]*3.2; img=np.clip(img+f,0,255).astype(np.uint8)   # a film's fine grain
    return img
def save(img, name):
    small = cv2.resize(img, (1920, 1200), interpolation=cv2.INTER_AREA)
    cv2.imencode(".jpg", small, [cv2.IMWRITE_JPEG_QUALITY, 90])[1].tofile(pathlib.Path(__file__).parent / "photos" / name)


if __name__ == "__main__":
    save(poster(), "christmas_poster.jpg")
