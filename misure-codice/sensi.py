import json,urllib.request,time
P=[(44.48665450085165,11.338663632078475),(41.157175783062584,15.077086893488705),(41.124824078888835,14.805990493360673),(44.491824257092055,11.329136225553928),(41.16280236875673,15.104679619553298),(41.12863227909234,14.778314341438879),(44.492702631935856,11.335596171913618),(41.91041404083302,12.47415399765768),(44.49051806283305,11.35605670912547),(41.90400119588026,12.495810830465054),(41.89494710165483,12.509712237178087),(44.50088793515706,11.340870115141714),(41.11332369706249,14.780293312562446),(44.48815371852481,11.324059457124964),(41.14773842743461,14.779562075948839),(41.132098152847576,14.804626103006752)]
def post(p,b): return json.loads(urllib.request.urlopen(urllib.request.Request('https://valhalla1.openstreetmap.de'+p,json.dumps(b).encode(),{'User-Agent':'PartiOra-prova'}),timeout=30).read())
u=0
for la,lo in P:
    e=post('/locate',{'locations':[{'lat':la,'lon':lo}],'costing':'auto','verbose':True})[0]['edges'][0]['edge']; f=e['access']['car'] if 'access' in e else None; g=e.get('geo_attributes',{}); time.sleep(1)
    x=post('/locate',{'locations':[{'lat':la,'lon':lo}],'costing':'auto','verbose':True})[0]['edges']; stessa=[y for y in x if y['distance']<3]; versi=len({y['edge_id']['value'] if isinstance(y.get('edge_id'),dict) else str(y.get('edge_id')) for y in stessa}); uno=versi<2; u+=uno
    print('ESITO',la,lo,'senso unico' if uno else 'due sensi',e.get('classification',{}).get('use'),x[0].get('edge_info',{}).get('names'),'lunga',g.get('length')); time.sleep(1)
print('ESITO sensi unici',u,'su',len(P))
