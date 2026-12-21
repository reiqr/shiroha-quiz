const assert = require('node:assert/strict');
const fs = require('node:fs');
const vm = require('node:vm');
const path = require('node:path');

// 只替换浏览器 DOM/存储，验证 AI 辅助整理超限时「开始整理」禁用且给出可见提示。
const source = fs.readFileSync(path.join(__dirname, '..', 'app.js'), 'utf8');
const apiSource = source.replace(/\ninit\(\);\s*\n\}\)\(\);/, `
globalThis.api={refreshAiImportPanelV99,getState(){return state}};
})();`);
assert.notEqual(source, apiSource);

function field() {
  const classes = new Set();
  return {
    value: '', textContent: '', className: '', checked: false, disabled: false,
    classList: {
      toggle(name, force) { force ? classes.add(name) : classes.delete(name); },
      contains(name) { return classes.has(name); },
      add(name) { classes.add(name); },
      remove(name) { classes.delete(name); }
    }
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

// 超限：提示显示实际字数与上限，按钮禁用
text.value = 'a'.repeat(86000);
api.refreshAiImportPanelV99();
assert.equal(hint.classList.contains('ai-hidden-v99'), false);
assert.match(hint.textContent, /86,000 字/);
assert.match(hint.textContent, /50,000 字限制/);
assert.match(hint.textContent, /当前选中文本/);
assert.equal(start.disabled, true);

// 恰好等于上限：不超限，提示隐藏
text.value = 'a'.repeat(50000);
api.refreshAiImportPanelV99();
assert.equal(hint.classList.contains('ai-hidden-v99'), true);
assert.equal(start.disabled, false);

// 未配置模型：按钮隐藏，提示也不单独出现
configure('');
text.value = 'a'.repeat(86000);
api.refreshAiImportPanelV99();
assert.equal(start.classList.contains('ai-hidden-v99'), true);
assert.equal(hint.classList.contains('ai-hidden-v99'), true);

console.log('ai import limit hint tests passed');
