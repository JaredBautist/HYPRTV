import test from 'node:test';
import assert from 'node:assert/strict';
import { validateNativeSnapshot, createAndroidSource } from '../adapters/android-home-source.js';
import { createLiveHomeController } from '../application/live-home-controller.js';

const app = {id:'com.netflix.ninja',name:'Netflix',iconUrl:'https://hyprtv.local/apps/com.netflix.ninja/icon.png',bannerUrl:'https://hyprtv.local/apps/com.netflix.ninja/banner.png'};
const snapshot = {protocolVersion:1,mode:'native',apps:[app],connection:{connected:true,validated:true,transport:'Wi-Fi'},metrics:{memoryPercent:42,storagePercent:25,freeStorageGb:3},quietMode:false};
test('native boundary rejects unsafe artwork, duplicated apps and invalid metrics',()=>{
  assert.equal(validateNativeSnapshot(structuredClone(snapshot)).apps[0].name,'Netflix');
  for (const mutate of [s=>s.apps[0].iconUrl='https://evil.test/x.png',s=>s.apps.push(s.apps[0]),s=>s.metrics.memoryPercent=NaN,s=>s.protocolVersion=2,s=>s.apps[0].id='x;sh',s=>s.connection.connected='yes']) {
    const invalid=structuredClone(snapshot);mutate(invalid);assert.throws(()=>validateNativeSnapshot(invalid));
  }
});
test('live controller launches only installed app IDs and preserves launch errors',async()=>{
  const commands=[];
  const controller=createLiveHomeController(snapshot,{command:async(action,args)=>{commands.push({action,...args});}});
  await controller.launch(app.id);assert.deepEqual(commands,[{action:'launchApp',packageName:app.id}]);
  await assert.rejects(controller.launch('missing'));assert.equal(commands.length,1);
  controller.update({...snapshot,apps:[]});await assert.rejects(controller.launch(app.id));
});
test('native adapter correlates responses, reports errors, and ignores unrelated responses',async()=>{
  const events=new EventTarget();const sent=[];
  const source=createAndroidSource({snapshot:()=>JSON.stringify(snapshot),dispatch:request=>sent.push(JSON.parse(request))},events);
  assert.equal((await source.load()).mode,'native');
  const operation=source.command('launchApp',{packageName:app.id});
  const notify=detail=>events.dispatchEvent(new CustomEvent('hypr-native-result',{detail}));
  notify({id:'unrelated',ok:true});notify({id:sent[0].id,ok:true});await operation;
  const failed=source.command('launchApp',{packageName:app.id});
  notify({id:sent[1].id,ok:false,error:{code:'APP_UNAVAILABLE',message:'La aplicación ya no está disponible.'}});
  await assert.rejects(failed,/ya no está disponible/);source.dispose();
});
test('native source rejects a lost bridge without leaving pending commands',async()=>{
  const source=createAndroidSource({snapshot:()=>JSON.stringify(snapshot),dispatch:()=>{throw new Error('bridge unavailable');}},new EventTarget());
  await assert.rejects(source.command('openSettings'),/bridge unavailable/);source.dispose();
});
