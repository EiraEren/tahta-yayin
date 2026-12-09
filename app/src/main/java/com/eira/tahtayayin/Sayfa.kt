package com.eira.tahtayayin

/** Akilli tahtada ve ogrenci telefonlarinda acilan izleme sayfasi. */
object Sayfa {
    val HTML = """<!doctype html>
<html lang="tr"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="theme-color" content="#080b26">
<title>Tahta Yayın</title>
<style>
html,body{margin:0;height:100%;background:#000;overflow:hidden;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
#e{position:fixed;left:0;top:0;width:100%;height:100%;object-fit:contain;display:none}
#cz{position:fixed;left:0;top:0;width:100%;height:100%;display:none}
#cz canvas{position:absolute;left:0;top:0}
#ust{position:fixed;top:16px;right:16px;display:flex;gap:10px;align-items:center;transition:opacity .4s;z-index:8}
#ust.gizli{opacity:0;pointer-events:none}
.b{width:60px;height:60px;border-radius:18px;border:1px solid #2c3577;background:rgba(20,25,71,.9);color:#fff;font-size:26px;cursor:pointer;display:flex;align-items:center;justify-content:center;text-decoration:none}
.b:active{background:#7fa6ff}
#d{padding:12px 18px;border-radius:999px;border:1px solid #2c3577;background:rgba(20,25,71,.9);color:#eef1ff;font-size:17px;display:flex;align-items:center}
#d i{display:inline-block;width:11px;height:11px;border-radius:50%;background:#facc15;margin-right:9px}
#d.on i{background:#4ade80}
#sy{position:fixed;left:16px;bottom:16px;padding:8px 14px;border-radius:999px;border:1px solid #2c3577;background:rgba(20,25,71,.85);color:#eef1ff;font-size:16px;display:none;z-index:6}
#say{position:fixed;left:16px;top:16px;padding:10px 22px;border-radius:22px;border:1px solid #2c3577;background:rgba(20,25,71,.92);color:#eef1ff;font-size:44px;font-weight:700;font-variant-numeric:tabular-nums;display:none;z-index:7;box-shadow:0 8px 30px rgba(0,0,0,.35)}
#say.az{color:#facc15}
#say.bitti{color:#fff;background:#dc2626;border-color:#f87171;animation:yan 1s steps(2) infinite}
@keyframes yan{50%{opacity:.55}}
#perde{position:fixed;left:0;top:0;right:0;bottom:0;display:none;flex-direction:column;align-items:center;justify-content:center;background:radial-gradient(1100px 700px at 25% 15%,#141c5e,#080b26);color:#a7b0e2;font-size:28px;z-index:5}
#perde .ik{font-size:110px;line-height:1;margin-bottom:18px;color:#7fa6ff;font-family:Segoe UI Symbol,DejaVu Sans,sans-serif}
#bek{position:fixed;left:0;top:0;right:0;bottom:0;display:flex;flex-direction:column;align-items:center;justify-content:center;color:#a7b0e2;font-size:24px;background:radial-gradient(1100px 700px at 25% 15%,#141c5e,#080b26);z-index:4}
#bek .ik{font-size:80px;margin-bottom:18px;animation:n 1.6s ease-in-out infinite}
@keyframes n{50%{opacity:.35;transform:scale(.92)}}
body.imlecsiz{cursor:none}
@media (max-width:600px){.b{width:48px;height:48px;font-size:22px}#d{font-size:14px;padding:9px 13px}#say{font-size:30px}}
</style></head>
<body>
<img id="e" alt="">
<div id="cz"><canvas id="ak"></canvas><canvas id="kt"></canvas><canvas id="us"></canvas></div>
<div id="sy"></div>
<div id="say"></div>
<div id="perde"><div class="ik">⏸&#xFE0E;</div><div>Kısa bir ara</div></div>
<div id="bek"><div class="ik">📡</div><div id="bekY">Tablete bağlanılıyor…</div></div>
<div id="ust">
  <div id="d"><i></i><span id="dy">Bağlanıyor</span></div>
  <a class="b" id="pdf" href="/ders.pdf" download="ders.pdf" title="Ders notlarını PDF indir">📥</a>
  <button class="b" id="tam" title="Tam ekran">⛶</button>
  <button class="b" id="yen" title="Yenile">⟳</button>
</div>
<script>
var e=document.getElementById('e'),cz=document.getElementById('cz'),d=document.getElementById('d'),dy=document.getElementById('dy');
var bek=document.getElementById('bek'),bekY=document.getElementById('bekY'),ust=document.getElementById('ust'),sy=document.getElementById('sy');
var say=document.getElementById('say'),perdeEl=document.getElementById('perde'),pdfBtn=document.getElementById('pdf');
var ak=document.getElementById('ak'),kt=document.getElementById('kt'),us=document.getElementById('us');
var akx=ak.getContext('2d'),ktx=kt.getContext('2d'),usx=us.getContext('2d');
var mod=null,es=null,bagli=false,kopuk=false,sayac=0,gizleZ=null,perde='yok';

function durum(on,msg){
  bagli=on;d.className=on?'on':'';dy.textContent=on?'Canlı':'Bağlanıyor';
  bek.style.display=on?'none':'flex';if(msg)bekY.textContent=msg;
}
function goruntuModu(){return mod=='ekran'||mod=='kamera';}

/* ---------------- EKRAN / KAMERA (MJPEG) */
function baglan(){if(goruntuModu())e.src='/stream?t='+Date.now();}
e.onerror=function(){if(!goruntuModu())return;durum(false);setTimeout(baglan,1000);};
e.onload=function(){if(goruntuModu()&&e.naturalWidth>0)durum(true);};

/* ---------------- TAHTA MODU (canli cizim) */
var C={w:1600,h:1000,arka:'beyaz',c:[],m:{},g:{z:1,tx:0,ty:0},res:null,on:null},s=1,ox=0,oy=0,dpr=window.devicePixelRatio||1,lz=[],ustKirli=false;
var resimler={};
var ZEMIN={beyaz:'#ffffff',kareli:'#ffffff',cizgili:'#ffffff',siyah:'#0f172a'},IZ=40;
function tr0(x){x.setTransform(s*dpr,0,0,s*dpr,ox*dpr,oy*dpr);}
function trV(x){var g=C.g;x.setTransform(s*g.z*dpr,0,0,s*g.z*dpr,(ox+s*g.tx)*dpr,(oy+s*g.ty)*dpr);}
function kirp(x){tr0(x);x.beginPath();x.rect(0,0,C.w,C.h);x.clip();}
function boyutla(){
  dpr=window.devicePixelRatio||1;var cw=window.innerWidth,ch=window.innerHeight;
  [ak,kt,us].forEach(function(c){c.width=Math.round(cw*dpr);c.height=Math.round(ch*dpr);c.style.width=cw+'px';c.style.height=ch+'px';});
  s=Math.min(cw/C.w,ch/C.h);ox=(cw-C.w*s)/2;oy=(ch-C.h*s)/2;
  zeminCiz();hepsiniCiz();ustKirli=true;
}
function resimAl(r){
  if(!r)return null;var im=resimler[r.i];
  if(!im){im=new Image();im.onload=function(){zeminCiz();};im.src='/resim/'+r.i;resimler[r.i]=im;}
  return im.complete&&im.naturalWidth>0?im:null;
}
function zeminCiz(){
  var x=akx;x.save();x.setTransform(1,0,0,1,0,0);x.fillStyle='#080b26';x.fillRect(0,0,ak.width,ak.height);
  kirp(x);x.fillStyle=ZEMIN[C.arka]||'#fff';x.fillRect(0,0,C.w,C.h);
  var g=C.g;
  if(C.arka=='kareli'||C.arka=='cizgili'){
    var ad=IZ*g.z;
    if(ad>=6){
      x.strokeStyle='#dbe3ee';x.lineWidth=1.5;x.beginPath();
      var y=((g.ty%ad)+ad)%ad;for(;y<C.h;y+=ad){x.moveTo(0,y);x.lineTo(C.w,y);}
      if(C.arka=='kareli'){var X=((g.tx%ad)+ad)%ad;for(;X<C.w;X+=ad){x.moveTo(X,0);x.lineTo(X,C.h);}}
      x.stroke();
    }
  }
  var im=resimAl(C.res);
  if(im){trV(x);x.drawImage(im,C.res.x,C.res.y,C.res.w,C.res.h);}
  x.restore();
}
function stil(x,c){
  x.lineCap='round';x.lineJoin='round';x.lineWidth=c.k;
  if(c.p=='silgi'){x.globalCompositeOperation='destination-out';x.globalAlpha=1;x.strokeStyle='#000';x.fillStyle='#000';}
  else{x.globalCompositeOperation='source-over';x.strokeStyle=c.r;x.fillStyle=c.r;x.globalAlpha=(c.p=='fosfor')?0.353:1;}
}
function nokta(x,c){stil(x,c);x.beginPath();x.arc(c.n[0],c.n[1],c.k/2,0,7);x.fill();}
function yolCiz(x,c){
  var n=c.n,L=n.length;if(L<=2){nokta(x,c);return;}
  stil(x,c);x.beginPath();x.moveTo(n[0],n[1]);
  if(c.d){for(var j=2;j<L;j+=2)x.lineTo(n[j],n[j+1]);x.stroke();return;}
  for(var i=2;i<L;i+=2){x.quadraticCurveTo(n[i-2],n[i-1],(n[i-2]+n[i])/2,(n[i-1]+n[i+1])/2);}
  x.lineTo(n[L-2],n[L-1]);x.stroke();
}
function parca(x,c,k){
  var n=c.n,i=2*k,sx,sy2;if(k<1)return;
  if(c.d){stil(x,c);x.beginPath();x.moveTo(n[i-2],n[i-1]);x.lineTo(n[i],n[i+1]);x.stroke();return;}
  if(k==1){sx=n[0];sy2=n[1];}else{sx=(n[i-4]+n[i-2])/2;sy2=(n[i-3]+n[i-1])/2;}
  stil(x,c);x.beginPath();x.moveTo(sx,sy2);
  x.quadraticCurveTo(n[i-2],n[i-1],(n[i-2]+n[i])/2,(n[i-1]+n[i+1])/2);x.stroke();
}
function sonParca(x,c){
  var n=c.n,L=n.length;if(L<4||c.d)return;
  stil(x,c);x.beginPath();x.moveTo((n[L-4]+n[L-2])/2,(n[L-3]+n[L-1])/2);x.lineTo(n[L-2],n[L-1]);x.stroke();
}
function ktdeCiz(f){ktx.save();kirp(ktx);trV(ktx);f(ktx);ktx.restore();ktx.globalCompositeOperation='source-over';ktx.globalAlpha=1;}
function hepsiniCiz(){
  ktx.save();ktx.setTransform(1,0,0,1,0,0);ktx.globalCompositeOperation='source-over';ktx.clearRect(0,0,kt.width,kt.height);ktx.restore();
  ktdeCiz(function(x){for(var i=0;i<C.c.length;i++){var c=C.c[i];if(c.p=='fosfor'&&!c.bitti)continue;yolCiz(x,c);}});
}
function olay(o){
  if(o.t=='mod'){modUygula(o.v);return;}
  if(o.t=='perde'){perdeUygula(o.v);return;}
  if(o.t=='sayac'){sayacUygula(o);return;}
  if(perde=='dondur'&&o.t!='durum')return;
  if(o.t=='durum'){
    if(perde=='dondur')return;
    var boyutDegisti=(o.w!=C.w||o.h!=C.h);
    C.w=o.w;C.h=o.h;C.arka=o.arka;C.c=[];C.m={};C.g=o.g||{z:1,tx:0,ty:0};C.res=o.res;C.on=null;
    for(var i=0;i<o.c.length;i++){var c=o.c[i];c.bitti=true;C.c.push(c);C.m[c.i]=c;}
    sy.textContent='Sayfa '+o.sayfa+' / '+o.toplam;sy.style.display=(o.toplam>1&&mod=='cizim')?'block':'none';
    if(boyutDegisti)boyutla();else{zeminCiz();hepsiniCiz();ustKirli=true;}
  }else if(o.t=='g'){
    C.g={z:o.z,tx:o.tx,ty:o.ty};zeminCiz();hepsiniCiz();ustKirli=true;
  }else if(o.t=='b'){
    var c={i:o.i,r:o.r,k:o.k,p:o.p,d:o.d,n:[o.x,o.y],bitti:false};C.c.push(c);C.m[o.i]=c;
    if(c.p=='fosfor')ustKirli=true;else ktdeCiz(function(x){nokta(x,c);});
  }else if(o.t=='e'){
    var c=C.m[o.i];if(!c)return;
    if(c.p=='fosfor'&&c.bitti){c.bitti=false;hepsiniCiz();}
    ktdeCiz(function(x){for(var j=0;j<o.n.length;j+=2){c.n.push(o.n[j],o.n[j+1]);if(c.p!='fosfor')parca(x,c,c.n.length/2-1);}});
    if(c.p=='fosfor')ustKirli=true;
  }else if(o.t=='s'){
    var c=C.m[o.i];if(!c)return;c.bitti=true;
    ktdeCiz(function(x){if(c.p=='fosfor')yolCiz(x,c);else sonParca(x,c);});
    if(c.p=='fosfor')ustKirli=true;
  }else if(o.t=='x'){
    var c=C.m[o.i];if(!c)return;delete C.m[o.i];C.c=C.c.filter(function(q){return q!==c;});hepsiniCiz();ustKirli=true;
  }else if(o.t=='o'){
    C.on=o.n?o:null;ustKirli=true;
  }else if(o.t=='l'){
    lz.push({x:o.x,y:o.y,t:performance.now()});ustKirli=true;
  }
}
function kare(){
  var simdi=performance.now();
  while(lz.length&&simdi-lz[0].t>700)lz.shift();
  if(mod=='cizim'&&(ustKirli||lz.length)){
    usx.setTransform(1,0,0,1,0,0);usx.clearRect(0,0,us.width,us.height);
    usx.save();kirp(usx);trV(usx);
    for(var i=0;i<C.c.length;i++){var c=C.c[i];if(c.p=='fosfor'&&!c.bitti)yolCiz(usx,c);}
    if(C.on)yolCiz(usx,C.on);
    usx.globalAlpha=1;usx.globalCompositeOperation='source-over';
    for(var j=0;j<lz.length;j++){
      var p=lz[j],o=1-(simdi-p.t)/700;
      usx.globalAlpha=Math.max(0,o*0.85);usx.fillStyle='#ef4444';usx.shadowColor='#ef4444';usx.shadowBlur=18;
      usx.beginPath();usx.arc(p.x,p.y,(4+7*o)/C.g.z,0,7);usx.fill();
    }
    usx.restore();
    ustKirli=lz.length>0;
  }
  sayacCiz();
  requestAnimationFrame(kare);
}
requestAnimationFrame(kare);
window.addEventListener('resize',function(){if(mod=='cizim')boyutla();});

/* ---------------- PERDE (dondur / karart) */
function perdeUygula(v){
  perde=v;
  perdeEl.style.display=(v=='karart')?'flex':'none';
}

/* ---------------- SAYAC */
var sayacBitis=0,sayacTop=0,bittiZaman=0,bipCalindi=false;
function sayacUygula(o){
  sayacTop=o.top;bipCalindi=false;bittiZaman=0;
  if(!o.top){sayacBitis=0;say.style.display='none';return;}
  sayacBitis=performance.now()+o.kalan*1000;
  if(o.kalan<=0)bipCalindi=true;
}
function bip(){
  try{var A=window.AudioContext||window.webkitAudioContext;var a=new A();
    [0,0.35,0.7].forEach(function(t){var os=a.createOscillator(),g=a.createGain();os.frequency.value=880;g.gain.value=0.25;os.connect(g);g.connect(a.destination);os.start(a.currentTime+t);os.stop(a.currentTime+t+0.22);});
  }catch(_){}
}
function sayacCiz(){
  if(!sayacTop)return;
  var kalan=Math.max(0,sayacBitis-performance.now());
  say.style.display='block';
  if(kalan<=0){
    if(!bittiZaman)bittiZaman=performance.now();
    if(!bipCalindi){bipCalindi=true;bip();}
    say.className='bitti';say.textContent='⏰ Süre doldu!';
    if(performance.now()-bittiZaman>15000){say.style.display='none';sayacTop=0;}
    return;
  }
  var sn=Math.ceil(kalan/1000),dk=Math.floor(sn/60),ss=sn%60;
  say.className=(sn<=30)?'az':'';
  say.textContent='⏱\uFE0E '+dk+':'+(ss<10?'0':'')+ss;
}

/* ---------------- MOD GECISI */
function canliBaglan(){
  if(es)return;
  es=new EventSource('/olay');
  es.onmessage=function(ev){try{olay(JSON.parse(ev.data));}catch(_){}};
  es.onopen=function(){if(mod=='cizim')durum(true);};
  es.onerror=function(){if(mod=='cizim')durum(false);};
}
function modUygula(m){
  if(!m||m==mod)return;mod=m;
  pdfBtn.style.display=(m=='cizim')?'flex':'none';
  if(m=='cizim'){
    e.style.display='none';e.removeAttribute('src');cz.style.display='block';boyutla();
    if(es&&es.readyState==1)durum(true);
  }else{
    cz.style.display='none';sy.style.display='none';e.style.display='block';baglan();
  }
}
function kontrol(){
  var x=new XMLHttpRequest();
  x.open('GET','/durum?t='+Date.now(),true);x.timeout=2500;
  x.onload=function(){
    var j={};try{j=JSON.parse(x.responseText);}catch(_){}
    if(!j.yayinda){durum(false,'Tabletten yayın başlatılmadı');kopuk=true;return;}
    canliBaglan();
    if(j.perde&&j.perde!=perde)perdeUygula(j.perde);
    var yeni=(j.mod||'ekran');
    if(yeni!=mod){modUygula(yeni);kopuk=false;return;}
    if(mod=='cizim'){if(es&&es.readyState==1)durum(true);kopuk=false;return;}
    if(kopuk){kopuk=false;baglan();return;}
    if(e.naturalWidth>0)durum(true);else if(++sayac%3==0)baglan();
  };
  x.onerror=x.ontimeout=function(){durum(false,'Tablete ulaşılamıyor… (aynı Wi-Fi’de mi?)');kopuk=true;};
  x.send();
}

/* ---------------- ARAYUZ */
function tamEkran(){
  var el=document.documentElement;
  if(!document.fullscreenElement&&!document.webkitFullscreenElement){
    var f=el.requestFullscreen||el.webkitRequestFullscreen;if(f)f.call(el);
  }else{var c=document.exitFullscreen||document.webkitExitFullscreen;if(c)c.call(document);}
}
document.getElementById('tam').onclick=tamEkran;
document.getElementById('yen').onclick=function(){
  if(es){es.close();es=null;}canliBaglan();
  if(mod=='cizim'){var m=mod;mod=null;modUygula(m);}else baglan();
};
document.addEventListener('dblclick',tamEkran);
function goster(){
  ust.className='';document.body.className='';
  clearTimeout(gizleZ);
  gizleZ=setTimeout(function(){if(bagli){ust.className='gizli';document.body.className='imlecsiz';}},3000);
}
['mousemove','touchstart','click'].forEach(function(t){document.addEventListener(t,goster,{passive:true});});
kontrol();setInterval(kontrol,2000);goster();
</script>
</body></html>
"""
}
