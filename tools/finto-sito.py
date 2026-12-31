#!/usr/bin/env python3
# Un sito finto per provare che l'app legge scritte, scelte, avvisi e tariffe dal sito, e che un file rotto non rovina niente.
import http.server, json, sys
rotto = len(sys.argv) > 1 and sys.argv[1] == "rotto"
class Sito(http.server.BaseHTTPRequestHandler):
    def do_GET(self):
        q = self.path; print(q[:120], flush=True); t = None
        if "dati=impostazioni.json" in q:
            t = '{"quando": 1, "testi": {"Dove vai' if rotto else json.dumps({"quando": 1798761600, "testi": {"Dove vai?": "Dove andiamo oggi?"}, "scelte": {"conta": "spesa", "musica": "inventata"}, "avviso": {"id": "prova-1", "titolo": "Avviso di prova", "testo": "Questo testo arriva dal sito, senza una nuova versione dell'app."}})
        elif "dati=tariffe.json" in q:
            t = open("app/src/main/assets/tariffe.json").read() if not rotto else '{"v": 1, "tratte": 3}'
        self.send_response(200 if t else 404); self.end_headers(); self.wfile.write((t or "").encode())
    def log_message(self, *a): pass
http.server.ThreadingHTTPServer(("127.0.0.1", 8099), Sito).serve_forever()
