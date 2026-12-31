# PartiOra

Navigatore 3D per l'Italia: app Android nativa che funziona anche senza internet e versione HTML per tutti gli altri dispositivi.

- **App Android:** scarica `Navigatore-Italia.apk` dalla pagina [Releases](../../releases/tag/app).
- **Mappe offline:** si scaricano dall'app (Impostazioni, Mappe offline). Le prepara il workflow "Mappe offline", una volta al mese.
- **Versione HTML:** cartella `web`, pubblicata con GitHub Pages; lo zip pronto è tra i file della release.

## Come è fatto
| Parte | Tecnologia |
|---|---|
| Mappa 3D | MapLibre Native, GPU con Vulkan |
| Veicolo 3D | Filament, GPU |
| Percorsi offline | BRouter sul telefono, un'alternativa per ogni core del processore |
| Percorsi online | Valhalla (FOSSGIS), oppure TomTom con traffico. La chiave sta in `config.php` sul sito: la pagina web chiede ad `api.php`, che inoltra solo le richieste ammesse e non la rivela |
| Punti sulla mappa | OpenStreetMap per ospedali, stazioni, semafori, parcheggi, ristoranti e altri; gli elenchi pubblicati da InPost, Poste Italiane e Intesa Sanpaolo raccolti da AllThePlaces (CC0); Overture Maps per UPS, GLS e BRT, di cui si conoscono quasi solo le sedi. Divisi in quadrati nel ramo `punti` ogni settimana (`tools/marchi.py`, `tools/punti.py`). Dei semafori si sa solo la posizione, mai il colore |
| Consumi delle auto | Dati ufficiali pubblici: ADEME (Francia, Licence Ouverte) e RDW (Paesi Bassi, CC0), ramo `auto`. Gli stessi valori, corretti con lo scarto su strada misurato dall'ICCT, danno il costo stimato dei percorsi nella pagina web |
| Pedaggi | Stima per chilometro con le tariffe 2026 delle concessionarie: fonti e limiti in `tools/pedaggi/LEGGIMI.md` |
| Dati | OpenStreetMap |

Guida e tempi sono indicativi: valgono sempre la segnaletica e le condizioni della strada.

## Licenze
Codice di BRouter: MIT (`core/LICENZA-BROUTER.txt`). Font Overpass: OFL. MapLibre: BSD. Dati © collaboratori OpenStreetMap, ODbL. Mappe offline in schema OpenMapTiles, CC-BY. Negozi e attività: Overture Maps Foundation (licenze nel ramo `attivita`). Voci della guida: Kokoro-82M, Apache 2.0, e Piper, MIT (dettagli nel ramo `voci`).
