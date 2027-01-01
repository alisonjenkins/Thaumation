// The Essentia Engine. One set of brass parts; each nature is only a different pose for them.
// Angles are degrees from straight up, leaning outwards, for the four pieces of an arm. Everything must stay inside 2 x 2 blocks, 3 high.
const ENGINE=(()=>{
const T=THREE,{S,V,TAU}=SHOP,D=Math.PI/180;
const ASP={Motus:'#cfc9ff',Ignis:'#ff7426',Ordo:'#f2f0ff',Aqua:'#45d2ff',Terra:'#6fce35',Perditio:'#b3a2c4',Fabrico:'#f0bd55',Permutatio:'#56d8a4',Herba:'#8fe04a',Bestia:'#ff9f88',Instrumentum:'#6a7cff',Vacuos:'#8d86a8',Metallum:'#b9cbd6',Vitium:'#a03fd0'};
// a, b: even and odd arms [limb, lower plate, upper plate, tip, twist]. orb: [height, size]. hoops: [radius, height, tilt x, tilt z, turn speed]. spin: how fast the arms circle.
// shape: how the essentia itself behaves [cube, spike, flame, ripple, hollow]. item: height at which work is held.
const bud=[50,0,-35,-70,0];
const POSE={
 empty:{a:bud,b:bud,orb:[1.5,.13],hoops:[[.3,1.5,90,0,.3],[.3,1.5,90,0,.3],[.3,1.5,90,0,.3]],spin:0,shape:[0,0,0,0,0],item:1.5,mote:'none',beat:0},
 Aqua:{a:[-19,1,47,130,0],b:[-18,0,38,112,0],orb:[2.42,.24],hoops:[[.3,2.16,90,0,.4],[.46,1.3,90,0,-.4],[.36,1.1,90,0,.4]],spin:.16,shape:[0,0,0,1,0],item:2.42,mote:'fall',beat:1},
 Perditio:{a:[30,-42,38,-18,88],b:[4,28,-40,18,88],orb:[1.62,.25],hoops:[[.3,1.62,60,0,-3],[.34,1.62,0,60,3.4],[.26,1.62,30,30,-4]],spin:-2.6,shape:[0,1,0,0,.3],item:1.62,mote:'shards',beat:4},
 Fabrico:{a:[20,8,-40,-140,0],b:[60,-62,-80,-178,0],orb:[2.56,.15],hoops:[[.34,2.56,0,0,.9],[.26,2.56,90,0,-.9],[.2,2.56,45,0,1.2]],spin:.1,shape:[0,0,0,0,0],item:1.66,mote:'sparks',beat:5},
 Instrumentum:{a:[-25,42,86,2,12],b:[-25,42,86,2,12],orb:[2.02,.17],hoops:[[.62,2.02,90,0,2.5],[.45,2.1,90,0,-2],[.3,2.2,90,0,2.5]],spin:3,shape:[0,.5,0,0,0],item:2.38,mote:'shards',beat:0}};
// ---- materials ----
const metal=(c,r,m=1,o)=>new T.MeshStandardMaterial({color:c,roughness:r,metalness:m,opacity:0,envMapIntensity:1,...o});
const M={brass:metal('#e9c272',.3),old:metal('#a98348',.45),leaf:metal('#dcb05c',.36,1,{side:T.DoubleSide}),steel:metal('#8f9aa0',.3),wood:metal('#5a3820',.85,0),woodL:metal('#7d5230',.8,0),stone:metal('#586863',.9,0),stoneL:metal('#74857f',.85,0),red:metal('#b23324',.5,.2)};
function light(R){const e=new T.Scene();e.background=new T.Color('#2a241b');const q=(c,x,y,z,w,h)=>{const m=new T.Mesh(new T.BoxGeometry(w,h,w),new T.MeshBasicMaterial({color:c}));m.position.set(x,y,z);e.add(m)};q('#fff0cf',3,6,3,3,1);q('#ffe3b4',-6,2,2,1.4,4);q('#a9d8c8',0,4,-7,2,3);q('#fff0d0',6,0,-2,1,3);q('#2b1a0c',0,-5,0,16,1);const g=new T.PMREMGenerator(R),t=g.fromScene(e,.03).texture;for(const k in M){M[k].envMap=t;M[k].envMapIntensity=M[k].metalness>.5?1:.3}}
// ---- small builders ----
const add=(p,geo,m,x=0,y=0,z=0)=>{const q=new T.Mesh(geo,m);q.position.set(x,y,z);p.add(q);return q},box=(p,w,h,d,m,x,y,z)=>add(p,new T.BoxGeometry(w,h,d),m,x,y,z),cyl=(p,a,b,h,n,m,x,y,z)=>add(p,new T.CylinderGeometry(a,b,h,n),m,x,y,z);
const hoopG=(r,w)=>new T.TorusGeometry(r,w,8,56),flat=(p,r,w,m,y)=>{const t=add(p,hoopG(r,w),m,0,y,0);t.rotation.x=Math.PI/2;return t};
function gear(p,r,w,n,m){const g=new T.Group();g.add(new T.Mesh(new T.TorusGeometry(r,w*.5,8,32),m));for(let i=0;i<n;i++){const a=i*TAU/n,b=box(g,w*.95,w*1.15,w*.9,m,Math.cos(a)*(r+w*.7),Math.sin(a)*(r+w*.7),0);b.rotation.z=a}for(let i=0;i<3;i++)box(g,w*.5,r*1.95,w*.5,m,0,0,0).rotation.z=i*TAU/6;cyl(g,w*.9,w*.9,w*1.1,12,m).rotation.x=Math.PI/2;p.add(g);return g}

function make(x,z){
const root=new T.Group();root.position.set(x,0,z);S.add(root);
const c1=new T.Color('#ffffff'),c2=new T.Color('#ffffff'),t1=c1.clone(),t2=c2.clone();
// ---- base: a slab on two blocks by two, with the body set back so the corners hold the fittings ----
box(root,1.94,.14,1.94,M.stone,0,.07,0);box(root,1.84,.12,1.84,M.stoneL,0,.2,0);
for(const a of[-.9,.9])for(const b of[-.9,.9])box(root,.14,.3,.14,M.brass,a,.15,b);
const body=cyl(root,.72,.8,.5,8,M.wood,0,.5,0);body.rotation.y=Math.PI/8;for(const[y,r]of[[.29,.8],[.74,.74]]){const b=cyl(root,r+.02,r+.04,.06,8,M.brass,0,y,0);b.rotation.y=Math.PI/8}
for(let i=0;i<8;i++){const g=new T.Group();g.rotation.y=i*TAU/8+TAU/16;box(g,.05,.46,.06,M.brass,.79,.5,0).rotation.z=.15;root.add(g)}
cyl(root,.6,.72,.1,24,M.old,0,.82,0);
// windows into the body: gears behind, lit by the essentia
const paneM=new T.MeshBasicMaterial({color:'#fff',transparent:true,opacity:.3,depthWrite:false}),wheels=[];
for(const[i,a]of[0,Math.PI].entries()){const g=new T.Group();g.rotation.y=a;root.add(g);box(g,.46,.3,.02,paneM.clone(),0,.51,.735).userData.pane=1;const w1=gear(g,.13,.045,9,M.brass),w2=gear(g,.09,.04,7,M.steel);w1.position.set(-.1,.52,.78);w2.position.set(.135,.47,.78);wheels.push([w1,1],[w2,-1.35]);for(const y of[.34,.68])box(g,.56,.035,.05,M.brass,0,y,.78)}
// sockets where Spouts feed in
for(const s of[-1,1]){const g=new T.Group();g.rotation.y=s>0?0:Math.PI;root.add(g);const c=cyl(g,.16,.2,.2,16,M.brass,.84,.42,0);c.rotation.z=-Math.PI/2;const r=add(g,hoopG(.17,.03),M.old,.94,.42,0);r.rotation.y=Math.PI/2}
// a band of invented writing that lights up
const rc=document.createElement('canvas');rc.width=1024;rc.height=64;{const k=rc.getContext('2d');k.strokeStyle='#fff';k.lineWidth=5;k.lineCap='round';let s=77;const r=n=>(s=(s*16807)%2147483647)%n;for(let i=0;i<24;i++){const X=i*1024/24+21;k.beginPath();for(let j=0;j<3+r(2);j++){const px=X+[-12,0,12][r(3)],py=12+r(4)*13;j?k.lineTo(px,py):k.moveTo(px,py)}k.stroke();if(r(2)){k.beginPath();k.arc(X,32,4,0,TAU);k.stroke()}}}
const runeT=new T.CanvasTexture(rc);runeT.wrapS=T.RepeatWrapping;const runeM=new T.MeshBasicMaterial({map:runeT,transparent:true,opacity:.9,depthWrite:false,side:T.DoubleSide});const runes=add(root,new T.CylinderGeometry(.63,.7,.12,48,1,true),runeM,0,.83,0);
// ---- turntable and arms ----
const table=new T.Group();root.add(table);{const g=gear(table,.43,.07,22,M.brass);g.rotation.x=Math.PI/2;g.position.y=.9}cyl(table,.3,.36,.08,24,M.old,0,.92,0);
const glassM=new T.MeshPhongMaterial({color:'#fff',transparent:true,opacity:.3,shininess:120,specular:'#fff',side:T.DoubleSide,depthWrite:false,emissive:'#fff',emissiveIntensity:.35});
const LEN=[.48,.42,.42,.36],BEND=.42,RT=.4,RY=.95;
const plate=(L,w0,wm,w1,ribs,solid)=>{const g=new T.Group(),W=v=>(1-v)*(1-v)*w0+2*v*(1-v)*wm+v*v*w1,P=(u,v)=>V(-BEND*(u*W(v))**2+.0,v*L,u*W(v)),pts=[];for(let i=0;i<=8;i++)pts.push(P(-1,i/8));for(let i=8;i>=0;i--)pts.push(P(1,i/8));if(w1<.03)pts.splice(9,1);
 add(g,new T.TubeGeometry(new T.CatmullRomCurve3(pts,true,'catmullrom',.12),64,.029,6,true),M.brass);for(const k of ribs)add(g,new T.TubeGeometry(new T.CatmullRomCurve3([0,.25,.5,.75,1].map(v=>P(k*Math.sin(v*Math.PI)*.62,v))),14,.016,5),M.old);
 const n=6,pos=[],ix=[];for(let j=0;j<=n;j++)for(let i=0;i<=n;i++){const q=P(i/n*2-1,j/n);pos.push(q.x,q.y,q.z);if(i<n&&j<n){const b=j*(n+1)+i;ix.push(b,b+1,b+n+1,b+1,b+n+2,b+n+1)}}const q=new T.BufferGeometry();q.setAttribute('position',new T.Float32BufferAttribute(pos,3));q.setIndex(ix);q.computeVertexNormals();add(g,q,solid?M.leaf:glassM).renderOrder=solid?0:2;return g};
const proto=[plate(LEN[1],.11,.34,.31,[1,-1]),plate(LEN[2],.31,.33,.23,[1,-1]),plate(LEN[3],.22,.2,.012,[0],1)];
const arms=[];for(let i=0;i<6;i++){const yaw=new T.Group();yaw.rotation.y=i*TAU/6;table.add(yaw);const j=[],tw=[];let p=yaw;for(let k=0;k<4;k++){const g=new T.Group();g.position.set(k?0:RT,k?LEN[k-1]:RY,0);p.add(g);j.push(g);const c=cyl(g,k?.042:.06,k?.042:.06,k?.15:.2,10,M.old);c.rotation.x=Math.PI/2;if(!k){for(const s of[-1,1])box(g,.045,LEN[0],.03,M.brass,0,LEN[0]/2,s*.055);cyl(g,.022,.022,LEN[0]*.8,8,M.steel,0,LEN[0]*.45,0)}else{const q=proto[k-1].clone();g.add(q);tw.push(q)}p=g}
 arms.push({yaw,j,tw,cur:[...bud],vel:[0,0,0,0,0],lag:i*.05})}
// ---- hoops and the essentia itself ----
const hoops=[0,1,2].map(i=>{const g=new T.Group();g.add(new T.Mesh(new T.TorusGeometry(1,.045,8,64),i===1?M.steel:M.brass));for(let k=0;k<4+i*2;k++){const a=k*TAU/(4+i*2);const b=box(g,.14,.1,.13,M.old,Math.cos(a),Math.sin(a),0);b.rotation.z=a}const o=new T.Group();o.add(g);root.add(o);return{o,g,cur:[.3,1.5,90,0,.3],r:i}});
const OU={t:{value:0},c1:{value:c1},c2:{value:c2},cube:{value:0},spike:{value:0},flame:{value:0},rip:{value:0},hol:{value:0},bright:{value:1}};
const NO=`float h(vec3 p){return fract(sin(dot(p,vec3(12.99,78.23,37.72)))*43758.55);}float no(vec3 p){vec3 i=floor(p),f=fract(p);f=f*f*(3.-2.*f);return mix(mix(mix(h(i),h(i+vec3(1,0,0)),f.x),mix(h(i+vec3(0,1,0)),h(i+vec3(1,1,0)),f.x),f.y),mix(mix(h(i+vec3(0,0,1)),h(i+vec3(1,0,1)),f.x),mix(h(i+vec3(0,1,1)),h(i+vec3(1,1,1)),f.x),f.y),f.z);}`;
const orb=add(root,new T.SphereGeometry(1,64,44),new T.ShaderMaterial({uniforms:OU,vertexShader:`uniform float t,cube,spike,flame,rip;varying vec3 n,e,o;${NO}
 void main(){vec3 d=normalize(position),q=d;vec3 a=abs(d);q=mix(q,d/max(a.x,max(a.y,a.z))*.84,cube);float s=no(d*3.5+vec3(0.,0.,t*.9));q*=1.+spike*(pow(s,2.5)*1.5-.25);
 q*=1.+rip*.09*(sin(d.y*9.-t*4.)+sin(d.x*7.+t*3.));float up=smoothstep(-.3,1.,d.y),f=no(vec3(d.x*2.,d.y*1.5-t*2.6,d.z*2.));q.y+=flame*up*(.7+f*1.1);q.xz*=1.-flame*up*(.45+.25*f);q.x+=flame*up*up*.18*sin(t*5.);
 n=normalize(normalMatrix*mix(d,normalize(q),.5));vec4 m=modelViewMatrix*vec4(q,1.);e=normalize(-m.xyz);o=q;gl_Position=projectionMatrix*m;}`,
 fragmentShader:`uniform float t,hol,bright,flame;uniform vec3 c1,c2;varying vec3 n,e,o;${NO}
 void main(){float f=clamp(1.-abs(dot(normalize(n+1e-5),normalize(e))),0.,1.),a=atan(o.z,o.x);float w=no(vec3(cos(a),sin(a),0.)*1.4+o*2.2+vec3(t*.5,-t*.8,t*.3)),v=no(o*6.+vec3(0.,-t*1.6,t*.4));vec3 c=mix(c1,c2,smoothstep(.38,.62,w));c=mix(c*.42,c,.35+.65*smoothstep(.25,.8,v));c+=vec3(1.,.97,.9)*pow(v,5.)*1.1;c=mix(c,vec3(1.,.93,.62),flame*(1.-f)*.55*smoothstep(1.4,-.6,o.y));
 c+=c1*pow(f,2.5)*.7;c=mix(c,mix(vec3(.01,.0,.03),c1*1.25+.1,pow(f,2.2)),hol);gl_FragColor=vec4(clamp(c*bright,0.,4.),mix(.8,f,hol));}`}));
const halo=add(root,new T.PlaneGeometry(1,1),new T.ShaderMaterial({uniforms:{c:{value:c1},k:{value:.5}},transparent:true,depthWrite:false,blending:T.AdditiveBlending,vertexShader:'varying vec2 u;void main(){u=uv-.5;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}',fragmentShader:'uniform vec3 c;uniform float k;varying vec2 u;void main(){float d=max(0.,1.-length(u)*2.);gl_FragColor=vec4(c,d*d*k);}'}));halo.renderOrder=3;
const lamp=new T.PointLight('#fff',1.4,5.5,1.5);root.add(lamp);
// ---- corner fittings ----
const jars=[[-.76,.76],[-.76,-.76]].map(([X,Z],i)=>{const g=new T.Group();g.position.set(X,.26,Z);root.add(g);cyl(g,.16,.17,.05,14,M.brass,0,.025,0);const m=new T.MeshBasicMaterial({color:'#fff',opacity:.55});const f=cyl(g,.118,.118,1,14,m,0,0,0);cyl(g,.145,.145,.42,14,new T.MeshPhongMaterial({color:'#dff',transparent:true,opacity:.2,shininess:120,depthWrite:false}),0,.26,0).renderOrder=2;cyl(g,.1,.15,.06,14,M.wood,0,.5,0);cyl(g,.06,.06,.06,10,M.brass,0,.55,0);
 const c=new T.CatmullRomCurve3([V(0,.57,0),V(0,.63,0),V(-X*.12,.66,-Z*.12),V(-X*.42,.64,-Z*.42)]);add(g,new T.TubeGeometry(c,14,.032,8),M.brass);return{g,m,f,lvl:0,want:0,c:new T.Color('#fff')}});
const gov=new T.Group();gov.position.set(.74,.26,.74);root.add(gov);cyl(gov,.13,.16,.08,14,M.brass,0,.04,0);cyl(gov,.018,.018,.62,8,M.steel,0,.36,0);add(gov,new T.SphereGeometry(.035,10,8),M.brass,0,.68,0);
const gs=new T.Group();gov.add(gs);const balls=[0,1].map(i=>{const h=new T.Group();h.rotation.y=i*Math.PI;h.position.y=.62;gs.add(h);const a=new T.Group();h.add(a);box(a,.016,.24,.016,M.brass,0,-.12,0);add(a,new T.SphereGeometry(.048,12,10),M.brass,0,-.25,0);return a});const collar=cyl(gov,.045,.045,.05,12,M.brass,0,.3,0);
const pin=new T.Group();gov.add(pin);{const b=cyl(pin,.014,.014,.2,8,M.red);b.rotation.x=Math.PI/2;add(pin,new T.TorusGeometry(.03,.01,6,14),M.red,0,0,.12).rotation.y=Math.PI/2}pin.position.set(0,.14,0);
const waste=new T.Group();waste.position.set(.76,.26,-.76);root.add(waste);cyl(waste,.16,.17,.05,14,M.old,0,.025,0);const sludgeM=new T.MeshBasicMaterial({color:'#7a2aa6',opacity:.4}),sludge=cyl(waste,.118,.118,1,14,sludgeM);cyl(waste,.145,.145,.42,14,new T.MeshPhongMaterial({color:'#edf',transparent:true,opacity:.2,shininess:120,depthWrite:false}),0,.26,0).renderOrder=2;cyl(waste,.1,.15,.06,14,M.wood,0,.5,0);add(waste,new T.TubeGeometry(new T.CatmullRomCurve3([V(0,.52,0),V(0,.61,0),V(-.1,.63,.1),V(-.3,.58,.3)]),14,.036,8),M.old);
const port=new T.Group();port.position.copy(waste.position);root.add(port);cyl(port,.07,.1,.12,12,M.old,-.16,.3,.16);
// ---- changing shape ----
const st={key:'empty',pose:POSE.empty,prev:0,fold:0,busy:1,v:.3,t:0,spin:0,flux:0,pin:1,waste:0,sludge:.05,rest:0,cough:0,item:1.5,cols:[],orbY:1.5,orbR:.13,shape:[0,0,0,0,0]};
function set(list){const key=list.length===2?[...list].sort().join('+'):list[0]||'empty';const ok=!!POSE[key];st.cols=list;st.key=ok?key:list.length===2?'quarrel':'idle';const next=POSE[ok?key:'empty'];st.pose=next;st.fold=.55;if(st.key==='quarrel')st.cough=2.4;else st.cough=0;
 t1.set(ASP[list[0]]||'#d8c48e');t2.set(ASP[list[1]]||ASP[list[0]]||'#d8c48e');jars.forEach((j,i)=>{const n=list[i]||list[0];j.want=n?.82:0;if(n)j.c.set(ASP[n])});return st.key}
const near=(a,b,k)=>a+(b-a)*k;
function tick(dt,cam){st.t+=dt;const t=st.t,P=st.pose;st.fold=Math.max(0,st.fold-dt);st.cough=Math.max(0,st.cough-dt);
 const live=st.pose!==POSE.empty,wild=live&&!st.pin,run=live&&st.busy&&!st.rest;
 // strain: the Governor lets the Engine rest before the flux is a danger
 if(run)st.flux+=dt*(wild?.16:.045)*(st.waste?.1:1);else st.flux-=dt*.13;st.flux=Math.max(0,Math.min(st.flux,1.35));if(run&&st.waste)st.sludge=Math.min(.95,st.sludge+dt*(wild?.03:.01));if(st.pin){if(st.flux>=1&&live)st.rest=1;if(st.flux<.25)st.rest=0}else st.rest=0;
 st.v=near(st.v,run?(wild?2.3:1):live?.22:.12,Math.min(1,dt*2.4));const k=Math.min(1,dt*3.2),folded=st.fold>0;
 const beat=P.beat,w=t*st.v;st.w=(st.w||0)+dt*st.v*2.6;const W=st.w;
 for(const[i,A]of arms.entries()){const src=folded?bud:i%2?P.b:P.a,ph=W+i*TAU/6;let d0=0,d1=0,d2=0,d3=0;
  if(!folded&&live){const s=run?1:.15;if(beat===1){d2=Math.sin(ph*.8)*5*s;d3=Math.sin(ph*.8-.8)*10*s}if(beat===2){d2=Math.sin(ph*2)*3*s;d3=Math.sin(ph*2.3)*7*s}if(beat===3){const q=Math.pow(Math.max(0,Math.sin(W*1.1)),6);d1=q*-5*s;d2=q*-5*s;d3=q*12*s}if(beat===4){d3=Math.sin(ph*3)*10*s}if(beat===5){const q=Math.pow(Math.max(0,Math.sin(W*1.6+i*2.1)),4);d2=q*-14*s;d3=q*-22*s;d1=q*-5*s}if(beat===6){const q=Math.sin(W*.9)*6*s;d2=i%2?-q:q;d3=q}if(beat===7){d3=i%2?Math.sin(W*1.1+i)*13*s:Math.sin(W*.9)*4*s;d1=Math.sin(W*.9)*2*s}if(!beat)d3=Math.sin(ph)*3*s}
  if(!live||folded){const tk=Math.pow(Math.max(0,Math.sin(t*Math.PI)),14);d3=tk*4}
  if(st.cough){const q=Math.sin(t*31+i*2)*Math.min(1,st.cough);d1=q*3;d2=7*Math.max(0,Math.sin(t*5))+q*3;d3=16*Math.max(0,Math.sin(t*5))+q*6}
  if(wild&&!folded){d1+=Math.sin(t*37+i*3)*1.3;d3+=Math.sin(t*43+i)*3}
  const tgt=[src[0],src[1]+d1,src[2]+d2,src[3]+d3,src[4]],stf=folded?150:78,dmp=folded?22:13.5;
  for(let q=0;q<5;q++){A.vel[q]+=((tgt[q]-A.cur[q])*stf*(1-.05*i)-A.vel[q]*dmp)*dt;A.cur[q]+=A.vel[q]*dt}
  let last=0;for(let q=0;q<4;q++){A.j[q].rotation.z=-(A.cur[q]-last)*D;last=A.cur[q]}A.tw.forEach((g,q)=>g.rotation.y=A.cur[4]*D*(q?1:.5))}
 st.spin=near(st.spin,folded?0:P.spin*st.v,Math.min(1,dt*2));table.rotation.y+=st.spin*dt;
 hoops.forEach((H,i)=>{const h=P.hoops[i];for(let q=0;q<5;q++)H.cur[q]=near(H.cur[q],folded&&q===0?.3:folded&&q===1?1.5:h[q],k);H.o.position.y=H.cur[1];H.g.scale.set(H.cur[0],H.cur[0],Math.min(.5,H.cur[0]));H.o.rotation.set(H.cur[2]*D,0,H.cur[3]*D);if(P===POSE.Ignis||P===POSE.empty||Math.abs(H.cur[2]-90)<1)H.g.rotation.z+=dt*H.cur[4]*st.v;else{H.g.rotation.z+=dt*H.cur[4]*st.v*.5;H.g.rotation.x+=dt*H.cur[4]*st.v}if(Math.abs(h[2]-90)<1)H.g.rotation.x+=(Math.round(H.g.rotation.x/Math.PI)*Math.PI-H.g.rotation.x)*k});
 c1.lerp(t1,k);c2.lerp(t2,k);st.orbY=near(st.orbY,folded?1.5:P.orb[0],k);st.orbR=near(st.orbR,(folded?.17:P.orb[1])*(st.cough?.7+.5*Math.abs(Math.sin(t*13)):1),k);st.item=near(st.item,P.item,k);['cube','spike','flame','rip','hol'].forEach((n,i)=>{st.shape[i]=near(st.shape[i],folded?0:P.shape[i],k);OU[n].value=st.shape[i]});
 OU.t.value=(OU.t.value+dt*(.4+st.v*.8))%1000;OU.bright.value=live?.7+.3*Math.min(1.3,st.v):.45;orb.position.y=st.orbY+Math.sin(t*1.5)*.02;orb.scale.setScalar(st.orbR*(1+.03*Math.sin(W*2)));orb.rotation.y+=dt*st.v*(st.shape[0]>.5?.5:1);
 halo.position.copy(orb.position);halo.quaternion.copy(cam.quaternion);halo.scale.setScalar(st.orbR*7);halo.material.uniforms.k.value=(live?.34:.14)*Math.min(1.3,.4+st.v*.6)*(1-st.shape[4]*.6);
 lamp.position.set(0,st.orbY+.05,0);lamp.color.copy(c1);lamp.intensity=(live?1.5:.45)*(.5+.5*Math.min(1.6,st.v));glassM.color.copy(c1).lerp(c2,.35);glassM.emissive.copy(c1).lerp(c2,.5);glassM.emissiveIntensity=live?.3+.12*st.v:.1;glassM.opacity=.34+.14*Math.min(1,st.v)+(live?0:.05);
 runeM.color.copy(c1).multiplyScalar(live?.5+.5*Math.min(1,st.v):.18);runes.rotation.y-=dt*.15*st.v;for(const[g,s]of wheels)g.rotation.z+=dt*s*st.v*1.6;root.traverse(o=>{if(o.userData.pane){o.material.color.copy(c1);o.material.opacity=live?.5:.15}});
 for(const j of jars){j.lvl=near(j.lvl,j.want,Math.min(1,dt*2));if(j.want&&run)j.want=Math.max(.35,j.want-dt*.004);j.f.visible=j.lvl>.03;j.f.scale.y=j.lvl*.4;j.f.position.y=.055+j.lvl*.2;j.m.color.copy(j.c)}
 const rise=live?Math.min(1.25,.25+st.v*.55):.15;gs.rotation.y+=dt*(1+st.v*7);balls.forEach(b=>b.rotation.z=(wild?.84+.05*Math.sin(t*30):rise*.85));collar.position.y=.24+.12*rise;pin.position.set(0,st.pin?.14:.06,st.pin?.0:.05);pin.rotation.x=st.pin?0:.4;
 waste.visible=!!st.waste;sludge.scale.y=Math.max(.02,st.sludge*.4);sludge.position.y=.055+st.sludge*.2}
// the space the moving parts take up, for checking they never leave their blocks
function reach(){root.updateMatrixWorld(true);const b=new T.Box3(),v=V(0,0,0);let r=0,y0=9,y1=0,side=0;const see=o=>{const p=o.geometry.attributes.position;for(let i=0;i<p.count;i+=1){v.fromBufferAttribute(p,i).applyMatrix4(o.matrixWorld);v.x-=x;v.z-=z;side=Math.max(side,Math.abs(v.x),Math.abs(v.z));y1=Math.max(y1,v.y);y0=Math.min(y0,v.y)}};root.traverse(o=>{if(o.isMesh&&o!==halo&&o!==orb)see(o)});return{side:+side.toFixed(3),low:+y0.toFixed(3),top:+y1.toFixed(3)}}
return{root,st,set,tick,reach,orb,c1,c2,V:V}}
return{make,POSE,ASP,light}})();
