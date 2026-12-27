import os,json,time
from playwright.sync_api import sync_playwright
exec(open('guida.py').read().split("JS='''")[0].split("quale, senza, contro")[0]); exec('FINTO='+repr(open('guida.py').read().split("FINTO='''")[1].split("'''")[0]))
FINTO=FINTO.replace("[{name:'Alice',lang:'it-IT',localService:true}]","[{name:'Alice',lang:'it-IT',localService:true,voiceURI:'a'},{name:'Alice',lang:'it-IT',localService:true,voiceURI:'b'},{name:'Samantha',lang:'en-US',localService:true}]")
IPH='Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1'
with sync_playwright() as p:
    b=p.chromium.launch(args=['--use-angle=swiftshader','--use-gl=angle','--enable-unsafe-swiftshader','--ignore-gpu-blocklist']); x=b.new_context(viewport={'width':390,'height':700},device_scale_factor=2,locale='it-IT',timezone_id='Europe/Rome',user_agent=IPH,has_touch=True,is_mobile=True); html=open('partiora.html').read()
    x.route('**/partiora.html*',lambda r:r.fulfill(body=html,content_type='text/html')); x.add_init_script(FINTO); x.add_init_script('localStorage["nav.chiaveTraffico"]='+json.dumps(json.dumps(os.environ.get('TT','')))); g=x.new_page(); g.on('pageerror',lambda e:print('ERR',str(e)[:200]))
    g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html'); g.wait_for_function('window.NAV',timeout=90000); g.add_style_tag(content='#blocco{display:none!important}'); g.evaluate("__gps([15.0885,41.1528],0,0)"); g.touchscreen.tap(200,300); g.wait_for_timeout(16000)
    def conta(): return g.evaluate("(()=>{const o={};for(const l of mappa.getStyle().layers)if(l.id.startsWith('utile-')&&l.type==='symbol'){const n=mappa.queryRenderedFeatures({layers:[l.id]}).length;if(n)o[l.id]=n}return o})()")
    for nome,c,z in (('ariano',[15.0885,41.1528],16.2),('montecalvo',[15.0345,41.1965],16),('stazione',[15.0600,41.2080],14.6),('napoli',[14.2725,40.8530],16.2),('napoli-vicino',[14.2725,40.8530],17.9)):
        g.evaluate("([c,z])=>mappa.jumpTo({center:c,zoom:z,pitch:0,bearing:0})",[c,z]); g.wait_for_timeout(14000); t=time.time(); print(nome,conta()); g.screenshot(path='foto-'+nome+'.png')
    t=g.evaluate("(()=>{const l=[];for(let i=0;i<5;i++){const a=performance.now();NAV.attivita.sullaMappa([14.27,40.853],900,['bar','tabacchi','negozi']);l.push(Math.round(performance.now()-a))}return l})()"); print('ms per sceglierli',t)
    # i nomi delle voci
    g.evaluate("NAV.paginaVoci()"); g.wait_for_timeout(5000); print('voci:',g.evaluate("[...document.querySelectorAll('.pacchetto')].map(x=>x.innerText.replace(/\\n/g,' | '))")); g.screenshot(path='foto-voci.png')
    # voci diverse: si scaricano Nicola e Sara e si guarda quale suono parte
    g.evaluate("(()=>{window.__s=[];const o=AudioBufferSourceNode.prototype.start;AudioBufferSourceNode.prototype.start=function(...a){const d=this.buffer.getChannelData(0);let z=0,q=0;for(let i=1;i<d.length;i++){z+=(d[i-1]<0)!==(d[i]<0);q+=d[i]*d[i]}__s.push([+(d.length/this.buffer.sampleRate).toFixed(2),Math.round(z/d.length*this.buffer.sampleRate)]);return o.apply(this,a)}})()")
    for n in ('Nicola','Sara','Paola'):
        g.evaluate("__s.length=0;__dette.length=0"); r=g.locator('.pacchetto',has_text=n).first; r.locator('button').first.click(); g.wait_for_timeout(14000); print(n,'suoni (durata, frequenza media):',g.evaluate('__s'),'voce del telefono:',g.evaluate('__dette'))
    g.screenshot(path='foto-voci2.png')
    # si chiude e si riapre: la voce scelta deve parlare senza sceglierla di nuovo
    g.reload(); g.wait_for_function('window.NAV',timeout=90000); g.add_style_tag(content='#blocco{display:none!important}'); g.wait_for_timeout(5000); g.evaluate("(()=>{window.__s=[];const o=AudioBufferSourceNode.prototype.start;AudioBufferSourceNode.prototype.start=function(...a){__s.push(1);return o.apply(this,a)}})()"); g.touchscreen.tap(200,300); g.wait_for_timeout(1200); g.evaluate("__dette.length=0;NAV.pronuncia('Tra 300 metri, svolta a destra.')"); g.wait_for_timeout(1500); print('riaperta: suoni del pacchetto',g.evaluate('__s.length'),'voce del telefono',g.evaluate('__dette'))
    # guida in paese: quanti simboli restano
    g.evaluate("__gps([15.0885,41.1528],0,0)"); g.evaluate("NAV.vaiA({nome:'Stazione',dove:'',p:[15.0600,41.2080]})"); g.wait_for_selector('.via',timeout=60000); g.wait_for_timeout(2500); g.locator('#itinerari .grande').first.tap(); g.wait_for_timeout(1000)
    r=g.evaluate("NAV.percorsi[0].pts.slice(0,14)")
    for q in r[:12]: g.evaluate("q=>__gps(q,0,9)",q); g.wait_for_timeout(1100)
    g.wait_for_timeout(5000); print('in guida',conta()); g.screenshot(path='foto-guida.png'); b.close()
