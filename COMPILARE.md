# Compilare PartiOra sul proprio computer

Un comando solo crea tutto: APK per il telefono e per l'autoradio, AAB per Google Play, pagina web e `aggiornamento.zip`.

## Prima volta

1. **Codice.** Scompatta lo zip in una cartella dal nome semplice, senza spazi e senza accenti, per esempio `C:\partiora` su Windows o `partiora` nella tua cartella utente su Mac.
2. **Chiavi.** Nella tua cartella utente (`C:\Users\tuonome` su Windows, `/Users/tuonome` su Mac) crea la cartella `PartiOra-chiavi` e mettici:
   - `firma-app-privata.txt`: firma gli APK e `aggiornamento.zip`;
   - `partiora-caricamento.p12` e `password-chiave.txt`: firmano l'AAB per Google Play;
   - `dati-sito.txt`, se ce l'hai: nome, titolare ed email da scrivere nella pagina web e nella privacy. Se manca, il comando li chiede e lo crea.

   Le chiavi non stanno nel codice. Non metterle nella cartella del codice, nel repository o in una chat: chi le ha può firmare un'app a nome tuo. Tienine una copia al sicuro, perché senza non si può più aggiornare l'app installata.

## Il comando

- **Windows:** doppio clic su `compila-windows.bat`. Se compare l'avviso blu di Windows, scegli «Ulteriori informazioni» e poi «Esegui comunque». Se manca Python lo installa lui.
- **Mac:** apri il Terminale, scrivi `bash ` con uno spazio dopo, trascina nella finestra il file `compila-mac.command` e premi Invio. Se manca Python, prima scrivi `xcode-select --install`.

La prima volta scarica da solo Java e gli strumenti Android e chiede di accettare le condizioni di Google. Servono Internet, circa 6 GB liberi e da 10 a 20 minuti. Le volte dopo bastano pochi minuti. Gli strumenti finiscono in `PartiOra-strumenti`, nella tua cartella utente: se la cancelli, li riscarica.

I file escono in `consegna/PartiOra-VERSIONE/`. Sul sito, in `/app/nav/`, si carica prima `partiora.html` e poi `aggiornamento.zip`, intero. I file in `altri-file-del-sito` servono solo se sono cambiati. Mai toccare `config.php` e `dati/`.

Senza le chiavi vere il comando avvisa e si ferma. Se scrivi PROVA continua, ma i file si chiamano `PROVA-…`: l'app non si installa sopra quella che hai e Google Play rifiuta l'AAB.

## Una versione nuova

Prima di compilare cambia:

- `numero.txt`: ogni versione vuole un numero più alto di quella prima (la 2.13 è 67; per il Play diventa da solo 1067);
- `versionName` in `app/build.gradle.kts`, il nome che si legge, e in `web/index.html` sia `nome-versione` sia `versione`, che sale di uno;
- `novita.txt`, la frase che l'app mostra quando propone l'aggiornamento.

## A mano

`gradlew :app:assembleSitoRelease` e `gradlew :app:bundlePlayRelease`, con `NUMERO`, `FIRMA_FILE`, `FIRMA_PASSWORD` e `FIRMA_ALIAS` (`navigatore` per gli APK, `caricamento` per l'AAB). Per la pagina: `python3 -X utf8 tools/file-unico.py PERCORSO_DI_ESBUILD partiora.html`.
