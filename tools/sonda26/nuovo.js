// Solo per i disegni: sceglie i quattro itinerari fra percorsi veri e li mostra nel pannello della pagina.
(() => {
  const D = { c: ['Consigliato', '#1450ff'], a: ['Autostrada', '#0a7d3c'], b: ['Bilanciato', '#8a2bd0'], n: ['No autostrade', '#d96400'], d: ['Alternativa', '#c2185b'] };
  const tempo = (s) => { const m = Math.round(s / 60); return m < 60 ? m + ' min' : Math.floor(m / 60) + ' h' + (m % 60 ? ' ' + String(m % 60).padStart(2, '0') : ''); }, soldi = (x) => x.toLocaleString('it-IT', { minimumFractionDigits: 2, maximumFractionDigits: 2 }) + ' €', km = (m) => Math.round(m / 1000) + ' km';
  /** Quota di strada che è davvero autostrada, dalla sigla: le superstrade non contano. */
  const quota = (r) => { let s = 0; r.man.forEach((m, i) => { if (/^A\s?\d/.test(m.ref)) s += (r.man[i + 1]?.at ?? r.metri) - m.at; }); return s / r.metri; };
  const punti = (x, ora) => x.e + x.r.secondi / 3600 * ora + x.curve * .05;
  const cella = (p) => Math.round(p[0] / .004) + '|' + Math.round(p[1] / .003), dove = new Map(), celle = (x) => { if (!dove.has(x)) { const s = new Set(), P = x.r.pts ?? []; for (let i = 1; i < P.length; i++) { const a = P[i - 1], b = P[i], n = Math.max(1, Math.ceil((x.r.cum[i] - x.r.cum[i - 1]) / 250)); for (let k = 0; k <= n; k++) s.add(cella([a[0] + (b[0] - a[0]) * k / n, a[1] + (b[1] - a[1]) * k / n])); } dove.set(x, s); } return dove.get(x); };
  const comune = (a, b) => { const x = celle(a), y = celle(b); if (!x.size || !y.size) return 0; let n = 0; for (const c of x) if (y.has(c)) n++; return n / Math.min(x.size, y.size); };
  const uguali = (a, b) => Math.abs(a.r.metri - b.r.metri) < 1500 && Math.abs(a.r.secondi - b.r.secondi) < 150 || comune(a, b) > .85;
  /** Dove l'autostrada non serve: il consigliato e altri tre percorsi veri, chiamati con quello in cui sono i migliori. */
  function senzaAutostrada(v, c, ora) {
    const o = { c, libero: true, nomi: {} }, min = (l, f) => l.reduce((a, b) => f(b) < f(a) ? b : a), resto = [...v].filter((x) => x !== c).sort((a, b) => punti(a, ora) - punti(b, ora)).slice(0, 3), tutti = [c, ...resto], k = ['a', 'b', 'n'];
    const pregi = [['Più veloce', (x) => x.r.secondi], ['Più corto', (x) => x.r.metri], ['Meno curve', (x) => x.curve], ['Meno spesa', (x) => x.e]], usati = new Set(); for (const [n, f] of pregi) { const x = min(tutti, f); if (usati.has(x)) continue; const altri = tutti.filter((y) => y !== x); if (altri.every((y) => f(y) > f(x))) { usati.add(x); o.nomi[x === c ? 'c' : k[resto.indexOf(x)]] = n; } }
    resto.forEach((x, i) => { o[k[i]] = x; o.nomi[k[i]] ??= x.r.ref ? 'Via ' + x.r.ref : 'Alternativa'; }); return o;
  }
  function scegli(l, ora = 15) {
    const v = []; for (const x of [...l].sort((a, b) => punti(a, ora) - punti(b, ora))) if (!v.some((y) => uguali(x, y))) v.push(x); const min = (l, f) => l.reduce((a, b) => f(b) < f(a) ? b : a), o = {};
    const alte = v.filter((x) => x.q > .6); if (alte.length) o.a = min(alte, (x) => x.r.secondi); const no = v.filter((x) => x.q < .01 && !x.ped && x.no); if (no.length) o.n = min(no, (x) => x.r.secondi);
    o.c = min(v, (x) => punti(x, ora)); if (!o.a) return senzaAutostrada(v, o.c, ora); const miste = v.filter((x) => x !== o.a && x !== o.n && x !== o.c && (x.q > .05 || x.r.autostrada)); if (miste.length) o.b = min(miste, (x) => punti(x, ora));
    // se il consigliato è già uno degli altri, il quarto posto va alla migliore fra le strade rimaste
    o.nomi = {}; const presi = new Set([o.a, o.b, o.c, o.n]), altre = v.filter((x) => !presi.has(x)); if ([...presi].filter(Boolean).length < 4 && altre.length) { o.d = min(altre, (x) => punti(x, ora)); o.nomi.d = !o.d.ped && o.d.r.autostrada ? 'Senza pedaggio' : 'Alternativa'; } return o;
  }
  const el = (h) => { const t = document.createElement('template'); t.innerHTML = h.trim(); return t.content.firstChild; };
  function voci(o) { // chi coincide con il consigliato diventa un riquadro solo
    const veloce = Math.min(...['c', 'a', 'b', 'n', 'd'].filter((k) => o[k]).map((k) => o[k].r.secondi)), l = []; for (const k of ['c', 'a', 'b', 'd', 'n']) if (o[k] && !(k !== 'c' && o[k] === o.c)) { const pari = k === 'c' ? ['a', 'b', 'n'].find((j) => o[j] === o.c) : null, doppio = o.libero ? k === 'c' && o.nomi.c : pari && D[pari][0], x = o[k], più = Math.round((x.r.secondi - veloce) / 60); l.push({ k, x, col: D[k][1], nome: k !== 'c' && o.nomi?.[k] || D[k][0], doppio, diff: più < 2 ? 'il più veloce' : '+' + tempo(più * 60) }); } return l;
  }
  const criticita = (x) => [x.r.ritardo > 60 ? `traffico +${Math.round(x.r.ritardo / 60)} min` : 'scorrevole', x.curve > 3 ? `${x.curve} curve strette` : 'poche curve'];
  function spiega(o, l, s) {
    const c = s.x, alt = l.filter((y) => y !== s).map((y) => y.x).reduce((a, b) => b.r.secondi < a.r.secondi ? b : a), dt = Math.round((c.r.secondi - alt.r.secondi) / 60), de = alt.e - c.e;
    const perche = s.k !== 'c' ? '' : dt > 0 && de > 0 ? `Perché: ${tempo(dt * 60)} in più, ma spendi ${soldi(de)} in meno.` : dt < 0 && de < 0 ? `Perché: arrivi ${tempo(-dt * 60)} prima con ${soldi(-de)} in più.` : dt <= 0 ? 'Perché: è il più veloce e costa meno degli altri.' : 'Perché: fra tempo, spesa e curve è il compromesso migliore.';
    return `<div class="spiega4"><b>${c.ped ? `Pedaggio circa ${soldi(c.ped)}` : 'Senza pedaggio'}</b>, diesel circa ${c.l.toLocaleString('it-IT', { maximumFractionDigits: 1 })} litri<br><span class="m">${c.q > .01 ? Math.round(c.q * 100) + '% autostrada' : c.r.via ? 'per la ' + c.r.via : 'niente autostrada'}, ${criticita(c).join(', ')}</span>${perche ? `<br>${perche}` : ''}</div>`;
  }
  const X = '<svg viewBox="0 0 20 20"><path d="M4 4l12 12M16 4L4 16"/></svg>';
  window.N26 = { scegli, voci, D, tempo, soldi, km, quota,
    pannello(meta, o, forma) {
      const l = voci(o), s = l[0], f = document.querySelector('#itinerari'), testa = f.querySelector('.testa'), tre = f.querySelector('.tre'), gett = f.querySelector('.gettoni'); testa.querySelector('h2').textContent = meta;
      const nomeDi = (v) => v.doppio ? `${v.nome}` : v.nome, sotto = (v) => v.doppio ? `${km(v.x.r.metri)}, ${v.doppio.toLowerCase()}` : `${km(v.x.r.metri)}, ${v.diff}`;
      const lista = forma === 'elenco' ? l.map((v) => `<button class="riga4" type="button" aria-pressed="${v === s}" style="--c:${v.col}"><span><span class="n"><i></i>${nomeDi(v)}</span><small>${v.x.ped ? 'pedaggio circa ' + soldi(v.x.ped) : 'senza pedaggio'}, ${v.x.q > .01 ? Math.round(v.x.q * 100) + '% autostrada' : 'niente autostrada'}</small><small>${v.diff}, ${criticita(v.x)[1]}</small></span><span class="d"><b>${tempo(v.x.r.secondi)}</b><small style="font-weight:500;color:var(--mut)">${km(v.x.r.metri)}</small><small>${soldi(v.x.e)}</small></span></button>`).join('')
        : `<div class="strade">${l.map((v) => `<button class="strada" type="button" aria-pressed="${v === s}" style="--c:${v.col}"><span class="n"><i></i>${nomeDi(v)}</span><b>${tempo(v.x.r.secondi)}</b><small class="p">${soldi(v.x.e)}</small><small>${sotto(v)}</small></button>`).join('')}</div>${spiega(o, l, s)}`;
      const senza = '';
      f.replaceChildren(testa, tre, el(`<div>${lista}${senza}</div>`), el('<div class="sotto4"><button type="button" class="link">Confronta tutti i numeri</button></div>'), el('<div class="riga" style="margin-top:-8px"><button type="button" class="grande">Parti</button><button type="button" class="grande">Simula</button></div>'), gett, el('<p class="nota">Costo stimato per la Fiat Tipo. Tempi con il traffico di adesso, dati TomTom.</p>')); f.hidden = false; f.scrollTop = 0; return l; },
    linee(o) {
      const l = voci(o).reverse(), M = window.mappa, vai = () => { for (const k of ['percorso', 'alternative']) M.getSource(k)?.setData({ type: 'FeatureCollection', features: [] }); };
      vai(); const prima = M.getStyle().layers.find((x) => x.type === 'symbol' && x.id.includes('place'))?.id;
      l.forEach((v, i) => { const id = 'q4' + v.k, su = i === l.length - 1; M.addSource(id, { type: 'geojson', data: { type: 'Feature', properties: {}, geometry: { type: 'LineString', coordinates: v.x.r.pts } } }); for (const [t, c, w] of [['b', '#fff', su ? 11 : 8], ['l', v.col, su ? 7 : 4.5]]) M.addLayer({ id: id + t, type: 'line', source: id, layout: { 'line-join': 'round', 'line-cap': 'round' }, paint: { 'line-color': c, 'line-width': w } }, prima); });
      let q = [1e9, 1e9, -1e9, -1e9]; for (const v of l) for (const p of v.x.r.pts) q = [Math.min(q[0], p[0]), Math.min(q[1], p[1]), Math.max(q[2], p[0]), Math.max(q[3], p[1])];
      M.fitBounds([[q[0], q[1]], [q[2], q[3]]], { pitch: 0, bearing: 0, duration: 0, padding: { top: 128, left: 26, right: 26, bottom: document.querySelector('#itinerari').offsetHeight + 16 } }); },
    etichette(o) { // l'etichetta sta dove quella strada è più lontana dalle altre
      const l = voci(o), M = window.mappa, posti = []; for (const v of l) { let m = [-1, null]; const altri = l.filter((y) => y !== v).map((y) => y.x.r.pts.filter((_, i) => i % 12 === 0).map((p) => M.project(p))); v.x.r.pts.forEach((p, i) => { if (i % 12) return; const q = M.project(p); if (q.x < 55 || q.x > innerWidth - 55 || q.y < 112 || (q.x > innerWidth - 150 && q.y < 250)) return; const d = Math.min(...altri.map((a) => Math.min(...a.map((z) => Math.hypot(z.x - q.x, z.y - q.y)))), ...posti.map((z) => Math.hypot((z.x - q.x) * .6, (z.y - q.y) * 1.6))); if (d > m[0]) m = [d, q]; }); if (!m[1]) continue; posti.push(m[1]); const e = el(`<div class="fumo" style="--c:${v.col};left:${m[1].x}px;top:${m[1].y - 6}px">${tempo(v.x.r.secondi)}</div>`); document.querySelector('#mappa').append(e); } },
    confronto(o) {
      const l = voci(o), r = (t, f, top) => `<tr class="${top ? 'top' : ''}"><td>${t}</td>${l.map((v) => `<td>${f(v)}</td>`).join('')}</tr>`, d = document.querySelector('dialog');
      d.innerHTML = `<div class="testa" style="display:flex;justify-content:space-between;align-items:center"><h2 style="margin:0">Confronto</h2><button type="button" aria-label="Chiudi" class="x4" style="width:44px;height:44px;border:0;border-radius:12px;background:var(--cam);display:grid;place-items:center">${X.replace('<svg', '<svg width="22" height="22" fill="none" stroke="currentColor" stroke-width="2.5" stroke-linecap="round"')}</button></div>
      <table class="tab4"><thead><tr><th></th>${l.map((v) => `<th style="--c:${v.col}"><i></i>${v.nome.replace('Consigliato', 'Consi&shy;gliato').replace('Autostrada', 'Auto&shy;strada').replace('Bilanciato', 'Bilan&shy;ciato')}</th>`).join('')}</tr></thead><tbody>
      ${r('Tempo', (v) => tempo(v.x.r.secondi))}${r('In più', (v) => v.diff === 'il più veloce' ? '0' : v.diff.slice(1))}${r('Strada', (v) => km(v.x.r.metri))}${r('Autostrada', (v) => Math.round(v.x.q * 100) + '%')}${r('Pedaggio', (v) => soldi(v.x.ped))}${r('Diesel', (v) => soldi(v.x.e - v.x.ped))}${r('Spesa', (v) => soldi(v.x.e), 1)}${r('Traffico', (v) => v.x.r.ritardo > 60 ? '+' + Math.round(v.x.r.ritardo / 60) + ' min' : 'libero')}${r('Curve strette', (v) => v.x.curve)}</tbody></table>
      <h3>Per te conta di più</h3><div class="tre"><button type="button" aria-pressed="false">Il tempo</button><button type="button" aria-pressed="true">Equilibrio</button><button type="button" aria-pressed="false">La spesa</button></div><p class="nota">Da qui dipende quale strada ti consiglio. Con Equilibrio un’ora in meno vale 15 €.</p><p class="nota">Pedaggi, diesel e curve sono stime.</p>`; d.showModal(); }
  };
})();
