import duckdb,json,time,urllib.request,re
x=urllib.request.urlopen('https://overturemaps-us-west-2.s3.amazonaws.com/?list-type=2&prefix=release/&delimiter=/',timeout=30).read().decode(); r=sorted(re.findall(r'<Prefix>release/([^<]+)/</Prefix>',x))[-1]; print('ESITO versione',r)
c=duckdb.connect(); c.execute("INSTALL httpfs;LOAD httpfs;INSTALL spatial;LOAD spatial;SET s3_region='us-west-2';")
S=f"read_parquet('s3://overturemaps-us-west-2/release/{r}/theme=places/type=place/*',hive_partitioning=1)"
print('ESITO colonne',[z[0] for z in c.execute(f"DESCRIBE SELECT * FROM {S}").fetchall()])
t=time.time(); c.execute(f"CREATE TABLE it AS SELECT id,names.primary nome,addresses,confidence,bbox.xmin lon,bbox.ymin lat,sources FROM {S} WHERE bbox.xmin BETWEEN 6.6 AND 18.6 AND bbox.ymin BETWEEN 35.4 AND 47.1 AND addresses[1].country='IT'")
print('ESITO italia',c.execute('SELECT count(*),count(*) FILTER(confidence>=.5),count(*) FILTER(confidence>=.77) FROM it').fetchone(),round(time.time()-t),'s')
print('ESITO fonti',c.execute("SELECT sources[1].dataset d,count(*) FROM it GROUP BY 1 ORDER BY 2 DESC LIMIT 8").fetchall())
print('ESITO ariano',c.execute("SELECT count(*) FROM it WHERE lat BETWEEN 41.08 AND 41.22 AND lon BETWEEN 15.0 AND 15.18").fetchone())
for l in c.execute("SELECT nome,addresses[1].freeform,addresses[1].locality,round(confidence,2),sources[1].dataset FROM it WHERE lat BETWEEN 40.95 AND 41.25 AND lon BETWEEN 14.85 AND 15.25 AND (nome ILIKE '%calzatur%' OR nome ILIKE 'pm %' OR nome ILIKE '%p.m.%') ORDER BY 4 DESC LIMIT 40").fetchall(): print('ESITO  ',l)
print('ESITO nomi lunghi medi',c.execute("SELECT avg(length(nome)),avg(length(addresses[1].freeform)) FROM it").fetchone())
