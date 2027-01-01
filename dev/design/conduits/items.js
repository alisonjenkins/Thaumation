// Small pixel items, given depth like items dropped in the game. All drawn for this mockup.
const ITEMS=(()=>{
const T=THREE,SH={
 wheat:['....g...g.','...gyg.gyg','..gyg.gyg.','..ygygyg..','...gyyg...','....bg....','...bgb....','..b.b.b...','.b..b.....'],
 cane:['..g...g...','..gc.gc.g.','..ac.acgc.','..ac.ac.ac','..gcgac.ac','..ac.gc.ac','..ac.ac.gc','..ac.ac.ac'],
 dust:['..........','....a.....','..a.cb....','...bcca...','..bccccb..','.acccbcca.','bccbccccab','.aabbaab..'],
 round:['...aaa....','..acccb...','.acwccca..','.acwcccb..','acccccccb.','acccccccb.','.acccccb..','..abbbb...'],
 bucket:['.ssssssss.','swwwwwwwws','sdwwwwwwds','.sddddddk.','.smmmmmmk.','.smmmmmmk.','..smmmmk..','..skkkkk..'],
 bread:['......aaa.','....aacca.','...accbcca','..accbcccb','.accbcccb.','accbcccb..','acccccb...','.bbbbb....'],
 cake:['..wrwwrw..','.wwwwwwww.','wrwwwrwwrw','wwwwwwwwww','twwtwwtwwt','tttttttttt','uttutttutt','.uuuuuuuu.'],
 ingot:['......aaa.','...aaacccb','aaacwwcccb','acwwcccbbb','acccbbb...','.bbb......'],
 gem:['..aaaaaa..','.acwwccca.','acwwccccba','.acwcccba.','..acccba..','...acba...','....aa....'],
 apple:['.....kk...','....k.gg..','..aakaa...','.acwaacca.','acwccccccb','acccccccbb','.accccccb.','..abccbb..','....bb....'],
 piston:['tttttttttt','tututtuttu','uuuuuuuuuu','....mm....','....mk....','mkkmmkkmkm','kmmkkmmkmk','mkmmkmkkmm','kmkkmmkmkk','mkmkkmmkkm'],
 book:['.aaaaaaa..','acccyycca.','accyccyca.','accyccyca.','acccyyccab','acccccccab','awwwwwwwab','.bbbbbbbb.'],
 potion:['...kkkk...','....ww....','....ww....','...w..w...','..wccccw..','.wccwcccw.','.wcwccccw.','.wccccccw.','..wwwwww..']};
const base={g:'#7fa536',y:'#f0cf58',b:'#8a6a25',s:'#dfe6e4',w:'#ffffff',d:'#dfe9ee',m:'#a9b6b8',k:'#5b4a3a',r:'#d8352c',t:'#c98a4b',u:'#8d5527'};
const pal=(a,c,b,x)=>({...base,a,c,b,...x});
// asp: the colour a stream takes while this item is passing
const K=[
 ['wheat','wheat',base,'#b8e04a'],['cane','cane',pal('#5c9a3c','#9fdc6a','#4a7f30',{g:'#3f7a2b'}),'#7fe05a'],['egg','round',pal('#b79f78','#f1e2bf','#c3ab82'),'#ffe0a0'],
 ['milk','bucket',base,'#e6f4ff'],['bucket','bucket',{...base,w:'#4d5a5c',d:'#7b898b'},'#a9c6d8'],['sugar','dust',pal('#c6d2d8','#ffffff','#dbe5ea'),'#f4f0ff'],
 ['apple','apple',pal('#8e1b17','#e0362b','#7d1512'),'#ff7a5a'],['bread','bread',pal('#7a4a16','#d99a45','#a86a26'),'#ffb95e'],['cake','cake',base,'#ff9ad0'],
 ['cobble','cube',['#7d807c','#5f635f','#9a9d98','#6d716c'],'#9fb6a8'],['stone','cube',['#8b8e8a','#838682','#949792','#8b8e8a'],'#c2d2c8'],
 ['piston','piston',base,'#d9a548'],
 ['gold','ingot',pal('#a8741a','#f7cf45','#8a5a12'),'#ffd24a'],['iron','ingot',pal('#8b9090','#d9dede','#6f7575'),'#d5e4e8'],['diamond','gem',pal('#1c8f92','#63e6dd','#15686c'),'#63e6dd'],
 ['emerald','gem',pal('#0c7a35','#35d96b','#085a27'),'#35d96b'],['pearl','round',pal('#0e4f48','#27a08c','#0b3b37'),'#27c0a8'],['redstone','dust',pal('#6d0a06','#e3240f','#a31408'),'#ff4a30'],
 ['potion','potion',pal('#a33','#e25a9a','#a33'),'#e25a9a'],['book','book',pal('#4a2410','#a8552a','#331608',{y:'#f0c650'}),'#c9a0ff'],
 ['planks','cube',['#a9793f','#9a6c36','#b88748','#a9793f'],'#d9a548'],['brass','ingot',pal('#8f5f1a','#e9b04a','#6e4712'),'#f0bd55'],['gravel','dust',pal('#5f5a57','#a39d99','#7d7672'),'#b3a2c4'],['ore','cube',['#7d807c','#e0a878','#8f928e','#c98a58'],'#ffc08a'],['bricks','cube',['#8b8e8a','#6f7370','#989b97','#5f6360'],'#aab4ff'],['powder','cube',['#5fa9c9','#8cc8df','#4e97b8','#74b8d4'],'#6fd0f0'],['concrete','cube',['#2389b6','#2389b6','#1f83b0','#258dba'],'#45d2ff'],['moss','cube',['#7d807c','#5f9445','#8f928e','#6aa04e'],'#7fe05a']];
const rnd=(s=>()=>(s=(s*16807)%2147483647)/2147483647)(4211);
function geo(shape,p){
 const pos=[],nor=[],col=[],c=new T.Color(),u=.1,d=.06;
 const quad=(a,b,e,f,n,sh)=>{for(const q of[a,b,e,a,e,f]){pos.push(...q);nor.push(...n);col.push(c.r*sh,c.g*sh,c.b*sh)}};
 if(shape==='cube'){const N=6,h=.36;for(const[ax,s]of[[0,1],[0,-1],[1,1],[1,-1],[2,1],[2,-1]])for(let i=0;i<N;i++)for(let j=0;j<N;j++){
   c.set(p[Math.floor(rnd()*4)]);const at=(x,y)=>{const v=[0,0,0];v[ax]=s*h;v[(ax+1)%3]=(x/N*2-1)*h*s;v[(ax+2)%3]=(y/N*2-1)*h;return v},n=[0,0,0];n[ax]=s;quad(at(i,j),at(i+1,j),at(i+1,j+1),at(i,j+1),n,ax===1?1:.84)}}
 else{const rows=SH[shape],H=rows.length,at=(x,y)=>rows[y]&&rows[y][x]&&rows[y][x]!=='.';
  rows.forEach((r,y)=>[...r].forEach((ch,x)=>{if(!at(x,y))return;c.set(p[ch]);const X=(x-5)*u,Y=(H/2-y)*u,X2=X+u,Y2=Y-u;
   quad([X,Y2,d],[X2,Y2,d],[X2,Y,d],[X,Y,d],[0,0,1],1);quad([X2,Y2,-d],[X,Y2,-d],[X,Y,-d],[X2,Y,-d],[0,0,-1],1);
   if(!at(x-1,y))quad([X,Y2,-d],[X,Y2,d],[X,Y,d],[X,Y,-d],[-1,0,0],.72);if(!at(x+1,y))quad([X2,Y2,d],[X2,Y2,-d],[X2,Y,-d],[X2,Y,d],[1,0,0],.72);
   if(!at(x,y-1))quad([X,Y,d],[X2,Y,d],[X2,Y,-d],[X,Y,-d],[0,1,0],.95);if(!at(x,y+1))quad([X,Y2,-d],[X2,Y2,-d],[X2,Y2,d],[X,Y2,d],[0,-1,0],.6)}))}
 const g=new T.BufferGeometry();g.setAttribute('position',new T.Float32BufferAttribute(pos,3));g.setAttribute('normal',new T.Float32BufferAttribute(nor,3));g.setAttribute('color',new T.Float32BufferAttribute(col,3));return g}
const list=K.map(([name,s,p,asp])=>({name,geo:geo(s,p),asp:new T.Color(asp)}));
return{list,id:Object.fromEntries(list.map((k,i)=>[k.name,i]))}})();
