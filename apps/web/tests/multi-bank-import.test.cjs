const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const testSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/,
  '\nglobalThis.testApi={isFullBankBackup,buildQuestionBanksExportPayloadV598,multiBankEntriesV1120,multiBankDisplayNameV1120,multiBankGroupNameV1120,splitMultiBankRowsV1120,multiBankPlan,normalizeQuestion,state};\n})();');
assert.notEqual(testSource, source);
const context = {
  localStorage: { getItem: () => null }, sessionStorage: { getItem: () => null },
  document: { getElementById: () => ({}), querySelector: () => null, querySelectorAll: () => [] },
  window: {}, console, URL, Blob, TextDecoder, btoa, setTimeout, clearTimeout, Event,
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
