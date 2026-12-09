package com.eira.tahtayayin

/** Akilli tahtada Chrome'un actigi izleme sayfasi. */
object Sayfa {
    val HTML = """<!doctype html>
<html lang="tr"><head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>Tahta Yayın</title>
<style>
html,body{margin:0;height:100%;background:#000;overflow:hidden;font-family:system-ui,-apple-system,Segoe UI,Roboto,sans-serif}
#e{position:fixed;left:0;top:0;width:100%;height:100%;object-fit:contain;display:block}
#ust{position:fixed;top:16px;right:16px;display:flex;gap:10px;align-items:center;transition:opacity .4s}
#ust.gizli{opacity:0;pointer-events:none}
.b{width:60px;height:60px;border-radius:18px;border:0;background:rgba(21,31,51,.88);color:#fff;font-size:28px;cursor:pointer;display:flex;align-items:center;justify-content:center}
.b:active{background:#3b82f6}
#d{padding:12px 18px;border-radius:999px;background:rgba(21,31,51,.88);color:#e5e7eb;font-size:17px;display:flex;align-items:center}
#d i{display:inline-block;width:11px;height:11px;border-radius:50%;background:#eab308;margin-right:9px}
#d.on i{background:#22c55e}
#bek{position:fixed;left:0;top:0;right:0;bottom:0;display:flex;flex-direction:column;align-items:center;justify-content:center;color:#94a3b8;font-size:24px;background:#0b1220}
#bek .ik{font-size:80px;margin-bottom:18px;animation:n 1.6s ease-in-out infinite}
@keyframes n{50%{opacity:.35;transform:scale(.92)}}
body.imlecsiz{cursor:none}
</style></head>
<body>
<img id="e" alt="">
<div id="bek"><div class="ik">📡</div><div id="bekY">Tablete bağlanılıyor…</div></div>
<div id="ust">
  <div id="d"><i></i><span id="dy">Bağlanıyor</span></div>
  <button class="b" id="tam" title="Tam ekran">⛶</button>
  <button class="b" id="yen" title="Yenile">⟳</button>
</div>
<script>
var e=document.getElementById('e'),d=document.getElementById('d'),dy=document.getElementById('dy');
var bek=document.getElementById('bek'),bekY=document.getElementById('bekY'),ust=document.getElementById('ust');
var bagli=false,kopuk=false,sayac=0,gizleZ=null;
function baglan(){e.src='/stream?t='+Date.now();}
function durum(on,msg){
  bagli=on;d.className=on?'on':'';dy.textContent=on?'Canlı':'Bağlanıyor';
  bek.style.display=on?'none':'flex';if(msg)bekY.textContent=msg;
}
e.onerror=function(){durum(false);setTimeout(baglan,1000);};
e.onload=function(){if(e.naturalWidth>0)durum(true);};
function kontrol(){
  var x=new XMLHttpRequest();
  x.open('GET','/durum?t='+Date.now(),true);x.timeout=2500;
  x.onload=function(){
    var j={};try{j=JSON.parse(x.responseText);}catch(_){}
    if(!j.yayinda){durum(false,'Tabletten yayın başlatılmadı');kopuk=true;return;}
    if(kopuk){kopuk=false;baglan();return;}
    if(e.naturalWidth>0)durum(true);else if(++sayac%3==0)baglan();
  };
  x.onerror=x.ontimeout=function(){durum(false,'Tablete ulaşılamıyor… (aynı Wi-Fi’de mi?)');kopuk=true;};
  x.send();
}
function tamEkran(){
  var el=document.documentElement;
  if(!document.fullscreenElement&&!document.webkitFullscreenElement){
    (el.requestFullscreen||el.webkitRequestFullscreen).call(el);
  }else{(document.exitFullscreen||document.webkitExitFullscreen).call(document);}
}
document.getElementById('tam').onclick=tamEkran;
document.getElementById('yen').onclick=function(){baglan();};
e.ondblclick=tamEkran;
function goster(){
  ust.className='';document.body.className='';
  clearTimeout(gizleZ);
  gizleZ=setTimeout(function(){if(bagli){ust.className='gizli';document.body.className='imlecsiz';}},3000);
}
['mousemove','touchstart','click'].forEach(function(t){document.addEventListener(t,goster,{passive:true});});
baglan();kontrol();setInterval(kontrol,2000);goster();
</script>
</body></html>
"""
}
