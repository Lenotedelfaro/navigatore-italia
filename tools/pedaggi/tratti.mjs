// Tratti con una tariffa diversa da quella base di Autostrade per l'Italia: nome, euro al km (classe A, 2026, IVA compresa), punti da unire lungo l'autostrada, euro fissi, vale anche se la mappa non dice "a pedaggio".
// Dove la concessionaria pubblica la tariffa al chilometro si usa quella; dove pubblica solo il pedaggio di una tratta si divide per i chilometri veri.
export const BASE = 0.07869, FISSO = 0.4;
const M = 0.09315;
export const SEZ = [
  ['A4 Torino-Novara', .13794, [7.79, 45.17], [8.685, 45.478]], ['A4 Novara-Milano', .14155, [8.695, 45.480], [9.09, 45.508]],
  ['A4 Brescia-Padova', .07006, [10.27, 45.505], [11.93, 45.437]], ['A4 Padova-Mestre', .145, [11.955, 45.437], [12.17, 45.470]],
  ['A4 Venezia-Trieste', .071, [12.40, 45.585], [13.55, 45.80]], ['A23 Palmanova-Udine', .071, [13.29, 45.90], [13.21, 46.02]], ['A28', .071, [12.82, 45.80], [12.36, 45.93]],
  ['A31', .07006, [11.46, 45.74], [11.60, 45.52]], ['A31 sud', .07006, [11.60, 45.42], [11.75, 45.09]],
  ['A22 montagna', .07592, [11.50, 46.99], [10.90, 45.47]], ['A22 pianura', .06412, [10.92, 45.42], [10.86, 44.66]],
  ['A5 Torino-Quincinetto', .10, [7.75, 45.19], [7.81, 45.56]], ['A5 Quincinetto-Aosta', .165, [7.80, 45.58], [7.38, 45.735]], ['A5 Aosta-Courmayeur', .318, [7.36, 45.735], [6.98, 45.80]],
  ['A35', .29, [10.05, 45.50], [9.42, 45.475]], ['A36', .143, [8.92, 45.64], [9.12, 45.65]], ['A58', .203, [9.41, 45.57], [9.33, 45.36]],
  ['A21 Torino-Asti', .0929, [7.80, 44.98], [8.17, 44.915]], ['A21 Asti-Tortona', .0947, [8.25, 44.90], [8.83, 44.885]], ['A21 Tortona-Piacenza', .0800, [8.90, 44.90], [9.65, 45.055]],
  ['A7 Milano-Serravalle', .080, [9.13, 45.36], [8.86, 44.75]], ['A7 Serravalle-Genova', M, [8.86, 44.72], [8.90, 44.47]],
  ['A10 Genova-Savona', M, [8.75, 44.43], [8.44, 44.33]], ['A10 Savona-Ventimiglia', .133, [8.41, 44.29], [7.62, 43.81]],
  ['A6', .107, [7.70, 44.87], [8.40, 44.33]], ['A15', .163, [10.21, 44.82], [9.86, 44.13]],
  ['A12 Genova-Sestri', M, [9.01, 44.41], [9.38, 44.285]], ['A12 Sestri-Livorno', .147, [9.42, 44.28], [10.44, 43.60]], ['A12 Livorno-Rosignano', .1874, [10.47, 43.57], [10.47, 43.41]], ['A11 Viareggio-Lucca', .147, [10.28, 43.86], [10.46, 43.84]],
  ['A1 Appennino', .11, [11.27, 44.45], [11.19, 43.87]], ['A26 Voltri-Alessandria', M, [8.75, 44.46], [8.60, 44.74]],
  ['A16 Baiano-Candela', M, [14.63, 40.95], [15.45, 41.15]], ['A23 Udine-Tarvisio', M, [13.13, 46.17], [13.57, 46.50]], ['A27 Vittorio Veneto-Belluno', M, [12.29, 45.95], [12.30, 46.17]],
  ['A14 Ravenna', BASE, [11.95, 44.40], [12.17, 44.41], 0, 1],
  ['A24', .108, [12.70, 41.926], [13.72, 42.63]], ['A25', .108, [13.35, 42.10], [14.10, 42.35]],
  ['A32', 0, [7.45, 45.08], [6.75, 45.09]], ['A3', 0, [14.31, 40.85], [14.76, 40.685], 2.30], ['A56', 0, [14.10, 40.85], [14.30, 40.87], 1.00, 1],
  ['A18', .040, [15.51, 38.13], [15.10, 37.58]], ['A20', .0619, [15.51, 38.20], [13.90, 37.98]],
];
// barriere e ingressi delle grandi città: il pedaggio conta anche chilometri che non si vedono sulla strada fatta
export const BARRIERE = [['Milano Est', 9.334, 45.551, 1.15], ['Milano Est', 9.31, 45.5624, 1.15], ['Milano Nord', 9.003, 45.579, 1.15], ['Gallarate', 8.8356, 45.649, 1.0], ['Milano Ghisolfa', 9.068, 45.513, 2.6], ['Milano Ovest', 9.142, 45.398, .9], ['Rondissone', 7.957, 45.237, 3.6], ['Villanova d’Asti', 7.93, 44.953, 2.8],
  ['Roma Nord', 12.606, 42.142, 1.5], ['Roma Sud', 12.66, 41.83, 2.4], ['Roma Est', 12.69, 41.925, 1.5], ['Roma Ovest', 12.203, 41.920, 2.9], ['Napoli Nord', 14.326, 40.983, 1.1], ['Napoli Est', 14.412, 40.905, 1.5], ['Avigliana', 7.404, 45.093, 5.5], ['Salbertrand', 6.90, 45.075, 7.5]];
