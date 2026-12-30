import duckdb, re, urllib.request
x = urllib.request.urlopen('https://overturemaps-us-west-2.s3.amazonaws.com/?list-type=2&prefix=release/&delimiter=/', timeout=60).read().decode(); data = sorted(re.findall(r'<Prefix>release/([^<]+)/</Prefix>', x))[-1]
c = duckdb.connect(); c.execute("INSTALL httpfs; LOAD httpfs; SET s3_region='us-west-2'; SET http_retries=8"); R = r'(?i)\bbrt\b|bartolini|fermo ?point|\bgls\b|\bups\b|general logistics'
c.execute(f"""CREATE TABLE a AS SELECT names.primary nome, brand.names.primary marca, addresses[1].freeform via, addresses[1].locality com, confidence cf, sources[1].dataset f, coalesce(taxonomy.primary, '') t, websites[1] w
 FROM read_parquet('s3://overturemaps-us-west-2/release/{data}/theme=places/type=place/*') WHERE bbox.xmin BETWEEN 6.6 AND 18.6 AND bbox.ymin BETWEEN 35.4 AND 47.2 AND addresses[1].country = 'IT' AND (regexp_matches(coalesce(names.primary,''), '{R}') OR regexp_matches(coalesce(brand.names.primary,''), '{R}'))""")
for n, r in {'brt': r'\bbrt\b|bartolini|fermo ?point', 'gls': r'\bgls\b|general logistics', 'ups': r'\bups\b'}.items():
    w = f"regexp_matches(coalesce(nome,'') || ' ' || coalesce(marca,''), '(?i){r}') and regexp_matches(t, 'courier|shipping|freight|post_office|package|delivery|warehouse|logist|transport')"
    print('==', n, c.execute(f'select count(*) from a where {w}').fetchone())
    for z in c.execute(f'select nome, marca, f, count(*) n from a where {w} group by 1,2,3 order by n desc limit 28').fetchall(): print('  ', z)
    for z in c.execute(f'select nome, via, com, round(cf,2), t, w from a where {w} using sample 10').fetchall(): print('     ', z)
