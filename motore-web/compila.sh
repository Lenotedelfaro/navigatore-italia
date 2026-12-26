#!/bin/sh
# Porta il motore dei percorsi dell'app nella pagina web. Serve Maven Central, quindi gira su GitHub (motore-web.yml).
set -e
cd "$(dirname "$0")"; rm -rf lavoro target; mkdir lavoro
cp -r ../core/src/main/java/* lavoro/; cp -r src/* lavoro/
# i file stanno nel browser, a pezzi: chi legge passa da Accesso
for f in btools/mapaccess/PhysicalFile btools/mapaccess/OsmFile it/navigatore/core/PmTiles; do sed -i 's/import java.io.RandomAccessFile;/import it.navigatore.web.Accesso;/; s/\bRandomAccessFile\b/Accesso/g' lavoro/$f.java; done
# un quadrato di strade non scaricato vale come vuoto
python3 - <<'P'
p='lavoro/btools/mapaccess/OsmFile.java'; t=open(p).read(); a="        return; // empty\n"; assert a in t
t=t.replace(a, a+"      if (!Accesso.presente(filename, fileOffset, indexsize)) return;\n",1); open(p,'w').write(t)
p='lavoro/btools/router/OsmTrack.java'; t=open(p).read()
import re; t,n=re.subn(r'OsmTrack\.class\.getPackage\(\)\.getImplementationVersion\(\)','"web"',t); assert n; open(p,'w').write(t)
p='lavoro/btools/router/RoutingContext.java'; t=open(p).read()
a='''        Class<?> clazz = Class.forName(className);
        pm = (OsmPathModel) clazz.getDeclaredConstructor().newInstance();
'''
assert a in t; t=t.replace(a,'        if (!className.endsWith("KinematicModel")) throw new Exception(className);\n        pm = new KinematicModel();\n'); open(p,'w').write(t)
P
mvn -q -B package
