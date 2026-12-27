"""Nome della via, inquadratura e voce nella pagina vera, con la mappa in rete."""
import sys,json
from playwright.sync_api import sync_playwright
f=open('partiora.html','rb').read()
P=[('Ariano, via Cardito',41.1560,15.0815),('Roma, via Nazionale',41.9006,12.4925),('Autostrada A1 a Orte',42.4600,12.3700),('Napoli, corso Umberto I',40.8462,14.2590)]
with sync_playwright() as p:
    b=getattr(p,sys.argv[1]).launch(args=['--use-angle=swiftshader','--use-gl=angle','--enable-unsafe-swiftshader','--ignore-gpu-blocklist'] if sys.argv[1]=='chromium' else [])
    ok=0; tot=0
    for n,la,lo in P:
        # un punto vero su una strada con il nome, preso dalla mappa
        punto=None
        for giro in (0,1):
            x=b.new_context(viewport={'width':390,'height':800},locale='it-IT',geolocation={'latitude':punto[1] if punto else la,'longitude':punto[0] if punto else lo,'accuracy':6},permissions=['geolocation'],service_workers='block'); g=x.new_page()
            x.route('**/app/nav/partiora.html*',lambda r:r.fulfill(body=f,content_type='text/html; charset=utf-8')); g.on('pageerror',lambda e:print('ESITO ERR',str(e)[:200]))
            g.add_init_script("localStorage['nav.stile']=JSON.stringify('plastico');localStorage['nav.notte']=JSON.stringify({modo:'mai',da:'20:00',a:'07:00'})")
            g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html'); g.wait_for_function('window.NAV',timeout=60000); g.wait_for_timeout(9000)
            if giro==0:
                punto=g.evaluate("(()=>{const f=mappa.queryRenderedFeatures({layers:['via-qui']}).filter(f=>f.properties.name&&f.geometry.type==='LineString'&&['primary','trunk','motorway','secondary','tertiary'].includes(f.properties.class)).concat(mappa.queryRenderedFeatures({layers:['via-qui']}).filter(f=>f.properties.name&&f.geometry.type==='LineString'))[0];if(!f)return null;const c=f.geometry.coordinates,i=Math.floor((c.length-1)/2);return [(c[i][0]+c[i+1][0])/2,(c[i][1]+c[i+1][1])/2,f.properties.name,f.properties.ref??'']})()")
                x.close()
                if not punto: print('ESITO',sys.argv[1],n,'nessuna via in vista'); break
            else:
                t=g.evaluate("(()=>{const t=performance.now();NAV.viaQui();return performance.now()-t})()"); v=g.evaluate("NAV.via"); tot+=1; giusto=v['nome']==punto[2]; ok+=giusto
                print('ESITO',sys.argv[1],n,'atteso',punto[2:],'letto',v,'in %.1f ms'%t,'GIUSTO' if giusto else 'SBAGLIATO','visibile',g.locator('#dove').is_visible(),flush=True)
                if n.startswith('Ariano'): g.screenshot(path=f'targhe-via-{sys.argv[1]}.png')
                x.close()
    print('ESITO',sys.argv[1],ok,'su',tot)
    b.close()
