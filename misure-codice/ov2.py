import duckdb,urllib.request,re
x=urllib.request.urlopen('https://overturemaps-us-west-2.s3.amazonaws.com/?list-type=2&prefix=release/&delimiter=/',timeout=30).read().decode(); r=sorted(re.findall(r'<Prefix>release/([^<]+)/</Prefix>',x))[-1]
c=duckdb.connect(); c.execute("INSTALL httpfs;LOAD httpfs;INSTALL spatial;LOAD spatial;SET s3_region='us-west-2';")
c.execute(f"CREATE TABLE it AS SELECT id,names.primary nome,addresses[1].freeform via,addresses[1].locality com,confidence cf,bbox.xmin lon,bbox.ymin lat,sources[1].dataset f,basic_category bc,taxonomy,operating_status st,brand.names.primary br FROM read_parquet('s3://overturemaps-us-west-2/release/{r}/theme=places/type=place/*') WHERE bbox.xmin BETWEEN 6.6 AND 18.6 AND bbox.ymin BETWEEN 35.4 AND 47.1 AND addresses[1].country='IT'")
def q(t,s): 
    print('ESITO',t); [print('ESITO  ',*z,sep=' | ') for z in c.execute(s).fetchall()]
q('stato','SELECT st,count(*) FROM it GROUP BY 1')
q('fonte per fiducia',"SELECT f,count(*) FILTER(cf<.4),count(*) FILTER(cf>=.4 AND cf<.6),count(*) FILTER(cf>=.6 AND cf<.77),count(*) FILTER(cf>=.77 AND cf<.9),count(*) FILTER(cf>=.9),count(*) FILTER(via IS NULL),count(*) FILTER(com IS NULL) FROM it GROUP BY 1 ORDER BY 2 DESC")
q('BQ a caso .5',"SELECT nome,via,com,bc FROM it WHERE f='BrightQuery' AND cf BETWEEN .4 AND .6 AND com ILIKE 'ariano irpino' ORDER BY id LIMIT 25")
q('BQ a caso .9',"SELECT nome,via,com,bc FROM it WHERE f='BrightQuery' AND cf>.9 AND com ILIKE 'ariano irpino' ORDER BY id LIMIT 25")
q('meta basso',"SELECT nome,via,com,bc,cf FROM it WHERE f='meta' AND cf<.5 AND com ILIKE 'ariano irpino' ORDER BY id LIMIT 20")
q('stessa posizione',"SELECT f,count(*),count(DISTINCT (lat,lon)) FROM it GROUP BY 1 ORDER BY 2 DESC LIMIT 4")
q('tassonomia esempio','SELECT taxonomy,bc FROM it LIMIT 3')
rows=c.execute("SELECT coalesce(bc,'-'),count(*) n FROM it GROUP BY 1 ORDER BY 2 DESC LIMIT 320").fetchall(); print('ESITO categorie',len(rows)); 
for i in range(0,len(rows),12): print('ESITO  ',', '.join(f'{a} {b}' for a,b in rows[i:i+12]))
q('celle 0.1',"SELECT max(n),avg(n),quantile_cont(n,.5),quantile_cont(n,.9),count(*) FROM (SELECT floor(lat*10),floor(lon*10),count(*) n FROM it GROUP BY 1,2)")
