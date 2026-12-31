// Il veicolo 3D, disegnato nella stessa scena della mappa.
import * as THREE from 'three';
import { GLTFLoader } from 'three/addons/loaders/GLTFLoader.js';
const LUNGO = { citycar: 3.7, crossover: 4.1, utilitaria: 4.06, suv: 4.8, piccola4x4: 4.15, compatta: 4.35, moto: 2.1, piedi: 1.1 };
function ambiente(r) { // cielo chiaro sopra e terreno sotto, per i riflessi della carrozzeria
  const s = new THREE.Scene(), g = new THREE.SphereGeometry(10, 32, 16), c = []; for (let i = 0; i < g.attributes.position.count; i++) { const y = g.attributes.position.getY(i) / 10, a = new THREE.Color('#8d8a80').lerp(new THREE.Color('#ffffff'), THREE.MathUtils.smoothstep(y, -.15, .12)).lerp(new THREE.Color('#9cc3e6'), THREE.MathUtils.smoothstep(y, .15, .9)); c.push(a.r, a.g, a.b); }
  g.setAttribute('color', new THREE.Float32BufferAttribute(c, 3)); s.add(new THREE.Mesh(g, new THREE.MeshBasicMaterial({ vertexColors: true, side: THREE.BackSide }))); const p = new THREE.PMREMGenerator(r), t = p.fromScene(s, .04).texture; p.dispose(); return t;
}
/** Toglie dalla scheda grafica forme, colori e immagini di un modello. */
export function svuota(g) { g.traverse((o) => { o.geometry?.dispose(); for (const m of [o.material ?? []].flat()) { for (const x of Object.values(m)) if (x?.isTexture) x.dispose(); m.dispose(); } }); }
export class Mezzo {
  constructor() { this.id = 'mezzo'; this.type = 'custom'; this.renderingMode = '3d'; this.pos = null; this.dir = 0; this.px = 74; this.scene = new THREE.Scene(); this.cam = new THREE.Camera(); this.sun = new THREE.DirectionalLight('#fff', 1.9); this.sun.position.set(-4, 8, 5); this.scene.add(this.sun, new THREE.HemisphereLight('#fff', '#9a978c', .5)); this.gruppo = new THREE.Group(); this.scene.add(this.gruppo); this.loader = new GLTFLoader(); this.cache = {}; }
  // un solo disegnatore finché la grafica è la stessa: rifarlo a ogni cambio di aspetto della mappa lascerebbe in memoria una copia del veicolo ogni volta
  onAdd(map, gl) { this.map = map; if (!this.sente) { this.sente = true; map.getCanvas().addEventListener('webglcontextlost', () => this.libera()); } if (gl.isContextLost()) { this.libera(); return; } if (this.r) return; this.r = new THREE.WebGLRenderer({ canvas: map.getCanvas(), context: gl, antialias: true }); this.r.autoClear = false; this.r.toneMapping = THREE.ACESFilmicToneMapping; this.scene.environment = ambiente(this.r); this.scene.environmentIntensity = .9; }
  /** La grafica si è persa: si butta quello che c'era sulla scheda, i modelli restano e si ricaricano con il disegnatore nuovo. */
  libera() { if (!this.r) return; for (const x of Object.values(this.cache)) svuota(x.scene); this.scene.environment?.dispose(); this.scene.environment = null; this.r.dispose(); this.r = null; }
  async carica(tipo, colore) {
    this.tipo = tipo; this.colore = colore;
    const g = (this.cache[tipo] ??= await this.loader.loadAsync(`assets/modelli/${tipo}.glb`)).scene; if (this.tipo !== tipo) return;
    if (this.m) this.gruppo.remove(this.m); this.m = g; this.gruppo.add(g); for (const k of Object.keys(this.cache)) if (k !== tipo) { svuota(this.cache[k].scene); delete this.cache[k]; }
    g.traverse((o) => { if (!o.isMesh) return; if (o.material.name === 'vernice') o.material.color.set(colore); o.renderOrder = o.material.name === 'ombra' ? 0 : o.material.transparent ? 2 : 1; });
    this.map?.triggerRepaint();
  }
  notte(n) { this.scene.environmentIntensity = n ? .45 : .9; this.sun.intensity = n ? .7 : 1.9; }
  render(gl, a) {
    if (!this.r || !this.pos || !this.m || this.nascosto) return;
    const mpp = 40075016.7 * Math.cos(this.pos[1] * Math.PI / 180) / (512 * 2 ** this.map.getZoom()), L = LUNGO[this.tipo], s = Math.max(1, this.px * (this.tipo === 'piedi' ? .5 : this.tipo === 'moto' ? .72 : 1) * mpp / L);
    const m = new THREE.Matrix4().fromArray(this.map.transform.getMatrixForModel(this.pos, .15)), rot = new THREE.Matrix4().makeRotationY(-this.dir * Math.PI / 180).scale(new THREE.Vector3(s, s, s));
    const P = new THREE.Matrix4().fromArray(a.defaultProjectionData.mainMatrix).multiply(m).multiply(rot);
    // punto di vista reale nello spazio del veicolo: serve a riflessi e luci
    const c = new THREE.Vector4(0, 0, 1, 0).applyMatrix4(P.clone().invert()), e = new THREE.Vector3(c.x / c.w, c.y / c.w, c.z / c.w);
    this.cam.matrixAutoUpdate = false; this.cam.matrixWorld.makeTranslation(e.x, e.y, e.z); this.cam.matrixWorldInverse.makeTranslation(-e.x, -e.y, -e.z); this.cam.matrixWorldAutoUpdate = false;
    this.cam.projectionMatrix = P.multiply(this.cam.matrixWorld); this.cam.projectionMatrixInverse = this.cam.projectionMatrix.clone().invert();
    this.r.resetState(); this.r.clearDepth(); this.r.render(this.scene, this.cam); this.r.resetState();
  }
}
export { LUNGO, THREE, GLTFLoader, ambiente };
