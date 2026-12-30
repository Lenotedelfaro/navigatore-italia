import duckdb, json, urllib.request
j = json.load(urllib.request.urlopen(urllib.request.Request('https://data.alltheplaces.xyz/runs/latest.json', headers={'User-Agent': 'NavigatoreItalia/1.0'}), timeout=60)); u = j['parquet_url']; print(j['run_id'], u)
c = duckdb.connect(); c.execute('INSTALL httpfs; LOAD httpfs; INSTALL spatial; LOAD spatial; SET http_retries=8'); d = c.execute(f"DESCRIBE SELECT * FROM read_parquet('{u}')").fetchall(); print([(x[0], x[1][:60]) for x in d][:80])
n = {x[0]: x[1] for x in d}; print(c.execute(f"SELECT * FROM read_parquet('{u}') LIMIT 1").fetchall()[0].__repr__()[:900])
import re
col = 'properties' if 'properties' in n else None
testo = "lower(cast(properties as varchar))" if col else "lower(coalesce(cast(brand as varchar),'') || ' ' || coalesce(cast(name as varchar),'') || ' ' || coalesce(cast(operator as varchar),''))"
c.execute(f"CREATE TABLE a AS SELECT * FROM read_parquet('{u}') WHERE regexp_matches({testo}, 'inpost|\\bbrt\\b|bartolini|fermopoint|\\bgls\\b|\\bups\\b|sanpaolo|poste italiane|punto ?poste') ")
print('righe', c.execute('select count(*) from a').fetchone())
sp = next((k for k in n if 'spider' in k.lower()), None); print('colonna spider', sp)
if col: c.execute("CREATE VIEW b AS SELECT json_extract_string(properties,'$.\"@spider\"') sp, json_extract_string(properties,'$.\"addr:country\"') paese, properties p FROM a")
else: c.execute(f"CREATE VIEW b AS SELECT \"{sp}\" sp, \"addr:country\" paese, a p FROM a")
for z in c.execute("select sp, paese, count(*) n from b where paese='IT' or sp like '%it' group by 1,2 order by n desc limit 40").fetchall(): print(z)
for (s,) in c.execute("select distinct sp from b where paese='IT' or sp like '%it' limit 12").fetchall():
    for (p,) in c.execute("select cast(p as varchar) from b where sp=? limit 2", [s]).fetchall(): print(s, p[:700])
