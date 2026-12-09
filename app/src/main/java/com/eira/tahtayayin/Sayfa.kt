package com.eira.tahtayayin

/** Akilli tahtada Chrome'un actigi izleme sayfasi (iki mod: ekran ve tahta). */
object Sayfa {
    val HTML = """<!doctype html>
<html lang="tr"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Tahta Yayın</title>
<style>
html,body{margin:0;height:100%;background:#000;overflow:hidden;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
#e{position:fixed;left:0;top:0;width:100%;height:100%;object-fit:contain;display:none}
#cz{position:fixed;left:0;top:0;width:100%;height:100%;display:none}
#cz canvas{position:absolute;left:0;top:0}
#ust{position:fixed;top:16px;right:16px;display:flex;gap:10px;align-items:center;transition:opacity .4s;z-index:5}
#ust.gizli{opacity:0;pointer-events:none}
.b{width:60px;height:60px;border-radius:18px;border:1px solid #2c3577;background:rgba(20,25,71,.88);color:#fff;font-size:28px;cursor:pointer;display:flex;align-items:center;justify-content:center}
.b:active{background:#7fa6ff}
#d{padding:12px 18px;border-radius:999px;border:1px solid #2c3577;background:rgba(20,25,71,.88);color:#eef1ff;font-size:17px;display:flex;align-items:center}
#d i{display:inline-block;width:11px;height:11px;border-radius:50%;background:#eab308;margin-right:9px}
#d.on i{background:#22c55e}
#sy{position:fixed;left:16px;bottom:16px;padding:8px 14px;border-radius:999px;background:rgba(20,25,71,.85);color:#eef1ff;font-size:16px;display:none;z-index:5}
#bek{position:fixed;left:0;top:0;right:0;bottom:0;display:flex;flex-direction:column;align-items:center;justify-content:center;color:#a7b0e2;font-size:24px;background:radial-gradient(1100px 700px at 25% 15%,#141c5e,#080b26);z-index:4}
#bek .ik{font-size:80px;margin-bottom:18px;animation:n 1.6s ease-in-out infinite}
@keyframes n{50%{opacity:.35;transform:scale(.92)}}
body.imlecsiz{cursor:none}
</style></head>
<body>
<img id="e" alt="">
<div id="cz"><canvas id="ak"></canvas><canvas id="kt"></canvas><canvas id="us"></canvas></div>
<div id="sy"></div>
<div id="bek"><div class="ik">📡</div><div id="bekY">Tablete bağlanılıyor…</div></div>
<div id="ust">
  <div id="d"><i></i><span id="dy">Bağlanıyor</span></div>
  <button class="b" id="tam" title="Tam ekran">⛶</button>
  <button class="b" id="yen" title="Yenile">⟳</button>
</div>
<script>
var e=document.getElementById('e'),cz=document.getElementById('cz'),d=document.getElementById('d'),dy=document.getElementById('dy');
var bek=document.getElementById('bek'),bekY=document.getElementById('bekY'),ust=document.getElementById('ust'),sy=document.getElementById('sy');
var ak=document.getElementById('ak'),kt=document.getElementById('kt'),us=document.getElementById('us');
var akx=ak.getContext('2d'),ktx=kt.getContext('2d'),usx=us.getContext('2d');
var mod=null,es=null,bagli=false,kopuk=false,sayac=0,gizleZ=null;

function durum(on,msg){
  bagli=on;d.className=on?'on':'';dy.textContent=on?'Canlı':'Bağlanıyor';
  bek.style.display=on?'none':'flex';if(msg)bekY.textContent=msg;
}

/* ---------------- EKRAN MODU (MJPEG) */
function baglan(){if(mod=='ekran')e.src='/stream?t='+Date.now();}
e.onerror=function(){if(mod!='ekran')return;durum(false);setTimeout(baglan,1000);};
e.onload=function(){if(mod=='ekran'&&e.naturalWidth>0)durum(true);};

/* ---------------- TAHTA MODU (canli cizim) */
var C={w:1600,h:1000,arka:'beyaz',c:[],m:{}},s=1,ox=0,oy=0,dpr=window.devicePixelRatio||1,lz=[],ustKirli=false;
var ZEMIN={beyaz:'#ffffff',kareli:'#ffffff',cizgili:'#ffffff',siyah:'#0f172a'},IZ=40;
function tr(x){x.setTransform(s*dpr,0,0,s*dpr,ox*dpr,oy*dpr);}
function boyutla(){
  dpr=window.devicePixelRatio||1;var cw=window.innerWidth,ch=window.innerHeight;
  [ak,kt,us].forEach(function(c){c.width=Math.round(cw*dpr);c.height=Math.round(ch*dpr);c.style.width=cw+'px';c.style.height=ch+'px';});
  s=Math.min(cw/C.w,ch/C.h);ox=(cw-C.w*s)/2;oy=(ch-C.h*s)/2;
  zeminCiz();hepsiniCiz();ustKirli=true;
}
function zeminCiz(){
  var x=akx;x.setTransform(1,0,0,1,0,0);x.fillStyle='#080b26';x.fillRect(0,0,ak.width,ak.height);
  tr(x);x.fillStyle=ZEMIN[C.arka]||'#fff';x.fillRect(0,0,C.w,C.h);
  if(C.arka=='kareli'||C.arka=='cizgili'){
    x.strokeStyle='#dbe3ee';x.lineWidth=1.5;x.beginPath();
    for(var y=IZ;y<C.h;y+=IZ){x.moveTo(0,y);x.lineTo(C.w,y);}
    if(C.arka=='kareli'){for(var X=IZ;X<C.w;X+=IZ){x.moveTo(X,0);x.lineTo(X,C.h);}}
    x.stroke();
  }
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
  for(var i=2;i<L;i+=2){x.quadraticCurveTo(n[i-2],n[i-1],(n[i-2]+n[i])/2,(n[i-1]+n[i+1])/2);}
  x.lineTo(n[L-2],n[L-1]);x.stroke();
}
function parca(x,c,k){
  var n=c.n,i=2*k,sx,sy2;if(k<1)return;
  if(k==1){sx=n[0];sy2=n[1];}else{sx=(n[i-4]+n[i-2])/2;sy2=(n[i-3]+n[i-1])/2;}
  stil(x,c);x.beginPath();x.moveTo(sx,sy2);
  x.quadraticCurveTo(n[i-2],n[i-1],(n[i-2]+n[i])/2,(n[i-1]+n[i+1])/2);x.stroke();
}
function sonParca(x,c){
  var n=c.n,L=n.length;if(L<4)return;
  stil(x,c);x.beginPath();x.moveTo((n[L-4]+n[L-2])/2,(n[L-3]+n[L-1])/2);x.lineTo(n[L-2],n[L-1]);x.stroke();
}
function hepsiniCiz(){
  ktx.setTransform(1,0,0,1,0,0);ktx.globalCompositeOperation='source-over';ktx.clearRect(0,0,kt.width,kt.height);
  tr(ktx);
  for(var i=0;i<C.c.length;i++){var c=C.c[i];if(c.p=='fosfor'&&!c.bitti)continue;yolCiz(ktx,c);}
  ktx.globalCompositeOperation='source-over';ktx.globalAlpha=1;
}
function olay(o){
  if(o.t=='durum'){
    var boyutDegisti=(o.w!=C.w||o.h!=C.h);
    C.w=o.w;C.h=o.h;C.arka=o.arka;C.c=[];C.m={};
    for(var i=0;i<o.c.length;i++){var c=o.c[i];c.bitti=true;C.c.push(c);C.m[c.i]=c;}
    sy.textContent='Sayfa '+o.sayfa+' / '+o.toplam;sy.style.display=o.toplam>1?'block':'none';
    if(boyutDegisti)boyutla();else{zeminCiz();hepsiniCiz();ustKirli=true;}
  }else if(o.t=='b'){
    var c={i:o.i,r:o.r,k:o.k,p:o.p,n:[o.x,o.y],bitti:false};C.c.push(c);C.m[o.i]=c;
    if(c.p=='fosfor')ustKirli=true;else{tr(ktx);nokta(ktx,c);}
  }else if(o.t=='e'){
    var c=C.m[o.i];if(!c)return;
    if(c.p=='fosfor'&&c.bitti){c.bitti=false;hepsiniCiz();}
    tr(ktx);
    for(var j=0;j<o.n.length;j+=2){c.n.push(o.n[j],o.n[j+1]);if(c.p!='fosfor')parca(ktx,c,c.n.length/2-1);}
    if(c.p=='fosfor')ustKirli=true;
  }else if(o.t=='s'){
    var c=C.m[o.i];if(!c)return;c.bitti=true;tr(ktx);
    if(c.p=='fosfor'){yolCiz(ktx,c);ustKirli=true;}else sonParca(ktx,c);
  }else if(o.t=='l'){
    lz.push({x:o.x,y:o.y,t:performance.now()});ustKirli=true;
  }
  ktx.globalCompositeOperation='source-over';ktx.globalAlpha=1;
}
function kare(){
  var simdi=performance.now();
  while(lz.length&&simdi-lz[0].t>700)lz.shift();
  if(ustKirli||lz.length){
    usx.setTransform(1,0,0,1,0,0);usx.clearRect(0,0,us.width,us.height);tr(usx);
    for(var i=0;i<C.c.length;i++){var c=C.c[i];if(c.p=='fosfor'&&!c.bitti)yolCiz(usx,c);}
    usx.globalAlpha=1;usx.globalCompositeOperation='source-over';
    for(var j=0;j<lz.length;j++){
      var p=lz[j],o=1-(simdi-p.t)/700;
      usx.globalAlpha=Math.max(0,o*0.85);usx.fillStyle='#ef4444';usx.shadowColor='#ef4444';usx.shadowBlur=18;
      usx.beginPath();usx.arc(p.x,p.y,(4+7*o),0,7);usx.fill();
    }
    usx.shadowBlur=0;usx.globalAlpha=1;
    ustKirli=lz.length>0;
  }
  requestAnimationFrame(kare);
}
requestAnimationFrame(kare);
window.addEventListener('resize',function(){if(mod=='cizim')boyutla();});

/* ---------------- MOD GECISI */
function modUygula(m){
  if(m==mod)return;mod=m;
  if(m=='cizim'){
    e.style.display='none';e.removeAttribute('src');cz.style.display='block';boyutla();
    if(!es){
      es=new EventSource('/olay');
      es.onmessage=function(ev){try{olay(JSON.parse(ev.data));}catch(_){}};
      es.onopen=function(){durum(true);};
      es.onerror=function(){durum(false);};
    }
  }else{
    if(es){es.close();es=null;}
    cz.style.display='none';sy.style.display='none';e.style.display='block';baglan();
  }
}
function kontrol(){
  var x=new XMLHttpRequest();
  x.open('GET','/durum?t='+Date.now(),true);x.timeout=2500;
  x.onload=function(){
    var j={};try{j=JSON.parse(x.responseText);}catch(_){}
    if(!j.yayinda){durum(false,'Tabletten yayın başlatılmadı');kopuk=true;return;}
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
    (el.requestFullscreen||el.webkitRequestFullscreen).call(el);
  }else{(document.exitFullscreen||document.webkitExitFullscreen).call(document);}
}
document.getElementById('tam').onclick=tamEkran;
document.getElementById('yen').onclick=function(){if(mod=='cizim'){if(es){es.close();es=null;}var m=mod;mod=null;modUygula(m);}else baglan();};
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
