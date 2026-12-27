import re,sys,subprocess
v=sys.argv[1]; B='app/src/main/java/it/navigatore/italia/'
def cambia(f,a,b):
    s=open(B+f).read(); assert s.count(a)==1,(f,a,s.count(a)); open(B+f,'w').write(s.replace(a,b))
if v in('livelli','tutto'):
    s=open(B+'Stile.kt').read(); n=re.sub(r'\n[^\n]*"via-qui-\$s"[^\n]*','',s); assert n!=s; open(B+'Stile.kt','w').write(n)
if v in('lettura','tutto'): cambia('MappaView.kt','riprendi(x, t); viaQui(t, x)','riprendi(x, t)')
if v in('cartelli','tutto'): subprocess.check_call(['git','checkout','3c11594','--','app/src/main/assets/stili'])
if v=='tasti':
    cambia('Schermate.kt','LaunchedEffect(Unit) { while (true) { m.voci.guardaMusica(); delay(1500) } };',''); cambia('Schermate.kt','Tondo("Comandi a voce", fai = {}) { Microfono(m, Modifier.matchParentSize()) }; Spacer(Modifier.height(6.dp))','')
if v=='lettura2': cambia('MappaView.kt','riprendi(x, t); viaQui(t, x)','riprendi(x, t)'); cambia('MappaView.kt','val leggi = System.nanoTime() - lettaAlle > 1_800_000_000L','val leggi = false')
print('variante',v)
