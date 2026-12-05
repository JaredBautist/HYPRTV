import test from 'node:test';
import assert from 'node:assert/strict';
import { selectedFavorites, updateFavoriteSelection } from '../domain/favorites.js';
import { weatherPresentation } from '../domain/weather.js';
import { musicPresentation } from '../domain/music.js';
import { validateNativeSnapshot } from '../adapters/android-home-source.js';
const apps=Array.from({length:6},(_,i)=>({id:`app.test${i}`,name:`App ${i}`,iconUrl:`https://hyprtv.local/apps/app.test${i}/icon.png`,bannerUrl:`https://hyprtv.local/apps/app.test${i}/banner.png`}));
const base={protocolVersion:1,mode:'native',apps,connection:{connected:true,validated:true,transport:'Wi-Fi'},metrics:{memoryPercent:40,storagePercent:50,freeStorageGb:2},quietMode:false};
test('favorite defaults, explicit empty, stale package filtering and ordered additions',()=>{
  assert.equal(selectedFavorites(base).length,4);
  assert.deepEqual(selectedFavorites({...base,favorites:[]}),[]);
  assert.deepEqual(selectedFavorites({...base,favorites:['app.test4','missing','app.test1']}).map(a=>a.id),['app.test4','app.test1']);
  assert.deepEqual(updateFavoriteSelection(['app.test4','app.test1'],'app.test5',true),['app.test4','app.test1','app.test5']);
  assert.deepEqual(updateFavoriteSelection(['app.test4','app.test1'],'app.test4',false),['app.test1']);
});
test('weather maps actual conditions and distinguishes cache/loading/offline',()=>{
  assert.match(weatherPresentation().description,/Cargando/);
  assert.equal(weatherPresentation({state:'ready',city:'Bogotá',temperatureCelsius:28.6,code:2,isDay:true,observedAt:100}).temperature,'29°');
  assert.equal(weatherPresentation({state:'ready',city:'Bogotá',temperatureCelsius:25,code:0,isDay:false,observedAt:100}).icon,'moon');
  assert.match(weatherPresentation({state:'stale',city:'Bogotá',temperatureCelsius:25,code:61,isDay:false,observedAt:100}).description,/guardado/);
  assert.equal(weatherPresentation({state:'unavailable',city:'Bogotá'}).temperature,'—');
});
test('Spotify skip buttons follow session capabilities and playback flags',()=>{
  assert.equal(musicPresentation({access:true,active:true,playing:true,canNext:true,canPrevious:false}).canNext,true);
  assert.equal(musicPresentation({access:false,active:false,playing:false,canNext:true}).canNext,false);
});
test('native boundary rejects unavailable favorites and invalid weather/capabilities',()=>{
  const weather={state:'ready',city:'Bogotá',temperatureCelsius:29,code:2,isDay:true,observedAt:1793200000,source:'Open-Meteo'};
  assert.doesNotThrow(()=>validateNativeSnapshot({...base,weather,favorites:['app.test4']}));
  for(const patch of [{favorites:['missing']},{favorites:['app.test1','app.test1']},{weather:{...weather,temperatureCelsius:NaN}},{weather:{...weather,state:'unknown'}},{weather:{...weather,code:999}},{music:{access:true,active:true,playing:true,title:'Song',artist:'Artist',canNext:'yes'}}]) {
    assert.throws(()=>validateNativeSnapshot({...base,...patch}));
  }
});
