# Copia di nucleo.js con i servizi raggiungibili uno per uno, solo per la sonda: non entra nella pagina.
set -e; D=$1; E=$2; cp web/*.js "$D/"; cp tools/sonda26/iti.js "$D/"
python3 - "$D" <<'P'
import sys; d = sys.argv[1]; s = open(d + '/nucleo.js').read()
def m(a, b):
    global s; assert s.count(a) == 1, a; s = s.replace(a, b)
m('async function valhalla(q)', 'export async function valhalla(q)'); m('async function tomtom(q, chiave', 'export async function tomtom(q, chiave')
m("routeType: q.panoramiche", "routeType: q.tipo ? q.tipo : q.panoramiche"); m("u.append('maxAlternatives', '2')", "u.append('maxAlternatives', String(q.quanti ?? 2))"); m("use_tolls: q.caselli ? 0 : .6", "use_tolls: q.caselli ? 0 : q.tutte ? 1 : .6")
m("if (s.sectionType === 'MOTORWAY') r.autostrada = true;", "if (s.sectionType === 'MOTORWAY') { r.autostrada = true; r.kmA = (r.kmA ?? 0) + r.cum[Math.min(s.endPointIndex, r.cum.length - 1)] - r.cum[s.startPointIndex]; (r.mot ??= []).length = r.pts.length; r.mot.fill(1, s.startPointIndex + 1, s.endPointIndex + 1); }")
open(d + '/nucleo26.js', 'w').write(s)
P
"$E" "$D/iti.js" --bundle --format=iife --outfile="$D/pacco.js" --log-level=warning
