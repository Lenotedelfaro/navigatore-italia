"""Prova il file HTML unico con i servizi veri: ricerca, percorsi, guida, satellite."""
import os, sys
from playwright.sync_api import sync_playwright
f, d = sys.argv[1:3]
log = open(d + '/esito.txt', 'w')
def dici(*a): print(*a); print(*a, file=log, flush=True)
def passo(pg, nome, fn):
    try: fn(); dici('OK  ', nome)
    except Exception as e: dici('NO  ', nome, str(e).split('\n')[0][:250])
    pg.wait_for_timeout(9000); pg.screenshot(path=f'{d}/{nome}.png')
def ferma(pg): pg.click('#b-fine'); pg.locator('#domanda').get_by_role('button', name='Ferma', exact=True).click(); pg.wait_for_function('!NAV.guida', timeout=10000)
with sync_playwright() as p:
    b = p.chromium.launch(args=['--use-angle=swiftshader', '--use-gl=angle', '--enable-unsafe-swiftshader', '--ignore-gpu-blocklist'])
    for nome, dim in (('pc', (1200, 760)), ('telefono', (390, 800))): # FORMATO=pc oppure telefono ne prova uno solo
        if os.environ.get('FORMATO', nome) != nome: continue
        c = b.new_context(viewport={'width': dim[0], 'height': dim[1]}, locale='it-IT', geolocation={'latitude': 44.4949, 'longitude': 11.3426}, permissions=['geolocation'])
        c.add_init_script("localStorage['nav.garage']??=JSON.stringify({veicoli:[{id:'a1',nome:'Auto di prova',al:1,moto:0,c:[7,5,6],serb:50,chiedi:1,m:1}],spese:[],costi:{},uso:{auto:'a1'}})")
        pg = c.new_page()
        pg.on('pageerror', lambda e: dici('ERR ', str(e)[:300]))
        pg.on('response', lambda r: dici('HTTP', r.status, r.url[:140]) if r.status >= 400 else None)
        pg.on('requestfailed', lambda r: dici('RETE', r.failure, r.url[:140]) if 'ABORTED' not in (r.failure or '') else None)
        def apri(): pg.goto('file://' + f); pg.wait_for_function('window.NAV', timeout=90000)
        def cerca():
            pg.fill('#q', 'Piazza Maggiore Bologna'); pg.wait_for_selector('#esiti > *', timeout=20000); pg.wait_for_timeout(1500); dici('     esiti:', pg.inner_text('#esiti').replace('\n', ' | ')[:300])
        def firenze():
            pg.fill('#q', 'Piazzale Michelangelo Firenze'); pg.wait_for_timeout(4000); dici('     esiti:', pg.inner_text('#esiti').replace('\n', ' | ')[:300]); pg.locator('#esiti > *').first.click()
            pg.wait_for_selector('#itinerari .strada', timeout=40000); dici('     percorsi:', pg.inner_text('#itinerari').replace('\n', ' | ')[:500]); assert '€' in pg.inner_text('#itinerari .strada')
        def caselli():
            pg.get_by_role('button', name='Evita caselli').click(); pg.wait_for_timeout(1000); pg.wait_for_selector('#itinerari .strada', timeout=40000); pg.wait_for_timeout(3000); dici('     percorsi:', pg.inner_text('#itinerari').replace('\n', ' | ')[:500])
        def guida(): pg.get_by_role('button', name='Simula', exact=True).click(); pg.wait_for_selector('#cartello', state='visible', timeout=10000); pg.wait_for_selector('#spesi', state='visible', timeout=10000); pg.wait_for_timeout(6000); dici('     cartello:', pg.inner_text('#cartello').replace('\n', ' | '))
        def mezzi(): # auto, moto e omino dalla schermata principale; strada già fatta di un altro colore
            pg.evaluate("NAV.S.stile='giorno';NAV.S.vista='dietro';NAV.cambiaStile()"); pg.wait_for_timeout(5000)
            pg.locator('#mezzi').get_by_role('button', name='A piedi').click(); pg.wait_for_timeout(6000); pg.screenshot(path=f'{d}/{nome}-14-omino.png'); assert pg.evaluate('NAV.S.opz.modo') == 'piedi'
            pg.evaluate("NAV.vaiA({nome:'Giardini Margherita',dove:'',p:[11.3530,44.4830]})"); pg.wait_for_selector('#itinerari .strada', timeout=40000); pg.get_by_role('button', name='Simula', exact=True).click(); pg.evaluate('NAV.S.volte=20'); pg.wait_for_timeout(20000)
            n = pg.evaluate("mappa.getSource('fatta-ora').serialize().data.features[0]?.geometry.coordinates.length ?? 0"); dici('     strada fatta, punti:', n); assert n > 1; pg.screenshot(path=f'{d}/{nome}-15-fatta-piedi.png'); ferma(pg); pg.wait_for_timeout(1500)
            pg.locator('#mezzi').get_by_role('button', name='Moto').click(); pg.wait_for_timeout(5000); pg.screenshot(path=f'{d}/{nome}-16-moto.png'); pg.locator('#mezzi').get_by_role('button', name='Auto').click()
            pg.evaluate("mappa.jumpTo({center:[11.3695,44.4690],zoom:14.6,pitch:0})"); pg.wait_for_timeout(9000)
        def satellite(): pg.keyboard.press('Escape'); pg.click('#b-stile'); pg.get_by_role('button', name='Satellite').click()
        passo(pg, nome + '-1-casa', apri); passo(pg, nome + '-2-cerca', cerca); passo(pg, nome + '-3-firenze', firenze)
        passo(pg, nome + '-4-senza-caselli', caselli); passo(pg, nome + '-5-guida', guida)
        def vicini(k):
            pg.click('#b-punti'); pg.get_by_role('button', name='Elenco dei vicini').click(); pg.locator('.tessera', has_text=k).first.click(); pg.wait_for_selector('.elenco .luogo', timeout=45000); dici('     ' + k + ':', pg.inner_text('.elenco').replace('\n', ' | ')[:260])
        def strada():
            pg.keyboard.press('Escape'); pg.evaluate("NAV.S.notte.modo='mai';NAV.S.stile='realistico';NAV.S.vista='strada';NAV.cambiaStile()"); pg.evaluate("NAV.vaiA({nome:'Porta San Mamolo',dove:'',p:[11.3405,44.4853]})"); pg.wait_for_selector('#itinerari .strada', timeout=40000); pg.get_by_role('button', name='Simula', exact=True).click(); pg.wait_for_timeout(14000)
        def notte(): pg.evaluate("NAV.S.notte.modo='sempre';NAV.cambiaStile()"); pg.wait_for_timeout(8000)
        def alto(): pg.evaluate("NAV.S.notte.modo='mai';NAV.S.vista='alto';NAV.cambiaStile()"); pg.wait_for_timeout(8000)
        ferma(pg)
        pg.wait_for_function('NAV.strada.dati.farmacie.length&&NAV.strada.dati.benzinai.length&&NAV.strada.dati.aree.length',timeout=120000); dici('     dati:', pg.evaluate("Object.entries(NAV.strada.dati).map(([k,v])=>k+' '+v.length).join(', ')"))
        for k in ('Benzinai', 'Farmacie', 'Stazioni', 'Poste Italiane', 'InPost', 'GLS', 'Ristoranti', 'Centri commerciali', 'Fermate bus', 'Tabacchi'): passo(pg, nome + '-7-' + k.split()[0].lower(), lambda: vicini(k)); pg.keyboard.press('Escape')
        passo(pg, nome + '-8-strada', strada); passo(pg, nome + '-9-strada-notte', notte); passo(pg, nome + '-10-alto', alto)
        ferma(pg) if pg.locator('#b-fine').is_visible() else None; passo(pg, nome + '-17-prezzi', mezzi)
        if nome == 'pc': passo(pg, 'pc-6-satellite', satellite)
        def aspetto(st, nt): pg.keyboard.press('Escape'); pg.evaluate(f"NAV.S.notte.modo='{nt}';NAV.S.stile='{st}';NAV.cambiaStile();mappa.jumpTo({{center:[11.12,46.07],zoom:10.5,pitch:40}})"); pg.wait_for_timeout(9000)
        if nome == 'pc':
            passo(pg, 'pc-11-rilievo', lambda: aspetto('rilievo', 'mai')); passo(pg, 'pc-12-rilievo-notte', lambda: aspetto('rilievo', 'sempre')); passo(pg, 'pc-13-satellite-notte', lambda: aspetto('satellite', 'sempre'))
        c.close()
    # l'accesso deve restare dopo aver chiuso e riaperto la pagina, anche quando il sito manda la chiave del traffico
    K = 'ab' * 32; c = b.new_context(viewport={'width': 390, 'height': 800}, locale='it-IT'); c.add_init_script("window.SITO='https://sito.prova/api.php'"); pg = c.new_page()
    def finto(r):
        import json as j
        try: d = j.loads(r.request.post_data or '{}')
        except Exception: d = {}
        si = d.get('chiave') == K; az = d.get('azione'); H = {'Access-Control-Allow-Origin': '*', 'Access-Control-Allow-Headers': '*', 'Content-Type': 'application/json'}
        if r.request.method == 'OPTIONS': return r.fulfill(status=204, headers=H)
        if az == 'base': return r.fulfill(status=200, headers=H, body='{"tomtom":"CHIAVEDIPROVA","pagina":0}')
        r.fulfill(status=200 if si else 401, headers=H, body=j.dumps({'io': {'id': 1, 'nome': 'Prova', 'email': 'p@p.it', 'codice': 'ABCDEFGH', 'presenza': True, 'gara': False, 'accordo': True, 'trovabile': True, 'mostrafoto': 0, 'storico': 0}, 'amici': [], 'arrivate': [], 'inviate': 0, 'classifica': [], 'bloccati': [], 'viaggi': []} if si else {'errore': 'Accesso scaduto: entra di nuovo.'}))
    c.route('https://sito.prova/**', finto)
    def accesso():
        pg.goto('file://' + f); pg.wait_for_function('window.NAV', timeout=90000); pg.wait_for_timeout(2500); pg.evaluate("k=>{localStorage['nav.accesso']=k}", K)
        for n in range(4):
            pg.goto('file://' + f); pg.wait_for_function('window.NAV', timeout=90000); pg.wait_for_timeout(2500)
            if not pg.evaluate("NAV.gente.iscritto() && NAV.gente.stato.io?.nome === 'Prova'"): raise Exception(f'accesso perso alla riapertura {n + 1}')
    passo(pg, 'accesso-resta', accesso); c.close()
    b.close()
