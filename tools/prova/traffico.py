"""Prova del passaggio verso TomTom: la chiave non esce mai, passano solo le richieste previste e la 2.3 continua a funzionare."""
import json, urllib.error, urllib.parse, urllib.request
S = 'http://127.0.0.1:8099/api.php'; K = 'chiave-di-prova'; fatte = 0
def chiedi(d=None, q='', h={}):
    r = urllib.request.Request(S + q, json.dumps(d).encode() if d is not None else None, {'Content-Type': 'application/json', **h})
    try: x = urllib.request.urlopen(r, timeout=20)
    except urllib.error.HTTPError as e: x = e
    return x.status if hasattr(x, 'status') else x.code, dict(x.headers), x.read()
def vero(n, si, *a):
    global fatte; fatte += 1; print('OK  ' if si else 'NO  ', n, *([] if si else a)); assert si, n
tt = lambda via, u='', **k: chiedi({'azione': 'tt', 'via': via, 'u': u, **k})
c, h, b = chiedi({'azione': 'base'}); j = json.loads(b); vero('la 2.3 riceve ancora la chiave', c == 200 and j['tomtom'] == K and 'traffico' not in j, b)
c, h, b = chiedi({'azione': 'base', 'tt': 1}); j = json.loads(b); vero('la 2.4 riceve solo che il traffico c’è', j['traffico'] is True and 'tomtom' not in j and K.encode() not in b, b)
V = '/routing/1/calculateRoute/40.825720,14.191500:40.843700,14.231500/json'; U = 'traffic=true&instructionsType=text&language=it-IT&travelMode=car&routeType=fastest&sectionType=motorway&sectionType=tollRoad&avoid=unpavedRoads&maxAlternatives=2&vehicleHeading=90'
c, h, b = tt(V, U); j = json.loads(b); vero('percorso', c == 200 and j['metodo'] == 'GET' and V in j['uri'] and j['uri'].count('sectionType') == 2 and 'vehicleHeading=90' in j['uri'] and K.encode() not in b, b)
R = {'avoidAreas': {'rectangles': [{'southWestCorner': {'latitude': 40.1, 'longitude': 14.1, 'altro': 'x'}, 'northEastCorner': {'latitude': 40.2, 'longitude': 14.2}}]}}
c, h, b = tt(V, U, corpo=R); j = json.loads(b); vero('percorso con strade da evitare', j['metodo'] == 'POST' and j['corpo']['avoidAreas']['rectangles'][0]['southWestCorner'] == {'latitude': 40.1, 'longitude': 14.1}, b)
c, h, b = tt('/search/2/search/caffè dell\'università, bari & co.json', 'typeahead=true&countrySet=IT&language=it-IT&limit=8&lat=41.1&lon=16.8'); j = json.loads(b); vero('ricerca con accenti', c == 200 and 'caffè dell\'università, bari & co.json' in j['uri'], b)
c, h, b = tt('/search/2/geocode/via Roma 1, Lecce.json', 'countrySet=IT&limit=1&lat=40.35&lon=18.17'); vero('indirizzo', c == 200)
c, h, b = tt('/traffic/services/4/flowSegmentData/relative0/12/json', 'point=40.82572%2C14.19150&unit=KMPH'); vero('velocità sulla strada', c == 200 and b'point=40.82572,14.19150' in b, b)
c, h, b = chiedi(q='?tt=/traffic/map/4/tile/flow/relative0/14/8838/6157.png'); vero('riquadro del traffico', c == 200 and h['Content-Type'] == 'image/png' and h['Cache-Control'] == 'public, max-age=120' and b == b'foto', c, h, b)
c, h, b = chiedi(q='?tt=/map/1/tile/sat/main/14/8838/6157.jpg'); vero('riquadro del satellite', c == 200 and h['Content-Type'] == 'image/jpeg', c, h)
for n, via, u in [('altro servizio', '/search/2/poiSearch/x.json', ''), ('uscire dalla cartella', '/search/2/search/../../routing/x.json', ''), ('altro sito', '//esempio.it/map/1/tile/sat/main/1/1/1.jpg', ''), ('parametro non previsto', V, 'key=altra'), ('valore strano', V, 'language=it%0d%0aX: 1'), ('fuori zona', '/routing/1/calculateRoute/10.000000,14.191500:40.843700,14.231500/json', ''), ('via mancante', None, ''), ('via non testo', ['x'], '')]:
    c, h, b = tt(via, u); vero('rifiutato: ' + n, 400 <= c < 500 and K.encode() not in b, c, b)
c, h, b = tt('/search/2/search/errore.json', 'limit=1'); vero('errore di TomTom riportato senza chiave', c == 429 and K.encode() not in b, c, b)
c, h, b = chiedi(q='?tt=/map/1/tile/sat/main/14/8838/6157.jpg', h={'Sec-Fetch-Site': 'cross-site'}); vero('altri siti non possono usarlo', c == 403)
for i in range(1250):
    c, h, b = tt(None) if i < 0 else tt('/search/2/search/a.json', 'limit=1')
    if c == 429: break
vero('freno dopo tante richieste', c == 429 and i > 1000, i, c); c, h, b = chiedi(q='?tt=/map/1/tile/sat/main/14/8838/6157.jpg'); vero('i riquadri hanno un freno a parte', c == 200)
print(fatte, 'prove superate')
