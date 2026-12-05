import test from 'node:test';
import assert from 'node:assert/strict';
import { musicPresentation } from '../domain/music.js';
import { validateNativeSnapshot } from '../adapters/android-home-source.js';
import { createLiveHomeController } from '../application/live-home-controller.js';
const snapshot = {protocolVersion:1,mode:'native',apps:[],connection:{connected:false,validated:false,transport:'Sin red'},metrics:{memoryPercent:30,storagePercent:40,freeStorageGb:2},quietMode:false};
test('music has honest permission, idle, playing and paused states',()=>{
  assert.equal(musicPresentation(undefined).action,'open-spotify');
  assert.equal(musicPresentation({access:false,active:false,playing:false,title:'',artist:''}).needsAccess,true);
  assert.equal(musicPresentation({access:true,active:false,playing:false,title:'',artist:''}).title,'Tu música');
  const music={access:true,active:true,playing:true,title:'Dreams',artist:'Fleetwood Mac'};
  assert.equal(musicPresentation(music).controlLabel,'Pausar Spotify');
  assert.equal(musicPresentation({...music,playing:false}).controlLabel,'Reanudar Spotify');
  assert.equal(musicPresentation(music).title,'Dreams');
});
test('music boundary rejects malformed session metadata and supports v1 snapshots',()=>{
  assert.doesNotThrow(()=>validateNativeSnapshot(snapshot));
  const valid={access:true,active:true,playing:false,title:'Dreams',artist:'Fleetwood Mac'};
  assert.doesNotThrow(()=>validateNativeSnapshot({...snapshot,music:valid}));
  for(const change of [{playing:'yes'},{title:4},{title:'x'.repeat(181)},{access:false,active:true},{active:false,playing:true}]) {
    assert.throws(()=>validateNativeSnapshot({...snapshot,music:{...valid,...change}}));
  }
});
test('music controller emits only narrow Spotify actions',async()=>{
  const commands=[];const controller=createLiveHomeController(snapshot,{command:async action=>commands.push(action)});
  await controller.openSpotify();await controller.toggleSpotify();await controller.openMediaAccess();
  assert.deepEqual(commands,['openSpotify','toggleSpotify','openMediaAccess']);
});
