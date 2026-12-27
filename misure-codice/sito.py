"""Misure sul sito in linea: disponibilità, tempi, intestazioni, file che non devono essere leggibili."""
import http.client, json, ssl, sys, time, urllib.request, urllib.error
B='https://www.lenotedelfaro.it/app/nav/'; r={'campioni':[]}
def chiedi(u,m='GET',d=None,h={},quanti=0):
    t=time.time()
    try:
        q=urllib.request.Request(u,data=d,method=m,headers={'User-Agent':'Mozilla/5.0 (prova PartiOra)',**h})
        with urllib.request.urlopen(q,timeout=30) as x: c=x.read(quanti or 200000); return x.status,dict(x.headers),c,round((time.time()-t)*1000)
    except urllib.error.HTTPError as e: return e.code,dict(e.headers),e.read(2000),round((time.time()-t)*1000)
    except Exception as e: return 0,{},str(e).encode(),round((time.time()-t)*1000)
s,h,c,ms=chiedi(B+'partiora.html',quanti=2000); r['pagina']={'stato':s,'intestazioni':h,'ms':ms}
s,h,c,ms=chiedi(B+'api.php',m='POST',d=b'{"azione":"base"}',h={'Content-Type':'application/json'}); 
try: k=list(json.loads(c).keys())
except Exception: k=c[:80].decode('utf8','replace')
r['base']={'stato':s,'intestazioni':h,'chiavi':k,'ms':ms}
r['http']=dict(zip(('stato','dove'),(lambda x:(x.status,x.getheader('location')))((lambda k:(k.request('GET','/app/nav/partiora.html'),k.getresponse())[1])(http.client.HTTPConnection('www.lenotedelfaro.it',timeout=20)))))
r['accessibili']={}
for f in ('','dati/','dati/.htaccess','config.php','config.esempio.php','utenti.html','privacy.html','.htaccess','firma-app-privata.txt','dati/archivio.sqlite','../','aggiornamento.json'):
    s,h,c,ms=chiedi(B+f,quanti=300); r['accessibili'][f or '(cartella)']={'stato':s,'tipo':h.get('Content-Type'),'byte':len(c),'elenco':b'Index of' in c}
c=ssl.create_default_context()
import socket
with socket.create_connection(('www.lenotedelfaro.it',443),timeout=20) as k, c.wrap_socket(k,server_hostname='www.lenotedelfaro.it') as t:
    z=t.getpeercert(); r['tls']={'versione':t.version(),'cifrario':t.cipher()[0],'emittente':[y for x in z['issuer'] for y in x],'scade':z['notAfter']}
for v in ('TLSv1','TLSv1_1','TLSv1_2','TLSv1_3'):
    try:
        c=ssl.SSLContext(ssl.PROTOCOL_TLS_CLIENT); c.load_default_certs(); c.set_ciphers('DEFAULT:@SECLEVEL=0'); c.minimum_version=c.maximum_version=getattr(ssl.TLSVersion,v)
        with socket.create_connection(('www.lenotedelfaro.it',443),timeout=20) as k, c.wrap_socket(k,server_hostname='www.lenotedelfaro.it') as t: r['tls'][v]=True
    except Exception as e: r['tls'][v]=str(e)[:80]
n=int(sys.argv[1])
for i in range(n):
    s,h,c,ms=chiedi(B+'api.php',m='POST',d=b'{"azione":"base"}',h={'Content-Type':'application/json'}); r['campioni'].append([round(time.time()),s,ms]); time.sleep(20)
json.dump(r,open('misure/sito.json','w'),ensure_ascii=False,indent=1); print(json.dumps({k:v for k,v in r.items() if k!='campioni'},ensure_ascii=False)[:3500])
