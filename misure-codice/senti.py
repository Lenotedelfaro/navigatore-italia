import json,re,sys,difflib,unicodedata,base64,subprocess,urllib.request,numpy as np
from faster_whisper import WhisperModel
F={x['k']:x['t'] for x in json.load(open('app/src/main/assets/voce/frasi.json'))}; m=WhisperModel('small',compute_type='int8')
N={'50':'cinquanta','100':'cento','150':'centocinquanta','200':'duecento','300':'trecento','400':'quattrocento','500':'cinquecento','600':'seicento','800':'ottocento','2':'due','3':'tre','5':'cinque','10':'dieci','20':'venti','1':'un'}
def p(s): s=re.sub(r'\d+',lambda x:N.get(x[0],x[0]),s.lower().replace("l'",'l ').replace('km','chilometri')); return re.sub(r'[^a-z ]','',''.join(c for c in unicodedata.normalize('NFD',s) if unicodedata.category(c)!='Mn')).split()
B='https://raw.githubusercontent.com/Lenotedelfaro/navigatore-italia/voci/'
def audio(b): return np.frombuffer(subprocess.run(['ffmpeg','-v','error','-i','-','-ac','1','-ar','16000','-f','f32le','-'],input=b,capture_output=True,check=True).stdout,np.float32)
def senti(a): s,_=m.transcribe(np.concatenate([np.zeros(4800,np.float32),a,np.zeros(8000,np.float32)]),language='it',beam_size=5); return ' '.join(x.text for x in s).strip()
FR=[('Tra duecento metri, svolta a destra.',['tra','d200','dx']),('Tra un chilometro, alla rotatoria prendi la seconda uscita.',['tra','d1000','rot2']),('Svolta a sinistra, poi mantieni la destra.',['sx','poi','tieni_dx']),('Autovelox tra trecento metri. Limite',['velox','tra','d300','limite'])]
for id in('sara','nicola','paola'):
    C=json.load(urllib.request.urlopen(B+id+'.json'))['clip']; male=[]; dur=0; A={k:audio(base64.b64decode(C[k])) for k in F}
    for k,t in F.items():
        a=A[k]; dur+=len(a)/16000; d=senti(a); r=difflib.SequenceMatcher(None,' '.join(p(t)),' '.join(p(d))).ratio()
        if r<.8: male.append((k,t,d,round(len(a)/16000,2)))
    print('ESITO',id,'frasi capite',len(F)-len(male),'su',len(F),'durata media %.2f s'%(dur/len(F))); [print('ESITO    ',x) for x in male]
    for t,ks in FR: print('ESITO    frase intera:',t,'->',senti(np.concatenate([A[k] for k in ks if k in A])),[k for k in ks if k not in A])
