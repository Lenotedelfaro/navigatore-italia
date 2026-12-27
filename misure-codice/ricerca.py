"""Ricerca nella pagina nuova con i servizi veri, dall'indirizzo del sito."""
import sys,time,json
import json as _j,urllib.request as _u
_r=_j.loads(_u.urlopen(_u.Request('https://www.lenotedelfaro.it/app/nav/api.php',data=b'{"azione":"base","chiave":""}',headers={'Content-Type':'application/json','User-Agent':'Mozilla/5.0'}),timeout=30).read()); CHIAVE=_r.get('tomtom',''); print('::add-mask::'+CHIAVE,flush=True)
from playwright.sync_api import sync_playwright
f=open('partiora.html','rb').read()
with sync_playwright() as p:
    b=getattr(p,sys.argv[1]).launch(args=['--use-angle=swiftshader','--use-gl=angle','--enable-unsafe-swiftshader','--ignore-gpu-blocklist'] if sys.argv[1]=='chromium' else [])
    x=b.new_context(viewport={'width':390,'height':800},locale='it-IT',geolocation={'latitude':41.153,'longitude':15.089},permissions=['geolocation'],service_workers='block'); g=x.new_page(); n=[0,0]
    x.route('**/app/nav/partiora.html*',lambda r:r.fulfill(body=f,content_type='text/html; charset=utf-8'))
    g.on('request',lambda r:n.__setitem__(0,n[0]+1) if 'api.tomtom.com/search' in r.url else n.__setitem__(1,n[1]+1) if 'photon' in r.url else None); g.on('pageerror',lambda e:print('ESITO ERR',str(e)[:200]))
    g.on('response',lambda r:print('ESITO api',r.status,r.request.post_data[:40] if r.request.post_data else '') if 'api.php' in r.url and r.request.method=='POST' else None); g.on('requestfailed',lambda r:print('ESITO fallita',r.url.split('?')[0][:90],r.failure) if 'api.php' in r.url or 'tomtom' in r.url else None)
    g.add_init_script('localStorage["nav.chiaveTraffico"]='+_j.dumps(_j.dumps(CHIAVE)))
    g.add_init_script("localStorage['nav.luoghi']??=JSON.stringify([{n:'Piscina comunale',d:'Via Serra, Ariano Irpino',a:41.15,o:15.08,t:'preferito',m:Date.now()},{n:'Via Roma 1',d:'Napoli',a:40.85,o:14.26,t:'casa',m:Date.now()}])")
    g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html'); g.wait_for_function('window.NAV',timeout=60000); g.wait_for_timeout(5000); print('ESITO chiave presente',g.evaluate("(localStorage['nav.chiaveTraffico']??'').length"), 'versione', g.evaluate("document.querySelector('meta[name=versione]').content"), g.url)
    def scrivi(t,attesa=2500):
        g.fill('#q',''); a=n[:]; g.focus('#q'); primo=None; t0=None
        for i,c in enumerate(t):
            g.keyboard.type(c); g.wait_for_timeout(90)
            if i in(1,): print('ESITO  dopo',t[:i+1],'->',[z.replace('\n',' | ') for z in g.locator('#esiti .luogo').all_inner_texts()][:3])
        t0=time.time()
        while time.time()-t0<6:
            if g.locator('#esiti .luogo').count(): primo=round((time.time()-t0)*1000); break
            g.wait_for_timeout(30)
        g.wait_for_timeout(attesa); print('ESITO',t,'| primi suggerimenti dopo',primo,'ms | richieste TomTom',n[0]-a[0],'Photon',n[1]-a[1],'|',[z.replace('\n',' | ') for z in g.locator('#esiti .luogo').all_inner_texts()][:7])
    g.wait_for_timeout(6000); print('ESITO in memoria',g.evaluate("NAV.attivita.quante()"),'attivita')
    for t in ('pm calzature ariano','pm calz','calzature','parrucchiere','gommista ariano','sensation','p.m. calzature','pizzeria','bar roma','via cardito 12 ariano irpino','ariano irpino','conad avellino','casa','calzature napoli'): scrivi(t)
    print('ESITO tempo di ricerca ms',g.evaluate("(()=>{const t=performance.now();for(let i=0;i<10;i++)NAV.attivita.cerca('calzature ariano',[15.089,41.153]);return ((performance.now()-t)/10).toFixed(1)})()"),'su',g.evaluate("NAV.attivita.quante()"))
    g.fill('#q',''); g.focus('#q'); g.keyboard.type('pm calz'); g.wait_for_timeout(2500); g.screenshot(path='r.png')
    q=g.locator('#esiti .luogo',has_text='PM Calzature').filter(has_text='Ariano'); print('ESITO scelgo',q.count(),q.first.inner_text().replace('\n',' | ') if q.count() else ''); (q.first if q.count() else g.locator('#esiti .luogo').first).click(); g.wait_for_timeout(9000); print('ESITO percorso:',g.inner_text('#itinerari').replace('\n',' | ')[:200]); print('ESITO meta salvata',g.evaluate("JSON.parse(localStorage['nav.luoghi']).filter(v=>v.t=='recente').slice(-1)")); g.screenshot(path='r2.png')
    if g.locator('#itinerari button[aria-label=Chiudi]').count(): g.locator('#itinerari button[aria-label=Chiudi]').first.click()
    x.set_offline(True); g.wait_for_timeout(500); print('ESITO --- senza rete')
    for t in ('pm calzature ariano','parrucchiere','sensation'): scrivi(t)
    x.set_offline(False)
    c2=b.new_context(viewport={'width':390,'height':800},locale='it-IT',geolocation={'latitude':41.9,'longitude':12.49},permissions=['geolocation'],service_workers='block'); g=c2.new_page(); peso=[0,0]
    c2.route('**/app/nav/partiora.html*',lambda r:r.fulfill(body=f,content_type='text/html; charset=utf-8')); g.add_init_script('localStorage["nav.chiaveTraffico"]='+_j.dumps(_j.dumps(CHIAVE)))
    def conta(r):
        if '/attivita/' in r.url: peso[0]+=1; peso[1]+=int(r.headers.get('content-length','0'))
    g.on('response',conta); g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html'); g.wait_for_function('window.NAV',timeout=60000); g.wait_for_timeout(16000); print('ESITO Roma: in memoria',g.evaluate("NAV.attivita.quante()"),'file',peso[0],'kB',peso[1]//1000)
    for t in ('pm calzature ariano','calzature','bar sport','farmacia'): scrivi(t)
    print('ESITO Roma: file',peso[0],'kB',peso[1]//1000)
    t=time.time(); print('ESITO regione',g.evaluate("NAV.attivita.regione([[14.3,40.9],[15.3,40.9],[15.3,41.4],[14.3,41.4]])"),round(time.time()-t,1),'s')
    import base64
    for q in('r.png','r2.png'): print('IMMAGINE',q); s=base64.b64encode(open(q,'rb').read()).decode(); [print('B64 '+s[i:i+3000]) for i in range(0,len(s),3000)]
    b.close()
