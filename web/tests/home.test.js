import test from 'node:test';
import assert from 'node:assert/strict';
import { nextTarget } from '../domain/navigation.js';
import { demoSnapshot, validateSnapshot, HomeDataError } from '../adapters/demo-home-source.js';
import { createHomeController } from '../application/home-controller.js';

const targets = [
  { id: 'a', x: 0, y: 0, width: 100, height: 60 },
  { id: 'b', x: 120, y: 0, width: 100, height: 60 },
  { id: 'c', x: 0, y: 100, width: 100, height: 60 },
  { id: 'd', x: 120, y: 100, width: 100, height: 60 }
];
test('arrows traverse adjacent controls and remain at boundaries', () => {
  assert.equal(nextTarget('a', 'ArrowRight', targets), 'b');
  assert.equal(nextTarget('b', 'ArrowDown', targets), 'd');
  assert.equal(nextTarget('d', 'ArrowLeft', targets), 'c');
  assert.equal(nextTarget('c', 'ArrowUp', targets), 'a');
  for (const [id, direction] of [['a','ArrowLeft'],['a','ArrowUp'],['b','ArrowRight'],['d','ArrowDown']]) assert.equal(nextTarget(id, direction, targets), id);
});
test('rapid repeat reaches edge, never wraps or loses focus', () => {
  let id = 'a'; for (let i = 0; i < 25; i++) id = nextTarget(id, 'ArrowRight', targets);
  assert.equal(id, 'b'); assert.equal(nextTarget(null, 'ArrowDown', []), null);
});
test('direction favors aligned row over a nearby diagonal target', () => {
  assert.equal(nextTarget('a', 'ArrowRight', [...targets,{ id:'diagonal',x:105,y:65,width:20,height:20 }]), 'b');
});
test('source accepts declared demo values and honest missing states', () => {
  assert.equal(validateSnapshot(structuredClone(demoSnapshot)).metrics.value.temperatureCelsius, null);
  const empty = structuredClone(demoSnapshot); empty.continueWatching = []; empty.nowPlaying = { state:'unavailable',reason:'No hay reproducción.' }; empty.weather = { state:'unavailable',reason:'Sin proveedor.' };
  assert.equal(validateSnapshot(empty).continueWatching.length, 0);
});
test('source rejects duplicates, unknown references, and nonfinite/range violations', () => {
  const mutations = [s => s.apps.push(s.apps[0]),s => s.continueWatching[0].appId = 'missing',s => s.continueWatching[0].progress = 2,s => s.metrics.value.cpuPercent = NaN,s => s.weather.value.celsius = Infinity,s => s.nowPlaying.source = 'live',s => s.continueWatching.push(s.continueWatching[0])];
  for (const mutate of mutations) { const snapshot = structuredClone(demoSnapshot); mutate(snapshot); assert.throws(() => validateSnapshot(snapshot), HomeDataError); }
});
test('library drill-in returns focus to the original trigger', () => {
  const controller = createHomeController(demoSnapshot);
  controller.dispatch({type:'open-library'}, 'library-top');
  const state = controller.dispatch({type:'open-app',appId:'netflix'}, 'app-netflix');
  assert.match(state.panel.message, /solo demuestra/);
  assert.equal(controller.dispatch({type:'close-panel'}).restoreId, 'library-top');
  assert.equal(controller.getState().panel, null);
});
test('media actions are previews and invalid commands fail explicitly', () => {
  const controller = createHomeController(demoSnapshot);
  assert.match(controller.dispatch({type:'preview-media',mediaId:'cryin'},'music-play').panel.message,/no se inicia reproducción/);
  assert.throws(() => controller.dispatch({type:'open-app',appId:'missing'}), RangeError);
});
