"""Quante targhe SS90 si vedono lungo la strada, nello stile Plastico."""
import json,sys
from playwright.sync_api import sync_playwright
f=open('partiora.html','rb').read()
CONTA="""(rif)=>{const l=mappa.getStyle().layers.filter(l=>l.id.startsWith('sigle-strade')).map(l=>l.id), v=mappa.queryRenderedFeatures({layers:l}).filter(x=>x.properties.ref===rif); return v.length}"""
with sync_playwright() as p:
    b=p.chromium.launch(args=['--use-angle=swiftshader','--use-gl=angle','--enable-unsafe-swiftshader','--ignore-gpu-blocklist'])
    x=b.new_context(viewport={'width':390,'height':800},device_scale_factor=2,locale='it-IT',geolocation={'latitude':41.153,'longitude':15.089},permissions=['geolocation'],service_workers='block'); g=x.new_page()
    x.route('**/app/nav/partiora.html*',lambda r:r.fulfill(body=f,content_type='text/html; charset=utf-8')); g.on('pageerror',lambda e:print('ESITO ERR',str(e)[:200]))
    g.add_init_script("localStorage['nav.stile']=JSON.stringify('plastico');localStorage['nav.notte']=JSON.stringify({modo:'mai',da:'20:00',a:'07:00'})")
    g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html'); g.wait_for_function('window.NAV',timeout=60000); g.wait_for_timeout(5000)
    g.evaluate("mappa.jumpTo({center:[15.075,41.165],zoom:14,pitch:0});0"); g.wait_for_timeout(6000)
    r=g.evaluate("""()=>{const v=mappa.querySourceFeatures('mappa',{sourceLayer:'transportation_name'}).filter(f=>/SS ?90/.test(f.properties.ref??'')); const L=(c)=>{let s=0;for(let i=1;i<c.length;i++)s+=Math.hypot((c[i][0]-c[i-1][0])*83800,(c[i][1]-c[i-1][1])*111195);return s}; const t=[]; for(const f of v)for(const c of f.geometry.type==='LineString'?[f.geometry.coordinates]:f.geometry.coordinates)t.push([Math.round(L(c)),c.length,c[Math.floor(c.length/2)],JSON.stringify(f.properties)]); return t.sort((a,b)=>a[0]-b[0])}""")
    print('ESITO pezzi di SS90 nei dati',len(r),'lunghezze',[q[0] for q in r][:60]); print('ESITO proprieta',list({q[3] for q in r})[:8])
    if not r: sys.exit()
    lunghi=[q for q in r if q[0]>150][-3:] or r[-3:]
    def prova(nome,zoom,pitch,brg=None):
        o=[]
        for i,q in enumerate(lunghi):
            for b0 in ([brg] if brg is not None else [60,240]):
                g.evaluate(f"mappa.jumpTo({{center:{json.dumps(q[2])},zoom:{zoom},pitch:{pitch},bearing:{b0},padding:{{top:300,bottom:0,left:0,right:0}}}});0"); g.wait_for_timeout(3500); o.append(g.evaluate(CONTA,json.loads(q[3])['ref']))
                if i==0 and b0!=240: g.screenshot(path=f'targhe-{nome}-{zoom}.png')
        print('ESITO',nome,'zoom',zoom,'pitch',pitch,'targhe',o,flush=True)
    for z,pi in ((14,45),(16.2,62),(17.4,62),(20.6,78)): prova('ora',z,pi)
    for nome,cambia in {'imbottite':"mappa.setLayoutProperty('sigle-strade','icon-padding',60);",'spaziate':"mappa.setLayoutProperty('sigle-strade','icon-padding',2);mappa.setLayoutProperty('sigle-strade','symbol-spacing',1200);",'tutt e due':"mappa.setLayoutProperty('sigle-strade','icon-padding',60);"}.items():
        g.evaluate(cambia+'0'); 
        for z,pi in ((16.2,62),(17.4,62),(20.6,78)): prova(nome.replace(' ','-'),z,pi)
    b.close()
