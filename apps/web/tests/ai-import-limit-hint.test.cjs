const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

// 只替换浏览器 DOM/存储，验证 AI 辅助整理超过单次上限时仍可点击，并显示自动分段提示。
const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const apiSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/, `
globalThis.api={buildAiImportChunksV993,captureAiImportSelectionV992,refreshAiImportPanelV99,getState(){return state}};
})();`);
assert.notEqual(source, apiSource);

function field() {
  const classes = new Set();
  return {
    value: '', textContent: '', className: '', checked: false, disabled: false,
    style: {}, dataset: {},
    classList: {
      toggle(name, force) { force ? classes.add(name) : classes.delete(name); },
      contains(name) { return classes.has(name); },
      add(name) { classes.add(name); },
      remove(name) { classes.delete(name); }
    },
    addEventListener() {}, setAttribute() {}, removeAttribute() {}
  };
}

const selectors = [
  '#import-text', '#ai-import-scope-all-v992', '#ai-import-scope-selection-v992',
  '#ai-import-selection-size-v992', '#ai-import-provider-v99', '#ai-import-model-v99',
  '#ai-import-size-v99', '#ai-import-preview-count-v99', '#ai-import-badge-v99',
  '#ai-import-privacy-v99', '#ai-import-start-btn-v99', '#ai-import-settings-btn-v99',
  '#ai-import-range-hint-v992', '#ai-import-limit-hint-v992'
];
const elements = new Map(selectors.map(selector => [selector, field()]));
elements.get('#ai-import-scope-all-v992').checked = true;
const context = {
  console, window: {}, URL, crypto: require('node:crypto').webcrypto,
  document: {
    querySelector: selector => elements.get(selector) || null,
    querySelectorAll: () => []
  },
  localStorage: { getItem: () => null, setItem() {} },
  sessionStorage: { getItem: () => null, setItem() {} }
};
vm.createContext(context);
vm.runInContext(apiSource, context);
const api = context.api;
const el = selector => elements.get(selector);

function configure(model) {
  api.getState().settings = {
    aiImportV99: {
      provider: 'ollama',
      endpoint: 'http://127.0.0.1:11434/v1/chat/completions',
      model
    }
  };
}

configure('qwen3:8b');
const text = el('#import-text');
const hint = el('#ai-import-limit-hint-v992');
const start = el('#ai-import-start-btn-v99');

// 未超限：提示隐藏，按钮可用
text.value = 'a'.repeat(100);
api.refreshAiImportPanelV99();
assert.equal(hint.classList.contains('ai-hidden-v99'), true);
assert.equal(hint.textContent, '');
assert.equal(start.disabled, false);

// 超限：提示显示实际字数、上限与自动分段说明，按钮仍可点击
text.value = 'a'.repeat(86000);
api.refreshAiImportPanelV99();
assert.equal(hint.classList.contains('ai-hidden-v99'), false);
assert.match(hint.textContent, /86,000 字/);
assert.match(hint.textContent, /50,000 字限制/);
assert.match(hint.textContent, /全部原始文本/);
assert.match(hint.textContent, /自动/);
assert.match(hint.textContent, /分成约 \d+ 段/);
assert.match(hint.textContent, /合并结果/);
assert.equal(start.disabled, false);

// 恰好等于上限：不超限，提示隐藏
text.value = 'a'.repeat(50000);
api.refreshAiImportPanelV99();
assert.equal(hint.classList.contains('ai-hidden-v99'), true);
assert.equal(start.disabled, false);

for(const length of [49999,50000,50001,100000,150000,300000]){
  const sample=('1. '+('材料。'.repeat(330))+'\n').repeat(310).slice(0,length);
  for(const selection of [true,false]){
    text.value=selection?'前'+sample+'后':sample;
    text.selectionStart=1;text.selectionEnd=length+1;
    api.captureAiImportSelectionV992();
    el('#ai-import-scope-selection-v992').checked=selection;
    el('#ai-import-scope-all-v992').checked=!selection;
    api.refreshAiImportPanelV99();
    assert.equal(start.textContent,length>50000?'开始分段整理':'开始整理');
    if(length>50000){
      assert(hint.textContent.includes(selection?'当前选中文本':'全部原始文本'));
      assert(hint.textContent.includes(length.toLocaleString('zh-CN')));
    }
  }
  if(length>50000){
    const chunks=api.buildAiImportChunksV993(sample);
    assert.equal(chunks.map(c=>c.sourceText).join(''),sample);
    assert(chunks.every(c=>c.sourceText.length<=45000));
  }
}
// 未配置模型：按钮隐藏，提示也不单独出现
configure('');
text.value = 'a'.repeat(86000);
api.refreshAiImportPanelV99();
assert.equal(start.classList.contains('ai-hidden-v99'), true);
assert.equal(start.disabled, false);
assert.equal(hint.classList.contains('ai-hidden-v99'), true);

console.log('ai import limit hint tests passed');
