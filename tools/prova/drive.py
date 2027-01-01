"""Un finto Google Drive per le prove: tiene i documenti in una cartella, così si possono guardare. Porta 8097."""
import json, pathlib, re, sys
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from urllib.parse import parse_qs, unquote, urlparse
P = 'prova@example.com'; scritture = {}; pathlib.Path('drive').mkdir(exist_ok=True)
def chi(): f = pathlib.Path('chi.txt'); return f.read_text().strip() if f.exists() else P # chi.txt: un altro account Google, con il suo Drive
class Cartella:
    def __truediv__(self, n): d = pathlib.Path('drive' if chi() == P else 'drive-altro'); return d / n
D = Cartella()
class R(BaseHTTPRequestHandler):
    def log_message(self, *a): pass
    def dai(self, x, c=200):
        b = x if isinstance(x, bytes) else json.dumps(x).encode(); self.send_response(c); self.send_header('Content-Type', 'application/json'); self.send_header('Content-Length', str(len(b))); self.end_headers(); self.wfile.write(b)
    def do_GET(self):
        u = urlparse(self.path); q = parse_qs(u.query); nome = u.path.split('/')[-1]
        if u.path.endswith('/userinfo'): return self.dai({'sub': '1', 'email': chi(), 'name': 'Prova'})
        if u.path.endswith('/scritture'): return self.dai(scritture)
        if 'alt' in q: return self.dai((D / nome).read_bytes())
        n = re.search("name='([^']+)'", q.get('q', [''])[0]).group(1); self.dai({'files': [{'id': n}] if (D / n).exists() else []})
    def scrivi(self, n, b): json.loads(b); (D / n).parent.mkdir(exist_ok=True); (D / n).write_bytes(b); scritture[n] = scritture.get(n, 0) + 1; self.dai({})
    def do_POST(self):
        b = self.rfile.read(int(self.headers['Content-Length'])); u = urlparse(self.path)
        if self.headers.get('X-HTTP-Method-Override') == 'PATCH': return self.scrivi(u.path.split('/')[-1], b)
        p = [x.split(b'\r\n\r\n', 1)[1].strip() for x in b.split(b'--NAV') if b'\r\n\r\n' in x]; self.scrivi(json.loads(p[0])['name'], p[1])
    def do_DELETE(self): (D / urlparse(self.path).path.split('/')[-1]).unlink(missing_ok=True); self.send_response(204); self.end_headers()
ThreadingHTTPServer(('127.0.0.1', 8097), R).serve_forever()
