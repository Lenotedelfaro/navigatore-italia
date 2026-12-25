import * as THREE from 'three';
function compatta(g){const ix=g.index.array,map=new Map(),out=[];for(const i of ix){if(!map.has(i))map.set(i,map.size);out.push(map.get(i))}for(const n of Object.keys(g.attributes)){const a=g.attributes[n],b=new Float32Array(map.size*a.itemSize);for(const[o,q]of map)for(let c=0;c<a.itemSize;c++)b[q*a.itemSize+c]=a.array[o*a.itemSize+c];g.setAttribute(n,new THREE.BufferAttribute(b,a.itemSize))}g.setIndex(out)}
const sp=(v,p)=>Math.sign(v)*Math.pow(Math.abs(v),p);
const lerp=(a,b,t)=>a+(b-a)*t, cl=(v,a=0,b=1)=>Math.min(b,Math.max(a,v)), ss=(a,b,x)=>{const t=cl((x-a)/(b-a));return t*t*(3-2*t)};
function loft(N,M,f){const p=[],ix=[];for(let i=0;i<=N;i++)for(let j=0;j<=M;j++)p.push(...f(i/N,j/M*2*Math.PI));
 for(let i=0;i<N;i++)for(let j=0;j<M;j++){const a=i*(M+1)+j,b=a+1,c=a+M+1,d=c+1;ix.push(a,c,b,b,c,d)}
 const g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(p,3));g.setIndex(ix);g.computeVertexNormals();
 // weld seam normals
 const n=g.attributes.normal;for(let i=0;i<=N;i++){const a=i*(M+1),b=a+M;const v=new THREE.Vector3(n.getX(a)+n.getX(b),n.getY(a)+n.getY(b),n.getZ(a)+n.getZ(b)).normalize();n.setXYZ(a,v.x,v.y,v.z);n.setXYZ(b,v.x,v.y,v.z)}
 return g}
function decal(geo,axis,sign,L,W,H,draw,mat,off=.006){ // planar projected decal
 const S=200,cw=Math.round((axis=='z'?L:W)*S),ch=Math.round(H*S);const c=document.createElement('canvas');c.width=cw;c.height=ch;const x=c.getContext('2d');
 x.setTransform(S,0,0,-S,cw/2,ch);draw(x);const t=new THREE.CanvasTexture(c);t.colorSpace=THREE.SRGBColorSpace;t.anisotropy=8;
 const g=geo.clone(),P=g.attributes.position,Nn=g.attributes.normal,uv=[];
 for(let i=0;i<P.count;i++){uv.push((axis=='z'?P.getX(i)/L:P.getZ(i)/W)+.5,P.getY(i)/H);P.setXYZ(i,P.getX(i)+Nn.getX(i)*off,P.getY(i)+Nn.getY(i)*off,P.getZ(i)+Nn.getZ(i)*off)}
 g.setAttribute('uv',new THREE.Float32BufferAttribute(uv,2));const ix=geo.index.array,k=[];
 const comp=(i)=>axis=='z'?Nn.getZ(i):Nn.getX(i);
 for(let i=0;i<ix.length;i+=3){const s=(comp(ix[i])+comp(ix[i+1])+comp(ix[i+2]))/3*sign;if(s>.22)k.push(ix[i],ix[i+1],ix[i+2])}
 g.setIndex(k);compatta(g);const m=mat.clone();m.map=t;m.transparent=true;m.alphaTest=.04;m.depthWrite=false;m.polygonOffset=true;m.polygonOffsetFactor=-1;const me=new THREE.Mesh(g,m);me.castShadow=false;me.renderOrder=mat.isMeshBasicMaterial?2:1;return me}
const poly=(x,pts,col)=>{x.fillStyle=col;x.beginPath();pts.forEach((p,i)=>i?x.lineTo(...p):x.moveTo(...p));x.closePath();x.fill();x.strokeStyle=col;x.lineWidth=.05;x.lineJoin='round';x.stroke()};
const rr=(x,a,b,w,h,r,col)=>{x.fillStyle=col;x.beginPath();x.roundRect(a,b,w,h,r);x.fill()};
export const CARS={
 city:{L:3.7,W:1.7,H:1.58,belt:1.0,hood:.93,nose:.8,x0:1.28,x1:.62,x2:-1.5,x3:-1.86,r:.33,clr:.2,wb:2.3,off:-.02,lean:.1,sq:6,clad:.1,rail:1,lamp:'sq',tail:'vert'},
 cross:{L:4.1,W:1.82,H:1.56,belt:.98,hood:.94,nose:.8,x0:1.2,x1:.42,x2:-1.4,x3:-2.0,r:.36,clr:.23,wb:2.6,off:0,lean:.13,sq:5,clad:.17,rail:1,lamp:'y',tail:'c'},
 util:{L:4.06,W:1.77,H:1.44,belt:.93,hood:.88,nose:.72,x0:1.22,x1:.32,x2:-1.3,x3:-2.0,r:.34,clr:.16,wb:2.54,off:0,lean:.14,sq:5,clad:0,rail:0,lamp:'slim',tail:'slim',blackroof:1},
 suv:{L:4.8,W:1.9,H:1.72,belt:1.1,hood:1.08,nose:.92,x0:1.42,x1:.72,x2:-2.0,x3:-2.38,r:.39,clr:.22,wb:2.82,off:.02,lean:.11,sq:6,clad:.14,rail:1,lamp:'vert',tail:'vert2'},
 mini4:{L:4.15,W:1.76,H:1.62,belt:1.0,hood:.95,nose:.82,x0:1.3,x1:.55,x2:-1.6,x3:-2.05,r:.35,clr:.24,wb:2.5,off:0,lean:.13,sq:4.6,clad:.15,rail:1,lamp:'round',tail:'vert'},
 comp:{L:4.35,W:1.82,H:1.42,belt:.93,hood:.88,nose:.74,x0:1.2,x1:.25,x2:-1.3,x3:-2.12,r:.36,clr:.14,wb:2.64,off:.02,lean:.17,sq:4.8,clad:0,rail:0,lamp:'ang',tail:'slim'}
};
export function makeCar(id,color,{lights=false}={}){
 const p=CARS[id],G=new THREE.Group(),{L,W,H}=p,bk='#14171a';
 const paint=new THREE.MeshPhysicalMaterial({name:'vernice',color,metalness:.25,roughness:.36,clearcoat:1,clearcoatRoughness:.06});
 const dark=new THREE.MeshPhysicalMaterial({roughness:.5,metalness:.1});
 const glass=new THREE.MeshPhysicalMaterial({roughness:.06,metalness:.5,clearcoat:1});
 const lit=new THREE.MeshBasicMaterial({toneMapped:false});
 const top=x=>{const a=lerp(p.belt,p.hood,ss(p.x0-.35,p.x0+.1,x));return lerp(a,p.nose,Math.pow(cl((x-p.x0)/(L/2-p.x0)),1.9))-.03*ss(-L/2+.35,-L/2,x)};
 const m=5.2,nn=p.sq;
 const body=loft(72,48,(t,th)=>{let u=t*2-1;u=Math.sign(u)*(1-Math.pow(1-Math.abs(u),2.1));const mm=u<0?11:m,s=Math.pow(Math.max(0,1-Math.pow(Math.abs(u),mm)),1/mm),x=u*L/2;
  const plan=1-.07*Math.pow(cl((x-L*.2)/(L*.3)),2)-.045*Math.pow(cl((-x-L*.2)/(L*.3)),2);
  const yt=top(x),yb=p.clr+.07*Math.pow(Math.abs(u),6),mid=lerp(yb,yt,.45);const sn=Math.sin(th),c=Math.cos(th);
  const h=(sn>0?yt-mid:mid-yb)*lerp(u<0?.88:.55,1,s)*(s<.02?s*20+0:1);const y=mid+h*sp(sn,2/nn);
  const tumble=1-.05*cl((y-mid)/(yt-mid))**2-.05*cl((mid-y)/(mid-yb))**2;
  return[x,y,W/2*plan*s*tumble*sp(c,2/nn)]});
 const roof=x=>x>p.x1?lerp(H,p.belt-.06,Math.pow((x-p.x1)/(p.x0-p.x1),1.12)):x<p.x2?lerp(H-.05,p.belt-.06,Math.pow((p.x2-x)/(p.x2-p.x3),1.35)):H-.05*Math.pow(cl((p.x1-x)/(p.x1-p.x2)),2);
 const cab=loft(72,48,(t,th)=>{const x=lerp(p.x3+.1,p.x0,t),yt=roof(x),yb=p.belt-.12,sn=Math.sin(th),c=Math.cos(th);const y=yb+(yt-yb)*Math.max(0,sp(sn,2/5));
  const e=Math.pow(Math.max(0,1-Math.pow(Math.abs(2*t-1),7)),1/7);const f=(y-p.belt)/(H-p.belt);
  return[x,y,(W/2-.06)*(1-p.lean*Math.max(0,f))*lerp(.86,1,e)*sp(c,2/6.5)]});
 const add=(g,m)=>{const o=new THREE.Mesh(g,m);o.castShadow=o.receiveShadow=true;G.add(o);return o};
 const pad=(g)=>g;add(body,paint);add(cab,p.blackroof?new THREE.MeshPhysicalMaterial({color:'#15181b',roughness:.2,clearcoat:1}):paint);
 const wx=[p.wb/2+p.off,-p.wb/2+p.off],b=p.belt,yT=H-.13;
 const inset=(y)=>{ // window front/rear x at y
  const f=(y-b+.06)/(H-b+.06);return[p.x1+(p.x0-p.x1)*Math.pow(1-f,1/1.12)-.17,p.x2-(p.x2-p.x3)*Math.pow(1-f,1/1.35)+.2]};
 const bp=.02-(.62-p.x1)*.3, y0=b+.07;const [f0,r0]=inset(y0),[f1,r1]=inset(yT);
 for(const s of[1,-1]){
  G.add(decal(cab,'z',s,L,W,H,x=>{poly(x,[[bp+.07,y0],[f0-.05,y0],[f1,yT],[bp+.05,yT]],'#0d1318');const cp=r0+.52;poly(x,[[bp-.07,y0],[cp,y0],[cp-.05,yT],[bp-.06,yT]],'#0d1318');if(L>3.9||p.sq>5)poly(x,[[cp-.13,y0+.01],[r0+.12,y0+.05],[r1+.05,yT],[cp-.16,yT]],'#0d1318')},glass));
  G.add(decal(body,'z',s,L,W,H,x=>{
   for(const w of wx){x.fillStyle=bk;x.beginPath();x.arc(w,p.r,p.r*1.2+(p.clad?.05:0),0,7);x.fill()}
   x.fillStyle=bk;if(p.clad)x.fillRect(-L/2,0,L,p.clr+.05+p.clad);else x.fillRect(-L/2,0,L,p.clr+.05);
   x.strokeStyle='rgba(0,0,0,.95)';x.lineWidth=.011;for(const d of[bp,p.x0-.42,r0+.42]){x.beginPath();x.moveTo(d,p.clr+.12);x.lineTo(d,b);x.stroke()}
   rr(x,bp+.06,b-.17,.17,.035,.017,'#1b1f23');rr(x,r0+.5,b-.17,.17,.035,.017,'#1b1f23');},dark));
 }
 const zz=(W/2);
 G.add(decal(cab,'x',1,L,W,H,x=>poly(x,[[-zz+.17,b-.04],[zz-.17,b-.04],[zz-.27,H-.12],[-zz+.27,H-.12]],'#0d1318'),glass));
 G.add(decal(cab,'x',-1,L,W,H,x=>{poly(x,[[-zz+.22,b+.08],[zz-.22,b+.08],[zz-.3,H-.16],[-zz+.3,H-.16]],'#0d1318')},glass));
 const n=p.nose;
 G.add(decal(body,'x',1,L,W,H,x=>{x.fillStyle=bk;x.fillRect(-zz,0,W,p.clr+.09+p.clad*.6);rr(x,-.5,p.clr+.13,1,.15,.04,bk);
  if(p.lamp=='vert')rr(x,-.52,n-.33,1.04,.2,.05,bk);else if(p.lamp=='ang')poly(x,[[-.36,n-.17],[.36,n-.17],[.42,n-.32],[.26,n-.42],[-.26,n-.42],[-.42,n-.32]],bk);else rr(x,-zz+.12,n-.27,W-.24,.15,.05,bk);
  rr(x,-.26,p.clr+.17,.52,.11,.01,'#f1f3f2')},dark));
 G.add(decal(body,'x',1,L,W,H,x=>{for(const s of[1,-1]){const q=(a,y,w,h,r,c)=>rr(x,s>0?a:-a-w,y,w,h,r,c||'#f6fbff');
  if(p.lamp=='sq'){for(let i=0;i<3;i++)for(let j=0;j<2;j++)q(.46+i*.085,n-.25+j*.075,.065,.055,.008)}else if(p.lamp=='vert'){q(.56,n-.4,.09,.32,.03);q(.56,n-.15,.24,.06,.02)}else if(p.lamp=='round'){x.fillStyle='#f6fbff';x.beginPath();x.arc(s*.58,n-.2,.1,0,7);x.fill()}else if(p.lamp=='y'){q(.48,n-.215,.24,.035,.01);q(.62,n-.27,.035,.15,.01)}else if(p.lamp=='ang')poly(x,[[s*.5,n-.2],[s*.76,n-.15],[s*.74,n-.22],[s*.55,n-.24]],'#f6fbff');else q(.46,n-.215,.3,.045,.015)}},lit,.012));
 G.add(decal(body,'x',-1,L,W,H,x=>{x.fillStyle=bk;x.fillRect(-zz,0,W,p.clr+.12+p.clad*.7);x.strokeStyle='#000';x.lineWidth=.012;x.beginPath();x.roundRect(-zz+.24,p.clr+.24+p.clad*.4,W-.48,1.2,.06);x.stroke();
  rr(x,-.29,b-.38,.58,.13,.012,'#f1f3f2');rr(x,-.29,b-.38,.05,.13,.01,'#1c4fbf');rr(x,.24,b-.38,.05,.13,.01,'#1c4fbf');rr(x,-.2,b-.2,.4,.03,.01,'#cfd4d8');
  if(p.tail=='slim')rr(x,-zz+.12,b-.2,W-.24,.1,.04,'#3a0608')},dark));
 G.add(decal(body,'x',-1,L,W,H,x=>{for(const s of[1,-1]){const q=(a,y,w,h,r)=>rr(x,s>0?a:-a-w,y,w,h,r,lights?'#ff2a24':'#d6120f');
  if(p.tail=='vert')q(zz-.25,b-.42,.12,.32,.03);else if(p.tail=='vert2'){q(zz-.27,b-.5,.07,.4,.02);q(zz-.17,b-.44,.045,.34,.02)}else if(p.tail=='c'){q(zz-.4,b-.17,.27,.05,.02);q(zz-.4,b-.33,.27,.05,.02);q(zz-.19,b-.33,.06,.2,.02)}else q(zz-.52,b-.185,.38,.065,.025)}},lit,.012));
 // wheels
 const ty=new THREE.MeshStandardMaterial({color:'#0c0d0e',roughness:.85}),ri=new THREE.MeshStandardMaterial({color:'#c9ced3',metalness:.85,roughness:.28}),dk=new THREE.MeshStandardMaterial({color:'#1a1c1f',roughness:.6});
 for(const w of wx)for(const s of[1,-1]){const g=new THREE.Group(),r=p.r,wd=.22;
  const lp=[[r*.66,-wd/2],[r*.9,-wd/2],[r*.985,-wd/2+.03],[r,-wd/2+.06],[r,wd/2-.06],[r*.985,wd/2-.03],[r*.9,wd/2],[r*.66,wd/2]].map(a=>new THREE.Vector2(...a));
  const t=new THREE.Mesh(new THREE.LatheGeometry(lp,48),ty);t.rotation.x=Math.PI/2;t.castShadow=true;g.add(t);
  const d=new THREE.Mesh(new THREE.CylinderGeometry(r*.68,r*.68,.12,40),dk);d.rotation.x=Math.PI/2;g.add(d);
  const rim=new THREE.Mesh(new THREE.TorusGeometry(r*.67,.014,10,48),ri);rim.position.z=s*(wd/2-.012);g.add(rim);
  for(let i=0;i<5;i++){const a=i/5*Math.PI*2+.3;for(const k of[-.13,.13]){const sg=new THREE.BoxGeometry(r*.6,.03,.03);sg.translate(r*.35,0,0);const o=new THREE.Mesh(sg,ri);o.rotation.z=a+k;o.position.z=s*(wd/2-.03);g.add(o)}}
  const h=new THREE.Mesh(new THREE.CylinderGeometry(r*.17,r*.17,.05,24),ri);h.rotation.x=Math.PI/2;h.position.z=s*(wd/2-.03);g.add(h);
  g.position.set(w,r,s*(W/2-wd/2+.012));G.add(g)}
 // mirrors, rails, shark fin
 const mg=new THREE.SphereGeometry(1,20,14);for(const s of[1,-1]){const o=add(mg,paint);o.scale.set(.09,.075,.13);o.position.set(p.x0-.52,b+.08,s*(W/2+.05));
  if(p.rail){const g=new THREE.CapsuleGeometry(.018,(p.x1-p.x2)*.82,4,8);const q=add(g,new THREE.MeshStandardMaterial({color:'#2a2e32',roughness:.4,metalness:.5}));q.rotation.z=Math.PI/2;q.position.set((p.x1+p.x2)/2-.05,H-.015,s*(W/2-.06)*(1-p.lean)*.8)}}
 if(p.sq<6){const f=add(new THREE.ConeGeometry(.05,.1,12),dk);f.scale.z=.35;f.position.set(p.x2+.12,H-.01,0)}
 return G}
const M=(c,o={})=>new THREE.MeshPhysicalMaterial({color:c,roughness:.55,...o});
function limb(G,a,b,r,m,r2){const A=new THREE.Vector3(...a),B=new THREE.Vector3(...b),d=B.clone().sub(A);const g=new THREE.CylinderGeometry(r2??r,r,d.length(),18,1);const o=new THREE.Mesh(g,m);o.position.copy(A).lerp(B,.5);o.quaternion.setFromUnitVectors(new THREE.Vector3(0,1,0),d.normalize());o.castShadow=true;G.add(o);for(const[q,k]of[[A,r],[B,r2??r]]){const s=new THREE.Mesh(new THREE.SphereGeometry(k,18,12),m);s.position.copy(q);s.castShadow=true;G.add(s)}return o}
const ell=(G,p,s,m)=>{const o=new THREE.Mesh(new THREE.SphereGeometry(1,28,20),m);o.position.set(...p);o.scale.set(...s);o.castShadow=true;G.add(o);return o};
export function makeMoto(color){const G=new THREE.Group(),pt=M(color,{name:'vernice',clearcoat:1,roughness:.3}),bk=M('#17191c'),mt=M('#aab0b6',{metalness:.9,roughness:.3}),ja=M('#2b3442',{roughness:.8}),je=M('#1d2430',{roughness:.9});
 for(const[x,w]of[[.75,.055],[-.72,.085]]){const t=new THREE.Mesh(new THREE.TorusGeometry(.27,w,16,48),bk);t.position.set(x,.33,0);t.castShadow=true;G.add(t);const r=new THREE.Mesh(new THREE.TorusGeometry(.2,.018,10,40),mt);r.position.copy(t.position);G.add(r);for(let i=0;i<5;i++)limb(G,[x,.33,0],[x+.2*Math.cos(i*1.257),.33+.2*Math.sin(i*1.257),0],.014,mt)}
 for(const s of[1,-1]){limb(G,[.75,.33,s*.1],[.5,.95,s*.1],.026,mt);limb(G,[-.72,.33,s*.11],[-.1,.42,s*.1],.032,bk);limb(G,[.42,1.02,0],[.3,1.06,s*.36],.018,bk);limb(G,[.38,1.07,s*.3],[.36,1.24,s*.34],.008,bk);ell(G,[.36,1.26,s*.36],[.03,.05,.08],bk);
  const c=new THREE.Mesh(new THREE.BoxGeometry(.44,.34,.2),bk);c.position.set(-.62,.68,s*.3);c.castShadow=true;G.add(c);const l=new THREE.Mesh(new THREE.BoxGeometry(.45,.05,.21),pt);l.position.set(-.62,.83,s*.3);G.add(l)}
 ell(G,[.05,.5,0],[.32,.22,.17],mt);ell(G,[.2,.86,0],[.36,.18,.17],pt);ell(G,[.55,.98,0],[.2,.17,.17],pt);ell(G,[-.35,.86,0],[.42,.07,.15],bk);limb(G,[-.1,.42,.16],[-.75,.55,.2],.045,mt,.055);
 const ws=ell(G,[.6,1.2,0],[.04,.2,.16],M('#9fc4d6',{transparent:true,opacity:.45,roughness:.05}));ws.rotation.z=.5;
 ell(G,[-.84,.86,0],[.03,.035,.11],new THREE.MeshBasicMaterial({color:'#ff2a1e',toneMapped:false}));const pl=new THREE.Mesh(new THREE.BoxGeometry(.01,.15,.17),M('#f3f4f3'));pl.position.set(-.93,.62,0);G.add(pl);
 const tb=new THREE.Mesh(new THREE.BoxGeometry(.32,.28,.44),bk);tb.position.set(-.76,1.08,0);tb.castShadow=true;G.add(tb);const tl=new THREE.Mesh(new THREE.BoxGeometry(.02,.05,.3),new THREE.MeshBasicMaterial({color:'#c4160f'}));tl.position.set(-.925,1.1,0);G.add(tl);
 ell(G,[-.28,1.0,0],[.17,.14,.19],je);limb(G,[-.26,1.02,0],[-.1,1.45,0],.17,ja,.19);for(const s of[1,-1]){limb(G,[-.25,1,s*.1],[.12,.88,s*.24],.085,je,.07);limb(G,[.12,.88,s*.24],[-.02,.45,s*.22],.065,je,.055);limb(G,[-.08,1.47,s*.2],[.08,1.2,s*.34],.065,ja,.055);limb(G,[.08,1.2,s*.34],[.3,1.08,s*.33],.052,ja,.045)}
 ell(G,[-.02,1.76,0],[.15,.16,.135],pt);ell(G,[.05,1.76,0],[.1,.085,.125],bk);const st=new THREE.Mesh(new THREE.BoxGeometry(.02,.035,.32),M('#e9edf0',{emissive:'#667'}));st.position.set(-.275,1.32,0);st.rotation.z=-.36;G.add(st);return G}
export function makeWalker(color){const G=new THREE.Group(),sh=M(color,{name:'vernice',roughness:.85}),pa=M('#38414f',{roughness:.9}),sk=M('#d9a07c',{roughness:.7}),bg=M('#e8a21a',{roughness:.7}),ha=M('#3a2618',{roughness:.9}),so=M('#f2f2ee');
 limb(G,[0,.92,0],[.03,1.38,0],.15,sh,.17);ell(G,[0,.92,0],[.14,.13,.17],pa);
 limb(G,[0,.9,.09],[.2,.5,.09],.08,pa,.062);limb(G,[.2,.5,.09],[.3,.09,.09],.058,pa,.045);limb(G,[0,.9,-.09],[-.08,.48,-.09],.08,pa,.062);limb(G,[-.08,.48,-.09],[-.33,.17,-.09],.058,pa,.045);ell(G,[.36,.05,.09],[.13,.05,.05],so);ell(G,[-.33,.1,-.09],[.11,.055,.05],so).rotation.z=-.7;
 for(const s of[1,-1]){limb(G,[.02,1.4,s*.19],[-s*.12,1.13,s*.25],.055,sh,.048);limb(G,[-s*.12,1.13,s*.25],[-s*.1+.14,.92,s*.24],.042,sk,.034)}
 limb(G,[.03,1.45,0],[.05,1.58,0],.05,sk);ell(G,[.06,1.7,0],[.105,.13,.1],sk);ell(G,[.03,1.73,0],[.115,.125,.112],ha);
 const b=new THREE.Mesh(new THREE.CapsuleGeometry(.14,.24,8,18),bg);b.scale.set(.75,1,1.05);b.position.set(-.21,1.2,0);b.castShadow=true;G.add(b);ell(G,[-.31,1.1,0],[.05,.09,.1],M('#c98607',{roughness:.7}));return G}
