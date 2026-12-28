"""Puts a studio render on Home's own ground: a photographed sky, what burns or flies in it, and a veil where the words are read."""
import os
os.environ.setdefault('OPENCV_IO_ENABLE_OPENEXR','0')
import numpy as np,cv2,sys
ROOT=os.environ.get('STUDIO') or os.path.abspath(os.path.join(os.path.dirname(os.path.abspath(__file__)),'../../work/studio'))
W,H=1920,704; GR={'J':np.array([249,244,241.]),'N':np.array([20,14,11.])}
def ss(a,b,x): t=np.clip((x-a)/(b-a),0,1); return t*t*(3-2*t)
yy,xx=np.mgrid[0:H,0:W].astype(np.float32)
def fog(seed,sx,sy=None): r=np.random.default_rng(seed); n=cv2.GaussianBlur(r.normal(0,1,(H,W)).astype(np.float32),(0,0),sigmaX=sx,sigmaY=sy or sx); return n/n.std()
def stars(bg,seed=3,n=230,low=380):
    r=np.random.default_rng(seed); L=np.zeros((H,W,3),np.float32)
    for _ in range(n): x,y,b=r.uniform(0,W),r.uniform(0,low),r.uniform(.12,.85)**2.2; cv2.circle(L,(int(x*8),int(y*8)),int(r.uniform(5,11)),(b,b*.95,b*.88),-1,cv2.LINE_AA,3)
    return bg+255*(L+.5*cv2.GaussianBlur(L,(0,0),2))
def clouds(bg,seed,col,k,y0,sp,x0=1100,wx=900,sx=95,sy=20,cut=.35): n=np.clip(fog(seed,sx,sy)*.62+fog(seed+50,sx*.35,sy*.45)*.30-cut,0,1.2); a=np.clip(n*k,0,1)*np.exp(-((yy-y0)/sp)**2)*np.exp(-((xx-x0)/wx)**2); a=a[...,None]; return bg*(1-a)+np.array(col)*a
HZ={'winter':300,'christmas':290,'spring':330,'autumn':350,'july-14':470,'easter':300,'halloween':300,'summer':215}
def photo(name,az,span,hz,up,k=1.,soft=.35):
    """A slice of a photographed sky, its horizon laid on row hz."""
    h=cv2.imread(f'{ROOT}/assets/hdris/{name}.hdr',-1); n,m=h.shape[:2]; px=span/360*m/W; u=((az/360*m+(xx-W/2)*px)%m).astype(np.float32); v=(n/2-(hz-yy)*up*px).astype(np.float32); s=cv2.remap(h,u,np.clip(v,0,n-1),cv2.INTER_CUBIC,borderMode=cv2.BORDER_WRAP); s=np.maximum(s,0)*k; s=s/(1+s*soft); return np.clip(255*np.power(np.clip(s,0,1),1/2.2),0,255).astype(np.float32)
def back(k,m):
    g=GR[m]; bg=np.ones((H,W,3),np.float32)*g
    if m=='N' and k in ('winter','spring','autumn','july-14','christmas','halloween','easter','new-year'): bg=stars(bg,3,230 if k!='halloween' else 120)
    if m=='J' and k in HZ:
        hz=HZ[k]; s=photo('citrus_orchard_puresky',{'summer':40,'spring':95,'easter':150,'july-14':210,'autumn':265,'halloween':300,'winter':330,'christmas':10}[k],115,hz+30,1.25,.95); lum=s.mean(2,keepdims=True); s=lum+(s-lum)*{'winter':.55,'christmas':.55}.get(k,.95); kc=.30 if k=='july-14' else .80; s=s+(255-s)*{'winter':.45,'christmas':.45}.get(k,.24)
        cl=np.clip((lum[...,0]-cv2.GaussianBlur(lum[...,0],(0,0),130))/38+.42,0,1); cl=(cl*cl*(3-2*cl))[...,None]; t_=ss(-40,hz+20,yy)[...,None]; top,low=[np.array(x,float) for x in {'autumn':((238,214,184),(206,226,248)),'halloween':((236,212,186),(188,214,246)),'winter':((246,226,204),(246,238,230)),'christmas':((246,226,204),(246,238,230)),'july-14':((232,168,98),(248,220,182))}.get(k,((246,206,158),(250,234,214)))]
        s=(top*(1-t_)+low*t_)*(1-cl*kc)+np.array([253,252,251.])*cl*kc
        a=(ss(-60,170,yy)*.55+.40)*(.35+.65*ss(500,1050,xx)); a=(a*ss(hz+190,hz+40,yy))[...,None]; bg=bg*(1-a)+s*a
    if m=='N' and k in HZ and k!='summer':
        hz=HZ[k]; a=np.exp(-((yy-hz)/170.)**2)[...,None]*(.45+.55*ss(500,1100,xx))[...,None]; bg=bg+np.array([46,27,15.])*a*.8
    if k=='july-14' and m=='J':
        col=[(196,98,30),(252,250,248),(52,40,222)]; hd=.95; path=lambda s:(560+1230*s,455-290*s**1.35+30*np.sin(s*3.0)); S_=np.linspace(0,hd,1100); PX=np.array([path(s) for s in S_]); D=np.gradient(PX,axis=0); D/=np.linalg.norm(D,axis=1,keepdims=True); NN=np.stack([-D[:,1],D[:,0]],1); puff,fine=fog(6,13),fog(7,4); rs=np.random.default_rng(9)
        for i,c in enumerate(col):
            A=np.zeros((H,W),np.float32); Q=A.copy()
            for s,p,n in zip(S_,PX,NN): old=1-s/hd; g=4.2+19*old**.75; q=p+n*((i-1)*(15+21*old**.8)+rs.normal(0,.10)*g); cv2.circle(A,(int(q[0]*8),int(q[1]*8)),int(g*8),1.,-1,cv2.LINE_AA,3); cv2.circle(Q,(int((q[0]-n[0]*g*.35)*8),int((q[1]-n[1]*g*.35)*8)),int(g*.62*8),1.,-1,cv2.LINE_AA,3)
            age=ss(560,930,xx); soft=cv2.GaussianBlur(A,(0,0),9)*(1-age)+cv2.GaussianBlur(A,(0,0),2.6)*age; d=np.clip(soft*(1.06+.10*puff),0,1)*ss(545,840,xx)**.8; lit=cv2.GaussianBlur(Q,(0,0),8); sh=np.clip(.80+.24*lit+.035*puff+.02*fine,0,1.06)[...,None]; cc=np.array(c,float); cc=np.clip(cc*sh if i!=1 else cc*np.clip(.50+.52*sh,0,1)*np.array([1.,.985,.965]),0,255); a=(d*.95)[...,None]; bg=bg*(1-a)+cc*a
        for i in (-1,0,1):
            x,y=path(hd+.012); x2,y2=path(hd+.02); a=np.arctan2(y2-y,x2-x); y+=i*17; x-=abs(i)*19; P=np.array([(17,0),(2,2.4),(-6,9.5),(-9,9.5),(-6,2.2),(-13,5),(-14,0),(-13,-5),(-6,-2.2),(-9,-9.5),(-6,-9.5),(2,-2.4)])*.86; R=np.array([[np.cos(a),-np.sin(a)],[np.sin(a),np.cos(a)]]); q=np.clip(bg,0,255).astype(np.uint8).copy(); cv2.fillPoly(q,[np.round((P@R.T+[x,y])*16).astype(int)],(112,66,34),cv2.LINE_AA,4); bg=q.astype(np.float32)
    if k=='summer' and m=='N':
        hz=HZ[k]; s=photo('belfast_sunset_puresky',194.7,120,hz+12,1.35,.15,1.); lum=s.mean(2,keepdims=True); s=np.clip(lum+(s-lum)*1.35,0,255)*np.array([.80,.84,1.06]); a=(ss(-70,230,yy)*.95*(.62+.38*ss(100,1250,xx))*ss(hz+140,hz+30,yy))[...,None]; bg=bg*(1-a)+s*a
        d=np.hypot(xx-1330,yy-(hz-30)); disc=ss(39,36,d)[...,None]; bg=bg+np.array([40,110,235.])*(np.exp(-(d/105)**2)*.50+np.exp(-(d/420)**2)*.26)[...,None]; bg=bg*(1-disc)+np.array([150,214,255.])*disc
    if k=='halloween' and m=='N':      # the full moon behind the bare tree, and what flies before it
        cx,cy,R=1668,226,74; d=np.hypot(xx-cx,yy-cy); disc=ss(R+1.2,R-1.2,d)[...,None]; mt=np.clip(.90+.055*fog(41,26)+.04*fog(42,9)+.02*fog(43,3),0,1.04); r=np.random.default_rng(6)
        for _ in range(26): a,q,s=r.uniform(0,6.28),R*np.sqrt(r.uniform(0,.85)),r.uniform(3,13); dd=np.hypot(xx-cx-q*np.cos(a),yy-cy-q*np.sin(a)); mt=mt-.10*np.exp(-(dd/s)**2)+.08*np.exp(-((dd-s*1.1)/(s*.22))**2)
        limb=np.clip(1-(d/R)**2,0,1)**.22; moon=np.array([186,226,250.])*(mt*(.72+.28*limb))[...,None]; bg=bg+np.array([120,150,190.])*(np.exp(-(d/170)**2)*.42+np.exp(-(d/420)**2)*.20)[...,None]; bg=bg*(1-disc)+moon*disc; bg=clouds(bg,33,(46,34,30),1.5,300,60,1500,620,130,10,.30)
    return bg
TABLE=('hearts','party','may-1','new-year','carnival','epiphany','mothers-day')
def scene(k,m,src='out'):
    i=cv2.imread(f'{ROOT}/{src}/{k}_{m}.png',-1); i=(i/257. if i.dtype==np.uint16 else i).astype(np.float32)
    if i.shape[1]!=W: i=np.clip(cv2.resize(i,(W,H),interpolation=cv2.INTER_CUBIC),0,255)
    c,a=i[...,:3],i[...,3:]/255
    if k=='easter':      # the orchard behind, out of focus; and a clean horizon
        t=cv2.medianBlur(i[...,3].astype(np.uint8),5).astype(np.float32)/255; z=ss(44,26,np.abs(yy-HZ[k]-8))*(np.abs(xx-1340)>130); a=(a[...,0]*(1-z)+t*z)[...,None]
        j=cv2.imread(f'{ROOT}/{src}/orchard_{m}.png',-1).astype(np.float32)/257; j=cv2.resize(j,(W,H),interpolation=cv2.INTER_AREA) if j.shape[1]!=W else j; b=j[...,3:]/255; p=np.dstack([j[...,:3]*b,b]); q=np.zeros_like(p); d=np.hypot(*np.mgrid[-8:9,-8:9]); d=np.clip(8.5-d,0,1).astype(np.float32); q=cv2.filter2D(p,-1,d/d.sum()); q=cv2.GaussianBlur(q,(0,0),1.6); b=q[...,3:]; o=c*a+q[...,:3]*(1-a); n=a+b*(1-a); c,a=o/np.maximum(n,1e-4),n
    if k=='summer': z=ss(12,6,np.abs(yy-HZ[k]+3))*(np.abs(xx-950)>75); a=(a[...,0]*(1-z)+cv2.GaussianBlur(a[...,0],(0,0),sigmaX=24,sigmaY=.6)*z)[...,None]
    return c,a
def compose(k,m,src='out',veil=1.):
    c,a=scene(k,m,src); g=GR[m]
    if k=='summer' and m=='N': t=ss(120,235,c.max(2,keepdims=True)); c=c*(1-t+t*np.array([.50,.76,.99])); c=c*(1-.42*ss(70,130,c.max(2,keepdims=True))*(ss(45,135,np.abs(xx-1312))*ss(HZ[k]+190,HZ[k]+40,yy))[...,None])
    bg=back(k,m); o=bg*(1-a)+c*a
    if m=='N': L=np.clip(o.max(2,keepdims=True)-215,0,40)/40*o; q=.8 if k in ('july-14','new-year','halloween','party') else .45; o=o+q*(.30*cv2.GaussianBlur(L,(0,0),6)+.34*cv2.GaussianBlur(L,(0,0),26))
    v=np.clip((1230-xx)/620,0,1); v=v*v*v*(v*(6*v-15)+10)*(1-.25*ss(560,704,yy)); o=g+(o-g)*(1-veil*v*(.80 if m=='J' else .88 if k in ('party','epiphany') else .76))[...,None]
    tw=ss(735,640,xx)*ss(100,60,yy); o=g+(o-g)*(1-tw*.5)[...,None]
    o=g+(o-g)*(1-ss(H-78,H-6,yy+2.5*fog(11,160)))[...,None]
    o=o+np.random.default_rng(1).uniform(-.7,.7,(H,W,1)); return np.clip(o,0,255).astype(np.uint8)
if __name__=='__main__':
    src=os.environ.get('SRC','out'); os.makedirs(f'{ROOT}/bands',exist_ok=True)
    for s in sys.argv[1:]: k,m=s.rsplit('_',1); cv2.imwrite(f'{ROOT}/bands/{k}_{m}.png',compose(k,m,src))
