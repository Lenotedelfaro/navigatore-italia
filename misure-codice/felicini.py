import json,urllib.request,urllib.parse,math
def g(u,d=None):
    r=urllib.request.Request(u,data=d,headers={'User-Agent':'PartiOra-prova','Content-Type':'application/x-www-form-urlencoded' if d and b'data=' in d else 'application/json'}); return json.loads(urllib.request.urlopen(r,timeout=60).read())
q='[out:json];way["name"="Via dei Felicini"](44.48,11.32,44.51,11.36);out tags geom;'
for s in('https://overpass-api.de/api/interpreter','https://overpass.private.coffee/api/interpreter'):
    try: w=g(s,('data='+urllib.parse.quote(q)).encode())['elements']; break
    except Exception as e: print('ESITO',s,e)
def dist(a,b): return math.hypot((a[0]-b[0])*111320,(a[1]-b[1])*111320*math.cos(math.radians(a[0])))
for x in w:
    p=[(n['lat'],n['lon']) for n in x['geometry']]; print('ESITO via',x['id'],{k:v for k,v in x['tags'].items() if k in('highway','oneway','access','motor_vehicle','name')},round(sum(dist(a,b) for a,b in zip(p,p[1:]))),'m',p[0],p[-1])
def val(o,poli=None,h=None):
    l=[{'lat':o[0],'lon':o[1],**({'heading':h,'heading_tolerance':60} if h is not None else {})},{'lat':44.51,'lon':11.36}]; b={'locations':l,'costing':'auto','language':'it-IT'}
    if poli: b['exclude_polygons']=[poli]
    try: r=g('https://valhalla1.openstreetmap.de/route',json.dumps(b).encode())['trip']; return round(r['summary']['length'],2),[m.get('street_names',['-'])[0] for m in r['legs'][0]['maneuvers']][:6]
    except urllib.error.HTTPError as e: return e.read()[:160]
print('ESITO dalla partenza della prova',val((44.4938,11.3387)))
for x in w:
    p=[(n['lat'],n['lon']) for n in x['geometry']]
    if x['tags'].get('oneway')=='-1': p=p[::-1]
    # punto a meta della via, chiusura da 8 a 48 metri davanti
    pts=[p[0]]
    for a,b in zip(p,p[1:]):
        n=max(1,int(dist(a,b)/2)); pts+=[(a[0]+(b[0]-a[0])*k/n,a[1]+(b[1]-a[1])*k/n) for k in range(1,n+1)]
    for f in(.1,.3,.5):
        i=int(len(pts)*f); o=pts[i]; z=pts[i+6:i+24]
        if len(z)<4: continue
        a,b=z[0],z[-1]; h=(math.degrees(math.atan2((b[1]-a[1])*math.cos(math.radians(a[0])),b[0]-a[0]))+360)%360; u=((b[0]-a[0]),(b[1]-a[1])); L=dist(a,b); nx,ny=-u[1]/L*6*math.cos(math.radians(a[0])),u[0]/L*6/math.cos(math.radians(a[0]))
        poli=[[a[1]+ny,a[0]+nx],[b[1]+ny,b[0]+nx],[b[1]-ny,b[0]-nx],[a[1]-ny,a[0]-nx],[a[1]+ny,a[0]+nx]]
        print('ESITO',x['id'],f,'libera',val(o,None,round(h)),'| chiusa davanti',val(o,poli,round(h)),'| chiusa, anche tornando indietro',val(o,poli))
