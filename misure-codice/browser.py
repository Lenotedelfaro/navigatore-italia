"""Apre la pagina pubblicata in un motore di browser, cerca una meta e calcola un percorso."""
import json, sys, time
from playwright.sync_api import sync_playwright
n=sys.argv[1]; r={'browser':n,'errori':[],'passi':[]}
with sync_playwright() as p:
    a={'chromium':['--use-angle=swiftshader','--use-gl=angle','--enable-unsafe-swiftshader','--ignore-gpu-blocklist']}.get(n,[])
    b=getattr(p,n).launch(args=a); r['versione']=b.version
    c=b.new_context(viewport={'width':390,'height':800},locale='it-IT',geolocation={'latitude':44.4949,'longitude':11.3426},permissions=['geolocation'])
    g=c.new_page(); g.on('pageerror',lambda e:r['errori'].append(str(e)[:200])); byte=[0]
    g.on('response',lambda x:byte.__setitem__(0,byte[0]+int(x.headers.get('content-length') or 0)))
    def passo(k,f):
        t=time.time()
        try: v=f(); r['passi'].append([k,'ok',round((time.time()-t)*1000),v])
        except Exception as e: r['passi'].append([k,'no',round((time.time()-t)*1000),str(e).split('\n')[0][:200]])
        g.screenshot(path=f'misure/{n}-{k}.png')
    def apri(): g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html',timeout=90000); g.wait_for_function('window.NAV',timeout=90000)
    passo('apertura',apri); g.wait_for_timeout(9000); r['byte']=byte[0]
    r['webgl']=g.evaluate("(()=>{const g=document.createElement('canvas').getContext('webgl2');return g?String(g.getParameter(g.VERSION)):'no'})()")
    def cerca(): g.fill('#q','Piazzale Michelangelo Firenze'); g.wait_for_timeout(4000); g.locator('#esiti > *').first.click(); g.wait_for_selector('.via',timeout=60000); return g.inner_text('#itinerari').replace('\n',' | ')[:300]
    passo('percorso',cerca); g.wait_for_timeout(5000)
    r['dimensioni']=g.evaluate('document.documentElement.scrollWidth<=innerWidth'); b.close()
json.dump(r,open(f'misure/browser-{n}.json','w'),ensure_ascii=False,indent=1); print(json.dumps(r,ensure_ascii=False)[:1500])
