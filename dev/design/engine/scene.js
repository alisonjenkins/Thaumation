// The stage around the Engine: work arriving, work leaving, and what the Engine is working on.
{
const $=i=>document.getElementById(i),T=THREE,{S,M,V,TAU,rnd}=SHOP,ID=ITEMS.id,cv=$('c');
const calm=matchMedia('(prefers-reduced-motion: reduce)').matches,ease=x=>x<0?0:x>1?1:x*x*(3-2*x);
const R=new T.WebGLRenderer({canvas:cv,antialias:false,powerPreference:'high-performance'});let sharp=Math.min(devicePixelRatio||1,1.5);R.setPixelRatio(sharp);ENGINE.light(R);
const cam=new T.PerspectiveCamera(42,1,.1,200);SHOP.movers[0].visible=false;SHOP.core.intensity=.35;
const E=ENGINE.make(0,0),st=E.st;let t=0;
const old=SHOP.engine(0,0,'#e2b65a',0);old.visible=false;
// ---- spouts and the streams of light that reach them ----
const inS=SHOP.spout(E.root,Math.PI,.97,0,'Welcome'),outS=SHOP.spout(E.root,0,.97,0,'Draw'),streams=[];
const stream=(p,c)=>{const q=new T.CatmullRomCurve3(p),u={t:{value:0},c:{value:new T.Color(c)},k:{value:.5},d:{value:p[0].y>p[p.length-1].y?1:-1}};const m=new T.Mesh(new T.TubeGeometry(q,60,.085,10),new T.ShaderMaterial({uniforms:u,transparent:true,depthWrite:false,blending:T.AdditiveBlending,vertexShader:'varying vec2 v;varying vec3 n,e;void main(){v=uv;n=normalize(normalMatrix*normal);vec4 m=modelViewMatrix*vec4(position,1.);e=normalize(-m.xyz);gl_Position=projectionMatrix*m;}',fragmentShader:'uniform float t,k;uniform vec3 c;varying vec2 v;varying vec3 n,e;void main(){float f=pow(abs(dot(normalize(n),normalize(e))),2.);float w=.55+.45*sin(v.x*34.-t*7.+sin(v.y*6.28)*1.2);float end=smoothstep(0.,.06,v.x)*smoothstep(0.,.3,1.-v.x+.28);gl_FragColor=vec4(c,f*w*k*end*.8);}'}));S.add(m);const o={q,u,m};streams.push(o);return o};
const inL=stream([V(-7,5.4,-3),V(-4.6,4.3,-1.8),V(-2.4,2.9,-.5),inS.mouth.clone().setY(1.9),inS.mouth.clone().setY(1.2)],'#8ff0da'),outL=stream([outS.mouth.clone().setY(1.2),outS.mouth.clone().setY(1.9),V(2.4,2.9,-.5),V(4.6,4.3,-1.8),V(7,5.4,-3)],'#8ff0da');
// ---- item drawing: one pool for each kind ----
const im=new T.MeshLambertMaterial({vertexColors:true,opacity:0,side:T.DoubleSide}),pools=ITEMS.list.map(()=>[]),used=ITEMS.list.map(()=>0);
function put(k,p,s,ry,rx=0){const a=pools[k];let m=a[used[k]];if(!m){m=new T.Mesh(ITEMS.list[k].geo,im);S.add(m);a.push(m)}used[k]++;m.visible=true;m.position.copy(p);m.rotation.set(rx,ry,0);m.scale.setScalar(s)}
// ---- motes ----
const N=300,mp=new Float32Array(N*3),mc=new Float32Array(N*3),ms=new Float32Array(N),seed=Array.from({length:N},()=>[rnd(),rnd(),rnd(),rnd()]);
const mg=new T.BufferGeometry();mg.setAttribute('position',new T.BufferAttribute(mp,3));mg.setAttribute('c',new T.BufferAttribute(mc,3));mg.setAttribute('s',new T.BufferAttribute(ms,1));const mu={px:{value:800}};
const mm=new T.Points(mg,new T.ShaderMaterial({uniforms:mu,transparent:true,depthWrite:false,blending:T.AdditiveBlending,vertexShader:'attribute vec3 c;attribute float s;uniform float px;varying vec3 v;void main(){v=c;vec4 m=modelViewMatrix*vec4(position,1.);gl_PointSize=min(40.,s*px/-m.z);gl_Position=projectionMatrix*m;}',fragmentShader:'varying vec3 v;void main(){float d=length(gl_PointCoord-.5)*2.;float a=max(0.,1.-d);gl_FragColor=vec4(v+a*a*.35,a*a);}'}));mm.frustumCulled=false;mm.renderOrder=4;S.add(mm);
const pol=(r,a,y)=>[Math.cos(a)*r,y,Math.sin(a)*r];
// each gives a place and a size for a mote with seed q at time w; all of them stay over the Engine's own blocks
const MOTE={none:()=>null,
 wind:(q,w)=>{const f=(q[0]+w*.3)%1;return[pol(.25+.65*Math.sin(f*3.14),q[1]*TAU+f*9,1.1+f*1.75),.05*Math.sin(f*3.14)]},
 fire:(q,w)=>{const f=(q[0]+w*(.25+.2*q[2]))%1,r=(.34*(1-f)+.06)*Math.sqrt(q[1]);return[pol(r+.08*Math.sin(w*3+q[3]*9)*f,q[3]*TAU+f*2,1.35+f*1.5),.075*(1-f)]},
 order:(q,w)=>{const k=Math.floor(q[0]*3);return[pol([.74,.52,.32][k],Math.floor(q[1]*24)/24*TAU+w*(k%2?-.25:.25),[2.02,2.16,2.3][k]),.035]},
 fall:(q,w)=>{const f=(q[0]+w*.4)%1,a=Math.floor(q[1]*6)/6*TAU+q[2]*.45,r=.1+.86*Math.min(1,f*1.9);return[pol(r,a,f<.5?2.5+.3*Math.sin(f*6.28)-f*.9:2.05-(f-.5)*2.5),.055*(1-f*.4)]},
 dust:(q,w)=>{const f=(q[0]+w*.16)%1;return[pol(.25+.6*q[1],q[2]*TAU,1+f*.5),.04*(1-f)]},
 shards:(q,w)=>{const f=(q[0]+w*.7)%1;return[pol(.2+.72*f,q[1]*TAU+f*1.5,1.62+(q[2]-.5)*f*1.3),.055*(1-f)]},
 sparks:(q,w)=>{const f=(q[0]+w*.55)%1,a=q[1]*TAU;return[pol(.1+.55*f,a,1.66+(q[2]*.9)*f-1.1*f*f),.05*(1-f)]},
 swap:(q,w)=>{const f=(q[0]+w*.22)%1,u=q[3]<.5?f:1-f;return[pol(.1+.5*Math.abs(u-.45)*1.7,q[1]*TAU+f*7*(q[3]<.5?1:-1),1.05+u*1.45),.045]},
 leaf:(q,w)=>{const f=(q[0]+w*.14)%1;return[pol(.2+.7*Math.sin(f*2.4),q[1]*TAU+f*4,2.5-f*1.4),.05*Math.sin(f*3.14)]},
 soft:(q,w)=>{const f=(q[0]+w*.12)%1;return[pol(.55*q[1],q[2]*TAU+f,1.3+f*1.2),.05*Math.sin(f*3.14)]},
 suck:(q,w)=>{const f=(q[0]+w*.4)%1,r=.92*Math.pow(1-f,1.4)+.08;return[pol(r,q[1]*TAU+f*11,2.7-f*1.05),.06*(.4+f)]}};
const tmp=V(0,0,0),col=new T.Color(),flux=new T.Color(ENGINE.ASP.Vitium);
function motes(dt){const f=MOTE[st.pose.mote],show=(motes.k=(motes.k||0)+((st.fold>0||motes.f!==f?0:1)-(motes.k||0))*Math.min(1,dt*5));if(motes.k<.1||!motes.f)motes.f=f;const g=motes.f,w=st.w||0,loose=st.pose.mote==='none'?0:st.waste?.45*Math.min(1,st.v):Math.max(0,Math.min(1,st.flux)-.4)*1.6;
 for(let i=0;i<N;i++){const q=seed[i],i3=i*3;let r=null,c=i%2?E.c1:E.c2,s=1;
  if(i<70){if(i/70<loose){const u=(q[0]+t*.13)%1;c=flux;if(st.waste){const k=ease(u*1.3);r=[[.1+.62*k+Math.cos(q[1]*TAU)*.5*(1-k),1.5-.65*k+(q[2]-.5)*(1-k),-.1-.62*k+Math.sin(q[1]*TAU)*.5*(1-k)],.13*(1-k*.6)]}else r=[pol(.4+.5*u,q[1]*TAU+u*3,1+u*2),.17*Math.sin(u*3.14)]}}
  else if(i<250){r=g(q,w);s=show*(.55+.45*Math.min(1,st.v))}
  if(!r){ms[i]=0;continue}mp[i3]=r[0][0];mp[i3+1]=r[0][1];mp[i3+2]=r[0][2];mc[i3]=c.r;mc[i3+1]=c.g;mc[i3+2]=c.b;ms[i]=r[1]*s*1.5}
 for(const b of bits){const k=(t-b.s)/b.d;if(k<1&&b.i<N){const i=b.i;mp[i*3]=b.p.x+b.v.x*k;mp[i*3+1]=b.p.y+b.v.y*k-.6*k*k;mp[i*3+2]=b.p.z+b.v.z*k;mc[i*3]=b.c.r;mc[i*3+1]=b.c.g;mc[i*3+2]=b.c.b;ms[i]=.13*(1-k)}}
 for(const n of['position','c','s'])mg.attributes[n].needsUpdate=true}
const bits=[];let bi=250;function burst(p,c,n=14,sp=.7){for(let k=0;k<n;k++){bits.push({i:bi,s:t,d:.5+rnd()*.4,p:p.clone(),v:V((rnd()-.5)*sp,(rnd()-.2)*sp,(rnd()-.5)*sp),c:new T.Color(c)});bi=bi>=N-1?250:bi+1}while(bits.length>50)bits.shift()}
// ---- what stands in front of the Engine ----
const F=V(0,0,2.5),front={};const grp=(k,f)=>{const g=new T.Group();g.position.copy(F);S.add(g);front[k]={g,n:0,...f(g)}};
const brickT=(a,b,c)=>{const k=document.createElement('canvas');k.width=k.height=16;const x=k.getContext('2d');let n=41;const f=()=>(n=(n*16807)%2147483647)/2147483647;x.fillStyle=c;x.fillRect(0,0,16,16);for(let y=0;y<4;y++)for(let i=-1;i<3;i++){const X=i*8+(y%2?4:0);x.fillStyle=f()<.5?a:b;x.fillRect(X,y*4,7,3);x.fillStyle='#ffffff14';x.fillRect(X,y*4,7,1)}const t=new T.CanvasTexture(k);t.magFilter=T.NearestFilter;return t};
// a furnace of dark brick, three blocks each way: things drop in at the top and come back out of its mouth
grp('furnace',g=>{g.position.z=3.9;const brick=new T.MeshLambertMaterial({map:brickT('#7a3f3a','#653230','#2f1a1d'),opacity:0}),edge=new T.MeshLambertMaterial({map:brickT('#4a3d66','#3b3054','#1f182e'),opacity:0});for(let y=0;y<3;y++)for(const x of[-1,1])for(const z of[-1,1])SHOP.box(1,.97,1,y===1?brick:edge,x,y*.97+.48,z,g);for(let y=0;y<3;y++){SHOP.box(1,.97,.94,y===1?edge:brick,0,y*.97+.48,1,g);for(const x of[-1,1])SHOP.box(.94,.97,1,y===1?edge:brick,x,y*.97+.48,0,g)}SHOP.box(1.04,1.5,.9,brick,0,2.15,-1,g);SHOP.box(1.04,.45,.9,edge,0,.22,-1,g);SHOP.box(1.04,2.1,1.04,edge,0,1.05,0,g);
 for(const y of[.05,2.9])for(const[x,z,w,d]of[[0,-1.47,3,.1],[0,1.47,3,.1],[-1.47,0,.1,3],[1.47,0,.1,3]])SHOP.box(w,.16,d,edge,x,y,z,g);const hot=new T.MeshBasicMaterial({color:'#ff7a22',opacity:.55});SHOP.box(1,.06,1,hot,0,2.45,0,g);SHOP.box(1,.96,.06,hot,0,.92,-1.3,g);for(const x of[-1.475,1.475])for(const z of[-.25,0,.25])SHOP.box(.02,.5,.09,hot,x,1.45,z,g);for(const x of[-.3,0,.3])SHOP.box(.07,.94,.07,SHOP.M.iron,x,.92,-1.44,g);return{hot}});
// its gentler cousin: a round clay bread oven on a stone plinth, with a flue to drop things in and a sill for the dish it copies
grp('oven',g=>{g.position.z=3.9;const clay=new T.MeshLambertMaterial({map:brickT('#c98a5c','#b9774c','#8a5638'),opacity:0}),foot=new T.MeshLambertMaterial({map:brickT('#8f8a80','#7f7a72','#5b5650'),opacity:0});clay.map.wrapS=clay.map.wrapT=T.RepeatWrapping;clay.map.repeat.set(9,4);
 for(const x of[-1,0,1])for(const z of[-1,0,1])SHOP.box(1,.9,1,foot,x,.45,z,g);SHOP.box(3,.08,3,M.brass,0,.93,0,g);
 const dome=new T.Mesh(new T.SphereGeometry(1.36,28,14,0,TAU,0,Math.PI/2),clay);dome.position.y=.96;dome.scale.y=1.12;g.add(dome);const band=new T.Mesh(new T.TorusGeometry(1.345,.045,8,40),M.brass);band.rotation.x=Math.PI/2;band.position.y=1.16;g.add(band);
 const fl=new T.Mesh(new T.CylinderGeometry(.34,.44,.6,16,1,true),new T.MeshLambertMaterial({color:'#a9683f',opacity:0,side:T.DoubleSide}));fl.position.y=2.6;g.add(fl);const rim=new T.Mesh(new T.TorusGeometry(.35,.05,8,24),M.brass);rim.rotation.x=Math.PI/2;rim.position.y=2.9;g.add(rim);
 const hot=new T.MeshBasicMaterial({color:'#ff9a3c',opacity:.6});const fh=new T.Mesh(new T.CircleGeometry(.33,20),hot);fh.rotation.x=-Math.PI/2;fh.position.y=2.72;g.add(fh);
 const a=new T.Shape();a.moveTo(-.46,0);a.lineTo(-.46,.42);a.absarc(0,.42,.46,Math.PI,0,true);a.lineTo(.46,0);const am=new T.Mesh(new T.ShapeGeometry(a,16),hot);am.position.set(0,.98,-1.415);am.rotation.y=Math.PI;g.add(am);
 for(let i=0;i<=8;i++){const q=i/8*Math.PI,b=SHOP.box(.26,.2,.34,foot,Math.cos(q)*.57,1.4+Math.sin(q)*.57,-1.28,g);b.rotation.z=q}for(const x of[-.57,.57])for(const y of[1.06,1.25])SHOP.box(.2,.19,.34,foot,x,y,-1.28,g);
 return{hot}});
const beam=new T.Mesh(new T.CylinderGeometry(.03,.07,1,10,1,true),new T.MeshBasicMaterial({color:'#fff',transparent:true,opacity:0,depthWrite:false,blending:T.AdditiveBlending}));S.add(beam);let beamK=0;const beamTo=V(0,0,2);
const shine=(p,k=1)=>{beamTo.copy(p);beamK=k};
const drops=Array.from({length:9},()=>{const m=new T.Mesh(new T.SphereGeometry(.07,10,8),new T.MeshBasicMaterial({color:'#ff8a30',opacity:.6}));m.visible=false;S.add(m);return m}),drop=(i,p)=>{drops[i].visible=true;drops[i].position.copy(p)};
// ---- jobs ----
const sorted=['gold','apple','emerald','cobble','diamond','bread'];let turn=0;
const smelt=['ore','cobble'],smelted={ore:'iron',cobble:'stone'};
const JOB={
 Fabrico:{every:2.6,in:()=>[ID.planks,ID.cobble,ID.iron,ID.redstone],out:()=>ID.piston},
 Instrumentum:{every:1.7,in:()=>[ID.stone],out:()=>ID.bricks},
 Perditio:{every:1.5,in:()=>[ID.cobble],out:()=>ID.gravel},
 Aqua:{every:2,in:()=>[[ID.powder,ID.concrete],[ID.moss,ID.cobble]][turn%2].slice(0,1),out:k=>k[0]===ID.powder?ID.concrete:ID.cobble}};
let work=[],next=0;const mouthIn=inS.mouth,core=V(0,0,0);
// life of one piece of work: 0-1 down the stream, 1-1.25 through the Spout, 1.25-2.5 held in the Engine, 2.5-2.75 out, 2.75-3.75 away
function jobs(dt){const J=JOB[st.key],run=J&&!feed&&st.busy&&!st.rest&&st.fold<=0&&!old.visible;if(run&&t>next){const sp=Math.max(.5,st.v);next=t+J.every/sp;turn++;const w={J,a:0,in:null,from:null,spun:rnd()*6,acted:0,ring:turn%3};if(J.in)w.in=J.in();else{const r=J.act();if(r){w.in=[r[0]];w.from=r[1];w.a=1.25;w.acted=1}else w.gone=1}if(!w.gone)work.push(w)}
 core.set(0,st.item,0);work=work.filter(w=>{w.a+=dt*(.75+.45*st.v)*(w.J.quick?1.25:1);const J=w.J,n=w.in.length;
  // work lent to another device: there, through it, and back
  if(J.via&&w.a>=1.9&&(w.b||0)<1){const[p0,p1,stay,c]=J.via,len=1.5+stay;w.a=1.9;w.b=(w.b||0)+dt*(.6+.4*st.v)/len;const u=w.b*len,hop=(a,b,q,k)=>{const e=ease(q);tmp.copy(a).lerp(b,e);tmp.y+=Math.sin(e*3.14)*.7;put(k,tmp,.55,t*3,.2)};if(u<.75)w.in.forEach((k,i)=>{const q=Math.min(1,Math.max(0,(u-i*.07)/(.75-.07*(w.in.length-1))));if(q<1)hop(core,p0,q,k)});else if(!w.fed){w.fed=1;burst(p0,c,18,1);front[J.front].heat=1.3}else if(u>.75+stay){if(!w.back){w.back=1;burst(p1,c,14,.9)}hop(p1,core,Math.min(1,(u-.75-stay)/.75),J.out(w.in))}return true}
  const a=w.a;
  if(a>=1.9&&!w.turned){w.turned=1;if(J.out||J.act)burst(core,E.c1,12);if(J.act&&!w.acted){J.act();w.acted=1;if(!J.out)return false}}
  w.in.forEach((k,i)=>{const lag=i*.13;if(a<1+lag&&a-lag>0&&!w.from){const q=ease(Math.min(1,a-lag)*.5+.5*(a-lag));inL.q.getPoint(Math.min(1,a-lag),tmp);put(k,tmp,.58*Math.min(1,(1+lag-a)*6+.25)*Math.min(1,(a-lag)*6),w.spun+a*3,.2)}
   else if(a>=1.25&&a<1.9){const e=ease((a-1.25)/.3),s=n>1?.5:.62,an=i/n*TAU+t*2,r=n>1?.3*(1-ease((a-1.5)/.4)):0;if(w.from){tmp.copy(w.from).lerp(core,ease((a-1.25)/.6));tmp.y+=Math.sin(ease((a-1.25)/.6)*3.14)*.5;put(k,tmp,.5,t*3,.3)}else if(J.rings){const rr=[.74,.52,.32][w.ring];tmp.set(Math.cos(a*3+w.spun)*rr,[2.02,2.16,2.3][w.ring]+.02,Math.sin(a*3+w.spun)*rr);put(k,tmp,.34*e,t*2)}else{tmp.set(Math.cos(an)*r,core.y,Math.sin(an)*r);put(k,tmp,s*e,t*2+i,J.flip?t*4:.15)}}});
  if(J.out&&a>=1.9&&(!J.via||w.b>=1)){const k=J.out(w.in);if(a<2.5){const e=J.rings?1:Math.min(1,(a-1.9)*7)*Math.min(1,(2.5-a)*5);if(J.rings){const rr=[.74,.52,.32][w.ring];tmp.set(Math.cos(a*3+w.spun)*rr,[2.02,2.16,2.3][w.ring]+.02,Math.sin(a*3+w.spun)*rr);put(k,tmp,.34*Math.min(1,(2.5-a)*5),t*2)}else put(k,core,(J.quick?.5:.75)*e,t*2,J.flip?0:.15)}else if(a>=2.75){const q=Math.min(1,a-2.75);outL.q.getPoint(q,tmp);const z=.6*Math.min(1,q*7+.15)*Math.min(1,(1-q)*6);put(k,tmp,z,w.spun+a*3,.2);if(J.two&&q>.1){outL.q.getPoint(q-.1,tmp);put(k,tmp,z,w.spun+a*3+1,.2)}}}
  return a<(J.out?3.75:2.6)});
 const use=!!J&&!old.visible&&!feed;inL.u.k.value+=((use&&J.in?.62:.0)-inL.u.k.value)*Math.min(1,dt*3);outL.u.k.value+=((use&&J.out?.62:.0)-outL.u.k.value)*Math.min(1,dt*3);for(const s of[inL,outL]){s.u.t.value=t;s.u.c.value.lerp(E.c1,Math.min(1,dt*2));s.m.visible=s.u.k.value>.02}
 for(const s of[inS,outS])s.g.visible=!old.visible&&!feed;
 for(const k in front){const f=front[k],on=!old.visible&&(feed?feed===k:J&&J.front===k);f.v=(f.v||0)+((on?1:0)-(f.v||0))*Math.min(1,dt*4);f.g.visible=f.v>.03;f.g.scale.setScalar(Math.max(.03,f.v))}

 for(const k of['furnace','oven']){const f=front[k];f.heat=Math.max(0,(f.heat||0)-dt*.55);const h=.55+.45*Math.min(1,f.heat)+.05*Math.sin(t*13);f.hot.color.setRGB(h*1.15,h*(k==='furnace'?.46:.62),h*.16);f.hot.opacity=.35+.4*Math.min(1,f.heat)}
 beamK=Math.max(0,beamK-dt*1.7);beam.visible=beamK>.02&&!!J&&!feed;if(beam.visible){const o=E.orb.position;tmp.copy(beamTo).sub(o);const L=tmp.length();beam.position.copy(o).addScaledVector(tmp,.5);beam.quaternion.setFromUnitVectors(V(0,1,0),tmp.normalize());beam.scale.set(1+beamK,L,1+beamK);beam.material.opacity=Math.min(1,beamK)*.75;beam.material.color.copy(E.c1)}}
const sill=new T.Mesh(ITEMS.list[ID.cake].geo,im);sill.position.set(-1.02,1.27,-1.25);sill.rotation.y=-2.4;sill.scale.setScalar(.6);front.oven.g.add(sill);
// ---- the furnace and the oven need no Engine: a Spout over the top drops things in, and a chest before the mouth catches them ----
let feed='',fw=[],fnext=0;const feedS=new T.Group(),FZ=3.9;S.add(feedS);const fOut=(()=>{const c=SHOP.chest(0,FZ-2,0);S.remove(c);feedS.add(c);const o=SHOP.spout({position:V(0,0,FZ-2),rotation:{y:0}},0,.45,0,'Draw');S.remove(o.g);feedS.add(o.g);return{c,o}})();
const topS=new T.Group();topS.position.set(0,2.97,FZ);feedS.add(topS);{const cy=(a,b,h,y,m,o)=>{const q=new T.Mesh(new T.CylinderGeometry(a,b,h,20,1,!!o),m);q.position.y=y;topS.add(q);return q};cy(.4,.15,.36,.72,M.brass,1).material.side=T.DoubleSide;const rr=(r,y,w)=>{const q=new T.Mesh(new T.TorusGeometry(r,w,8,28),M.brass);q.rotation.x=Math.PI/2;q.position.y=y;topS.add(q)};rr(.4,.9,.045);rr(.16,.5,.035);rr(.42,.05,.05);cy(.13,.13,.14,.47,SHOP.glowM(SHOP.SIG.Welcome,.5));cy(.12,.2,.3,.27,M.brass,1);for(let i=0;i<4;i++){const a=i*Math.PI/2+Math.PI/4,q=SHOP.box(.06,.62,.06,M.brass,Math.cos(a)*.38,.32,Math.sin(a)*.38,topS);q.rotation.y=-a}}
const signT=(()=>{const q=SHOP.spout({position:V(0,0,0),rotation:{y:0}},0,0,0,'Welcome');S.remove(q.g);q.s.position.set(0,1.45,0);topS.add(q.s);return q.s})();
const fin=stream([V(-6,6.6,8.5),V(-3.4,6,6.6),V(-1.2,5.4,4.7),V(0,4.7,FZ),V(0,3.85,FZ)],'#ffb35a'),fm=fOut.o.mouth,fout=stream([fm.clone(),fm.clone().setY(2.1),V(2.6,3.2,1.2),V(5,4.6,-.6),V(7.6,5.8,-2)],'#ffcf8a');
const FEED={furnace:{every:2.2,stay:1.3,mouth:V(0,.95,2.3),in:()=>[ID[smelt[turn%2]]],out:k=>k===ID.ore?ID.iron:ID.stone},oven:{every:3.2,stay:1.9,mouth:V(0,1.35,2.4),in:()=>[ID.wheat,ID.egg,ID.sugar,ID.milk],out:()=>ID.cake}};
function feeding(dt){feedS.visible=!!feed;const F0=FEED[feed];for(const s of[fin,fout]){s.u.k.value+=((feed?.62:0)-s.u.k.value)*Math.min(1,dt*3);s.u.t.value=t;s.m.visible=s.u.k.value>.02}if(!feed){fw=[];return}fOut.o.tick(t,dt,cam);topS.rotation.y=0;signT.rotation.y=Math.atan2(cam.position.x,cam.position.z-FZ)+Math.sin(t*.8)*.3;signT.position.y=1.45+Math.sin(t*1.4)*.04;
 if(t>fnext){fnext=t+F0.every;turn++;const k=F0.in();fw.push({k,o:F0.out(k[0]),a:0})}
 fw=fw.filter(w=>{w.a+=dt;const S1=1.7,n=w.k.length,end=S1+(n-1)*.16+.45,o=end+F0.stay;w.k.forEach((k,i)=>{const a=w.a-i*.16;if(a<=0)return;if(a<S1){const q=a/S1;fin.q.getPoint(q,tmp);put(k,tmp,.6*Math.min(1,q*7+.1),t*2+i,.2)}else if(a<S1+.4){const q=(a-S1)/.4;tmp.set(0,3.85-1.3*q*q,FZ);put(k,tmp,.5*(1-q*.45),t*3,.2)}});
  if(w.a>end-.1&&!w.f){w.f=1;front[feed].heat=1.4;burst(V(0,3,FZ),'#ffb35a',16,1)}
  if(w.a>o){const q=(w.a-o)/.6;if(!w.p){w.p=1;burst(F0.mouth,'#ffcf8a',14,.9);fOut.c.userData.open=1.1}if(q<1){tmp.copy(F0.mouth).lerp(V(0,.6,FZ-2),q);tmp.y+=Math.sin(q*3.14)*.55;put(w.o,tmp,.55,t*3,.2)}else{const z=(w.a-o-1.1)/1.9;if(z>0&&z<1){fout.q.getPoint(z,tmp);put(w.o,tmp,.58*Math.min(1,z*7+.1)*Math.min(1,(1-z)*6),t*2,.2)}}}
  return w.a<o+3})}
const FSAY={furnace:['The Infernal Furnace, with no Engine','A Spout sits over the open top and drops things in. The furnace throws what it makes into the chest in front of its mouth, as it always has, and a second Spout takes it back to the storm. The Spout only lets in what will smelt, because the furnace burns up anything else.'],oven:['The oven, with no Engine','The oven bakes whatever dish you set on its sill. A Spout over the flue drops in wheat, sugar, an egg and milk, and the cake lands in the chest in front.']};
function setFeed(k){if(old.visible)toggleOld();feed=k;fw=[];fnext=t+.5;work=[];E.root.visible=mm.visible=!k;for(const n of['furnace','oven'])$(n).setAttribute('aria-pressed',n===k)}
// ---- choosing ----
const SAY={empty:['It only ticks','With nothing in its jars the Engine folds shut around a spark. It has no opinion of its own. Give it an essentia and it opens as something else.'],
 Fabrico:['Fabrico: it crafts','Three arms hold and three arms tap, like six hands at a bench. The Pattern Crafter still has recipes that repeat one ingredient. This is for recipes that mix several things, such as a piston. Set how many to keep, and it stops when it has them. Baking belongs to the oven.'],
 Instrumentum:['Instrumentum: it cuts','The plates fold out flat and the whole crown spins as one great saw. You choose the shape you want, and it cuts stone as a stonecutter does, with nobody standing at it.'],
 Perditio:['Perditio: it crushes','Every plate turns edge-on and becomes a saw. It only works on what you hand it. Breaking blocks is still for golems and the Arcane Bore.'],
 Aqua:['Aqua: it washes','The plates droop like a lily and the water runs down them over whatever it holds. Concrete powder sets hard, and mossy stone comes out clean. Carrying liquids is a pipe’s job, so it no longer does that.'],
 idle:['Not enough to go on','On its own, this essentia gives the Engine nothing to do.']};
// what the Engine actually does with each, as set out in the design
const DOES={Fabrico:'Crafts recipes with mixed ingredients, and arcane workbench recipes. Stops at the number you set.',Perditio:'Crushes items, such as cobblestone into gravel.',Aqua:'Washes items, such as concrete powder into concrete.',Instrumentum:'Cuts stone into bricks, slabs and stairs, as a stonecutter does.',
 empty:'Nothing. An empty Engine only waits.'};
const doesNow=()=>DOES[st.key]||DOES[picked[0]]||'';
let picked=[],extra='';const names=['Fabrico','Perditio','Aqua','Instrumentum'];
const say=()=>{$('does').textContent=old.visible||extra?'':doesNow();const s=SAY[st.key];$('name').textContent=old.visible?'The old look':extra?extra[0]:s[0];$('text').textContent=old.visible?'A wooden box with gears and two hoops. It looked the same whatever it was doing, and only the jar changed colour.':extra?extra[1]:s[1]};
for(const k of['furnace','oven'])$(k).onclick=()=>{if(feed===k){choose(['Fabrico']);return}stopTour();picked=[];setFeed(k);marks();extra=FSAY[k];say();look(V3.feed)};
function choose(l,keep){if(feed)setFeed('');picked=l;work=[];if(JOB[st.key])beamK=0;E.set(l);next=t+1.35;extra='';if(old.visible)toggleOld();if(!keep)stopTour();marks();say();look(V3[st.key]||V3.any)}
function marks(){for(const b of $('list').querySelectorAll('button'))b.setAttribute('aria-pressed',b.dataset.k===[...picked].sort().join('+'));for(const b of $('jars').querySelectorAll('button'))b.setAttribute('aria-pressed',picked.includes(b.dataset.n))}
for(const n of names){const b=document.createElement('button');b.dataset.n=n;b.id='j-'+n;b.textContent=n;b.style.setProperty('--c',ENGINE.ASP[n]);b.onclick=()=>choose(picked.includes(n)?[]:[n]);$('jars').append(b)}
for(const[h,ks]of[['',names]]){const t=document.createElement('h3');t.textContent=h;if(h)$('list').append(t);for(const k of ks){const b=document.createElement('button'),n=document.createElement('b'),l=k.split('+');b.dataset.k=k;for(const x of l){const i=document.createElement('i');i.style.setProperty('--c',ENGINE.ASP[x]);n.append(i)}n.append(l.join(' and '));b.append(n,DOES[k]);b.onclick=()=>{choose(l);if(innerWidth<=1000)guide(false)};$('list').append(b)}}
function guide(on){$('guide').hidden=!on;$('book').setAttribute('aria-pressed',on)}$('book').onclick=()=>guide($('guide').hidden);guide(innerWidth>1000);
{const b=document.createElement('button');b.id='clear';b.textContent='Empty the jars';b.onclick=()=>choose([]);$('jars').append(b)}
// camera: [turn, lift, distance, height looked at, and how far towards the work in front]
const V3={any:[-.55,.24,6.1,1.4,.1],front:[-.7,.3,7,1.25,.6],pin:[.62,.16,4.6,1.15,.2],waste:[2.3,.24,4.4,.95,0]};for(const k in JOB)if(JOB[k].front)V3[k]=V3.front;V3.feed=[-2.1,.3,9,1.75,3];V3.empty=V3.idle=[-.55,.2,6,1.3,.1];
const view={a:-.9,e:.3,r:9,y:1.35,z:.3,hold:0};let aim=null;function look(v){const o={a:v[0],e:v[1],r:v[2],y:v[3],z:v[4]};o.a=view.a+(((o.a-view.a+Math.PI)%TAU+TAU)%TAU-Math.PI);aim=o}
$('pin').onclick=()=>{stopTour();st.pin=st.pin?0:1;$('pin').setAttribute('aria-pressed',!st.pin);$('pin').textContent=st.pin?'Pull the Governor’s pin':'Put the pin back';if(!picked.length)choose(['Fabrico']);look(V3.pin);extra=st.pin?['The Governor is back','The brass balls settle. When the flux climbs too high the Engine finishes what it holds and rests until the air clears.']:['The Governor is slipped','The balls fly out flat, the whole Engine shakes, and it works more than twice as fast. Flux pours off it and nothing will stop it now.'];say()};
$('waste').onclick=()=>{stopTour();st.waste=st.waste?0:1;$('waste').setAttribute('aria-pressed',!!st.waste);$('waste').textContent=st.waste?'Remove the waste jar':'Fit a waste jar';if(!picked.length)choose(['Fabrico']);look(V3.waste);extra=st.waste?['The waste is caught','A jar at the port draws off the strain as Vitium before it reaches the aura, so the Engine hardly ever has to rest.']:['The port is open','Without a jar, the strain goes back to the aura as flux.'];say()};
function toggleOld(){if(feed)setFeed('');old.visible=!old.visible;E.root.visible=!old.visible;mm.visible=!old.visible;$('old').setAttribute('aria-pressed',old.visible);$('old').textContent=old.visible?'Back to the new look':'Compare the old look'}
$('old').onclick=()=>{stopTour();toggleOld();extra='';if(old.visible){old.userData.busy=1;work=[];look([-.55,.24,7.2,1.35,.1])}say()};
const ORDER=[['Fabrico'],['Perditio'],['Aqua'],['Instrumentum'],[]];let tour=0,ti=0;
const stopTour=()=>{tour=0;$('tour').setAttribute('aria-pressed',false)},goTour=()=>{tour=1;ti=t;ORDER.i=0;choose(ORDER[0],1);$('tour').setAttribute('aria-pressed',true)};$('tour').onclick=()=>tour?stopTour():goTour();
// ---- soft glow, as in the conduit mockup: only surfaces marked as glowing spread light ----
const glow=(()=>{const q=new T.Mesh(new T.PlaneGeometry(2,2)),s=new T.Scene(),c=new T.Camera();q.frustumCulled=false;s.add(q);const vs='varying vec2 u;void main(){u=uv;gl_Position=vec4(position.xy,0.,1.);}',mk=(f,u)=>new T.ShaderMaterial({uniforms:u,vertexShader:vs,fragmentShader:f,depthTest:false,depthWrite:false});
 const pickM=mk('uniform sampler2D a;uniform vec2 d;varying vec2 u;void main(){vec3 c=vec3(0.);for(int i=0;i<4;i++){vec2 o=vec2(i<2?-1.:1.,(i==0||i==2)?-1.:1.)*d;vec4 q=texture2D(a,u+o);c+=clamp(q.rgb,0.,1.)*clamp(q.a,0.,1.);}gl_FragColor=vec4(c*.25,1.);}',{a:{value:null},d:{value:new T.Vector2()}});
 const blur=mk('uniform sampler2D a;uniform vec2 d;varying vec2 u;void main(){vec3 c=texture2D(a,u).rgb*.2;for(int i=1;i<6;i++){float f=float(i),w=.17*exp(-f*f*.09);c+=(texture2D(a,u+d*f).rgb+texture2D(a,u-d*f).rgb)*w;}gl_FragColor=vec4(c,1.);}',{a:{value:null},d:{value:new T.Vector2()}});
 const mix=mk('uniform sampler2D a,b;varying vec2 u;void main(){vec3 x=texture2D(a,u).rgb,y=texture2D(b,u).rgb*.6;float g=1.-.5*dot(u-.5,u-.5)*2.;gl_FragColor=vec4((x+y*(1.-x*.75))*g,1.);}',{a:{value:null},b:{value:null}});
 let A,B,C,w=0,h=0;const pass=(m,to)=>{q.material=m;R.setRenderTarget(to);R.render(s,c)};
 return{draw(){const W=cv.width,H=cv.height;if(W!==w||H!==h){w=W;h=H;for(const t of[A,B,C])t&&t.dispose();A=R.capabilities.isWebGL2?new T.WebGLMultisampleRenderTarget(W,H):new T.WebGLRenderTarget(W,H);const o={depthBuffer:false};B=new T.WebGLRenderTarget(Math.max(1,W>>2),Math.max(1,H>>2),o);C=B.clone()}
  R.setRenderTarget(A);R.render(S,cam);const b=blur.uniforms;pickM.uniforms.a.value=A.texture;pickM.uniforms.d.value.set(1/w,1/h);pass(pickM,B);for(const k of[1,2.3]){b.a.value=B.texture;b.d.value.set(k*4/w,0);pass(blur,C);b.a.value=C.texture;b.d.value.set(0,k*4/h);pass(blur,B)}mix.uniforms.a.value=A.texture;mix.uniforms.b.value=B.texture;pass(mix,null)}}})();
// ---- one step of time ----
let rested=0;
function step(dt){t+=dt;if(tour&&t-ti>9){ti=t;ORDER.i=(ORDER.i+1)%ORDER.length;choose(ORDER[ORDER.i],1)}used.fill(0);E.tick(dt,cam);if(old.visible)old.userData.busy=1;jobs(dt);feeding(dt);motes(dt);for(const m of SHOP.movers)m.userData.tick(t,dt);for(const s of[inS,outS])s.tick(t,dt,cam);
 if(!!st.rest!==!!rested&&picked.length&&!feed&&!old.visible){rested=st.rest;if(rested){extra=['The Governor bids it rest','The flux has climbed too high, so the Engine has put its work down. It will start again when the air clears.'];say()}else if(extra&&extra[0].includes('rest')){extra='';say()}}
 pools.forEach((a,k)=>{for(let i=used[k];i<a.length;i++)a[i].visible=false})}
function camera(dt){if(aim){const k=Math.min(1,dt*2.2);let far=0;for(const n in aim){view[n]+=(aim[n]-view[n])*k;far+=Math.abs(aim[n]-view[n])}if(far<.01)aim=null}if(!calm&&!view.hold){view.a+=dt*.03;if(aim&&aim.a!==undefined)aim.a+=dt*.03}
 const r=view.r*(cam.aspect<1.15?1+(1.15-cam.aspect)*.7:1);cam.position.set(Math.sin(view.a)*Math.cos(view.e)*r,Math.max(.3,view.y+Math.sin(view.e)*r),view.z+Math.cos(view.a)*Math.cos(view.e)*r);cam.lookAt(0,view.y,view.z);cam.updateMatrixWorld()}
const pts=new Map();let gap=0;const zoom=k=>{if(aim)delete aim.r;view.r=Math.max(2.2,Math.min(16,view.r*k))};
cv.onpointerdown=e=>{cv.setPointerCapture(e.pointerId);pts.set(e.pointerId,[e.clientX,e.clientY]);view.hold=1;gap=0;if(aim){delete aim.a;delete aim.e}};
cv.onpointermove=e=>{const p=pts.get(e.pointerId);if(!p)return;if(pts.size===1){view.a-=(e.clientX-p[0])*.006;view.e=Math.max(-.08,Math.min(1.45,view.e+(e.clientY-p[1])*.005))}pts.set(e.pointerId,[e.clientX,e.clientY]);if(pts.size===2){const[a,b]=[...pts.values()],d=Math.hypot(a[0]-b[0],a[1]-b[1]);if(gap)zoom(gap/d);gap=d}};
cv.onpointerup=cv.onpointercancel=e=>{pts.delete(e.pointerId);gap=0;if(!pts.size)view.hold=0};cv.addEventListener('wheel',e=>{e.preventDefault();zoom(1+e.deltaY*.001)},{passive:false});
function size(){const r=$('stage').getBoundingClientRect();R.setSize(r.width,r.height,false);mu.px.value=cv.height*1.3;cam.aspect=r.width/Math.max(1,r.height);cam.updateProjectionMatrix();draw(0)}
function draw(dt){camera(dt);glow.draw()}
let last=0,frames=0,since=0,slow=0;
function frame(ms){requestAnimationFrame(frame);const dt=Math.min(.033,(ms-last)/1000||0);last=ms;step(dt);draw(dt);frames++;if(ms-since>800){const f=frames*1000/(ms-since);frames=0;since=ms;if(!document.hidden&&f<42&&sharp>.7){if(++slow>2){slow=0;sharp=Math.max(.7,sharp*.82);R.setPixelRatio(sharp);size()}}else slow=0}}
if(calm)choose(['Fabrico'],1);else goTour();for(let i=0;i<70;i++)step(.03);size();if(aim){Object.assign(view,aim);aim=null}new ResizeObserver(size).observe($('stage'));$('note').hidden=true;
window.mock={E,st,step,choose,stopTour,look:v=>{look(Array.isArray(v)?v:V3[v]||V3.any);Object.assign(view,aim);aim=null},run(s){for(let i=0;i<s*40;i++)step(.025);draw(0)},keys:Object.keys(ENGINE.POSE)};
const note=$('note'),tell=(m,ask)=>{note.hidden=!m;note.firstChild.textContent=m||'';$('again').hidden=!ask};let back=0;
cv.addEventListener('webglcontextlost',e=>{e.preventDefault();tell('The graphics card dropped this page. Starting it again…');back=setTimeout(()=>tell('The graphics card dropped this page.',true),3000)});
cv.addEventListener('webglcontextrestored',()=>{clearTimeout(back);location.reload()});
if(!/[?&]still/.test(location.search))requestAnimationFrame(frame);
}
