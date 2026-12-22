const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const testSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/,
  `
globalThis.testApi={isFullBankBackup,buildQuestionBanksExportPayloadV598,multiBankEntriesV1120,
  multiBankDisplayNameV1120,multiBankGroupNameV1120,splitMultiBankRowsV1120,multiBankPlan,normalizeQuestion,state,
  parseImport,confirmImport,startAiPreviewTaskV991,retryPreviewItems,
  switchMode(mode){aiPreviewPanelModeV991=mode},
  visible(){return importCache.map(q=>q.question)},
  hasRetry(){return !!previewRetry},
  suggestions(){return Array.from(aiAnalysisSuggestionsV991.keys())}
};
showNotice=toast=renderAll=()=>{};
})();`);
assert.notEqual(testSource, source);
const fields=new Map();
function field(selector){
  if(!fields.has(selector))fields.set(selector,{
    dataset:{},style:{},value:'',classList:{add(){},remove(){},contains(){return false},toggle(){}},
    setAttribute(){},removeAttribute(){},closest(){return null},insertAdjacentHTML(){},scrollIntoView(){}
  });
  return fields.get(selector);
}
const context = {
  localStorage: { getItem: () => null, setItem(){} }, sessionStorage: { getItem: () => null },
  document: { getElementById: () => ({}), querySelector: field, querySelectorAll: () => [] },
  window: {}, AbortController,Response,console, URL, Blob, TextDecoder, btoa, setTimeout, clearTimeout, Event,
  crypto: require('node:crypto').webcrypto,
  location: { origin: 'https://reiqr.github.io', href: 'https://reiqr.github.io/shiroha-quiz' },
  fetch: () => Promise.reject(new Error('unused')),
};
vm.createContext(context);
vm.runInContext(testSource, context, { filename: 'app.js' });
const api = context.testApi;

const bankA = { name: '线性代数', questions: [{ type: 'blank', question: 'A1', answer: ['1'] }] };
const bankB = { name: '大学物理CⅠ', groupName: '期末', questions: [{ type: 'single', question: 'B1', options: [{ key: 'A', text: 'x' }], answer: ['A'] }] };

const exported=api.buildQuestionBanksExportPayloadV598([bankA,bankB]);
assert.equal(exported.exportType,'question_banks');
assert.equal(api.isFullBankBackup(exported),false);
assert.equal(api.isFullBankBackup({kind:'shiroha_quiz_selected_banks',banks:[bankA,bankB],wrongBook:[]}),false);
assert.equal(api.isFullBankBackup({kind:'shiroha_quiz_full_backup',banks:[bankA]}),true);
assert.equal(api.isFullBankBackup({kind:'shiroha_quiz_web_full_backup',banks:[bankA,bankB]}),true);
// A plain question array must not be mistaken for a bank collection.
assert.equal(api.multiBankEntriesV1120([{ type: 'single', question: 'q', options: [], answer: [] }]), null);
assert.equal(api.multiBankEntriesV1120({ questions: [{}] }), null);
assert.equal(api.multiBankEntriesV1120({ name: 'x' }), null);
// Objects with a banks array and arrays of bank objects are collections.
assert.equal(api.multiBankEntriesV1120({ banks: [bankA, bankB] }).length, 2);
assert.equal(api.multiBankEntriesV1120([bankA, bankB]).length, 2);
// Mixed arrays (questions + banks) are rejected and fall back to plain JSON parsing.
assert.equal(api.multiBankEntriesV1120([bankA, { type: 'single', question: 'q' }]), null);

assert.equal(api.multiBankDisplayNameV1120({ name: ' 复变函数 ' }, 0), '复变函数');
assert.equal(api.multiBankDisplayNameV1120({ title: 'T' }, 2), 'T');
assert.equal(api.multiBankDisplayNameV1120({}, 1), '题库2');
assert.equal(api.multiBankGroupNameV1120({}), '');
assert.equal(api.multiBankGroupNameV1120({ groupName: '期末' }), '期末');

const meta={banks:[{name:'数学',selected:true},{name:'英语',selected:true}],owner:new Map([['a',0],['b',1]])};
const rows=['b','a'].map(id=>api.normalizeQuestion({id,type:'blank',question:id,number:1,importChapterTitle:'第一章'}));
rows[1]=api.normalizeQuestion({...rows[1],question:'已编辑'});
let plan=api.multiBankPlan(meta,rows);
assert.equal(plan.groups[0].questions[0].question,'已编辑');
assert.equal(plan.groups[1].questions[0].question,'b');
assert.throws(()=>api.multiBankPlan(meta,rows.slice(1)),/英语/);
assert.throws(()=>api.multiBankPlan(meta,[rows[1],rows[1]]),/重复/);
assert.throws(()=>api.multiBankPlan(meta,[{id:'unknown'}]),/归属/);
meta.group='';api.state.banks.push({name:'数学'});
assert.equal(api.multiBankPlan(meta,rows).conflicts[0],'数学');
meta.banks.push({name:'空库',selected:true});
assert.equal(api.multiBankPlan(meta,rows).groups.length,2);
meta.merge=true;meta.target='合并';
plan=api.multiBankPlan(meta,rows);
assert.equal(plan.total,2);
assert.equal(plan.duplicates[0],'第一章');
meta.banks[1].selected=false;
assert.equal(api.multiBankPlan(meta,rows).total,1);
meta.owner.delete('b');
assert.equal(api.multiBankPlan(meta,rows.slice(1)).total,1);
console.log('Multi-bank detection, identity, deletion, selection and merge passed');

// Inspect outgoing JSON including an intentionally late response that ignores abort.
(async()=>{
  const received=[];
  let behavior='ok',finish;
  context.fetch=async(_,options)=>{
    const payload=JSON.parse(JSON.parse(options.body).messages[1].content);
    const rows=payload.questions;
    received.push(rows.map(q=>q.question));
    if(behavior==='delay')await new Promise(resolve=>{finish=resolve});
    const results=(behavior==='partial'?rows.slice(0,1):rows).map(q=>({id:q.id,analysis:'模拟解析'}));
    return new Response(JSON.stringify({choices:[{message:{content:JSON.stringify({results})}}]}));
  };
  api.state.banks=[];
  api.state.settings.aiImportV99={provider:'ollama',endpoint:'http://127.0.0.1:11434/v1/chat/completions',model:'local'};
  field('#import-mode').value='json';
  const q=question=>({question,number:'1',id:'duplicate',type:'blank',answer:['2']});
  field('#import-text').value=JSON.stringify({banks:[
    {name:'数学',questions:[q('数学一'),q('数学二')]},{name:'英语',questions:[q('英语一')]}
  ]});
  api.parseImport();
  const pick=(i,checked)=>field('#multi-bank-preview').oninput({target:{dataset:{bankPick:String(i)},checked}});
  const send=async(mode,how='ok',size=10)=>{
    api.switchMode(mode);
    behavior=how;
    field('#ai-preview-scope-v991').value='all';
    field('#ai-preview-batch-v991').value=String(size);
    await api.startAiPreviewTaskV991();
  };
  pick(1,false);
  const math=['数学一','数学二'];
  assert.deepEqual(Array.from(api.visible()),math);
  await send('review');
  await send('analysis','partial');
  assert(api.hasRetry());
  behavior='ok';
  await api.retryPreviewItems();
  assert.deepEqual(received,[math,math,['数学二']]);
  await send('analysis','partial');
  pick(0,false);
  assert.equal(api.visible().length,0);
  assert(!api.hasRetry());
  await api.retryPreviewItems();
  await send('review');
  await api.confirmImport();
  assert.equal(received.length,4);
  assert.equal(api.state.banks.length,0);
  pick(1,true);
  assert.deepEqual(Array.from(api.visible()),['英语一']);
  const before=Array.from(api.suggestions());
  const pending=send('analysis','delay',1);
  pick(0,true);
  finish();
  await pending;
  assert.deepEqual(Array.from(api.suggestions()),before);
  assert.equal(received.length,5);
  assert(!api.hasRetry());
  pick(0,false);
  await send('analysis');
  assert.deepEqual(received.at(-1),['英语一']);
  const saving=api.confirmImport();
  pick(1,false);
  await saving;
  assert.equal(api.state.banks.length,0);
  pick(1,true);
  await api.confirmImport();
  assert.deepEqual(Array.from(api.state.banks,b=>b.name),['英语']);
  console.log('Selected bank payloads, partial retry, late response and save race passed');
})().catch(error=>{console.error(error);process.exitCode=1});
