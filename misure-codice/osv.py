import json,re,sys,urllib.request
s=set()
for l in open(sys.argv[1]):
    m=re.search(r'([\w.\-]+):([\w.\-]+):(?:[\w.\-{} ,]+ -> )?([\w.\-]+)',l)
    if m and ('--- ' in l): s.add((m[1]+':'+m[2],m[3]))
npm=[tuple(x.split('@')) for x in sys.argv[2:]]
q=[{'package':{'ecosystem':'Maven','name':n},'version':v} for n,v in sorted(s)]+[{'package':{'ecosystem':'npm','name':n},'version':v} for n,v in npm]
r=json.load(urllib.request.urlopen(urllib.request.Request('https://api.osv.dev/v1/querybatch',data=json.dumps({'queries':q}).encode(),headers={'Content-Type':'application/json'}),timeout=60))
o=[[x['package']['name'],x['version'],[v['id'] for v in y.get('vulns',[])]] for x,y in zip(q,r['results'])]
json.dump(o,open('misure/osv.json','w'),indent=0); print(len(o),'componenti;',[x for x in o if x[2]])
