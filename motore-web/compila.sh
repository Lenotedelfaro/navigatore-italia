#!/bin/sh
# Porta il motore dei percorsi dell'app nella pagina web. Serve Maven Central, quindi gira su GitHub (motore-web.yml).
set -e
cd "$(dirname "$0")"; rm -rf lavoro target; mkdir lavoro
cp -r ../core/src/main/java/* lavoro/; cp -r src/* lavoro/
# i file stanno nel browser, a pezzi: chi legge passa da Accesso
for f in btools/mapaccess/PhysicalFile btools/mapaccess/OsmFile it/navigatore/core/PmTiles; do sed -i 's/import java.io.RandomAccessFile;/import it.navigatore.web.Accesso;/; s/\bRandomAccessFile\b/Accesso/g' lavoro/$f.java; done
python3 - <<'P'
# i quadrati di strade scaricati uno per uno formano un file finto: il suo indice lo prepara la pagina, senza somma di controllo
p='lavoro/btools/mapaccess/PhysicalFile.java'; t=open(p).read(); a="} else if ((crcData ^ 2) == fileIndexCrc) {"; assert a in t
t=t.replace(a,"} else if (crcData == -2 || (crcData ^ 2) == fileIndexCrc) {",1); open(p,'w').write(t)
p='lavoro/btools/router/OsmTrack.java'; t=open(p).read()
import re; t,n=re.subn(r'OsmTrack\.class\.getPackage\(\)\.getImplementationVersion\(\)','"web"',t); assert n; open(p,'w').write(t)
p='lavoro/btools/router/RoutingContext.java'; t=open(p).read()
a='''        Class<?> clazz = Class.forName(className);
        pm = (OsmPathModel) clazz.getDeclaredConstructor().newInstance();
'''
assert a in t; t=t.replace(a,'        if (!className.endsWith("KinematicModel")) throw new Exception(className);\n        pm = new KinematicModel();\n'); open(p,'w').write(t)
P
mvn -q -B package
mkdir -p ../web/motore; cp target/js/motore.js ../web/motore/motore.js; ls -la ../web/motore
