# La strada vera di chi ha segnalato il difetto: la guida vuole San Vito, lui tira dritto. Pagina vecchia e nuova, con i servizi veri.
import sys, time, json, math, os
from playwright.sync_api import sync_playwright
quale, senza, contro = sys.argv[1], 'senza' in sys.argv[2], 'contro' in sys.argv[2]
IPH='Mozilla/5.0 (iPhone; CPU iPhone OS 18_5 like Mac OS X) AppleWebKit/605.1.15 (KHTML, like Gecko) Version/18.5 Mobile/15E148 Safari/604.1'
FINTO='''(()=>{const l=new Map();let n=0,u=null;const g={watchPosition(f){l.set(++n,f);if(u)setTimeout(()=>f(u),5);return n},clearWatch(i){l.delete(i)},getCurrentPosition(f){if(u)f(u)}};
Object.defineProperty(navigator,'geolocation',{value:g,configurable:true});window.__gps=(p,h,v)=>{u={timestamp:Date.now(),coords:{longitude:p[0],latitude:p[1],accuracy:7,heading:h,speed:v,altitude:null}};for(const f of l.values())f(u)};
window.__dette=[];const S={speaking:false,pending:false,paused:false,getVoices:()=>[{name:'Alice',lang:'it-IT',localService:true}],resume(){},pause(){},addEventListener(){},cancel(){},speak(x){if(x.text)__dette.push(x.text);setTimeout(()=>{x.onstart?.({});x.onend?.({})},20)}};
Object.defineProperty(window,'speechSynthesis',{value:S,configurable:true});window.SpeechSynthesisUtterance=class{constructor(t){this.text=t}}})()'''
JS='''()=>{const g=NAV.guida;return {f:g?.fuori??-1,su:g?.su,at:Math.round(g?.at??0),km:NAV.percorsi[0]?+(NAV.percorsi[0].metri/1000).toFixed(1):0,id:NAV.percorsi[0]?NAV.percorsi[0].pts.length+':'+Math.round(NAV.percorsi[0].metri):'',sec:Math.round(NAV.percorsi[0]?.secondi??0),pts:NAV.percorsi[0]?.pts.slice(0,400)??[],c:document.querySelector('#cartello').innerText.replace(/\\n/g,' '),a:document.querySelector('#avviso').hidden?'':document.querySelector('#avviso').textContent,d:__dette.splice(0)}}'''
def dist(a,b): c=math.cos(math.radians(a[1])); return math.hypot((a[0]-b[0])*c,a[1]-b[1])*111195
def verso(a,b): return math.degrees(math.atan2((b[0]-a[0])*math.cos(math.radians(a[1])),b[1]-a[1]))%360
def lungo(l,m):
    for i in range(1,len(l)):
        d=dist(l[i-1],l[i])
        if m<=d and d>0: k=m/d; return [l[i-1][0]+(l[i][0]-l[i-1][0])*k,l[i-1][1]+(l[i][1]-l[i-1][1])*k],verso(l[i-1],l[i])
        m-=d
    return l[-1],verso(l[-2],l[-1])
def lontano(p,l): 
    m=1e9
    for i in range(1,len(l)):
        c=math.cos(math.radians(p[1])); ax,ay=(l[i-1][0]-p[0])*c,l[i-1][1]-p[1]; bx,by=(l[i][0]-p[0])*c,l[i][1]-p[1]; dx,dy=bx-ax,by-ay; t=max(0,min(1,-(ax*dx+ay*dy)/((dx*dx+dy*dy) or 1))); m=min(m,math.hypot(ax+dx*t,ay+dy*t)*111195)
    return m
with sync_playwright() as p:
    b=p.chromium.launch(args=['--use-angle=swiftshader','--use-gl=angle','--enable-unsafe-swiftshader','--ignore-gpu-blocklist']); x=b.new_context(viewport={'width':390,'height':700},device_scale_factor=1,locale='it-IT',timezone_id='Europe/Rome',user_agent=IPH,has_touch=True,is_mobile=True)
    html=open(quale+'.html').read(); taglia=[False]
    def rotta(r):
        u=r.request.url
        if '/app/nav/partiora.html' in u: return r.fulfill(body=html,content_type='text/html')
        if taglia[0]: return r.abort()
        r.continue_()
    x.route('**/*',rotta); x.add_init_script(FINTO); x.add_init_script('localStorage["nav.chiaveTraffico"]='+json.dumps(json.dumps(os.environ['TT']))); g=x.new_page(); g.on('pageerror',lambda e:print('ERR',str(e)[:200]))
    g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html'); g.wait_for_function('window.NAV',timeout=90000); g.add_style_tag(content='#blocco{display:none!important}'); g.evaluate("__gps([15.0329,41.1935],0,0)"); g.wait_for_timeout(6000); g.touchscreen.tap(200,300)
    for k in range(5):
        g.evaluate("NAV.vaiA({nome:'Farmacia Tricolle',dove:'',p:[15.0903,41.1531]})")
        try: g.wait_for_selector('.via',timeout=30000); break
        except Exception: print('riprovo')
    g.wait_for_timeout(3000); R=g.evaluate("NAV.percorsi.map(r=>({pts:r.pts,m:r.metri,s:r.secondi}))"); print(quale,sys.argv[2],'proposte',[(round(r['m']/1000,1),round(r['s']/60)) for r in R], g.evaluate('NAV.fonte'))
    # la strada vera e' la prima proposta; la guida segue l'altra
    alt=max(range(1,len(R)),key=lambda i:max(lontano(q,R[0]['pts']) for q in R[i]['pts'][::3])); vera,segue=(R[alt]['pts'],R[0]['pts']) if contro else (R[0]['pts'],R[alt]['pts']); s=0
    while lontano(lungo(vera,s)[0],segue)<25: s+=10
    print('bivio dopo',s,'m'); g.evaluate("i=>{const b=document.querySelectorAll('.via');b[i].click()}",0 if contro else alt); g.wait_for_timeout(1200); g.locator('#itinerari .grande').first.tap(); g.wait_for_timeout(1500)
    if quale!='vecchia':
        for k in range(60):
            z=g.evaluate("localStorage['nav.zona']??''")
            if len(z)>20: print('strade sul telefono:',z); break
            g.wait_for_timeout(2000)
        else: print('strade NON arrivate')
    m=max(0,s-700); fine=s+2800; v=14; t0=time.time(); ult=None; primo=True; n=0; bivio=None; fatti=[]; conta=[0,0]
    while m<fine:
        q,h=lungo(vera,m); g.evaluate("([p,h,v])=>__gps(p,h,v)",[q,h,v]); fatti.append(q)
        if m>=s and bivio is None: bivio=time.time(); print(f'--- BIVIO: tira dritto (dopo {time.time()-t0:.0f} s)')
        if senza and not taglia[0] and m>=s-250: taglia[0]=True; x.set_offline(True); print('--- rete tagliata')
        time.sleep(max(0,t0+n+1-time.time())); n+=1; o=g.evaluate(JS); quando=f'{time.time()-bivio:5.0f} s' if bivio else '  prima'
        if ult and o['id']!=ult['id']:
            l=o['pts']; k,vs=lungo(l,25); g_=abs((h-vs+540)%360-180); indietro=sum(1 for q2 in range(20,min(1500,int(sum(dist(l[i-1],l[i]) for i in range(1,len(l))))),20) if len(fatti)>4 and any(dist(lungo(l,q2)[0],f)<14 for f in fatti[:-3]))
            conta[0]+=1; conta[1]+=g_>120 or indietro>5
            print(quando,'NUOVO PERCORSO',o['km'],'km',round(o['sec']/60),'min','TORNA INDIETRO' if g_>120 or indietro>5 else 'in avanti',f'({(m-s):.0f} m dopo il bivio)')
        for d in o['d']: print(quando,'   voce:',d)
        if o['a'] and (not ult or o['a']!=ult['a']): print(quando,'   scritta:',o['a'])
        if o['f']>=1 and (not ult or ult['f']<1): print(quando,'   si accorge di essere fuori strada')
        if n%15==0 and bivio: print(quando,'   cartello:',o['c'][:90],'| su' if o['su'] else '| FUORI')
        if n in (60,120): g.screenshot(path=f'g-{quale}-{sys.argv[2]}-{n}.png')
        ult=o; m+=v
    print('RICALCOLI',conta[0],'di cui che tornano indietro',conta[1])
    print('secondi fuori percorso nel cartello finale:',ult['c'][:80]); b.close()
