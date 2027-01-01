// The network: rings joined by streams, spouts with sigils, and real items that find their own way.
{
const $=i=>document.getElementById(i),T=THREE,{S,M,V,TAU,rnd}=SHOP,ID=ITEMS.id,U=STORM.U,cv=$('c');
const calm=matchMedia('(prefers-reduced-motion: reduce)').matches,ease=x=>x<0?0:x>1?1:x*x*(3-2*x);
const R=new T.WebGLRenderer({canvas:cv,antialias:false,powerPreference:'high-performance'});let sharp=Math.min(devicePixelRatio||1,1.5);R.setPixelRatio(sharp);
const cam=new T.PerspectiveCamera(48,1,.1,200);S.add(STORM.g);
let t=0,motus=1,motusOut=false,kitchenFull=false,traffic=1;

// ---- the workshop's places ----
const G=SHOP;
G.crops([[-14,4,'wheat'],[-13,4,'wheat'],[-12,4,'wheat'],[-14,5,'wheat'],[-13,5,'wheat'],[-12,5,'wheat'],[-14,7,'cane'],[-13,7,'cane'],[-12,7,'cane'],[-13,8,'cane'],[-12,8,'cane'],[-11,8,'cane']]);
G.beast(-9,9.6,2.2);G.beast(-7.6,10.2,-1.9);G.beast(-8.3,11.2,.6);
G.fence(-14.5,-1.5,-10.5,-1.5);G.fence(-14.5,-8.5,-10.5,-8.5);G.beast(-12.6,-3.4,.9,true);G.beast(-12.2,-6.4,2,true);
ENGINE.light(R);const E=ENGINE.make(9.4,-7);E.root.rotation.y=Math.PI/4;E.root.userData={open:0};
const bread=DEV.oven(12,-.2,Math.PI/2),crafter=DEV.crafter(6.6,-11.6,0),oven=G.furnace(-3.4,-11.4),benchO=G.bench(0,10);
G.barrel(12.3,6.9);G.barrel(11.3,5.4);G.box(1.3,.12,2.4,M.wood,8.4,.95,8.6,S);for(const a of[-.5,.5])for(const b of[-1,1])G.box(.14,.9,.14,M.dark,8.4+a,.45,8.6+b,S);
const farmC=G.chest(-9,7,-Math.PI/2+1.6),keepC=G.chest(-8.6,-2.2,Math.PI/2),milkC=G.chest(-8.6,-7.2,Math.PI/2),kitC=G.chest(9.9,6.4,-Math.PI/2+.4),offB=G.barrel(3.2,-11.4),cakeC=G.chest(10,-.2,-Math.PI/2);
// golems do the fieldwork
const workers=[DEV.golem([[-10.6,4.4,1.6,ID.wheat],[-9.9,6.3,.5,null],[-10.7,7.2,1.6,ID.cane],[-9.9,7.2,.5,null]]),DEV.golem([[-11,-3.5,2,ID.milk],[-9.5,-6.9,.6,null],[-9.5,-2.5,.5,ID.bucket],[-10.9,-5.9,2,ID.milk],[-9.5,-7.2,.6,null],[-9.5,-2.4,.5,ID.bucket]])];
workers[0].onStop=i=>{if(i%2)farmC.userData.open=1.4};workers[1].onStop=i=>{if(i%3===1)milkC.userData.open=1.4;if(i%3===2)keepC.userData.open=1.4};

const N={};                                     // network nodes: the heart, rings and spouts
const ring=(id,x,y,z)=>N[id]={id,p:V(x,y,z),ring:G.ring(V(x,y,z)),e:[],up:true};
const spout=(id,kind,box,angle,half,reach,name,note)=>{const sp=G.spout(box,angle,half,reach,kind);N[id]={id,p:sp.mouth,sp,box,e:[],up:true,name,note,kind}};
N.heart={id:'heart',p:V(0,2.7,0),e:[],up:true};
ring('A',0,4.3,6.3);ring('B',-6.1,4.7,4.3);ring('C',-6.1,4.5,-4.3);ring('F',0,4.9,-8);ring('E',5.9,4.7,-4.3);ring('D',6.1,4.6,4.3);ring('G',8.6,5.4,-2.6);
N.bench={id:'bench',p:V(0,2,10),e:[],up:true,top:V(0,2,10)};
const P2=Math.PI;
spout('farm','Draw',farmC,0,.48,0,'Farm','Wheat, cane, eggs, apples');spout('keep','Keep',keepC,P2,.48,0,'Cows','16 buckets');spout('milk','Draw',milkC,0,.48,0,'Cows','Milk');
spout('kitchen','Welcome',kitC,0,.48,0,'Kitchen','All food');spout('barrel','Offer',offB,P2,.52,.06,'Barrel','Cobblestone');spout('oven','Make',oven,0,.53,.03,'Furnace','Stone');
const over=(id,kind,box,y,name,note)=>{const sp=DEV.topSpout(V(box.position.x,y,box.position.z),kind);N[id]={id,p:sp.mouth,sp,box,e:[],up:true,name,note,kind}};
spout('engine','Make',E.root,P2,.97,0,'Engine','');over('sugar','Make',crafter,1.92,'Pattern Crafter','Sugar');over('cake','Make',bread,2.97,'Oven','Cake');spout('cakes','Draw',cakeC,0,.48,0,'Oven','Finished cakes');
N.engine.top=V(9.4,2,-7);N.oven.top=oven.userData.top;

// ---- streams ----
const edges=[],EU={t:U.t,px:U.px,power:{value:1}};
const samples=30;
function join(a,b){const A=N[a],B=N[b],p=A.p,q=B.p,d=q.clone().sub(p),side=V(d.z,0,-d.x).normalize().multiplyScalar((edges.length%2?1:-1)*Math.min(.5,d.length()*.07));let pts;
 if(B.ring)pts=[p.clone(),p.clone().lerp(q,.33).addScaledVector(side,1).add(V(0,a==='heart'?.5:.35,0)),p.clone().lerp(q,.68).addScaledVector(side,-.6).add(V(0,a==='heart'?.75:.3,0)),q.clone()];
 else pts=[p.clone(),p.clone().lerp(q,.4).setY(p.y+.35),q.clone().lerp(p,.16).setY(q.y+1.5),q.clone().add(V(0,.55,0)),q.clone()];
 const c=new T.CatmullRomCurve3(pts,false,'centripetal'),L=c.getLength(),F=c.computeFrenetFrames(60,false),g=new T.Group();
 const u={...EU,col:{value:new T.Color('#8ff0da')},k:{value:.2},up:{value:1},fat:{value:1}};
 const add=(geo,vs,fs,blend=T.AdditiveBlending)=>{const m=new T.Mesh(geo,new T.ShaderMaterial({uniforms:u,transparent:true,depthWrite:false,side:T.DoubleSide,blending:blend,vertexShader:vs,fragmentShader:fs}));m.renderOrder=3;g.add(m);return m};
 // soft body of light; it thins to a thread when idle
 add(new T.TubeGeometry(c,60,.3,10,false),'uniform float k,fat,t;varying vec2 u;varying vec3 n,e;void main(){u=uv;vec3 p=position-normal*.3*(1.-fat*(.3+.9*k)*(1.+.16*sin(uv.x*18.-t*2.)));vec4 v=modelViewMatrix*vec4(p,1.);n=normalMatrix*normal;e=-v.xyz;gl_Position=projectionMatrix*v;}',
  `uniform float t,k,up,power;uniform vec3 col;varying vec2 u;varying vec3 n,e;void main(){float f=u.x*${L.toFixed(2)};float a=sin(f*3.2-t*5.+sin(u.y*6.283+f)*1.6),b=sin(f*2.1+t*3.6+u.y*12.566),rim=pow(1.-abs(dot(normalize(n),normalize(e))),1.7);float v=(.12+.36*smoothstep(.4,1.,a)+.22*smoothstep(.4,1.,b)+rim*.85)*(.62+.14*k)*up*power;gl_FragColor=vec4(col*v,min(.7,v));}`);
 // three ribbons wound around it, two flowing out and one back
 {const P=[],C=[],X=[],ix=[],W=3,Q=110;for(let j=0;j<W;j++)for(let i=0;i<=Q;i++){const q=i/Q,f=Math.min(60,Math.round(q*60)),p=c.getPointAt(q),n=F.normals[f],b=F.binormals[f],tg=F.tangents[f];for(const s of[-1,1]){P.push(p.x+tg.x*s*.07,p.y+tg.y*s*.07,p.z+tg.z*s*.07);C.push(n.x,n.y,n.z);X.push(b.x,b.y,b.z,j,q,s)}if(i<Q){const o=(j*(Q+1)+i)*2;ix.push(o,o+1,o+2,o+1,o+3,o+2)}}
  const ge=new T.BufferGeometry();ge.setAttribute('position',new T.Float32BufferAttribute(P,3));ge.setAttribute('nn',new T.Float32BufferAttribute(C,3));const ib=new T.InterleavedBuffer(new Float32Array(X),6);ge.setAttribute('bb',new T.InterleavedBufferAttribute(ib,3,0));ge.setAttribute('q',new T.InterleavedBufferAttribute(ib,3,3));ge.setIndex(ix);
  add(ge,`attribute vec3 nn,bb,q;uniform float t,k,fat;varying vec3 w;void main(){float dir=q.x<1.5?1.:-1.,a=q.y*${L.toFixed(2)}*1.5*dir-t*1.6+q.x*2.094,r=fat*(.16+.3*k)*(1.+.2*sin(q.y*20.+t));vec3 p=position+(nn*cos(a)+bb*sin(a))*r*smoothstep(0.,.06,q.y)*smoothstep(1.,.94,q.y);w=q;gl_Position=projectionMatrix*viewMatrix*vec4(p,1.);}`,
   `uniform float t,k,up,power;uniform vec3 col;varying vec3 w;void main(){float d=w.x<1.5?1.:-1.,f=.5+.5*sin(w.y*${L.toFixed(2)}*2.4*d-t*7.+w.x*2.);float v=(.12+.88*f*f*f)*(1.-w.z*w.z)*(.75+.45*k)*up*power;gl_FragColor=vec4(mix(col,vec3(1.),.1*f)*v,v);}`)}
 // specks carried along
 {const n=Math.round(L*16),a=new Float32Array(n*3),b=new Float32Array(n*3);const pts2=[];for(let i=0;i<n;i++){const q=i/n,p=c.getPointAt(q),nx=c.getPointAt(Math.min(1,q+.04));a.set([p.x,p.y,p.z],i*3);b.set([nx.x-p.x,nx.y-p.y,nx.z-p.z],i*3)}const ge=new T.BufferGeometry();ge.setAttribute('position',new T.BufferAttribute(a,3));ge.setAttribute('go',new T.BufferAttribute(b,3));
  const m=new T.Points(ge,new T.ShaderMaterial({uniforms:u,transparent:true,depthWrite:false,blending:T.AdditiveBlending,vertexShader:'attribute vec3 go;uniform float t,k,px,up,power;uniform vec3 col;varying vec3 w;float h(float n){return fract(sin(n*12.9898)*43758.5);}void main(){float i=dot(position,vec3(7.1,3.3,5.7)),f=fract(t*(.5+.5*h(i))+h(i+1.)),a=6.283*h(i+2.)+t;vec3 p=position+go*(h(i+5.)<.5?f:1.-f)+vec3(cos(a),sin(a*1.3),sin(a))*(.1+.34*h(i+3.)*(.4+k));vec4 v=viewMatrix*vec4(p,1.);w=mix(col,vec3(1.,.95,.8),.35)*sin(f*3.14159)*(.3+.9*k)*up*power;gl_PointSize=min(24.,px*(.03+.05*h(i+4.))/-v.z);gl_Position=projectionMatrix*v;}',fragmentShader:'varying vec3 w;void main(){float v=max(0.,1.-length(gl_PointCoord-.5)*2.);gl_FragColor=vec4(w*v,v*v);}'}));m.renderOrder=3;g.add(m)}
 S.add(g);const e={a:A,b:B,c,L,u,g,load:0,mix:new T.Color('#8ff0da'),pts:c.getSpacedPoints(samples)};edges.push(e);A.e.push(e);B.e.push(e)}
for(const s of'heart-A heart-C heart-E A-B B-C C-F F-E E-G G-D D-A A-bench B-farm C-keep C-milk F-oven F-barrel G-engine E-sugar G-cake G-cakes D-kitchen'.split(' '))join(...s.split('-'));

// shortest way through rings that are still standing; remembered until a ring changes
let routes=new Map();
function route(a,b){const key=a+'>'+b;if(routes.has(key))return routes.get(key);const D={[a]:0},from={},open=new Set([a]);let out=null;
 while(open.size){let x=null;for(const o of open)if(x===null||D[o]<D[x])x=o;open.delete(x);if(x===b){out=[];let c=b;while(c!==a){out.unshift(from[c]);c=from[c].a.id===c?from[c].b.id:from[c].a.id}break}
  for(const e of N[x].e){const o=e.a.id===x?e.b:e.a;if(!o.up)continue;if(!o.ring&&o.id!==b&&o.id!=='heart')continue;const d=D[x]+e.L;if(D[o.id]===undefined||d<D[o.id]){D[o.id]=d;from[o.id]=e;open.add(o.id)}}}
 routes.set(key,out);return out}

// ---- journeys: path and start time are fixed when an item leaves ----
let parcels=[],waiting=[];const LUT=110;
function plot(pts){const c=new T.CatmullRomCurve3(pts,false,'centripetal');c.arcLengthDivisions=260;const L=c.getLength(),p=c.getSpacedPoints(LUT);return{L,p}}
function send(k,from,to,done,tag){k=typeof k==='string'?ID[k]:k;if(to==='kitchen'&&kitchenFull)to='heart';const way=route(from,to);if(!way||waiting.length>140){if(tag||waiting.length<30)waiting.push({k,from,to,done,tag,next:t+1});return}launch({k,from,to,done,tag},way,null)}
function launch(o,way,start){const A=N[o.from],B=N[o.to],pts=[],marks=[];if(start)pts.push(start);else if(o.from==='heart'){const a=rnd()*TAU;for(const h of[.62,.45,.28,.12])pts.push(STORM.spot(h,a-h*1.5,t))}else if(A.top)pts.push(A.top.clone());else pts.push(A.p.clone().add(V(0,-.42,0)));
 let at=start?null:o.from;if(start)at=way.at;way.list=way.list||way;const list=way.list;let node=at;if(start&&!list.length&&o.to!=='heart')pts.push(N[at].p.clone());const ids=[node];
 for(const e of list){const fw=e.a.id===node,s=fw?e.pts:[...e.pts].reverse();marks.push({e,i:pts.length});for(let i=fw&&e.a.id==='heart'?4:(start&&node===at&&!marks[1]?0:1);i<(!fw&&e.a.id==='heart'?samples-3:samples);i+=3)pts.push(s[i]);node=fw?e.b.id:e.a.id;ids.push(node);if(!(node==='heart'&&e===list[list.length-1]))pts.push(s[samples])}
 if(o.to==='heart'){const a=rnd()*TAU;for(const h of[.1,.26,.45,.66])pts.push(STORM.spot(h,a-h*1.5,t+4))}else if(!B.sp)pts.push(B.top.clone());else pts.push(B.p.clone().add(V(0,-.42,0)));
 const clean=pts.filter((p,i)=>!i||p.distanceToSquared(pts[i-1])>.0025),{L,p}=plot(clean);
 // where each stream begins along the journey, for its glow and for turning back
 let acc=0;const dist=[0];for(let i=1;i<pts.length;i++)dist.push(acc+=pts[i].distanceTo(pts[i-1]));marks.forEach(m=>m.u=dist[Math.min(m.i,dist.length-1)]/acc);
 const P={...o,p,L,s:0,marks,ids,lane:start?o.lane:(.1+rnd()*.1)*1,spin:rnd()*6,cut:!!start};parcels.push(P);
 if(!start){if(A.box)A.box.userData.open=1.6;if(A.sp)burst(A.p,G.SIG[A.kind]);else if(o.from==='heart')U.pulse.value.y<.2&&rnd()<.15&&STORM.surge(.3)}}
function edgeAt(P){const q=P.s/P.L;let i=0;while(i<P.marks.length-1&&P.marks[i+1].u<=q)i++;return i}   // which stream it is in
function reroute(){routes=new Map();const old=parcels;parcels=[];for(const P of old){if(!P.marks.length){parcels.push(P);continue}const i=edgeAt(P);if(P.ids.slice(i).every(n=>N[n].up)){parcels.push(P);continue}const here=where(P,P.s/P.L).clone(),next=N[P.ids[i+1]].up?P.ids[i+1]:P.ids[i];let to=P.to,w=N[next].up?route(next,to):null;if(!w&&!P.tag&&next!=='heart'&&N[next].up){to='heart';w=route(next,to)}
  if(w)launch({...P,from:next,to,done:to===P.to?P.done:null},{list:w,at:next},here);else waiting.push({k:P.k,from:N[P.from].ring?'heart':P.from,to:P.to,done:P.done,tag:P.tag,next:t+1})}}
const tmp=V(0,0,0),tan=V(0,0,0);
function where(P,q){const x=Math.max(0,Math.min(.9999,q))*LUT,i=Math.floor(x),f=x-i;tmp.copy(P.p[i]).lerp(P.p[i+1],f);tan.copy(P.p[i+1]).sub(P.p[i]);const h=Math.hypot(tan.x,tan.z)+.05,o=P.lane*Math.min(1,q*9,(1-q)*9);tmp.x+=-tan.z/h*o;tmp.z+=tan.x/h*o;tmp.y+=Math.sin(P.spin+P.s*1.1)*.05;return tmp}

// ---- drawing the travelling items: one draw call for each kind ----
const CAP=260,kinds=ITEMS.list.map(k=>{const m=new T.InstancedMesh(k.geo,new T.MeshPhongMaterial({vertexColors:true,opacity:.06,shininess:8,specular:'#222',emissive:'#2a2a2a'}),CAP);m.frustumCulled=false;m.n=0;S.add(m);return m}),O=new T.Object3D();
const put=(k,p,s,ry,rx=0)=>{const m=kinds[k];if(m.n>=CAP||s<=0)return;O.position.copy(p);O.rotation.set(rx,ry,0);O.scale.setScalar(s);O.updateMatrix();m.setMatrixAt(m.n++,O.matrix)};
const TR=4200,tp=new Float32Array(TR*3),tc=new Float32Array(TR*4);let tn=0;const tg=new T.BufferGeometry();tg.setAttribute('position',new T.BufferAttribute(tp,3).setUsage(T.DynamicDrawUsage));tg.setAttribute('c',new T.BufferAttribute(tc,4).setUsage(T.DynamicDrawUsage));
{const m=new T.Points(tg,new T.ShaderMaterial({uniforms:EU,transparent:true,depthWrite:false,blending:T.AdditiveBlending,vertexShader:'attribute vec4 c;uniform float px;varying vec3 w;void main(){vec4 v=viewMatrix*vec4(position,1.);w=c.rgb;gl_PointSize=min(60.,px*c.a/-v.z);gl_Position=projectionMatrix*v;}',fragmentShader:'varying vec3 w;void main(){float v=max(0.,1.-length(gl_PointCoord-.5)*2.);gl_FragColor=vec4(w*v*v+vec3(pow(v,6.)*.3),v);}'}));m.frustumCulled=false;m.renderOrder=3;S.add(m)}
const spark=(p,c,b,s)=>{if(tn>=TR)return;tp[tn*3]=p.x;tp[tn*3+1]=p.y;tp[tn*3+2]=p.z;tc[tn*4]=c.r*b;tc[tn*4+1]=c.g*b;tc[tn*4+2]=c.b*b;tc[tn*4+3]=s;tn++};
// rune bursts at each arrival and departure
const bursts=[...Array(22)].map(()=>{const u={map:{value:STORM.runes},col:{value:new T.Color()},q:{value:1}};const g=new T.RingGeometry(.55,1,40);const m=new T.Mesh(g,new T.ShaderMaterial({uniforms:u,transparent:true,depthWrite:false,side:T.DoubleSide,blending:T.AdditiveBlending,vertexShader:'varying vec3 p;void main(){p=position;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}',fragmentShader:'uniform sampler2D map;uniform vec3 col;uniform float q;varying vec3 p;void main(){float a=atan(p.y,p.x)/6.28318+.5,r=(length(p)-.55)/.45;float v=texture2D(map,vec2(a*12./32.+q*.1,r)).a+smoothstep(.1,0.,abs(r-.95))+smoothstep(.1,0.,abs(r-.05));v*=(1.-q)*(1.-q);gl_FragColor=vec4(col*v*1.3,v);}'}));m.rotation.x=-Math.PI/2;m.visible=false;m.renderOrder=3;S.add(m);return{m,u,s:-9}});let bi=0;
function burst(p,c,size=1){const b=bursts[bi++%bursts.length];b.s=t;b.size=size;b.u.col.value.set(c);b.m.position.copy(p)}

// ---- machines at work: ingredients circle above, then draw together ----
const held={engine:[],sugar:[],oven:[],bench:[]},works=[];
const gather=(at,k)=>{held[at].push({k,a:held[at].length*2.4,s:t,p:0})};
function craft(at,take,makes,len=1.1){const h=held[at],use=h.splice(0,take);works.push({at,use,makes,s:t,d:len})}
function stepWorks(dt){for(const at in held){const m=at==='bench'?benchO:N[at].box;m.userData.busy=held[at].length||works.some(w=>w.at===at)?1:0;const top=N[at].top;if(at==='sugar')continue;const thin=at==='engine'?.5:1;held[at].forEach((o,i)=>{const e=at==='bench'?1:ease((t-o.s)/.7),a=i*TAU/Math.max(3,held[at].length)+t*.9,r=(held[at].length>6?.95:.62)*thin*ease((t-o.s)*2),y=(i%3-1)*.18;tmp.set(top.x+Math.cos(a)*r,top.y+y*e-(1-e)*.95+Math.sin(t*2+i)*.05,top.z+Math.sin(a)*r);put(o.k,tmp,.55*e,-a);if(i%2)spark(tmp,ITEMS.list[o.k].asp,.35,.28)})}
 for(let i=works.length-1;i>=0;i--){const w=works[i],q=(t-w.s)/w.d,top=w.at==='sugar'?N.sugar.p:N[w.at].top,thin=w.at==='engine'?.45:1;if(q>=1){works.splice(i,1);burst(top,'#ffe2a0',1.3);for(let j=0;j<12;j++)flecks.push({p:top.clone(),v:V(rnd()-.5,rnd()*.8,rnd()-.5).multiplyScalar(3),s:t});w.makes();continue}
  if(w.at==='sugar'){spark(top,{r:.7,g:1,b:.9},.4+q*.5,.5);continue}const r=.75*thin*(1-ease(q)),n=w.use.length;w.use.forEach((o,j)=>{const a=j*TAU/n+t*(2+q*9);tmp.set(top.x+Math.cos(a)*r,top.y+Math.sin(q*9+j)*.1,top.z+Math.sin(a)*r);put(o.k,tmp,.58*(1-q*.4),a*1.3);for(let z=1;z<4;z++){const b=a-z*.16;tmp.set(top.x+Math.cos(b)*r,top.y,top.z+Math.sin(b)*r);spark(tmp,ITEMS.list[o.k].asp,.6,.3-z*.05)}});spark(top,{r:1,g:.85,b:.5},q*.9,.5+q*1.5)}}
let flecks=[];
function stepFlecks(dt){flecks=flecks.filter(f=>{const q=(t-f.s)/.9;if(q>1)return false;f.v.y-=dt*3.5;f.p.addScaledVector(f.v,dt);spark(f.p,{r:1,g:.8,b:.4},1-q,.22);return true})}

// ---- the Engine: new essentia in its jars every so often, and a new shape each time ----
const TASK={Fabrico:[['planks','cobble','iron','redstone'],'piston','Crafts pistons'],Perditio:[['cobble'],'gravel','Crushes cobblestone'],Aqua:[['powder'],'concrete','Washes concrete powder'],Instrumentum:[['stone'],'bricks','Cuts stone bricks']},TURN=Object.keys(TASK);let task=0,changeAt=14;
const setTask=i=>{task=i;E.set([TURN[i]]);N.engine.note=TASK[TURN[i]][2];changeAt=t+15};
const feedEngine=()=>{if(t>changeAt||E.st.fold>0)return;const[need,out]=TASK[TURN[task]];let n=0;need.forEach((k,i)=>setTimeoutT(i*.3,()=>send(k,'heart','engine',()=>{gather('engine',ID[k]);if(++n===need.length)setTimeoutT(.8,()=>craft('engine',n,()=>send(out,'engine','heart')))})))};
function stepEngine(dt){E.st.busy=motusOut?0:1;E.st.flux=Math.min(E.st.flux,.8);E.tick(dt,cam);N.engine.top.y=E.st.item;if(t>changeAt&&!held.engine.length&&!works.some(w=>w.at==='engine')&&!parcels.some(p=>p.to==='engine')&&!waiting.some(w=>w.to==='engine'))setTask((task+1)%TURN.length);if(t>changeAt+20){held.engine.length=0}
 for(const w of workers)if(w.item!==null)put(w.item,w.at,.55,w.o.rotation.y)}

// ---- everyday work ----
const pick=a=>a[Math.floor(rnd()*a.length)];let nextJob=.3,stock=0;
const jobs=[
 [5,()=>{const k=pick(['wheat','wheat','cane','egg','apple']);k==='apple'?send(k,'farm','kitchen'):send(k,'farm','heart')}],
 [3,()=>send('milk','milk','heart')],[3,()=>send('bucket','heart','keep')],
 [2,()=>send('cane','heart','sugar',()=>{gather('sugar',ID.cane);setTimeoutT(1,()=>craft('sugar',1,()=>send('sugar','sugar','heart')))})],
 [2,()=>send('cobble','barrel','oven',()=>{gather('oven',ID.cobble);setTimeoutT(1,()=>craft('oven',1,()=>send('stone','oven','heart'),1.4))})],
 [2,()=>send(pick(['bread','apple','cake']),'heart','kitchen')],
 [1.5,()=>send(pick(['gold','iron','diamond','planks','book','pearl','redstone']),'heart','bench',()=>{const k=parcelKind;burst(N.bench.p,'#8ff0da');setTimeoutT(1.2,()=>send(k,'bench','heart'))})],
 [2.2,feedEngine]];
const total=jobs.reduce((a,j)=>a+j[0],0);let parcelKind=0,timers=[];const setTimeoutT=(d,f)=>timers.push({at:t+d,f});
// while you look at one piece, it gets more than its share of the work
const FOCUS={stream:[0,1],spout:[0],Draw:[0],Keep:[1,2],Welcome:[5,5,99],Offer:[4],Make:[4],engine:[7],bench:[6]};
function work(){const f=FOCUS[piece];if(f&&!order&&rnd()<.6){const i=pick(f);return i===99?send('apple','farm','kitchen'):jobs[i][1]()}let r=rnd()*total;for(const[w,f]of jobs)if((r-=w)<0){f();return}}

// ---- asking for 16 cakes ----
let order=null;const open=()=>parcels.filter(p=>p.tag).length+waiting.filter(p=>p.tag).length;
const many=(k,n,a,b,d,done,gap=.28)=>{order.left+=n;for(let i=0;i<n;i++)setTimeoutT(d+i*gap,()=>send(k,a,b,()=>{done&&done();if(order)order.left--},1))};
const drop=k=>{bread.userData.heat=1.2;burst(N.cake.p,ITEMS.list[ID[k]].asp,1)};
const STEPS=[
 {h:'You ask for 16 cakes',p:'The workbench shows the plan: 48 wheat, 32 sugar, 16 eggs and 48 buckets of milk. There is no sugar stored, so it adds 32 sugar cane and a first step.',look:'bench',min:5,go(){held.bench.length=0;for(const k of['wheat','sugar','egg','milk'])gather('bench',ID[k])}},
 {h:'The storm sets the ingredients aside',p:'Nothing else can take them halfway through. The sugar cane leaves first, for Thaumaturge’s Pattern Crafter, which has a Make Sigil for sugar.',look:'sugarWide',min:4,go(){held.bench.length=0;STORM.surge(1);many('cane',4,'heart','sugar',.4,()=>gather('sugar',ID.cane))}},
 {h:'Sugar first',p:'The Pattern Crafter handles recipes that use one ingredient. The sugar then goes straight on to the oven, without stopping at the storm.',look:'sugar',min:3,go(){for(let i=0;i<4;i++)setTimeoutT(.3+i*.9,()=>craft('sugar',1,()=>{send('sugar','sugar','cake',()=>{drop('sugar');if(order)order.left--},1)},.8));order.left+=4}},
 {h:'The rest streams out of the storm',p:'Wheat, eggs and milk find the shortest way. Each floating item here stands for part of a stack. Watch the streams change colour as different items pass.',look:'cakeWide',min:5,go(){const g=k=>()=>drop(k);many('wheat',5,'heart','cake',0,g('wheat'),.45);many('egg',2,'heart','cake',.5,g('egg'),.9);many('milk',6,'heart','cake',.3,g('milk'),.5)}},
 {h:'Sixteen cakes, out of the oven',p:'The oven copies the cake on its sill. Each one lands in the chest in front, and a Draw Spout sends it to you at the workbench, and the empty buckets go back to the cows, where a Keep Spout calls for them.',look:'cake',min:6,go(){order.left+=16;for(let i=0;i<16;i++)setTimeoutT(.6+i*.55,()=>{bread.userData.heat=1.3;burst(V(10.3,1.5,-.2),'#ffcf8a',1);send('cake','cakes','bench',()=>{gather('bench',ID.cake);burst(N.bench.p,'#ff9ad0');if(order)order.left--},1);if(i%3===0)send('bucket','cakes','keep')})}},
 {h:'Your cakes arrive',p:'A player’s request always goes first, ahead of restocking and sorting. Nothing in this factory was special to cakes: set a loaf on the sill and the same pieces make bread.',look:'bench',min:8,go(){}}];
function ask(){if(order)return;timers=timers.filter(x=>!x.order);held.sugar.length=0;order={i:-1,at:0,left:0};parcels=parcels.filter(p=>p.to!=='sugar'&&p.to!=='cake');nextStep()}
function nextStep(){order.i++;if(order.i>=STEPS.length){const h=held.bench.splice(0);h.forEach((o,i)=>setTimeoutT(i*.12,()=>send(o.k,'bench',i%2?'kitchen':'heart')));order=null;$('cakes').textContent='Ask for 16 cakes';show('all');return}const s=STEPS[order.i];order.at=t;order.left=0;say(s.h,s.p);look(s.look);$('cakes').textContent=`Cakes: step ${order.i+1} of ${STEPS.length}`;s.go()}
function stepOrder(){if(!order)return;const s=STEPS[order.i],stuck=waiting.some(w=>w.tag);if(stuck&&!order.stuck){order.stuck=1;say('The job pauses','No stream reaches the next device, so the ingredients wait safely and its Spout glows amber. Mend a ring to carry on.')}else if(!stuck&&order.stuck){order.stuck=0;say(s.h,s.p)}if(t-order.at>s.min&&order.left<=0)nextStep()}

// ---- pieces ----
const PIECES=[
 ['all','Whole workshop','A workshop around the storm','Streams of light carry your real items between the storm and everything around it. You say what each place should do, and items find their own way. There are no routes to draw.'],
 ['stream','Stream','Stream: how items travel','A ribbon of light between two Rings, up to 16 blocks apart. It takes the colour of what is passing through, swells as it gets busy and fades to a thread when idle. Items go both ways at once.'],
 ['ring','Ring','Ring: joins streams','Floating brass hoops that you link with your wand. Touch a third to branch the stream. They turn faster as more passes through, and redstone can close one. Set a Ring into a wall to pass through it.'],
 ['spout','Spout','Spout: where a stream meets a block','A brass funnel that stands beside a chest, an Engine or any machine that accepts items, and feeds in through the side. On an oven or an Infernal Furnace, it sits on top and drops things in. The Sigil floating next to it tells it what to do.'],
 ['Draw','Draw','Draw Sigil: pull items out','Takes items out of a container and sends them to the storm. Here it empties the farm chest as a golem fills it with wheat, sugar cane, eggs and apples.'],
 ['Keep','Keep','Keep Sigil: stay topped up','Holds a set amount. This chest always wants 16 buckets for the cows, so the storm sends more whenever it runs low.'],
 ['Welcome','Welcome','Welcome Sigil: take chosen items','Accepts items by name, mod or aspect. This one takes all food, so apples fly straight from the farm to the kitchen without visiting the storm.'],
 ['Offer','Offer','Offer Sigil: share without moving','Leaves items where they are but lets the storm use them. Cobblestone stays in this barrel until the furnace needs some.'],
 ['Make','Make','Make Sigil: craft on request','Tells the storm what a machine can make. It works with any machine, not only Engines: here an ordinary furnace turns cobblestone into stone.'],
 ['engine','Engine','Engine: the machine that does the work','The essentia in its jars decides its shape and its job. It crafts with Fabrico, crushes with Perditio, washes with Aqua and cuts with Instrumentum. Here the jars are changed every so often, so stay and watch it unfold.'],
 ['bench','Workbench','Stormbound Workbench: ask by hand','Pick a recipe and the ingredients fly out of the storm to you. It can also ask your Engines and other devices for missing parts. Anything left behind goes back to the storm.']];
const VIEWS={golemFarm:[-11,1.1,5.6,-.35,.34,7],golemCows:[-10.4,1.3,-4.7,1.1,.3,7],oven:[11,1.9,-.2,-1.3,.25,7.4],heart:[0,2,0,.42,.25,9],all:[0,3.6,.6,.42,.36,22],stream:[-3,4.6,5.6,-.25,.14,6.2],ring:[-6.1,4.6,4.3,-.5,.22,5],spout:[-8.4,1,7,.35,.3,4.2],Draw:[-9.8,1.5,6.4,.75,.34,7.5],Keep:[-8.9,1.4,-2.6,1.05,.34,7],Welcome:[9.9,1.7,6.4,-.35,.3,6.2],Offer:[.6,1.9,-11.2,.32,.3,7.6],Make:[-3.2,1.7,-11.2,.35,.25,5.4],engine:[9.2,1.65,-6.9,-2.3,.24,6],bench:[0,2.1,9.6,.42,.3,6.8],sugarWide:[4.5,3,-7,.3,.3,13],sugar:[6.6,1.8,-11.2,.3,.24,6.2],cakeWide:[8,3.4,-1,-.75,.32,13.5],cake:[10.8,2.1,-.2,-1.3,.25,7.4],broken:[5,3.4,-1.5,1.05,.5,17]};
const view={x:0,y:4,z:0,a:.42,e:.42,r:25,hold:0};let aim=null,piece='all';
function look(id){const v=VIEWS[id],o={};['x','y','z','a','e','r'].forEach((k,i)=>o[k]=v[i]);o.a=view.a+(((o.a-view.a+Math.PI)%TAU+TAU)%TAU-Math.PI);aim=o}
function say(h,p){$('name').textContent=h;$('text').textContent=p}
function show(id){piece=id;const q=PIECES.find(p=>p[0]===id);say(q[2],q[3]);look(id);for(const b of $('pieces').querySelectorAll('button'))b.setAttribute('aria-pressed',b.dataset.id===id);if(id==='spout'||id==='Draw')setTimeoutT(.8,()=>send('wheat','farm','heart'))}
for(const p of PIECES){const b=document.createElement('button');b.dataset.id=p[0];b.textContent=p[1];if(G.SIG[p[0]])b.style.boxShadow=`inset 0 -4px ${G.SIG[p[0]]}`;b.onclick=()=>{order&&cancel();show(p[0])};$('pieces').append(b)}
function cancel(){order=null;timers=[];for(const k in held)held[k].length=0;works.length=0;parcels.forEach(p=>{if(p.tag){p.tag=0;p.done=null}});waiting=waiting.filter(w=>!w.tag);$('cakes').textContent='Ask for 16 cakes'}

// ---- things that go wrong ----
function toggle(id,quiet){const n=N[id];n.up=!n.up;reroute();const broken=Object.values(N).filter(x=>!x.up);$('break').setAttribute('aria-pressed',broken.length>0);$('break').textContent=broken.length>1?'Mend the rings':broken.length?'Mend the ring':'Break a ring';
 if(!n.up)burst(n.p,'#ffb35a',2);if(quiet)return;if(!n.up)say('A Ring is down','Items already on their way turn round and take the next best route. If a place is cut off completely, its items wait where they are and its Spout glows amber. Nothing is ever dropped.');else say('The Ring is back','Routes are worked out again, once, and then remembered until you build or break something.')}
$('break').onclick=()=>{const b=Object.values(N).filter(x=>!x.up);if(b.length)b.forEach(n=>toggle(n.id));else{toggle('E');if(!order)look('broken')}};
$('full').onclick=()=>{kitchenFull=!kitchenFull;$('full').setAttribute('aria-pressed',kitchenFull);$('full').textContent=kitchenFull?'Empty the kitchen chest':'Fill the kitchen chest';if(!order)look('Welcome');if(kitchenFull){say('The kitchen chest is full','Its Spout glows amber and no more food sets off for it. Space is set aside before an item leaves, so food goes to the storm instead of piling up at the door.');parcels.forEach(p=>{if(p.to==='kitchen')p.ok=1})}else say('Room again','The Spout welcomes food once more.')};
$('motus').onclick=()=>{motusOut=!motusOut;$('motus').setAttribute('aria-pressed',motusOut);$('motus').textContent=motusOut?'Refill the Motus':'Run out of Motus';if(!order)look('all');say(...(motusOut?['The Motus has run out','Streams run on Motus essentia. Without it, deliveries slow to a crawl and the Rings dim, but nothing is locked or lost.']:['Motus is flowing again','The Rings brighten and deliveries pick up speed.']))};
$('cakes').onclick=()=>{if(order)return;for(const b of $('pieces').querySelectorAll('button'))b.setAttribute('aria-pressed',false);ask()};
const choose=(id,f)=>$(id).onclick=e=>{const b=e.target.closest('[data-v]');if(!b)return;$(id).querySelectorAll('[data-v]').forEach(x=>x.setAttribute('aria-pressed',x===b));f(b.dataset.v)};
choose('traffic',v=>{traffic=+v;nextJob=Math.min(nextJob,t+.1)});
$('names').onclick=()=>{const on=$('labels').classList.toggle('off');$('names').setAttribute('aria-pressed',!on)};

// ---- name tags ----
const tags=[];for(const n of Object.values(N)){if(!n.sp&&n.id!=='bench')continue;const b=document.createElement('button'),s=document.createElement('small');const id=n.sp?n.kind:'bench';b.textContent=n.sp?n.kind:'Workbench';if(n.sp)b.append(s);b.style.setProperty('--c',n.sp?G.SIG[n.kind]:'#8ff0da');b.onclick=()=>{order&&cancel();show(id);if(n.id==='sugar')look('sugar');if(n.id==='cake'||n.id==='cakes')look('oven');if(n.id==='engine'){show('engine')}if(n.id==='milk')look('Keep')};$('labels').append(b);tags.push({n,b,s,note:'',p:n.p.clone().add(V(0,n.sp?1.15:1,0))})}
const ABOUT={golemFarm:['Golem: the fieldwork','Golems harvest and replant the crops, and carry what they gather to the chest. From there a Draw Spout sends it to the storm.'],golemCows:['Golem: looking after the cows','A golem under a Husbandry seal milks the cows. It takes empty buckets from one chest and puts full ones in the other.'],oven:['Oven: bakes what is on its sill','A clay cousin of the Infernal Furnace, for dishes with several ingredients. A Spout on top drops them in, and the cakes land in the chest in front.'],sugar:['Pattern Crafter: one ingredient, repeated','Thaumaturge\u2019s own device for simple recipes. Here it turns sugar cane into sugar.']};
// things that do their work without a Spout of their own
for(const[name,what,x,y,z,id]of[['Golem','Harvests crops',-10.6,2,5.6,'golemFarm'],['Golem','Milks the cows',-10.6,2,-4.7,'golemCows'],['Oven','Bakes cakes',12,4.9,-.2,'oven'],['Pattern Crafter','Makes sugar',6.6,4,-11.6,'sugar'],['Ring','Joins streams',-6.1,5.9,4.3,'ring'],['Heart','Holds the storm',0,1,1.3,'heart']]){const b=document.createElement('button'),q=document.createElement('small');b.textContent=name;q.textContent=what;b.append(q);b.style.setProperty('--c','#d9a548');
 b.onclick=()=>{order&&cancel();if(id==='ring')return show('ring');if(id==='heart'){show('all');look('heart');return say('Heart: what holds the storm','The pedestal under the maelstrom. Every stream starts here, and everything you store turns above it.')}show('all');look(id);say(...ABOUT[id])};$('labels').append(b);tags.push({n:{id:''},b,s:q,note:what,p:V(x,y,z)})}
const pv=V(0,0,0);
function stepTags(){const w=cv.clientWidth,h=cv.clientHeight,used=[];if($('labels').classList.contains('off'))return;for(const g of tags){const n=g.n,bad=n.sp&&n.sp.bad,note=n.id==='kitchen'&&kitchenFull?'Full':bad?'Waiting':n.note;if(n.sp&&note!==g.note){g.note=note;g.s.textContent=note;g.b.classList.toggle('bad',!!bad)}pv.copy(g.p).applyMatrix4(cam.matrixWorldInverse);const d=-pv.z;pv.applyMatrix4(cam.projectionMatrix);const x=(pv.x*.5+.5)*w,y=(.5-pv.y*.5)*h,W=g.w||(g.w=g.b.offsetWidth)||180;let on=d>1&&d<48&&x>W/2+4&&x<w-W/2-4&&y>(w>800?84:60)&&y<h-20;if(on)for(const u of used)if(Math.abs(u[0]-x)<(u[2]+W)/2+4&&Math.abs(u[1]-y)<32){on=false;break}g.b.hidden=!on;if(on){used.push([x,y,W]);g.b.style.transform=`translate(${(x-W/2).toFixed(1)}px,${(y-15).toFixed(1)}px)`}else if(!g.w0){g.w0=1}}}

// ---- soft glow: only surfaces marked as glowing spread light, at quarter size ----
const glow=(()=>{const q=new T.Mesh(new T.PlaneGeometry(2,2)),s=new T.Scene(),c=new T.Camera();q.frustumCulled=false;s.add(q);const vs='varying vec2 u;void main(){u=uv;gl_Position=vec4(position.xy,0.,1.);}',mk=(f,u)=>new T.ShaderMaterial({uniforms:u,vertexShader:vs,fragmentShader:f,depthTest:false,depthWrite:false});
 const pickM=mk('uniform sampler2D a;uniform vec2 d;varying vec2 u;void main(){vec3 c=vec3(0.);for(int i=0;i<4;i++){vec2 o=vec2(i<2?-1.:1.,(i==0||i==2)?-1.:1.)*d;vec4 q=texture2D(a,u+o);c+=q.rgb*min(q.a,1.);}gl_FragColor=vec4(c*.25,1.);}',{a:{value:null},d:{value:new T.Vector2()}});
 const blur=mk('uniform sampler2D a;uniform vec2 d;varying vec2 u;void main(){vec3 c=texture2D(a,u).rgb*.2;for(int i=1;i<6;i++){float f=float(i),w=.17*exp(-f*f*.09);c+=(texture2D(a,u+d*f).rgb+texture2D(a,u-d*f).rgb)*w;}gl_FragColor=vec4(c,1.);}',{a:{value:null},d:{value:new T.Vector2()}});
 const mix=mk('uniform sampler2D a,b;varying vec2 u;void main(){vec3 x=texture2D(a,u).rgb,y=texture2D(b,u).rgb*.72;float g=1.-.28*dot(u-.5,u-.5)*2.;gl_FragColor=vec4((x+y*(1.-x*.75))*g,1.);}',{a:{value:null},b:{value:null}});
 let A,B,C,w=0,h=0;const pass=(m,to)=>{q.material=m;R.setRenderTarget(to);R.render(s,c)};
 return{draw(){const W=cv.width,H=cv.height;if(W!==w||H!==h){w=W;h=H;for(const t of[A,B,C])t&&t.dispose();A=R.capabilities.isWebGL2?new T.WebGLMultisampleRenderTarget(W,H):new T.WebGLRenderTarget(W,H);const o={depthBuffer:false};B=new T.WebGLRenderTarget(Math.max(1,W>>2),Math.max(1,H>>2),o);C=B.clone()}
  R.setRenderTarget(A);R.render(S,cam);const b=blur.uniforms;pickM.uniforms.a.value=A.texture;pickM.uniforms.d.value.set(1/w,1/h);pass(pickM,B);for(const k of[1,2.3]){b.a.value=B.texture;b.d.value.set(k*4/w,0);pass(blur,C);b.a.value=C.texture;b.d.value.set(0,k*4/h);pass(blur,B)}mix.uniforms.a.value=A.texture;mix.uniforms.b.value=B.texture;pass(mix,null)}}})();

// ---- one step of time ----
const white=new T.Color('#8ff0da');
function step(dt){t+=dt;STORM.step(dt,cv.height*1.15);for(const m of kinds)m.n=0;tn=0;motus+=((motusOut?.14:1)-motus)*Math.min(1,dt*1.5);EU.power.value=.35+.65*motus;
 for(let i=timers.length-1;i>=0;i--)if(timers[i].at<=t){const f=timers[i].f;timers.splice(i,1);f()}
 if(t>nextJob){if(!(order&&rnd()<.55))work();nextJob=t+.42/traffic*(.6+rnd()*.8)}
 // places that cannot be reached keep their items until they can
 waiting=waiting.filter(w=>{if(t<w.next)return true;w.next=t+1;const r=route(w.from,w.to);if(!r)return true;launch(w,r,null);return false});
 for(const n of Object.values(N))if(n.sp)n.sp.bad=(n.id==='kitchen'&&kitchenFull)||!route(n.id,'heart');
 for(const e of edges)e.now=0;const sp=4.6*motus,keep=[],n0=parcels.length;
 for(const P of parcels.slice()){P.s+=dt*sp*(P.tag?1.25:1);const q=P.s/P.L;if(q>=1){const B=N[P.to];if(B.box)B.box.userData.open=Math.max(1.6,B.box.userData.open||0);if(B.sp)burst(B.p,G.SIG[B.kind]);parcelKind=P.k;if(P.done)P.done();continue}keep.push(P);
  const K=ITEMS.list[P.k],grow=P.cut?1:ease(P.s/(P.from==='heart'?1.6:1)),shrink=ease((P.L-P.s)/(P.to==='heart'?1.6:.9)),p=where(P,q);put(P.k,p,.62*Math.min(grow,shrink),t*1.6+P.spin,Math.sin(t*1.3+P.spin)*.25);const st=.12/P.L;for(let i=0;i<12;i++){const u=q-i*st*1.3;if(u<=0)break;where(P,u);tmp.x+=Math.sin(i*2.1+P.spin+t*3)*.02*i;tmp.y+=Math.cos(i*1.7+P.spin+t*3)*.02*i;spark(tmp,K.asp,(.62-i*.05)*(.4+.6*motus),.5-i*.033)}
  const mk=P.marks[edgeAt(P)];if(mk){mk.e.now++;mk.e.mix.lerp(K.asp,Math.min(1,dt*2.2))}}
 parcels=keep.concat(parcels.slice(n0));
 stepEngine(dt);stepWorks(dt);stepFlecks(dt);tmp.set(8.4,1.42,8);put(ID.cake,tmp,.9,.5);tmp.set(8.2,1.1,9.2);put(ID.bread,tmp,.8,.4,1.5);tmp.set(8.7,1.25,8.9);put(ID.apple,tmp,.55,1);
 for(const e of edges){e.load+=(e.now-e.load)*Math.min(1,dt*1.6);e.u.k.value=Math.min(1,.16+e.load*.36);if(!e.now)e.mix.lerp(white,Math.min(1,dt*.5));e.u.col.value.copy(e.mix);const up=e.a.up&&e.b.up?1:0;e.u.up.value+=(up-e.u.up.value)*Math.min(1,dt*4);e.g.visible=e.u.up.value>.02}
 for(const n of Object.values(N))if(n.ring){const r=n.ring;let l=0,b=null;for(const e of n.e){l+=e.load;if(!b||e.load>b.load)b=e}r.v+=(((n.up?.5+Math.min(5,l*.75):0)*motus)-r.v)*Math.min(1,dt*2);r.fall+=((n.up?0:1)-r.fall)*Math.min(1,dt*(n.up?3:2.2));const f=r.fall;r.g.position.set(n.p.x,n.p.y*(1-f*f)+.1*f,n.p.z);
  r.hs[0].rotation.x+=dt*r.v*.5;r.hs[0].rotation.y+=dt*r.v*.8;r.hs[1].rotation.y-=dt*r.v;r.hs[1].rotation.x+=dt*r.v*.3;r.thin.rotation.y+=dt*r.v*.45;r.thin.rotation.z+=dt*r.v*.3;if(f>.01){for(const h of r.hs){h.rotation.x+=(Math.PI/2-h.rotation.x%TAU)*f*Math.min(1,dt*5);h.rotation.y+=(0-h.rotation.y%TAU)*f*Math.min(1,dt*5)}}
  r.col.lerp(b.mix,Math.min(1,dt*3));r.gl.color.copy(r.col).multiplyScalar((.25+Math.min(.9,l*.25))*(1-f*.9)*(.4+.6*motus));if(n.up)spark(n.p,r.col,.35+Math.min(.5,l*.12),.9)}
 for(const b of bursts){const q=(t-b.s)/.95;b.m.visible=q<1;if(q<1){b.u.q.value=q;b.m.scale.setScalar((.35+ease(q)*.95)*b.size)}}
 for(const m of G.movers)m.userData.tick(t,dt);for(const n of Object.values(N))if(n.sp)n.sp.tick(t,dt,cam);
 G.core.intensity=1.05+.15*Math.sin(t*1.7)+U.pulse.value.y*.5;
 for(const m of kinds){m.count=m.n;m.visible=m.n>0;m.instanceMatrix.needsUpdate=true}tg.setDrawRange(0,tn);tg.attributes.position.needsUpdate=tg.attributes.c.needsUpdate=true;stepOrder()}
function camera(dt){if(aim){const k=Math.min(1,dt*2.4);let far=0;for(const n in aim){view[n]+=(aim[n]-view[n])*k;far+=Math.abs(aim[n]-view[n])}if(far<.02)aim=null}if(!calm&&!view.hold)view.a+=dt*(piece==='all'&&!order?.035:.012);if(aim&&!calm&&!view.hold)aim.a+=dt*.012;
 const r=view.r*(cam.aspect<1.15?1+(1.15-cam.aspect)*.75:1);cam.position.set(view.x+Math.sin(view.a)*Math.cos(view.e)*r,Math.max(.5,view.y+Math.sin(view.e)*r),view.z+Math.cos(view.a)*Math.cos(view.e)*r);cam.lookAt(view.x,view.y,view.z);cam.updateMatrixWorld();for(const p of G.pillars)p.visible=cam.position.distanceTo(p.position)>(r>13?17:5)}

// ---- pointer, size, frames ----
const pts=new Map();let gap=0,moved=0;const zoom=k=>{if(aim)delete aim.r;view.r=Math.max(2.5,Math.min(34,view.r*k))};
cv.onpointerdown=e=>{cv.setPointerCapture(e.pointerId);pts.set(e.pointerId,[e.clientX,e.clientY]);view.hold=1;gap=0;moved=0;if(aim){delete aim.a;delete aim.e}};
cv.onpointermove=e=>{const p=pts.get(e.pointerId);if(!p)return;moved+=Math.abs(e.clientX-p[0])+Math.abs(e.clientY-p[1]);if(pts.size===1){view.a-=(e.clientX-p[0])*.006;view.e=Math.max(-.05,Math.min(1.4,view.e+(e.clientY-p[1])*.005))}pts.set(e.pointerId,[e.clientX,e.clientY]);if(pts.size===2){const[a,b]=[...pts.values()],d=Math.hypot(a[0]-b[0],a[1]-b[1]);if(gap)zoom(gap/d);gap=d}};
cv.onpointerup=cv.onpointercancel=e=>{if(e.type==='pointerup'&&moved<8){const r=cv.getBoundingClientRect();let best=null,bd=34;for(const n of Object.values(N)){if(!n.ring)continue;pv.copy(n.ring.g.position).project(cam);if(pv.z>1)continue;const d=Math.hypot((pv.x*.5+.5)*r.width-(e.clientX-r.left),(.5-pv.y*.5)*r.height-(e.clientY-r.top));if(d<bd){bd=d;best=n}}if(best)toggle(best.id);else STORM.surge(1)}pts.delete(e.pointerId);gap=0;if(!pts.size)view.hold=0};
cv.addEventListener('wheel',e=>{e.preventDefault();zoom(1+e.deltaY*.001)},{passive:false});
function size(){const r=$('stage').getBoundingClientRect();R.setSize(r.width,r.height,false);cam.aspect=r.width/Math.max(1,r.height);cam.updateProjectionMatrix();for(const g of tags)g.w=0;draw(0)}
function draw(dt){camera(dt);glow.draw();stepTags()}
let last=0,frames=0,since=0,slow=0;
function frame(ms){requestAnimationFrame(frame);const dt=Math.min(.05,(ms-last)/1000||0);last=ms;step(dt);draw(dt);frames++;if(ms-since>800){const f=frames*1000/(ms-since);frames=0;since=ms;$('stats').textContent=`${parcels.length} items on the move, ${Math.round(f)} frames a second`;if(!document.hidden&&f<42&&sharp>.7){if(++slow>2){slow=0;sharp=Math.max(.7,sharp*.82);R.setPixelRatio(sharp);size()}}else slow=0}}
setTask(0);if(calm)for(let i=0;i<1;i++)step(.02);for(let i=0;i<160;i++)step(.05);show('all');aim=null;const ro=new ResizeObserver(size);ro.observe($('stage'));size();$('note').hidden=true;
window.mock={E,setTask,R,step,draw,show,ask,toggle,view,N,state:()=>({parcels:parcels.length,waiting:waiting.length,order:order&&{i:order.i,left:order.left}}),snap(s,id){if(id)show(id);for(let i=0;i<s*20;i++){step(.05);camera(.05)}draw(0)},look(id){look(id);Object.assign(view,aim);aim=null;draw(0)}};
// a graphics card can drop a page's drawing; say so, pick up again if it comes back, and let go of it when leaving
const note=$('note'),tell=(m,ask)=>{note.hidden=!m;note.firstChild.textContent=m||'';$('again').hidden=!ask};let back=0;
cv.addEventListener('webglcontextlost',e=>{e.preventDefault();tell('The graphics card dropped this page. Starting it again…');back=setTimeout(()=>tell('The graphics card dropped this page.',true),3000)});
cv.addEventListener('webglcontextrestored',()=>{clearTimeout(back);tell('');size()});
addEventListener('pagehide',()=>{clearTimeout(back);R.forceContextLoss()});addEventListener('pageshow',e=>e.persisted&&location.reload());
if(!/[?&]still/.test(location.search))requestAnimationFrame(frame);
}
