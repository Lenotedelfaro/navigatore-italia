# Motore di Safari: dopo aver scritto, c'è ancora qualcosa da annullare? (è quello che fa comparire "Annulla inserimento")
from playwright.sync_api import sync_playwright
R=[]
def v(n,ok,x=''): R.append(ok); print('ESITO','OK ' if ok else 'NO ',n,x)
with sync_playwright() as p:
    for f in ('vecchia','partiora'):
        b=p.webkit.launch(); c=b.new_context(**p.devices['iPhone 13'],locale='it-IT'); html=open(f+'.html').read(); c.route('**/partiora.html*',lambda r:r.fulfill(body=html,content_type='text/html')); g=c.new_page(); er=[]; g.on('pageerror',lambda e:er.append(str(e)[:150]))
        g.goto('https://www.lenotedelfaro.it/app/nav/partiora.html'); g.wait_for_function('window.NAV',timeout=90000); g.add_style_tag(content='#blocco{display:none!important}'); g.wait_for_timeout(3000); g.evaluate("window.__i=0;document.querySelector('#q').addEventListener('input',()=>__i++)")
        g.focus('#q'); g.keyboard.type('ariano irpinoo',delay=60); g.keyboard.press('Backspace'); g.wait_for_timeout(1500); val=g.input_value('#q'); ric=g.evaluate("document.querySelector('#esiti').children.length"); n=g.evaluate('__i'); g.keyboard.press('Control+z'); g.wait_for_timeout(300); dopo=g.input_value('#q')
        a=g.evaluate("document.execCommand('undo')"); dopo2=g.input_value('#q')
        if f=='vecchia': print('ESITO prima:',repr(val),'dopo annulla:',repr(dopo),repr(dopo2))
        else:
            v('si scrive e si cancella come sempre',val=='ariano irpino',repr(val)); v('la ricerca parte mentre scrivi',ric>0,ric); v('una notifica per lettera',n==15,n); v('niente da annullare',dopo==val and dopo2==val,repr(dopo2))
            g.evaluate("document.querySelector('#q').setSelectionRange(0,6)"); g.keyboard.type('X'); v('sostituisce la parte scelta',g.input_value('#q')=='X irpino',g.input_value('#q')); g.keyboard.type('è 👍'); g.keyboard.press('Backspace'); v('accenti ed emoji',g.input_value('#q')=='Xè  irpino',repr(g.input_value('#q')))
            v('nessun errore',not er,er)
        b.close()
print('ESITO',sum(R),'su',len(R))
