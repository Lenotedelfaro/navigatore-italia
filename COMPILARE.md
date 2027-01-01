# Compilare PartiOra sul proprio computer

Serve una volta sola: [Android Studio](https://developer.android.com/studio), che porta con sé Java e gli strumenti di Android.

1. Scompatta il codice in una cartella dal nome corto e senza spazi, per esempio `C:\partiora`.
2. In Android Studio scegli **Open** e apri quella cartella. La prima volta scarica da solo quello che manca.
3. Apri **Terminal**, in basso, e scrivi:
   - Windows: `.\gradlew.bat :app:assembleSitoRelease`
   - Mac o Linux: `./gradlew :app:assembleSitoRelease`
4. Gli APK sono in `app/build/outputs/apk/sito/release/`. Per il file di Google Play il comando è `:app:bundlePlayRelease` e il file è in `app/build/outputs/bundle/playRelease/`.

Il numero della versione si dà prima del comando: su Windows `$env:NUMERO="67"`, su Mac o Linux `export NUMERO=67`. Ogni versione deve averne uno più alto di quella prima.

**Firma.** Senza chiavi l'app esce con una firma di prova: funziona, ma non si installa sopra quella già presente e Google Play la rifiuta. Le chiavi non sono in questa cartella e non vanno mai messe nel repository.

**Nome e indirizzo.** In `web/index.html`, `server/privacy.html` e `server/api.php` ci sono i segnaposto `%AUTORE%`, `%TITOLARE%` ed `%EMAIL%`: si riempiono solo nei file da caricare sul sito.

**Pagina web.** `sh tools/prepara-web.sh` e poi `python3 tools/file-unico.py` creano `partiora.html`; servono Node ed esbuild.
