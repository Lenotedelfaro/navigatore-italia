import time
from playwright.sync_api import sync_playwright
U='https://www.lenotedelfaro.it/app/nav/'
with sync_playwright() as p:
    for dev in ('iPhone 13',None):
        b=p.webkit.launch(); c=b.new_context(**(p.devices[dev] if dev else {})); g=c.new_page(); t0=time.time()
        g.on('request',lambda r:print('ESITO  parte',round(time.time()-t0,1),r.method,r.url[:80]) if 'api.php' in r.url else None)
        g.on('response',lambda r:print('ESITO  arriva',round(time.time()-t0,1),r.status,r.url[:80]) if 'api.php' in r.url else None)
        g.on('requestfailed',lambda r:print('ESITO  fallita',round(time.time()-t0,1),r.url[:80],r.failure) if 'api.php' in r.url else None)
        g.goto(U+'partiora.html',wait_until='commit',timeout=90000); g.wait_for_timeout(25000)
        print('ESITO vera',dev,'chiave',g.evaluate("(localStorage['nav.chiaveTraffico']??'').length"),'versione',g.evaluate("document.querySelector('meta[name=versione]')?.content"),'sw',g.evaluate("navigator.serviceWorker?.controller?.scriptURL??null"))
        print('ESITO a mano',g.evaluate("""async()=>{const t=Date.now();const r=await Promise.race([fetch('api.php',{method:'POST',headers:{'Content-Type':'application/json'},body:'{"azione":"base","chiave":""}'}).then(async r=>r.status+' '+(await r.text()).length),new Promise(s=>setTimeout(()=>s('fermo'),15000))]).catch(e=>'errore '+e);return r+' '+(Date.now()-t)+' ms'}"""))
        b.close()
