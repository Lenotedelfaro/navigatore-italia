"""Riunisce la versione HTML in un solo file che si apre con un doppio clic."""
import base64, gzip, json, pathlib, re, subprocess, sys
R = pathlib.Path(__file__).parent.parent; W = R / 'web'; A = R / 'app/src/main/assets'
esb = sys.argv[1]; out = pathlib.Path(sys.argv[2])
js = subprocess.run([esb, str(W / 'app.js'), '--bundle', '--format=esm', '--minify', '--charset=utf8', f'--alias:three={W}/lib/three.js', f'--alias:three/addons/loaders/GLTFLoader.js={W}/lib/three/loaders/GLTFLoader.js'], capture_output=True, text=True, check=True).stdout
b64 = lambda b: base64.b64encode(b).decode()
dati = {str(f.relative_to(A)): b64(gzip.compress(f.read_bytes(), 9)) for d in ('stili', 'glyphs', 'sprite', 'modelli', 'comuni', 'brouter') for f in sorted((A / d).rglob('*')) if f.is_file()}
dati['motore/motore.js'] = b64(gzip.compress((W / 'motore/motore.js').read_bytes(), 9))
lavoratore = subprocess.run([esb, str(W / 'lavoratore.js'), '--format=esm', '--minify', '--charset=utf8'], capture_output=True, text=True, check=True).stdout
css = (W / 'stile.css').read_text()
css = re.sub(r'url\(assets/font/([\w.]+)\)', lambda m: 'url(data:font/ttf;base64,' + b64((R / 'app/src/main/res/font' / m[1]).read_bytes()) + ')', css)
sicuro = lambda s: s.replace('</script', '<\\/script').replace('<!--', '<\\!--')
h = (W / 'index.html').read_text()
h = h.replace('href="manifest.webmanifest"', 'href="partiora.webmanifest"')
# sul sito le icone stanno accanto alla pagina; la favicon è anche dentro, così c'è pure aprendo il file dal computer
h = h.replace('href="marchio/favicon.ico" sizes="48x48"', 'type="image/png" sizes="64x64" href="data:image/png;base64,' + b64((W / 'marchio/favicon.png').read_bytes()) + '"').replace('href="marchio/', 'href="')
h = h.replace('<link rel="stylesheet" href="lib/maplibre-gl.css">', '<style>' + (W / 'lib/maplibre-gl.css').read_text() + '</style>').replace('<link rel="stylesheet" href="stile.css">', '<style>' + css + '</style>')
h = re.sub(r'<script type="importmap">.*?</script>\n', '', h)
ante = json.dumps({f.stem: 'data:image/webp;base64,' + b64(f.read_bytes()) for f in sorted((W / 'anteprime').glob('*.webp'))})
interni = 'window.ANTEPRIME=' + ante + ';window.LAVORATORE=' + sicuro(json.dumps(lavoratore, ensure_ascii=False)) + ';' + '''const D=JSON.parse(document.getElementById('dati').textContent),F=window.fetch.bind(window);window.BASE='https://interno.invalid/assets/';
window.fetch=async(r,o)=>{const u=decodeURIComponent(typeof r==='string'?r:r.url??String(r)),i=u.indexOf('assets/'),k=i<0?null:u.slice(i+7).split('?')[0];if(!k||!(k in D))return u.startsWith(window.BASE)?new Response('',{status:404}):F(r,o);
const b=Uint8Array.from(atob(D[k]),c=>c.charCodeAt(0));const s=new Blob([b]).stream().pipeThrough(new DecompressionStream('gzip'));return new Response(await new Response(s).arrayBuffer(),{headers:{'content-type':k.endsWith('json')?'application/json':k.endsWith('png')?'image/png':'application/octet-stream'}})};'''
i = h.index('<script src="lib/maplibre-gl.js">'); j = h.index('</body>')
h = h[:i] + '<script type="application/json" id="dati">' + json.dumps(dati) + '</script>\n<script>' + interni + '</script>\n<script>' + sicuro((W / 'lib/maplibre-gl.js').read_text()) + '</script>\n<script>' + sicuro((W / 'lib/pmtiles.js').read_text()) + '</script>\n<script type="module">' + sicuro(js) + '</script>\n' + h[j:]
out.write_text(h); print(out, round(out.stat().st_size / 1e6, 1), 'MB')
