# Pedaggio stimato

Il pedaggio mostrato nei percorsi è una stima: chilometri a pedaggio per la tariffa della concessionaria, più le barriere e gli importi fissi. Vale per la classe A (auto e moto) e per il 2026.

- `tratti.mjs`: tariffe al chilometro, importi fissi e barriere delle grandi città. È il file da aggiornare ogni gennaio.
- `genera.mjs`: rifà `web/tariffe.js`.
- `controlla.mjs`: confronta la stima con 44 pedaggi pubblicati.
- `motore.mjs`: il motore dell'app fuori dal browser.

Servono i quadrati delle strade (`.strade`) delle mappe offline, in una cartella indicata con `STRADE=`.

Ultimo controllo: 38 pedaggi su 44 entro il 10%. I più lontani: Teramo-L'Aquila −30%, Verona-Padova −21%, Tivoli-Roma +18%, A31 −17%, Pavia-Milano −14%, San Lazzaro-Ravenna −11%. Le tariffe sono state regolate anche su questi stessi pedaggi, quindi il confronto dice quanto la tabella è coerente, non è una prova indipendente.

Non ci sono: tariffa della A33 e della Pedemontana Veneta (si usa quella di base), trafori e autostrade all'estero, sconti Telepass, agevolazioni per residenti e pendolari, sistemi senza barriere con prezzi per fascia oraria.

## Fonti

- [Autostrade per l'Italia](https://www.autostrade.it/documents/10279/48940298/0163BV6_Carta_servizi_Settembre03%401_82.pdf), [Altroconsumo, aumenti 2026](https://www.altroconsumo.it/auto-e-moto/automobili/news/aumenti-pedaggi-autostrade-2026), [prezzi al chilometro 2026](https://www.fleetmagazine.com/autostrade-piu-costose-italia-prezzo-chilometro-2026/), [calcolo 2026](https://it.motor1.com/features/800805/calcolo-pedaggio-autostradale-2026/)
- [A22](https://www.autobrennero.it/media/fzulutir/it_tariffe-a22_2026.pdf), [A4 Brescia-Padova e A31](https://www.autobspd.it/documents/d/a4-brescia-padova/a4_carta_servizi26_brochure_ita_dgt_lr-pdf), [A4 Torino-Milano](https://www.satapweb.it/en/toll-info-a4/), [A32](https://www.sitaf.it/tariffe-e-abbonamenti-a32/), [A5](https://www.sav-a5.it/info-pedaggio/), [A35](https://www.brebemi.it/pedaggi/), [A36](https://www.pedemontana.com/en/general-information/rates), [A58](https://www.facile.it/assicurazioni/news/le-autostrade-piu-care-in-italia.html)
- [A56](https://www.telepass.com/it/privati/servizi/telepedaggio/tangenziale-napoli-autostrada-a56), [A6](https://www.telepass.com/it/privati/servizi/telepedaggio/a6-autostrada-fiori), [A10 Savona-Ventimiglia](https://moveo.telepass.com/calcolo-pedaggio/autostrada-savona-ventimiglia-calcolo-pedaggio-distanza-costo-carburante-e-tempi-di-percorrenza/), [A31](https://moveo.telepass.com/calcolo-pedaggio/autostrada-a31-valdastico-calcolo-pedaggio-distanze-costo-carburante-e-tempi-di-percorrenza/)
- [A18](https://www.telepass.com/it/privati/servizi/telepedaggio/autostrada-a-18-messina-catania), [A20](https://moveo.telepass.com/calcolo-pedaggio/autostrada-a20-messina-buonfornello-calcolo-pedaggio-costo-carburante-distanza-e-tempi-di-percorrenza/), [aumento 2026 in Sicilia](https://autostradesiciliane.it/files/Provvedimenti/2025/DG/decreto-n-495-dg-del-31-12-2025-aggiornamento-tariffe-autostradali-anno-2026-all-indice-di-infrazione-per-l-anno-2026.pdf)
