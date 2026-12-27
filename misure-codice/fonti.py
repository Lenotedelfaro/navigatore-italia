import json,os,sys,time,urllib.parse,urllib.request,urllib.error
def prendi(u,d=None,h={}):
    t=time.time()
    try:
        with urllib.request.urlopen(urllib.request.Request(u,data=d,headers={'User-Agent':'PartiOra/2.0 (lenotedelfaro.it)',**h}),timeout=20) as x: return x.status,json.loads(x.read()),round((time.time()-t)*1000)
    except urllib.error.HTTPError as e: return e.code,e.read()[:120].decode('utf8','replace').replace(K or '~~','***'),round((time.time()-t)*1000)
    except Exception as e: return 0,str(e)[:120],round((time.time()-t)*1000)
K=''; s,j,_=prendi('https://www.lenotedelfaro.it/app/nav/api.php',b'{"azione":"base"}',{'Content-Type':'application/json'}); K=j.get('tomtom','') if s==200 else ''
print('chiave',bool(K))
Q=['pm calzature ariano','pm calzature','pm calz','calzature ariano irpino','Ariano Irpino','ariano ir','via cardito ariano irpino','bar centrale ariano irpino','conad ariano irpino','piazzale michelangelo firenze','piazza mag']
qui=(41.153,15.089); e=urllib.parse.quote
for q in Q:
    print('\n##',q)
    s,j,ms=prendi(f'https://photon.komoot.io/api/?q={e(q)}&limit=6&lat={qui[0]}&lon={qui[1]}&bbox=6.6,35.4,18.6,47.1'); print(' photon',s,ms,[(f['properties'].get('name'),f['properties'].get('city')) for f in j['features']][:5] if s==200 else j)
    time.sleep(1.1); s,j,ms=prendi(f'https://nominatim.openstreetmap.org/search?q={e(q)}&format=jsonv2&countrycodes=it&limit=6'); print(' nominatim',s,ms,[x['display_name'][:60] for x in j][:4] if s==200 else j)
    if K:
        s,j,ms=prendi(f'https://api.tomtom.com/search/2/search/{e(q)}.json?key={K}&typeahead=true&countrySet=IT&language=it-IT&limit=6&lat={qui[0]}&lon={qui[1]}'); print(' tomtom',s,ms,[(r['type'],(r.get('poi') or {}).get('name') or r['address'].get('freeformAddress'),r['address'].get('municipality'),r['address'].get('streetName')) for r in j['results']][:6] if s==200 else j)
s,j,ms=prendi('https://overpass-api.de/api/interpreter',('data='+e('[out:json][timeout:25];nwr["shop"="shoes"](around:12000,41.153,15.089);out center tags;')).encode()); print('\noverpass scarpe vicino ad Ariano',s,ms,[x.get('tags',{}).get('name') for x in j['elements']] if s==200 else j)
s,j,ms=prendi('https://overpass-api.de/api/interpreter',('data='+e('[out:json][timeout:25];nwr["name"~"calzatur",i](around:15000,41.153,15.089);out center tags;')).encode()); print('overpass nome calzatur*',s,ms,[x.get('tags',{}) for x in j['elements']] if s==200 else j)
