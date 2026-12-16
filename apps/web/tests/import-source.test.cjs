const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

// Keep real file reading, parsing, invalidation and commit logic. Replace only browser UI and storage.
const source = fs.readFileSync(path.join(__dirname,'..','app.js'),'utf8');
const nodes = new Map();
function field(selector) {
  if (!nodes.has(selector)) nodes.set(selector, {
    value:'', dataset:{}, addEventListener(type, callback){ this[type]=callback; },
    setAttribute(){}, removeAttribute(){}
  });
  return nodes.get(selector);
}
const context = {
  console, window:{}, document:{querySelector:field,querySelectorAll:()=>[]},
  localStorage:{getItem:()=>null,setItem:()=>{}}, crypto:require('node:crypto').webcrypto, TextDecoder, Blob, URL, btoa,
  setTimeout,clearTimeout
};
const apiSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/, [
  'state.banks=[];',
  'toast=showNotice=renderAll=syncAiImportActionV99=closeAiPreviewPanelV991=closeAiImportPanelV99=()=>{};',
  'setOcrImportSource=resetOcrImportState=setOcrStatus=syncImportAppendUiV59=()=>{};',
  'renderImportPreview=arr=>{globalThis.preview=arr};',
  'bindImportSources();',
  'globalThis.api={state,readImportFile,readDualFile,parseImport,parseDualImport,confirmImport,',
  ' loadDualSample,applyOcrTextToImport,cache:()=>importCache,',
  ' useOcr(text){currentOcrText=()=>text;applyOcrTextToImport()}};',
  '})();'
].join('\n'));
vm.runInNewContext(apiSource, context);
const api=context.api;
const json = name => JSON.stringify([{question:name,type:'single',answer:['A'],
  options:[{key:'A',text:'one'},{key:'B',text:'two'}]}]);
const read = (name,text=async()=>json(name)) => api.readImportFile({target:{files:[{name:name+'.json',text}]}});
const text=field('#import-text');
const empty=()=>{assert.equal(api.cache().length,0);assert.equal(context.preview.length,0)};

(async()=>{
  await read('A');
  api.parseImport();
  assert.equal(api.cache()[0].question,'A');
  field('#import-bank-name').value='renamed A';
  let finish;
  const slow=read('slow',()=>new Promise(resolve=>{finish=resolve}));
  empty();
  assert.equal(text.value,'');
  await read('B');
  finish(json('slow'));
  await slow;
  assert.equal(text.value,json('B'));
  assert.equal(field('#import-bank-name').value,'B');
  await api.confirmImport();
  assert.equal(api.state.banks.length,0);
  api.parseImport();
  text.value=json('C');
  await api.confirmImport(); // Even a programmatic edit with no input event cannot reuse B.
  empty();
  assert.equal(api.state.banks.length,0);
  api.parseImport();
  const saving=api.confirmImport();
  api.useOcr(json('D'));
  await saving;
  assert.equal(api.state.banks.length,0);
  empty();
  api.parseImport();
  text.input();
  empty();
  api.loadDualSample();
  api.parseDualImport();
  assert(api.cache().length>0);
  field('#dual-answer-text').input();
  empty();
  api.loadDualSample();
  api.parseDualImport();
  await api.readDualFile({target:{files:[{name:'B.txt',text:async()=>'1. B'}]}},'answer');
  empty();
  await read('B');
  api.parseImport();
  field('#import-bank-group-v58').value='group';
  await api.confirmImport();
  await api.confirmImport();
  assert.equal(api.state.banks.length,1);
  assert.equal(api.state.banks[0].questions[0].question,'B');
  assert.equal(api.state.banks[0].groupName,'group');
  assert.equal(field('#import-bank-group-v58').value,'');
  empty();
  console.log('Import source changes, races, dual/OCR and one-shot commit passed');
})().catch(error=>{console.error(error);process.exitCode=1});
