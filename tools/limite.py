# Quante richieste insieme accetta il sito prima di rifiutarne? Poche e leggere: la stessa domanda «base» che la pagina fa quando si apre, e qualche riquadro del traffico.
import concurrent.futures as cf, json, sys, time, urllib.request, urllib.error
B='https://www.lenotedelfaro.it/app/nav/api.php'
def base(_=0):
    t=time.time()
    try:
        q=urllib.request.Request(B,data=json.dumps({'azione':'base','tt':1}).encode(),headers={'Content-Type':'application/json','User-Agent':'Mozilla/5.0'}); c=urllib.request.urlopen(q,timeout=20).status
    except urllib.error.HTTPError as e: c=e.code
    except Exception as e: c=type(e).__name__
    return c,round(time.time()-t,2)
def riq(k):
    t=time.time(); x=4400+k%6; y=3050+k//6
    try: c=urllib.request.urlopen(urllib.request.Request(f'{B}?tt=/traffic/map/4/tile/flow/relative0/13/{x}/{y}.png',headers={'User-Agent':'Mozilla/5.0'}),timeout=20).status
    except urllib.error.HTTPError as e: c=e.code
    except Exception as e: c=type(e).__name__
    return c,round(time.time()-t,2)
def conta(l):
    d={}
    for c,_ in l: d[c]=d.get(c,0)+1
    return d,'lento %.2f'%max(t for _,t in l)
for nome,f in (('base',base),('riquadri',riq)):
    for n in (1,2,4,6,8,12,16):
        with cf.ThreadPoolExecutor(n) as p: r=list(p.map(f,range(n)))
        print(nome,'insieme',n,*conta(r),flush=True); time.sleep(6)
t=time.time(); r=[]
for k in range(24): r.append(base()); time.sleep(.1)
print('in fila 24 in %.1f s'%(time.time()-t),*conta(r),[i for i,(c,_) in enumerate(r) if c!=200]); time.sleep(8)
for largo in (3,4,6):
    t=time.time()
    with cf.ThreadPoolExecutor(largo) as p: r=list(p.map(riq,range(24)))
    print('24 riquadri a',largo,'per volta in %.1f s'%(time.time()-t),*conta(r),flush=True); time.sleep(8)
