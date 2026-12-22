const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8')
  .replace(/\ninit\(\);\s*\n\}\)\(\);/, `
globalThis.api={state,promptText,savePromptSettings,askPreferences,buildAiMessagesV99,
  buildAiAnalysisMessagesV991,buildAiReviewMessagesV991};
})();`);
const storage = new Map();
let full = false;
function load() {
  const context = {
    localStorage: {getItem:key=>storage.get(key), setItem(key,value){
      if (full) throw Error('disk full');
      storage.set(key,value);
    }},
    document:{querySelector:()=>null},window:{},console,URL,Blob,TextDecoder,btoa,
    crypto:require('node:crypto').webcrypto,setTimeout,clearTimeout
  };
  vm.runInNewContext(source, context);
  return context.api;
}
let api = load();
const initial = api.promptText('ask');
api.state.settings.aiInstructions={ask:'旧问答',analysis:'旧批量',import:'旧导入',single:'旧单题'};
api.state.settings.promptTemplates={batch:'远端批量',review:'远端核对'};
assert.equal(api.promptText('batch'),'远端批量');
assert.equal(api.promptText('ask'),'旧问答');
assert.equal(api.promptText('organize'),'旧导入');
assert.equal(api.promptText('review'),'远端核对');
api.savePromptSettings('batch',api.promptText('batch'));
api.savePromptSettings('ask',initial,{style:'默认',instruction:''});
api=load();
assert.equal(api.promptText('ask'),initial);
assert.equal(api.promptText('single'),'旧单题');
assert.equal(api.promptText('organize'),'旧导入');
assert.equal(api.state.settings.aiInstructions.analysis,undefined);
assert.throws(()=>api.savePromptSettings('ask','有效',{style:'默认',instruction:'长'.repeat(501)}));
api.savePromptSettings('ask','用实例说明',{style:'详细',instruction:'先讲术语'});
api.savePromptSettings('batch','逐题解释');
api = load();
assert.equal(api.askPreferences().instruction,'先讲术语');
assert.equal(api.promptText('ask'),'用实例说明');
const snapshot = api.promptText('batch');
api.savePromptSettings('batch','简洁');
assert.match(api.buildAiAnalysisMessagesV991([],snapshot)[0].content,/逐题解释/);
assert.match(api.buildAiAnalysisMessagesV991([])[0].content,/简洁/);
assert.doesNotMatch(api.buildAiReviewMessagesV991([])[0].content,/逐题解释|用实例说明/);
api.savePromptSettings('organize','保留原题号');
const messages = api.buildAiMessagesV99('题目原文');
assert.match(messages[0].content,/保留原题号/);
assert.equal(JSON.parse(messages[1].content).sourceText,'题目原文');
assert.throws(()=>api.savePromptSettings('single','字'.repeat(4001)));
full=true;
assert.throws(()=>api.savePromptSettings(null));
assert.equal(api.promptText('ask'),'用实例说明');
full=false;
api.savePromptSettings(null);
assert.equal(load().promptText('ask'),initial);
assert.equal(load().askPreferences().instruction,'');
assert.equal(load().state.settings.aiInstructions,undefined);
assert.equal(load().state.settings.promptTemplates,undefined);
console.log('Prompt persistence, isolation, snapshots and rollback passed');
