const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8').replace(/\ninit\(\);\s*\n\}\)\(\);/,
  '\nglobalThis.api={saveCompletedRound,conceptQuestionPayload,normalizeQuestion,parseTextQuestions,parseTableRowsWithHeaderV49,serializeQuestionForCrossExportV53,questionHtml,displayAnswerKeys,choiceMediaOnly,choiceMediaText};\n})();');
const context = { localStorage:{getItem:()=>null}, document:{querySelector:()=>null},window:{}, console, URL, Blob, TextDecoder, btoa, crypto:require('node:crypto').webcrypto,setTimeout,clearTimeout };
vm.runInNewContext(source,context);
const api=context.api;
let warning=false;
context.localStorage.setItem=()=>{throw Object.assign(new Error('storage full'),{name:'QuotaExceededError'})};
context.document.body={append(){}};
context.document.createElement=()=>({querySelectorAll:()=>[{},{}],showModal(){warning=true}});
assert.equal(api.saveCompletedRound(),false);
assert.equal(warning,true);
context.localStorage.setItem=()=>{throw new Error('other error')};
assert.throws(()=>api.saveCompletedRound(),/other error/);
context.localStorage.setItem=()=>{};
assert.equal(api.saveCompletedRound(),true);
const first='data:image/png;base64,AQ==',second='data:image/png;base64,Ag==';
const raw={type:'single',question:'选择正确图形',answer:['B'],options:[{key:'A',images:[first]},{key:'B',images:[{dataUrl:second}]}]};
function check(q){
  assert.deepEqual(Array.from(q.options,o=>o.key),['A','B']);
  assert.ok(q.options[0].text.includes(first),q.options[0].text);
  assert.ok(q.options[1].text.includes(second),q.options[1].text);
  assert.equal(q.answer[0],'B');
  assert.ok(!q.question.includes('data:image/'));
}
const q=api.normalizeQuestion(raw);
check(q);
const photo={...q,question:'题干 '+q.options[0].text,analysis:q.options[1].text};
for(const review of [false,true]){
  const payload=api.conceptQuestionPayload(photo,review);
  assert.ok(!JSON.stringify(payload).includes('base64'));
  assert.ok(payload.question.startsWith('题干'));
  assert.equal(payload.options.length,2);
  assert.equal('answer' in payload,review);
}
assert.equal(api.choiceMediaText({images:[first,first]},''),'![选项图]('+first+')');
const broken=api.normalizeQuestion({...raw,options:[{key:'A',images:['https://example.invalid/a.jpg']},raw.options[1]]});
assert.equal(broken.options[0].key,'A');
assert.equal(broken.options[0].text,'[选项图片无效，请重新添加]');
assert.ok(api.choiceMediaOnly(q.options));
assert.deepEqual(Array.from(api.displayAnswerKeys(q,q.answer,['B','A'])),['A']);
check(api.normalizeQuestion(api.serializeQuestionForCrossExportV53(q)));
const mixed=api.normalizeQuestion({...raw,options:[{...raw.options[0],text:'文字'},raw.options[1]]});
assert.ok(!api.choiceMediaOnly(mixed.options));
check(mixed);
const row=['选择正确图形','','文字','B'];
row.sourceRow=7;
const images=new Map([[7,[{column:2,dataUrl:second},{column:1,dataUrl:first}]]]);
const table=api.parseTableRowsWithHeaderV49([['题干','选项A','选项B','答案'],row],'',images).questions;
check(table[0]);
assert.ok(table[0].options[1].text.includes('文字'));
const doc=api.parseTextQuestions('1. 选择正确图形\nA. ![甲]('+first+')\nB. ![乙]('+second+')\n答案：B');
check(doc[0]);
console.log('Option pictures: JSON, mixed, original key, table columns, Word image tokens and round trip passed');
