import osmium, collections, sys, re, json
PAROLE = re.compile(r'inpost|in post|\bbrt\b|bartolini|fermopoint|\bgls\b|\bups\b|access point|sanpaolo|san paolo|poste italiane|punto poste|amazon (locker|counter|hub)|\bdhl\b|locker', re.I)
c = collections.Counter(); es = collections.defaultdict(list)
class L(osmium.SimpleHandler):
    def f(self, t, dove):
        d = dict(t); a = d.get('amenity') or ('vending:' + d['vending'] if 'vending' in d else '') or ('shop:' + d['shop'] if 'shop' in d else '') or ('office:' + d['office'] if 'office' in d else '')
        for k in ('brand', 'operator', 'name', 'network', 'post_office:brand', 'post_office:parcel_pickup', 'post_office:parcel_from', 'post_office:service_provider', 'parcel_pickup:brand', 'description'):
            m = PAROLE.search(d.get(k, ''))
            if m:
                g = m[0].lower(); c[g, a, k] += 1
                if len(es[g, a]) < 3: es[g, a].append(d)
                break
        if d.get('amenity') == 'parcel_locker' or 'parcel_pickup' in d.get('vending', '') or d.get('post_office'): c['TUTTI', a, d.get('brand') or d.get('operator') or '-'] += 1
    def node(self, n): self.f(n.tags, 'n') if len(n.tags) else None
    def way(self, n): self.f(n.tags, 'w') if len(n.tags) else None
L().apply_file(sys.argv[1])
for k, n in c.most_common(110): print(n, *k, sep='\t')
for k, l in list(es.items())[:40]: print(k, json.dumps(l, ensure_ascii=False)[:700])
