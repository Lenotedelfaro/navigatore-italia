import duckdb, re, urllib.request
x = urllib.request.urlopen('https://overturemaps-us-west-2.s3.amazonaws.com/?list-type=2&prefix=release/&delimiter=/', timeout=60).read().decode(); data = sorted(re.findall(r'<Prefix>release/([^<]+)/</Prefix>', x))[-1]; print(data)
c = duckdb.connect(); c.execute("INSTALL httpfs; LOAD httpfs; SET s3_region='us-west-2'; SET http_retries=8")
R = r'(?i)inpost|in post|\bbrt\b|bartolini|fermopoint|\bgls\b|\bups\b|sanpaolo|san paolo.*(banc|filial)|banc.*san paolo|poste italiane|punto poste|ufficio postale'
c.execute(f"""CREATE TABLE a AS SELECT names.primary nome, brand.names.primary marca, addresses[1].freeform via, addresses[1].locality com, confidence cf, sources[1].dataset f, coalesce(taxonomy.primary, '') t, operating_status s, bbox.xmin x, bbox.ymin y
 FROM read_parquet('s3://overturemaps-us-west-2/release/{data}/theme=places/type=place/*') WHERE bbox.xmin BETWEEN 6.6 AND 18.6 AND bbox.ymin BETWEEN 35.4 AND 47.2 AND addresses[1].country = 'IT' AND (regexp_matches(coalesce(names.primary,''), '{R}') OR regexp_matches(coalesce(brand.names.primary,''), '{R}'))""")
print('trovati', c.execute('select count(*) from a').fetchone())
for n, r in {'inpost': 'inpost|in post', 'brt': r'\bbrt\b|bartolini|fermopoint', 'gls': r'\bgls\b', 'ups': r'\bups\b', 'intesa': 'sanpaolo|san paolo', 'poste': 'poste|postale'}.items():
    w = f"regexp_matches(coalesce(nome,'') || ' ' || coalesce(marca,''), '(?i){r}')"
    print('==', n, c.execute(f'select count(*), count(*) filter (cf>=.5), count(*) filter (cf>=.8) from a where {w}').fetchone())
    for z in c.execute(f'select t, f, count(*) n from a where {w} group by 1,2 order by n desc limit 12').fetchall(): print('  ', z)
    for z in c.execute(f'select nome, marca, via, com, round(cf,2), f, s from a where {w} using sample 14').fetchall(): print('     ', z)
