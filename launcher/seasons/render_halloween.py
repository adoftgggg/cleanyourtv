"""The day picture for Halloween: a pumpkin modelled in 3D, carved and lit by the sun, on an oak table before an autumn wood.

    python launcher/seasons/render_halloween.py        (needs numpy and opencv-python-headless; half a minute)
"""
import math
import pathlib

import cv2
import numpy as np

from render_christmas import SUN, save, ss

ROOT = pathlib.Path(__file__).resolve().parent.parent.parent
W,H=2400,1500
def noise(shape,s,r): n=cv2.GaussianBlur(r.normal(0,1,shape).astype(np.float32),(0,0),s); return n/n.std()
def fractal(shape,r,ss_=(60,22,8,3)): return sum(noise(shape,s,r)*w for s,w in zip(ss_,(.5,.28,.15,.07)))
def body(n,seed,ribs=11,flat=.80,turn=.2):
    """height map and shading inputs of a ribbed pumpkin of radius n/2.3, seen from slightly above"""
    q=n//2; yy,xx=np.mgrid[0:q,0:q].astype(np.float32); x=(xx-q/2)/(q/2.3); y=-(yy-q/2)/(q/2.3); tilt=.26; c,s=math.cos(tilt),math.sin(tilt)
    def out(z):                                      # how far a point is outside the pumpkin
        Y=(y*c+z*s)/flat; Z=-y*s+z*c; hor=np.hypot(x,Z); d=np.sqrt(hor*hor+Y*Y)+1e-6; th=np.arctan2(Z,x)+turn; side=np.clip(hor/d,0,1)
        g=1-np.abs(np.sin(th*ribs/2+.16*np.sin(3*np.clip(Y,-1,1)))); amp=.085*side**.55*(1+.10*np.sin(3*th))
        pole=np.arccos(np.clip(np.abs(Y)/d,0,1)); rho=(1-amp*g**1.9)*(1-(.27*np.exp(-(pole/.36)**2))*np.where(Y>0,1,.45))*(1+.016*np.sin(2*th+1))
        return d-rho,g*side,Y*flat
    z=np.full((q,q),1.25,np.float32); hit=np.zeros((q,q),bool)
    for _ in range(105):
        f,_g,_y=out(z); hit|=f<=0; z=np.where(hit,z,z-.02)
    lo,hi=z.copy(),z+.02
    for _ in range(9):
        mid=(lo+hi)/2; f,_g,_y=out(mid); lo=np.where(f<=0,mid,lo); hi=np.where(f<=0,hi,mid)
    z=lo; _f,gr,Y=out(z); m=cv2.medianBlur(hit.astype(np.uint8),5); zf=np.where(m>0,z,np.nan); fill=np.nanmin(zf); z=np.where(m>0,z,fill).astype(np.float32)
    up=lambda v:cv2.resize(v.astype(np.float32),(n,n),interpolation=cv2.INTER_CUBIC)
    # beyond its rim the surface goes on falling away, so the rim is lit like the skin beside it
    sm=cv2.erode(m,np.ones((3,3),np.uint8)); _d,lab=cv2.distanceTransformWithLabels((1-sm).astype(np.uint8),cv2.DIST_L2,5,labelType=cv2.DIST_LABEL_PIXEL); idx=np.zeros(lab.max()+1,np.int64); ii=np.flatnonzero(sm.ravel()); idx[lab.ravel()[ii]]=ii; z=np.where(sm>0,z,z.ravel()[idx[lab]]-_d*.02)
    z=up(z); groove=np.clip(up(gr),0,1)**2.2; Y=up(Y); m=(up(m)>.5).astype(np.uint8); x=up(x); y=up(y)
    zz=cv2.GaussianBlur(z,(0,0),n/420); gx=cv2.Sobel(zz,cv2.CV_32F,1,0,ksize=3)/8*(n/2.3); gy=cv2.Sobel(zz,cv2.CV_32F,0,1,ksize=3)/8*(n/2.3); N=np.dstack([-gx,gy,np.ones_like(gx)]); N/=np.linalg.norm(N,axis=2,keepdims=True)
    return x,y,Y,N,groove,m
def pumpkin(n,seed,face=None,ribs=11,flat=.80,hue=(18,104,226),turn=.2):
    r=np.random.default_rng(seed); x,y,Y,N,gr,m=body(n,seed,ribs,flat,turn); f1=fractal((n,n),r); f2=noise((n,n),1.3,r); streak=cv2.GaussianBlur(r.normal(0,1,(n,n)).astype(np.float32),(0,0),sigmaX=1.6,sigmaY=26); streak/=streak.std()
    b=np.dstack([cv2.Sobel(f1*.010+f2*.0035,cv2.CV_32F,1,0),-cv2.Sobel(f1*.010+f2*.0035,cv2.CV_32F,0,1),np.zeros((n,n),np.float32)]); N=N+b*1.2; N/=np.linalg.norm(N,axis=2,keepdims=True)
    dif=np.clip((N*SUN).sum(2),0,1); sky=np.clip(.5+.5*N[...,1],0,1); bounce=np.clip(-N[...,1],0,1)
    base=np.array(hue,np.float32)*(1+.075*f1+.03*streak)[...,None]; base=base*(1-.30*gr)[...,None]+np.array([10,62,168.])*(.16*gr)[...,None]; top=ss(.42,.75,Y)[...,None]*.35; base=base*(1-top)+np.array([36,132,206.])*top
    c=base*(.10+1.02*dif**.9)[...,None]*np.array([.92,.98,1.04])+base*np.array([1.5,1.05,.85])*(.26*sky*(1-.45*gr))[...,None]+base*np.array([.7,.95,1.1])*(.16*bounce)[...,None]
    hv=SUN+np.array([0,0,1.]); hv/=np.linalg.norm(hv); sp=np.clip((N*hv).sum(2),0,1); c+=np.array([236,246,255.])*(.40*sp**58+.15*sp**11)[...,None]
    c*=(1-.55*ss(-.30,-.80,y))[...,None]
    a=cv2.GaussianBlur(m.astype(np.float32),(0,0),1.2)
    if face is not None:
        F=face(n); k=n/900; t_=int(17*k)
        M=np.float32([[1,0,t_*.75],[0,1,t_*.95]]); inner=cv2.warpAffine(F,M,(n,n)); hole=np.minimum(F,inner); wall=np.clip(F-hole,0,1)
        wl=cv2.GaussianBlur(F,(0,0),6*k); flesh=np.array([92,186,246.])*(.70+.10*f1+.30*(1-wl))[...,None]
        gx,gy=np.mgrid[0:n,0:n][1]/n-.5,np.mgrid[0:n,0:n][0]/n-.60; lit=np.exp(-((gx/.30)**2+(gy/.20)**2))[...,None]; dark=np.array([8,26,62.])*(1-lit)+np.array([20,122,236.])*lit*.88
        edge=np.clip(cv2.GaussianBlur(F,(0,0),3.4*k)-F,0,1)[...,None]; c=c*(1-edge*.50)
        c=c*(1-F[...,None])+flesh*wall[...,None]+dark*hole[...,None]
    return np.clip(c,0,255),a
def carved(n):
    F=np.zeros((n*2,n*2),np.uint8); P=lambda q:np.round((np.array(q,np.float32)*.92+np.array([.040,.045]))*n*2).astype(int)
    for q in ([(.24,.40),(.345,.355),(.435,.485),(.33,.505),(.262,.47)],[(.76,.40),(.655,.355),(.565,.485),(.67,.505),(.738,.47)],[(.50,.495),(.548,.578),(.505,.566),(.458,.580)]): cv2.fillPoly(F,[P(q)],255)
    t=np.linspace(0,1,60); up=[(.205+.59*u,.590+.105*math.sin(math.pi*u)) for u in t]; lo=[(.205+.59*u,.590+.225*math.sin(math.pi*u)**.85) for u in t]; cv2.fillPoly(F,[P(up+lo[::-1])],255)
    def tooth(u,w,l,top):
        x=.205+.59*u; y0=.590+(.105 if top else .225)*math.sin(math.pi*u)**(1 if top else .85); s=1 if top else -1; cv2.fillPoly(F,[P([(x-w,y0-s*.03),(x+w,y0-s*.03),(x+w*.86,y0+s*l),(x-w*.86,y0+s*l)])],0)
    tooth(.30,.030,.050,1); tooth(.69,.030,.050,1); tooth(.50,.033,.052,0)
    F=cv2.GaussianBlur(F,(0,0),n/150); F=np.where(F>127,255,0).astype(np.uint8); return cv2.GaussianBlur(cv2.resize(F,(n,n),interpolation=cv2.INTER_AREA).astype(np.float32)/255,(0,0),.8)
def over(img,c,a,x,y):
    h,w=a.shape; x,y=int(x),int(y); ys,xs=slice(max(0,y),min(img.shape[0],y+h)),slice(max(0,x),min(img.shape[1],x+w)); k=a[ys.start-y:ys.stop-y,xs.start-x:xs.stop-x,None]; img[ys,xs]=img[ys,xs]*(1-k)+c[ys.start-y:ys.stop-y,xs.start-x:xs.stop-x]*k
def stem(n,seed):
    r=np.random.default_rng(seed); img=np.zeros((n,n,3),np.float32); a=np.zeros((n,n),np.float32); f=noise((n,n),2.2,r)
    T=np.linspace(0,1,520)
    for t in T:                       # from its foot up: slices of a bent, fluted stalk
        cx=n*(.40+.30*t**1.9); cy=n*(.93-.76*t+.10*t**3); rad=n*(.205*(1-t)**2.3+.088+.030*ss(.86,1,t)); ry=rad*.40
        yy,xx=np.mgrid[int(max(0,cy-ry-2)):int(min(n,cy+ry+3)),int(max(0,cx-rad-2)):int(min(n,cx+rad+3))]; u=(xx-cx)/rad; v=(yy-cy)/ry; d=np.hypot(u,v); k=np.clip((1-d)*rad*.6,0,1); ang=np.arccos(np.clip(u,-1,1)); fl=.5+.5*np.cos(ang*9+t*2.2)
        l=.20+.85*np.clip(-u*.62+.42*np.sqrt(np.clip(1-u*u,0,1)),0,1)+.16; col=(np.array([52,112,118.])*(1-t*.35)+np.array([96,150,168.])*t*.45)*(l*(.60+.46*fl)*(1+.08*f[yy,xx]))[...,None]
        img[yy,xx]=img[yy,xx]*(1-k[...,None])+col*k[...,None]; a[yy,xx]=np.maximum(a[yy,xx],k)
    cx,cy=n*.70,n*(.93-.76+.10); yy,xx=np.mgrid[0:n,0:n]; d=np.hypot((xx-cx)/(n*.112),(yy-cy)/(n*.047)); k=np.clip((1-d)*30,0,1); col=np.array([128,186,206.])*(1.0-.22*np.clip(1-np.abs(d-.55)*5,0,1)+.05*f)[...,None]; img=img*(1-k[...,None])+col*k[...,None]
    return img,np.maximum(a,k.astype(np.float32))
def leafshape(n,seed):
    """a maple leaf with its veins, curled a little"""
    r=np.random.default_rng(seed); tips=[(0,1.),(15,.74),(28,.58),(46,.92),(60,.68),(74,.50),(97,.72),(118,.48),(150,.40)]; pts=[]
    full=[(-a,l) for a,l in tips[:0:-1]]+tips
    for i,(a,l) in enumerate(full):
        a+=r.uniform(-4,4); l*=r.uniform(.92,1.06); pts.append((a,l))
        if i<len(full)-1: b,k=full[i+1]; pts.append(((a+b)/2,min(l,k)*.90))
    P=np.array([(n/2+math.sin(math.radians(a))*l*n*.46,n*.54-math.cos(math.radians(a))*l*n*.46) for a,l in pts]+[(n/2,n*.62)],np.float32)
    F=np.zeros((n,n),np.uint8); cv2.fillPoly(F,[np.round(P*16).astype(int)],255,cv2.LINE_AA,4); cv2.line(F,(n//2,int(n*.6)),(int(n*.53),int(n*.97)),255,max(2,n//50),cv2.LINE_AA); V=np.zeros((n,n),np.uint8)
    for a in (0,48,-48,98,-98):
        e=(int(n/2+math.sin(math.radians(a))*n*.38),int(n*.54-math.cos(math.radians(a))*n*.38)); cv2.line(V,(n//2,int(n*.58)),e,255,max(1,n//110),cv2.LINE_AA)
    return F.astype(np.float32)/255,V.astype(np.float32)/255
def leaves(img,spots,seed):
    r=np.random.default_rng(seed); C=[(24,58,196),(30,104,226),(44,158,238),(28,40,146),(34,84,176)]; S_=[leafshape(300,i) for i in range(7)]
    for x,y,s in spots:
        F,V=S_[r.integers(7)]; n=300; a=r.uniform(0,360); sq=r.uniform(.5,.8); M=cv2.getRotationMatrix2D((n/2,n/2),a,s/n); M=np.float32([[1,r.uniform(-.25,.25),0],[0,sq,0]])@np.vstack([M,[0,0,1]]); M[:,2]=[n/2-(M[0,0]*n/2+M[0,1]*n/2),n/2-(M[1,0]*n/2+M[1,1]*n/2)]
        f=cv2.warpAffine(F,M,(n,n),flags=cv2.INTER_AREA); v=cv2.warpAffine(V,M,(n,n)); q=fractal((n,n),r,(26,10,4,2)); g=np.mgrid[0:n,0:n]; lx=(g[1]-n/2)/s; ly=(g[0]-n/2)/s; w=r.uniform(-1,1,2)
        lum=.86+.17*q+.55*(w[0]*lx+w[1]*ly)-.30*lx; col=np.array(C[r.integers(5)],np.float32)*lum[...,None]*1.10; col=col*(1-.42*v[...,None])+np.array([120,190,236.])*(.42*v[...,None])
        sh=cv2.GaussianBlur(f,(0,0),5+s*.02)*.55; over(img,np.full((n,n,3),(16,24,34.)),sh,x-n/2+s*.05,y-n/2+s*.06); over(img,np.clip(col,0,255),f,x-n/2,y-n/2)
def poster():
    r=np.random.default_rng(5); bg=cv2.imdecode(np.fromfile(ROOT/'themes/nature-calm/wallpapers/002.jpg',np.uint8),1)[60:560]; bg=cv2.resize(bg,(W,H),interpolation=cv2.INTER_CUBIC).astype(np.float32); bg=np.clip(bg*1.55+16,0,255)
    lin=(bg/255)**2.4; K=np.zeros((121,121),np.float32); cv2.circle(K,(60,60),58,1,-1); K/=K.sum(); lin=cv2.filter2D(lin,-1,K); img=np.clip(lin,0,1)**(1/2.4)*255*1.02      # out of focus, as behind a portrait
    sp=np.zeros((H,W,3),np.float32)
    for _ in range(70):
        x,y,q=r.uniform(0,W),r.uniform(0,H*.62),r.uniform(16,60); o=np.zeros((H//4,W//4),np.float32); cv2.circle(o,(int(x/4),int(y/4)),int(q/4),1,-1,cv2.LINE_AA); sp+=cv2.resize(o,(W,H))[...,None]*np.array([(120,196,255.),(90,170,250.),(170,225,255.)][r.integers(3)])*r.uniform(.05,.20)
    img=255-(255-img)*(255-np.clip(sp,0,255))/255
    g=np.exp(-(((np.mgrid[0:H,0:W][1]-W*.2)/(W*.35))**2+((np.mgrid[0:H,0:W][0])/(H*.5))**2))[...,None]*.42; img=img*(1-g)+np.array([205,238,255.])*g
    # an old oak table
    y0=int(H*.70); n=H-y0; P=np.zeros((n,W,3),np.float32); yy,xx=np.mgrid[0:n,0:W].astype(np.float32); u=(xx-W/2)/(1+yy/n*1.15); v=1/(1.9-yy/n*1.35)
    tex=cv2.GaussianBlur(r.normal(0,1,(900,3000)).astype(np.float32),(0,0),sigmaX=85,sigmaY=1.5); tex/=tex.std(); wide=cv2.GaussianBlur(r.normal(0,1,(900,3000)).astype(np.float32),(0,0),sigmaX=260,sigmaY=11); wide/=wide.std(); knots=np.sin((np.mgrid[0:900,0:3000][0]+wide*26)/7.5)*.35
    tx=(u*.8+1500).astype(np.float32); ty=((v-v.min())/(v.max()-v.min())*880).astype(np.float32); G=cv2.remap(tex*.55+wide*.45+knots,tx,ty,cv2.INTER_LINEAR); bd=(ty/176)%1; gap=np.exp(-(np.minimum(bd,1-bd)/.018)**2); tone=np.array([.92,1.06,.97,1.03,.9,1.])[np.clip((ty/176).astype(int),0,5)]
    P=np.array([82,128,178.])*((.92+.13*G)*tone*(1-.72*gap)*(.80+.34*ss(W,0,xx)))[...,None]; e=ss(0,26,yy)[...,None]; P=P*(.72+.28*e); img[y0:]=img[y0:]*(1-ss(0,5,yy)[...,None])+P*ss(0,5,yy)[...,None]
    def shade(cx,cy,rx,ry,k):
        s=np.zeros((H,W),np.float32); cv2.ellipse(s,(int(cx+rx*.42),int(cy)),(int(rx*1.12),int(ry)),2,0,360,1,-1); t=np.zeros((H,W),np.float32); cv2.ellipse(t,(int(cx),int(cy-ry*.1)),(int(rx*.74),int(ry*.52)),0,0,360,1,-1); q=np.clip(cv2.GaussianBlur(s,(0,0),rx*.10)*.62+cv2.GaussianBlur(t,(0,0),rx*.035)*.62,0,.92)*k; q=q[...,None]; img[:]=img*(1-q)+np.array([22,34,52.])*q
    leaves(img,[(r.uniform(300,2150),r.uniform(1090,1180),r.uniform(110,150)) for _ in range(15)],3)
    def put(cx,foot,n,seed,face,sn,**k):
        shade(cx,foot-n*.045,n*.43,n*.095,1); c,a=pumpkin(n,seed,face,**k); over(img,c,a,cx-n/2,foot-n*.89); sc,sa=stem(sn,seed); hs=(cv2.GaussianBlur(sa,(0,0),sn*.05)*.5).astype(np.float32); X,Y=cx-sn*.42,foot-n*.89+n*(.5-k.get('flat',.8)*.80/2.3)-sn*.86; hs*=np.interp(np.arange(sn),[0,sn*.5,sn*.86,sn*.99],[0,0,1,0])[:,None]; over(img,np.full((sn,sn,3),(12,40,84.)),hs,X+sn*.10,Y+sn*.05); over(img,np.clip(sc,0,255),sa,X,Y)
    put(1830,1285,560,9,None,150,ribs=13,flat=.70,hue=(30,128,236),turn=.5); put(585,1310,470,4,None,130,ribs=12,flat=.72,hue=(62,158,226),turn=.1)
    put(1200,1395,1200,2,carved,300,ribs=11,flat=.84)
    leaves(img,[(420,1420,190),(720,1455,170),(1700,1425,200),(1980,1400,170),(1450,1462,160),(980,1470,150),(2130,1450,180),(260,1370,150)],11)
    img=np.clip(img+cv2.GaussianBlur(r.normal(0,1,(H,W)).astype(np.float32),(0,0),.8)[...,None]*3.0,0,255); return img.astype(np.uint8)
if __name__ == "__main__":
    save(poster(), "halloween_poster.jpg")
