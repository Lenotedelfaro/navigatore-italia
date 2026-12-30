import json, sys, collections
try: f = json.load(open(sys.argv[1]))['features']
except Exception as e: print('  illeggibile', e); sys.exit()
c = collections.Counter(); 
for x in f: p = x['properties']; c[p.get('amenity') or p.get('post_office') or p.get('shop') or '-', p.get('brand') or p.get('post_office:brand')] += 1
print('  tutti', len(f), c.most_common(8), 'con orari', sum('opening_hours' in x['properties'] for x in f), 'senza posto', sum(not x.get('geometry') for x in f))
v = set()
for x in f:
    p = x['properties']; k = p.get('amenity') or p.get('post_office')
    if k not in v: v.add(k); print('   ', json.dumps(p, ensure_ascii=False)[:800])
