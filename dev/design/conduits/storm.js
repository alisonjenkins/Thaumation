// The maelstrom from the load test, at workshop size. Every position is worked out on the graphics card.
const STORM=(()=>{
const T=THREE,TAU=Math.PI*2,rnd=(s=>()=>(s=(s*16807)%2147483647)/2147483647)(20277);
const U={t:{value:0},grow:{value:2.7},tall:{value:7.6},pulse:{value:new T.Vector2(99,0)},px:{value:800}};
const PATH=`uniform float t,grow,tall;uniform vec2 pulse;
float hash(float n){return fract(sin(n*12.9898)*43758.5453);}
float surge(vec3 p){float d=length(vec3(p.xz*.8,p.y))-pulse.x*(5.+tall*.75);return exp(-d*d*.2)*pulse.y;}
vec2 sway(float y){float h=clamp(y/tall,0.,1.2);return vec2(sin(t*.55+y*.16)+.5*sin(t*.9+y*.07),cos(t*.43+y*.13))*h*h*.45;}
vec3 storm(float a0,float h,float side,float spread){
 float y=2.1+h*tall,a=a0-t*.42+h*4.4+side*.35,b=1.+(.35*h+h*h)*grow*1.25,r=b*(.8-.3*side+.3*(spread-.5));
 r*=1.+.1*sin(y*.8-t*2.4)+.07*sin(a*2.+t*.8);y+=sin(a*2.-t*1.1)*h*.6;return vec3(cos(a)*r,y,sin(a)*r);}
vec3 aspect(float k){k=fract(k)*6.;return k<1.?vec3(.5,.9,.25):k<2.?vec3(1.,.85,.5):k<3.?vec3(.68,.5,1.):k<4.?vec3(1.,.65,.2):k<5.?vec3(.25,.95,.85):vec3(1.,.35,.22);}
`;
const g=new T.Group(),off=m=>{m.frustumCulled=false;g.add(m);return m};
const light=(geo,vs,fs,u)=>{const m=off(new T.Mesh(geo,new T.ShaderMaterial({uniforms:{...U,...u},transparent:true,depthWrite:false,side:T.DoubleSide,blending:T.AdditiveBlending,vertexShader:PATH+vs,fragmentShader:fs})));m.renderOrder=3;return m};
const strips=(N,L)=>{const p=[],ix=[];for(let j=0;j<N;j++)for(let i=0;i<=L;i++){for(const e of[-1,1])p.push(j,i/L,e);if(i<L){const b=(j*(L+1)+i)*2;ix.push(b,b+1,b+2,b+1,b+3,b+2)}}const q=new T.BufferGeometry();q.setAttribute('position',new T.Float32BufferAttribute(p,3));q.setIndex(ix);return q};
// the stored items
const itemMat=new T.ShaderMaterial({uniforms:U,side:T.DoubleSide,vertexShader:PATH+`attribute vec3 color;attribute vec4 seed;varying vec3 c;varying float gl;
 void main(){float w=seed.x/6.2831853,ph=6.2831853*fract(seed.y+t*(.022+.02*seed.w)),h=.5-.5*cos(ph),side=sin(ph);
 float a0=fract(w*7.)<.8?floor(w*5.)*1.2566+(fract(w*91.)+fract(w*57.)-1.)*.42:seed.x+t*(seed.z-.5)*.35;
 vec3 o=storm(a0,h,side,seed.z);o.xz+=sway(o.y);float k=surge(o);o.xz*=1.+k*.25;o.y+=k*.7;
 float s=t*(.5+seed.w)+seed.x*7.,cs=cos(s),sn=sin(s);vec3 p=position,n=normal;p=vec3(p.x*cs+p.z*sn,p.y,-p.x*sn+p.z*cs);n=vec3(n.x*cs+n.z*sn,n.y,-n.x*sn+n.z*cs);
 float in1=1.-smoothstep(0.,3.,length(o.xz));c=color*(.68+.25*n.y+.15*abs(n.x))+vec3(.3,.85,.72)*(in1*.25+k*.5);gl=in1*.1+k*.25;gl_Position=projectionMatrix*viewMatrix*vec4(o+p*.46,1.);}`,
 fragmentShader:'varying vec3 c;varying float gl;void main(){gl_FragColor=vec4(c,gl);}'});
ITEMS.list.forEach(k=>{const n=46,a=new Float32Array(n*4);for(let i=0;i<n;i++)a.set([rnd()*TAU,rnd(),rnd(),rnd()],i*4);const q=new T.InstancedBufferGeometry();for(const x in k.geo.attributes)q.setAttribute(x,k.geo.attributes[x]);q.setAttribute('seed',new T.InstancedBufferAttribute(a,4));q.instanceCount=n;off(new T.Mesh(q,itemMat))});
// column of light, ribbons, specks
light(new T.CylinderGeometry(.42,.3,10.4,20,20,true).translate(0,6,0),'varying vec2 u;void main(){u=uv;vec3 p=position;p.xz+=sway(p.y);gl_Position=projectionMatrix*viewMatrix*vec4(p,1.);}','uniform float t;varying vec2 u;void main(){float a=sin(u.y*36.-t*5.+sin(u.x*12.566)*1.4);float v=(.2+.34*smoothstep(.2,1.,a))*smoothstep(1.,.8,u.y);gl_FragColor=vec4(vec3(.45,.95,.82)*v,v);}');
light(strips(10,80),'varying vec3 c;varying vec2 u;void main(){float j=position.x,arm=mod(j,5.),o=step(5.,j);vec3 w=storm(arm*1.2566+o*.6,position.y,mix(.3,-1.,o),mix(.5,1.25,o));w.xz+=sway(w.y);w.y+=position.z*(.06+.3*position.y)*(.7+.3*sin(t+j));c=aspect(j/6.+.01);u=vec2(position.y,position.z);gl_Position=projectionMatrix*viewMatrix*vec4(w,1.);}',
 'uniform float t;varying vec3 c;varying vec2 u;void main(){float f=.5+.5*sin(u.x*26.-t*4.);float v=(.2+.7*f*f*f)*(1.-u.y*u.y)*smoothstep(0.,.08,u.x)*smoothstep(1.,.8,u.x);gl_FragColor=vec4(c*v,v);}');
{const M=2600,a=new Float32Array(M*3);for(let i=0;i<M*3;i++)a[i]=rnd();const q=new T.BufferGeometry();q.setAttribute('position',new T.BufferAttribute(a,3));
 const m=off(new T.Points(q,new T.ShaderMaterial({uniforms:U,transparent:true,depthWrite:false,blending:T.AdditiveBlending,vertexShader:PATH+'uniform float px;varying vec3 c;void main(){float ph=6.2831853*fract(position.y+t*(.05+.05*position.z));vec3 w=storm(position.x*6.2831853,.5-.5*cos(ph),sin(ph),position.z*1.5);w.xz+=sway(w.y);vec4 v=viewMatrix*vec4(w,1.);c=aspect(position.x*6.)*(.55+.45*sin(t*3.+position.z*40.));gl_PointSize=min(30.,px*(.05+.08*position.z)/-v.z);gl_Position=projectionMatrix*v;}',
 fragmentShader:'varying vec3 c;void main(){float v=max(0.,1.-length(gl_PointCoord-.5)*2.);gl_FragColor=vec4(c*v*v*1.3,v);}'})));m.renderOrder=3}
// made-up runes, from random strokes on a small grid
const runes=(()=>{const n=32,c=document.createElement('canvas');c.width=n*64;c.height=64;const x=c.getContext('2d');x.strokeStyle='#fff';x.lineWidth=5;x.lineCap=x.lineJoin='round';
 for(let i=0;i<n;i++){const P=()=>[i*64+14+Math.floor(rnd()*3)*18,10+Math.floor(rnd()*3)*22];x.beginPath();x.moveTo(i*64+32,8);x.lineTo(i*64+32,56);for(let k=0;k<3;k++){x.moveTo(...P());x.lineTo(...P())}x.stroke();if(i%3===0){x.beginPath();x.arc(i*64+32,32,10,0,TAU);x.stroke()}}
 const t=new T.CanvasTexture(c);t.wrapS=T.RepeatWrapping;t.generateMipmaps=false;t.minFilter=T.LinearFilter;return t})();
light(strips(4,96),`varying vec3 k;varying float j;void main(){j=position.x;float a=position.y*6.2831853,z=position.z*.5+.5,dir=mod(j,2.)*2.-1.,spin=a+dir*t*(.1+.05*j);
 float R=j<.5?4.9:j<1.5?3.5:j<2.5?4.:2.2,w=j<2.?.75:.6;float flat1=step(j,1.5)+step(2.5,j);float y=j<2.?.05:j<2.5?tall*.62:tall+3.6;
 vec3 p=vec3(cos(spin)*(R+z*w*flat1),y+(z-.5)*w*(1.-flat1),sin(spin)*(R+z*w*flat1));if(j>1.5&&j<2.5)p.y+=p.x*.2*sin(t*.3)+p.z*.16*cos(t*.25);p.xz+=sway(p.y)*step(1.5,j);k=vec3(position.y*floor(R*5.)/32.,z,surge(p));gl_Position=projectionMatrix*viewMatrix*vec4(p,1.);}`,
 `uniform sampler2D map;uniform float t;varying vec3 k;varying float j;void main(){float g=texture2D(map,vec2(k.x,clamp(k.y*1.5-.25,0.,1.))).a*step(.17,k.y)*step(k.y,.83),e=smoothstep(.07,0.,abs(k.y-.05))+smoothstep(.07,0.,abs(k.y-.95)),tw=.45+.55*sin(t*1.3+floor(k.x*32.)*2.4);
 vec3 c=mix(vec3(.3,.95,.8),vec3(1.,.72,.3),step(.5,mod(j,2.)));float v=(g*(.45+.5*tw)+e*.5)*(.8+k.z*1.6);gl_FragColor=vec4(c*(1.+k.z),v);}`,{map:{value:runes}});
// vis lightning, wisps, and the aura node at the top
light(strips(7,24),`varying vec2 k;varying float f;void main(){float j=position.x,i=position.y,tt=t*.75+j*.371,l=fract(tt),s=floor(tt)*17.+j*91.,h=.12+.8*hash(s);vec3 A=vec3(0.,2.1+h*tall*.9,0.);A.xz+=sway(A.y);vec3 B=storm(hash(s+1.)*6.2831853,clamp(h+.12,0.,1.),-.6,.5);B.xz+=sway(B.y);
 vec3 p=mix(A,B,i);float q=floor(t*11.)+s,x=floor(i*24.+.5);p+=(vec3(hash(x+q),hash(x*3.+q),hash(x*7.+q))-.5)*sin(i*3.14159)*.9;vec4 v=viewMatrix*vec4(p,1.);v.y+=position.z*.07;f=pow(1.-l,2.)*smoothstep(0.,.08,l)*step(.35,hash(s+5.));k=position.yz;gl_Position=projectionMatrix*v;}`,
 'varying vec2 k;varying float f;void main(){float c=1.-abs(k.y);gl_FragColor=vec4(mix(vec3(.35,.75,1.),vec3(.95,1.,1.),c*c),c*c*f*(1.-k.x*.5));}');
light(new T.PlaneGeometry(2,2),'varying vec2 u;void main(){u=uv*2.-1.;vec3 p=vec3(0.,tall+3.9,0.);p.xz+=sway(p.y);vec4 v=viewMatrix*vec4(p,1.);v.xy+=position.xy*2.3*(1.+pulse.y*exp(-pulse.x)*.35);gl_Position=projectionMatrix*v;}',
 `uniform float t;varying vec2 u;void main(){float d=length(u),a=atan(u.y,u.x),ray=.5+.5*sin(a*7.+t*.6+sin(a*3.-t*.9)*1.5),ray2=.5+.5*sin(a*11.-t*.8),body=exp(-d*d*26.)*1.3+exp(-d*5.)*(.35+.55*ray*ray2),ring=exp(-pow((d-.34-.03*sin(a*5.+t*2.))*26.,2.))*.5+exp(-pow((d-.52-.02*sin(a*4.-t*1.6))*34.,2.))*.28;
 vec3 c=.62+.38*cos(t*.35+d*5.+vec3(0.,2.1,4.2));gl_FragColor=vec4(mix(c,vec3(1.),exp(-d*d*30.)),min(1.,(body+ring)*smoothstep(1.,.6,d)*.8));}`);
{const pool=light(new T.PlaneGeometry(18,18),'varying vec2 u;void main(){u=uv*2.-1.;gl_Position=projectionMatrix*modelViewMatrix*vec4(position,1.);}','uniform float t;varying vec2 u;void main(){float d=length(u),a=atan(u.y,u.x);float v=pow(max(0.,1.-d),2.)*(.5+.22*sin(a*5.+d*9.+t*1.2));gl_FragColor=vec4(vec3(.3,.9,.75)*v,v);}');pool.rotation.x=-Math.PI/2;pool.position.y=.03}
let at=-99,next=6;
return{g,U,runes,strips,surge(k=1){at=U.t.value;U.pulse.value.y=k;next=at+13},
 // the same swirl, so a travelling item can leave from and return to the storm itself
 spot(h,a,t){const y=2.1+h*7.6,r=1+(.35*h+h*h)*2.7*1.25;a=a-t*.42+h*4.4;return new T.Vector3(Math.cos(a)*r,y,Math.sin(a)*r)},
 step(dt,px){U.t.value+=dt;U.px.value=px;const age=U.t.value-at;U.pulse.value.x=age;if(age>2)U.pulse.value.y*=Math.max(0,1-dt*2.5);if(U.t.value>next)this.surge(.6)}}})();
