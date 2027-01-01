"""Original art for the Thaumation tab: a 32x32 icon and a 1024x1024 seamless background."""
import os, numpy as np
from PIL import Image
R=os.path.join(os.path.dirname(os.path.abspath(__file__)),'..','playable-0.1/src/main/resources/assets/thaumation/textures')
for d in('research','gui'):os.makedirs(f'{R}/{d}',exist_ok=True)
rng=np.random.default_rng(7);N=1024
def noise(beta):
    f=np.hypot(*np.meshgrid(np.fft.fftfreq(N)*N,np.fft.fftfreq(N)*N));f[0,0]=1
    n=np.fft.ifft2(np.fft.fft2(rng.normal(size=(N,N)))*f**-beta).real;n-=n.min();return n/n.max()
y,x=np.mgrid[:N,:N].astype(float)
cloud=noise(1.9)**2.2
img=np.zeros((N,N,3));img+=np.array([2,7,12]);img+=cloud[...,None]*np.array([6,70,92])
for cx,cy,r,s in((300,340,250,1),(780,760,200,-1)):
    dx=(x-cx+N/2)%N-N/2;dy=(y-cy+N/2)%N-N/2;d=np.hypot(dx,dy)+1e-6
    arm=np.cos(2*np.arctan2(dy,dx)*s+np.log(d+12)*5)*.5+.5
    glow=arm**3*np.exp(-(d/r)**2*1.6)*(1-np.exp(-(d/28)**2))*(.45+cloud)
    img+=glow[...,None]*np.array([22,120,130])
for _ in range(95):
    sx,sy=rng.integers(0,N,2);b=rng.uniform(.4,1);c=np.array([255,214,140]) if rng.random()<.25 else np.array([190,240,255])
    for ox in range(-3,4):
        for oy in range(-3,4):img[(sy+oy)%N,(sx+ox)%N]+=c*b*np.exp(-(ox*ox+oy*oy)/1.6)
Image.fromarray(np.clip(img,0,255).astype('uint8')).save(f'{R}/gui/research_back_thaumation.png',optimize=True)
S=32;K=8;y,x=(np.mgrid[:S*K,:S*K]+.5)/K-16;d=np.hypot(x,y);a=np.arctan2(y,x)
o=np.zeros((S*K,S*K,4))
def lay(m,c):o[m]=[*c,255]
lay((d<15)&(d>12),(96,62,20));lay((d<14.3)&(d>12.6),(201,150,62));lay((d<14.3)&(d>12.6)&(x+y<-6),(246,212,128))
lay(d<=12,(8,22,32))
arm=np.cos(2*a+np.log(d+1)*4.6)
lay((d<=11.6)&(arm>-.1),(20,92,112));lay((d<=11)&(arm>.45),(58,178,190));lay((d<=10)&(arm>.86),(188,248,244))
lay(d<2.6,(255,255,246))
for t in(.6,2.7,4.8):
    lay((np.hypot(x-8*np.cos(t),y-8*np.sin(t))<1.5),(248,196,92))
im=Image.fromarray(o.astype('uint8')).resize((S,S),Image.BOX);p=np.array(im);p[...,3]=np.where(p[...,3]>127,255,0)
Image.fromarray(p).save(f'{R}/research/cat_thaumation.png')
b=Image.open(f'{R}/gui/research_back_thaumation.png');pv=Image.new('RGB',(1000,520));pv.paste(b.resize((500,500)),(5,10))
ic=Image.fromarray(p);pv.paste(ic.resize((320,320),0),(600,20),ic.resize((320,320),0));pv.paste(ic.resize((32,32),0),(740,400),ic);pv.paste(ic.resize((16,16)),(800,408),ic.resize((16,16)));pv.save('/tmp/pv.png')
